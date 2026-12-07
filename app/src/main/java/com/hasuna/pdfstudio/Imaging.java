package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Bitmap helpers: decoding, page composition, document scanning filters and perspective crop. */
final class Imaging {
    static final int FILTER_ORIGINAL = 0;
    static final int FILTER_MAGIC = 1;
    static final int FILTER_BW = 2;

    private Imaging() {
    }

    /** Decodes a picture no larger than maxSide, applying EXIF orientation plus extraRotation. */
    static Bitmap decode(Context c, Uri uri, int maxSide, int extraRotation) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            int m = Math.max(o.outWidth, o.outHeight);
            while (m / (sample * 2) >= maxSide) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                b = BitmapFactory.decodeStream(in, null, o);
            }
            if (b == null) return null;
            int rot = (exifRotation(c, uri) + extraRotation) % 360;
            float sc = (float) maxSide / Math.max(b.getWidth(), b.getHeight());
            Matrix mx = new Matrix();
            if (sc < 1f) mx.postScale(sc, sc);
            if (rot != 0) mx.postRotate(rot);
            if (!mx.isIdentity()) {
                Bitmap n = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), mx, true);
                if (n != b) b.recycle();
                b = n;
            }
            return b;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    private static int exifRotation(Context c, Uri uri) {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            ExifInterface ex = new ExifInterface(in);
            switch (ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    static byte[] jpeg(Bitmap b, int quality) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(256 * 1024);
        b.compress(Bitmap.CompressFormat.JPEG, quality, o);
        return o.toByteArray();
    }

    /** Flattens onto white, then draws the optional text watermark and signature. */
    static Bitmap compose(Bitmap src, String watermark, Bitmap signature) {
        int w = src.getWidth(), h = src.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawColor(Color.WHITE);
        cv.drawBitmap(src, 0, 0, null);
        if (watermark != null && !watermark.trim().isEmpty()) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x45707080);
            p.setTextAlign(Paint.Align.CENTER);
            p.setFakeBoldText(true);
            p.setTextSize(100f);
            float tw = p.measureText(watermark);
            p.setTextSize(Math.min(100f * (w * 0.8f) / Math.max(tw, 1f), w * 0.14f));
            cv.save();
            cv.rotate(-35f, w / 2f, h / 2f);
            cv.drawText(watermark, w / 2f, h / 2f, p);
            cv.restore();
        }
        if (signature != null) {
            float sw = w * 0.28f;
            float sh = sw * signature.getHeight() / signature.getWidth();
            if (sh > h * 0.18f) {
                sh = h * 0.18f;
                sw = sh * signature.getWidth() / signature.getHeight();
            }
            float mr = w * 0.05f;
            RectF dst = new RectF(w - mr - sw, h - mr - sh, w - mr, h - mr);
            cv.drawBitmap(signature, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        return out;
    }

    // ---- scanner ----

    /** Perspective-corrects the quad (tl, tr, br, bl as x,y pairs) into a flat rectangle. */
    static Bitmap warp(Bitmap src, float[] q) {
        float wTop = dist(q[0], q[1], q[2], q[3]);
        float wBot = dist(q[6], q[7], q[4], q[5]);
        float hL = dist(q[0], q[1], q[6], q[7]);
        float hR = dist(q[2], q[3], q[4], q[5]);
        float w = Math.max(wTop, wBot), h = Math.max(hL, hR);
        float k = Math.min(1f, 2400f / Math.max(w, h));
        int ow = Math.max(50, Math.round(w * k)), oh = Math.max(50, Math.round(h * k));
        Matrix m = new Matrix();
        m.setPolyToPoly(q, 0, new float[]{0, 0, ow, 0, ow, oh, 0, oh}, 0, 4);
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawColor(Color.WHITE);
        cv.drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return out;
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    /**
     * Finds the page corners by looking for the large bright region (paper on a darker
     * surface). Returns tl, tr, br, bl in bitmap coordinates. Falls back to a small inset.
     */
    static float[] detectQuad(Bitmap src) {
        int bw = src.getWidth(), bh = src.getHeight();
        float[] fallback = {bw * .06f, bh * .06f, bw * .94f, bh * .06f, bw * .94f, bh * .94f, bw * .06f, bh * .94f};
        try {
            float k = 240f / Math.max(bw, bh);
            int w = Math.max(8, Math.round(bw * k)), h = Math.max(8, Math.round(bh * k));
            Bitmap s = Bitmap.createScaledBitmap(src, w, h, true);
            int[] px = new int[w * h];
            s.getPixels(px, 0, w, 0, 0, w, h);
            int[] hist = new int[256];
            int[] l = new int[w * h];
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                l[i] = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100;
                hist[l[i]]++;
            }
            int total = w * h;
            float sumAll = 0;
            for (int i = 0; i < 256; i++) sumAll += i * hist[i];
            float sumB = 0, wB = 0, best = -1;
            int thr = 128;
            for (int t = 0; t < 256; t++) {
                wB += hist[t];
                if (wB == 0) continue;
                float wF = total - wB;
                if (wF == 0) break;
                sumB += t * hist[t];
                float mB = sumB / wB, mF = (sumAll - sumB) / wF;
                float between = wB * wF * (mB - mF) * (mB - mF);
                if (between > best) {
                    best = between;
                    thr = t;
                }
            }
            double bTL = 1e9, bTR = -1e9, bBR = -1e9, bBL = 1e9;
            int[] pTL = null, pTR = null, pBR = null, pBL = null;
            int count = 0;
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    int i = y * w + x;
                    if (l[i] <= thr) continue;
                    // require a bright neighbourhood to ignore specks
                    if (l[i - 1] <= thr || l[i + 1] <= thr || l[i - w] <= thr || l[i + w] <= thr) continue;
                    count++;
                    int sum = x + y, diff = x - y;
                    if (sum < bTL) { bTL = sum; pTL = new int[]{x, y}; }
                    if (diff > bTR) { bTR = diff; pTR = new int[]{x, y}; }
                    if (sum > bBR) { bBR = sum; pBR = new int[]{x, y}; }
                    if (-diff > -bBL) { bBL = diff; pBL = new int[]{x, y}; }
                }
            }
            if (pTL == null || pTR == null || pBR == null || pBL == null) return fallback;
            float frac = count / (float) total;
            if (frac < 0.15f || frac > 0.97f) return fallback;
            float inv = 1f / k;
            return new float[]{pTL[0] * inv, pTL[1] * inv, pTR[0] * inv, pTR[1] * inv,
                    pBR[0] * inv, pBR[1] * inv, pBL[0] * inv, pBL[1] * inv};
        } catch (Exception | OutOfMemoryError e) {
            return fallback;
        }
    }

    /** Lighting fix: divides by the local paper brightness so shadows and uneven light vanish. */
    static Bitmap enhance(Bitmap src, int mode) {
        if (mode == FILTER_ORIGINAL) return src;
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int[] integ = new int[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            int rowSum = 0;
            for (int x = 0; x < w; x++) {
                int c = px[y * w + x];
                rowSum += (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100;
                integ[(y + 1) * (w + 1) + x + 1] = integ[y * (w + 1) + x + 1] + rowSum;
            }
        }
        int r = Math.max(8, Math.max(w, h) / 20);
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - r), y1 = Math.min(h, y + r + 1);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - r), x1 = Math.min(w, x + r + 1);
                int area = (x1 - x0) * (y1 - y0);
                int sum = integ[y1 * (w + 1) + x1] - integ[y0 * (w + 1) + x1]
                        - integ[y1 * (w + 1) + x0] + integ[y0 * (w + 1) + x0];
                float mean = Math.max(sum / (float) area, 30f);
                int c = px[y * w + x];
                int rr = Color.red(c), gg = Color.green(c), bb = Color.blue(c);
                if (mode == FILTER_BW) {
                    float lum = (rr * 30 + gg * 59 + bb * 11) / 100f;
                    float v = (lum / mean - 0.72f) / 0.22f;
                    v = v < 0 ? 0 : (v > 1 ? 1 : v);
                    int g = Math.round(v * 255f);
                    px[y * w + x] = Color.rgb(g, g, g);
                } else {
                    float gain = Math.min(3f, 238f / mean);
                    px[y * w + x] = Color.rgb(mag(rr, gain), mag(gg, gain), mag(bb, gain));
                }
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    private static int mag(int c, float gain) {
        float v = (c * gain - 128f) * 1.12f + 128f;
        return v < 0 ? 0 : (v > 255 ? 255 : Math.round(v));
    }
}
