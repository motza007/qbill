package com.pmdeveloper.qbill;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.pmdeveloper.qbill.BillModels.BillSession;
import com.pmdeveloper.qbill.BillModels.DinerShare;
import com.pmdeveloper.qbill.BillModels.SplitResult;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates crisp EMVCo PromptPay QR bitmaps via ZXing and 2.5D Liquid Glass LINE Split Cards (1080x1920 PNG).
 */
public final class QrAndCardExporter {
    private QrAndCardExporter() {}

    public static Bitmap renderQrBitmap(String payload, int sizePx) {
        if (payload == null || payload.isEmpty()) return null;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            BitMatrix bm = new MultiFormatWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints);
            int w = bm.getWidth();
            int h = bm.getHeight();
            int[] pixels = new int[w * h];
            int fg = Color.parseColor("#0F291E");
            for (int y = 0; y < h; y++) {
                int off = y * w;
                for (int x = 0; x < w; x++) {
                    pixels[off + x] = bm.get(x, y) ? fg : Color.WHITE;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void exportSplitCardPng(
            Context ctx, BillSession session, SplitResult res, double qrAmount, String targetLabel, File outPng) throws Exception {
        int w = 1080;
        int h = 1600;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Soft ceramic mint-cream gradient background + floating Matcha/Tangerine orbs
        p.setShader(new LinearGradient(0f, 0f, w, h,
                Color.parseColor("#E8FBF3"), Color.parseColor("#FFF4E8"), Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h, p);

        p.setShader(new RadialGradient(880f, 260f, 340f,
                Color.argb(115, 16, 185, 129), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawCircle(880f, 260f, 340f, p);

        p.setShader(new RadialGradient(220f, 1280f, 360f,
                Color.argb(115, 249, 115, 22), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawCircle(220f, 1280f, 360f, p);
        p.setShader(null);

        // Main frosted 2.5D white-mint card
        p.setColor(Color.argb(232, 255, 255, 255));
        p.setShadowLayer(28f, 0f, 14f, Color.argb(65, 13, 148, 136));
        c.drawRoundRect(new RectF(72f, 80f, w - 72f, h - 80f), 44f, 44f, p);
        p.clearShadowLayer();

        boolean isThai = AppLang.isThai(ctx);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setColor(Color.parseColor("#0D9488"));
        tp.setTextSize(32f);
        c.drawText("QBill", 126f, 154f, tp);

        tp.setColor(Color.parseColor("#132A20"));
        tp.setTextSize(48f);
        String title = (session.restaurantName == null || session.restaurantName.trim().isEmpty())
                ? AppLang.t(ctx, "Dining Bill")
                : session.restaurantName.trim();
        c.drawText(title.length() > 26 ? title.substring(0, 26) : title, 126f, 218f, tp);

        tp.setTypeface(Typeface.DEFAULT);
        tp.setColor(Color.parseColor("#4B6B5B"));
        tp.setTextSize(30f);
        String meta = String.format(Locale.US, "%s ฿%,.2f  |  SC %.0f%%  VAT %.0f%%",
                isThai ? "รวมบิล" : "Total", res.grandTotal, session.serviceChargePct,
                session.vatIncluded ? 0.0 : session.vatPct);
        c.drawText(meta, 126f, 268f, tp);

        // Per-person shares breakdown
        float y = 330f;
        int maxRows = Math.min(res.shares.size(), 8);
        for (int i = 0; i < maxRows; i++) {
            DinerShare ds = res.shares.get(i);
            p.setColor(Color.parseColor("#F1FAF5"));
            c.drawRoundRect(new RectF(116f, y, w - 116f, y + 76f), 24f, 24f, p);

            tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tp.setColor(Color.parseColor("#132A20"));
            tp.setTextSize(32f);
            String dName = ds.diner.name + (ds.diner.paid ? (isThai ? " (จ่ายแล้ว)" : " (Paid)") : "");
            c.drawText(dName, 146f, y + 49f, tp);

            tp.setColor(ds.diner.paid ? Color.parseColor("#6B7280") : Color.parseColor("#059669"));
            String amtStr = String.format(Locale.US, "฿%,.2f", ds.total);
            float aw = tp.measureText(amtStr);
            c.drawText(amtStr, w - 146f - aw, y + 49f, tp);
            y += 92f;
        }

        // PromptPay QR block at bottom if valid PromptPay ID set
        String payload = PromptPayQr.buildPayload(session.promptPayId, qrAmount);
        if (!payload.isEmpty()) {
            Bitmap qrBmp = renderQrBitmap(payload, 420);
            if (qrBmp != null) {
                float qrTop = Math.max(y + 24f, h - 590f);
                float qrLeft = (w - 420f) / 2f;
                p.setColor(Color.WHITE);
                p.setShadowLayer(18f, 0f, 8f, Color.argb(45, 0, 0, 0));
                c.drawRoundRect(new RectF(qrLeft - 24f, qrTop - 24f, qrLeft + 444f, qrTop + 444f), 32f, 32f, p);
                p.clearShadowLayer();
                c.drawBitmap(qrBmp, qrLeft, qrTop, null);
                qrBmp.recycle();

                tp.setTextSize(30f);
                tp.setColor(Color.parseColor("#0F766E"));
                String ppLine = "PromptPay: " + PromptPayQr.normalizeDisplayId(session.promptPayId)
                        + (targetLabel != null && !targetLabel.isEmpty() ? "  •  " + targetLabel : "");
                float pw = tp.measureText(ppLine);
                c.drawText(ppLine, (w - pw) / 2f, qrTop + 478f, tp);
            }
        }

        File parent = outPng.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(outPng)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
        } finally {
            bmp.recycle();
        }
    }

    public static Uri savePngToDownloads(Context ctx, String fileName, File srcPng) throws Exception {
        byte[] bytes = java.nio.file.Files.readAllBytes(srcPng.toPath());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver cr = ctx.getContentResolver();
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Downloads.MIME_TYPE, "image/png");
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/QBill");
            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("Cannot create download entry");
            try (OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("Cannot open download stream");
                out.write(bytes);
                out.flush();
            }
            return uri;
        }
        File dir = new File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "QBill");
        if (!dir.exists()) dir.mkdirs();
        File dst = new File(dir, fileName);
        try (FileOutputStream fos = new FileOutputStream(dst)) {
            fos.write(bytes);
            fos.flush();
        }
        return Uri.fromFile(dst);
    }
}
