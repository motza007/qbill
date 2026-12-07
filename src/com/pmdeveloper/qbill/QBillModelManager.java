package com.pmdeveloper.qbill;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Unpacks and validates the bundled QTensor Thai/EN Text OCR model (openthai22_text.qocr ~8.2 MB).
 */
public final class QBillModelManager {
    public static final String ASSET_TEXT = "models/openthai22_text.qocr";
    public static final String FILE_TEXT = "openthai22_text.qocr";

    private final Context ctx;
    private final File modelsDir;

    public QBillModelManager(Context context) {
        this.ctx = context.getApplicationContext();
        this.modelsDir = new File(this.ctx.getFilesDir(), "models");
        if (!this.modelsDir.exists()) this.modelsDir.mkdirs();
    }

    public File ensureTextModel() throws IOException {
        if (!modelsDir.exists()) modelsDir.mkdirs();
        File dst = new File(modelsDir, FILE_TEXT);
        if (dst.exists() && dst.length() >= 1024L * 1024L) return dst;
        File tmp = new File(modelsDir, FILE_TEXT + ".tmp");
        try (InputStream in = ctx.getAssets().open(ASSET_TEXT);
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        if (dst.exists()) dst.delete();
        if (!tmp.renameTo(dst)) throw new IOException("Cannot finalize model file");
        return dst;
    }
}
