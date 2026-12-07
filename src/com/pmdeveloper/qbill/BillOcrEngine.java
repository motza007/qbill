package com.pmdeveloper.qbill;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Offline QTensor receipt OCR runner (initializes nativeCreate + openthai22_text.qocr safely off UI thread).
 */
public final class BillOcrEngine {
    private final Context ctx;
    private final QBillModelManager modelMgr;
    private long handle = 0L;
    private boolean textLoaded = false;

    public BillOcrEngine(Context context) {
        this.ctx = context.getApplicationContext();
        this.modelMgr = new QBillModelManager(this.ctx);
    }

    public synchronized void ensureLoaded() throws Exception {
        if (handle == 0L) {
            int cpus = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors()));
            handle = QTensorOcrNative.nativeCreate(cpus);
            if (handle == 0L) throw new IllegalStateException("Cannot init QTensor engine");
        }
        if (!textLoaded) {
            File modelFile = modelMgr.ensureTextModel();
            int rc = QTensorOcrNative.nativeLoadText(handle, modelFile.getAbsolutePath());
            if (rc != 0) throw new IllegalStateException("OCR model load rc=" + rc);
            textLoaded = true;
        }
    }

    public synchronized String scanReceiptUri(Uri uri) throws Exception {
        ensureLoaded();
        File tmpJpg = new File(ctx.getCacheDir(), "qbill_scan_" + System.currentTimeMillis() + ".jpg");
        try {
            decodeScaledJpeg(uri, tmpJpg);
            String out = QTensorOcrNative.nativeRunTextFile(handle, tmpJpg.getAbsolutePath());
            return out == null ? "" : out;
        } finally {
            if (tmpJpg.exists()) tmpJpg.delete();
        }
    }

    private void decodeScaledJpeg(Uri uri, File outJpg) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot open image");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (maxDim / sample > 1600) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new IllegalStateException("Cannot decode receipt image");
        try (FileOutputStream fos = new FileOutputStream(outJpg)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.flush();
        } finally {
            bmp.recycle();
        }
    }

    public synchronized void close() {
        if (handle != 0L) {
            try { QTensorOcrNative.nativeDestroy(handle); } catch (Throwable ignored) {}
            handle = 0L;
            textLoaded = false;
        }
    }
}
