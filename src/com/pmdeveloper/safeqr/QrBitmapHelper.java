package com.pmdeveloper.safeqr;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public final class QrBitmapHelper {

    private QrBitmapHelper() {}

    public static String decodeQrFromUri(Context ctx, Uri uri) throws Exception {
        BitmapFactory.Options bo = new BitmapFactory.Options();
        bo.inJustDecodeBounds = true;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(is, null, bo); }
        int s = 1;
        while ((bo.outWidth / s) > 1400 || (bo.outHeight / s) > 1400) s *= 2;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = s;
        Bitmap bmp;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) { bmp = BitmapFactory.decodeStream(is, null, o); }
        if (bmp == null) throw new IllegalStateException("Cannot decode image");

        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        bmp.recycle();

        LuminanceSource src = new RGBLuminanceSource(w, h, px);
        BinaryBitmap bb = new BinaryBitmap(new HybridBinarizer(src));
        Result res = new MultiFormatReader().decode(bb);
        return res.getText();
    }

    public static Bitmap mintStyledQrCard(String payload, String title, String subtitle, int accentColor) throws Exception {
        int cw = 900, ch = 1120;
        Bitmap out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFFF6FBFE);

        Paint cardP = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardP.setColor(Color.WHITE);
        cardP.setShadowLayer(22f, 0f, 8f, 0x220284C7);
        c.drawRoundRect(new RectF(56f, 56f, cw - 56f, ch - 56f), 44f, 44f, cardP);

        Paint hdrP = new Paint(Paint.ANTI_ALIAS_FLAG);
        hdrP.setColor(accentColor);
        c.drawRoundRect(new RectF(96f, 96f, cw - 96f, 224f), 28f, 28f, hdrP);

        Paint tP = new Paint(Paint.ANTI_ALIAS_FLAG);
        tP.setColor(Color.WHITE);
        tP.setTextSize(42f);
        tP.setTextAlign(Paint.Align.CENTER);
        tP.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        c.drawText(title != null ? title : "SafeQR Card", cw * 0.5f, 174f, tP);

        int qrSz = 620;
        BitMatrix bm = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, qrSz, qrSz);
        Bitmap qrBmp = Bitmap.createBitmap(qrSz, qrSz, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < qrSz; y++) {
            for (int x = 0; x < qrSz; x++) {
                qrBmp.setPixel(x, y, bm.get(x, y) ? 0xFF0F172A : Color.WHITE);
            }
        }
        c.drawBitmap(qrBmp, (cw - qrSz) * 0.5f, 270f, null);
        qrBmp.recycle();

        Paint subP = new Paint(Paint.ANTI_ALIAS_FLAG);
        subP.setColor(0xFF475569);
        subP.setTextSize(30f);
        subP.setTextAlign(Paint.Align.CENTER);
        c.drawText(subtitle != null ? subtitle : "Zero-Expiry Offline QR", cw * 0.5f, 975f, subP);
        return out;
    }

    public static Uri saveCardPng(Context ctx, Bitmap bmp) throws Exception {
        String name = "SafeQR_" + System.currentTimeMillis() + ".png";
        File outFile = new File(AppShareProvider.getExportsDir(ctx), name);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SafeQR");
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri u = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (u != null) {
                try (OutputStream out = ctx.getContentResolver().openOutputStream(u)) {
                    if (out != null) bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                cv.clear();
                cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                ctx.getContentResolver().update(u, cv, null, null);
            }
        } catch (Throwable ignored) {}
        return AppShareProvider.buildUri(name);
    }
}
