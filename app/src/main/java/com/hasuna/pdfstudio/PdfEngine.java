package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Builds PDFs from images or other PDFs, optionally shrinking to a target size. */
final class PdfEngine {

    static final int MODE_IMAGES = 0, MODE_ID = 1, MODE_MERGE = 2, MODE_PAGES = 3;

    static final class Level {
        final int maxSide, jpegQuality;

        Level(int maxSide, int jpegQuality) {
            this.maxSide = maxSide;
            this.jpegQuality = jpegQuality;
        }
    }

    /** Ladder used when shrinking to a target size, best quality first. */
    static final Level[] LADDER = {
            new Level(3000, 92), new Level(2600, 85), new Level(2200, 78), new Level(1800, 70),
            new Level(1500, 62), new Level(1250, 54), new Level(1050, 46), new Level(880, 40),
            new Level(740, 34), new Level(620, 28), new Level(520, 22), new Level(420, 18)};

    static final class Options {
        int mode;
        int pageSize;      // 0 A4, 1 A5, 2 Letter, 3 Legal, 4 fit image
        int orientation;   // 0 auto, 1 portrait, 2 landscape
        int margin;        // points
        int quality = 75;  // 30..100
        String watermark = "";
        Bitmap signature;
        boolean signatureAllPages;
        boolean pageNumbers;
        String password = "";
        long targetBytes;  // 0 = no limit
        String folder = "";   // optional sub-folder inside Downloads/PDF Studio
        Uri pdfSource;         // MODE_PAGES: source document
        List<int[]> pages;     // MODE_PAGES: {pageIndex, rotationDegrees}
    }

    static final class Result {
        long size;
        boolean targetReached = true;
        int pages;
    }

    interface Progress {
        void onProgress(int done, int total);
    }

    static Level levelFromQuality(int q) {
        float t = (Math.max(30, Math.min(100, q)) - 30) / 70f;
        return new Level(Math.round(900 + t * 2100), Math.round(40 + t * 52));
    }

    /** Runs the job, shrinking when a target size is set. The finished PDF is written to out. */
    static Result run(Context c, List<ImageItem> images, List<Uri> pdfs, Options o, File out, Progress p)
            throws IOException {
        Result r = new Result();
        if (o.targetBytes <= 0) {
            r.pages = build(c, images, pdfs, o, levelFromQuality(o.quality), out, p);
            r.size = out.length();
            return r;
        }
        // Binary search the ladder for the best level that fits the target.
        int lo = 0, hi = LADDER.length - 1, bestIdx = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            r.pages = build(c, images, pdfs, o, LADDER[mid], out, p);
            if (out.length() <= o.targetBytes) {
                bestIdx = mid;
                hi = mid - 1;
            } else {
                lo = mid + 1;
            }
        }
        if (bestIdx < 0) {
            r.targetReached = false;
            bestIdx = LADDER.length - 1;
        }
        r.pages = build(c, images, pdfs, o, LADDER[bestIdx], out, p);
        r.size = out.length();
        return r;
    }

    private static int build(Context c, List<ImageItem> images, List<Uri> pdfs, Options o, Level lv,
                             File out, Progress p) throws IOException {
        try (PdfWriter w = new PdfWriter(new BufferedOutputStream(new FileOutputStream(out), 1 << 16),
                o.password)) {
            if (o.mode == MODE_MERGE) {
                mergeInto(c, pdfs, o, lv, w, p);
            } else if (o.mode == MODE_PAGES) {
                pagesInto(c, o, lv, w, p);
            } else if (o.mode == MODE_ID) {
                idCardInto(c, images, o, lv, w, p);
            } else {
                imagesInto(c, images, o, lv, w, p);
            }
            w.finish();
            return w.pageCount();
        }
    }

    private static void imagesInto(Context c, List<ImageItem> items, Options o, Level lv, PdfWriter w,
                                   Progress p) throws IOException {
        int n = items.size();
        for (int i = 0; i < n; i++) {
            ImageItem it = items.get(i);
            Bitmap src = Imaging.decode(c, it.uri, lv.maxSide, it.rotation);
            if (src == null) throw new IOException("decode");
            float iw = src.getWidth(), ih = src.getHeight();
            float pw, ph;
            if (o.pageSize == 4) {
                float k = 842f / Math.max(iw, ih);
                pw = iw * k;
                ph = ih * k;
            } else {
                float[] base = baseSize(o.pageSize);
                boolean landscape = o.orientation == 2 || (o.orientation == 0 && iw > ih);
                pw = landscape ? base[1] : base[0];
                ph = landscape ? base[0] : base[1];
            }
            float aw = pw - 2 * o.margin, ah = ph - 2 * o.margin;
            float s = Math.min(aw / iw, ah / ih);
            float dw = iw * s, dh = ih * s;
            boolean sig = o.signature != null && (o.signatureAllPages || i == n - 1);
            Bitmap page = Imaging.compose(src, o.watermark, sig ? o.signature : null);
            src.recycle();
            PdfWriter.Placement pl = place(Imaging.jpeg(page, lv.jpegQuality), page.getWidth(), page.getHeight(),
                    (pw - dw) / 2f, (ph - dh) / 2f, dw, dh, false);
            page.recycle();
            List<PdfWriter.Placement> list = new ArrayList<>();
            list.add(pl);
            if (o.pageNumbers) list.add(numberStamp(pw, i + 1, n));
            w.addPage(pw, ph, list);
            if (p != null) p.onProgress(i + 1, n);
        }
    }

    private static void idCardInto(Context c, List<ImageItem> items, Options o, Level lv, PdfWriter w,
                                   Progress p) throws IOException {
        float pw = 595f, ph = 842f;
        float cardW = 242.6f;
        List<PdfWriter.Placement> list = new ArrayList<>();
        float top = ph - 110f;
        for (int i = 0; i < items.size() && i < 2; i++) {
            ImageItem it = items.get(i);
            Bitmap src = Imaging.decode(c, it.uri, Math.min(lv.maxSide, 1600), it.rotation);
            if (src == null) throw new IOException("decode");
            float cardH = cardW * src.getHeight() / src.getWidth();
            Bitmap page = Imaging.compose(src, "", null);
            src.recycle();
            top -= cardH;
            list.add(place(Imaging.jpeg(page, lv.jpegQuality), page.getWidth(), page.getHeight(),
                    (pw - cardW) / 2f, top, cardW, cardH, true));
            page.recycle();
            top -= 36f;
            if (p != null) p.onProgress(i + 1, 2);
        }
        w.addPage(pw, ph, list);
    }

    private static void mergeInto(Context c, List<Uri> pdfs, Options o, Level lv, PdfWriter w, Progress p)
            throws IOException {
        int total = 0;
        for (Uri u : pdfs) total += pageCount(c, u);
        int done = 0;
        for (Uri u : pdfs) {
            try (ParcelFileDescriptor fd = c.getContentResolver().openFileDescriptor(u, "r");
                 PdfRenderer r = new PdfRenderer(fd)) {
                for (int i = 0; i < r.getPageCount(); i++) {
                    try (PdfRenderer.Page pg = r.openPage(i)) {
                        float pw = pg.getWidth(), ph = pg.getHeight();
                        float k = lv.maxSide / Math.max(pw, ph);
                        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(pw * k)), Math.max(1, Math.round(ph * k)),
                                Bitmap.Config.ARGB_8888);
                        b.eraseColor(0xFFFFFFFF);
                        pg.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        Bitmap page = Imaging.compose(b, o.watermark, null);
                        b.recycle();
                        List<PdfWriter.Placement> list = new ArrayList<>();
                        list.add(place(Imaging.jpeg(page, lv.jpegQuality), page.getWidth(), page.getHeight(),
                                0, 0, pw, ph, false));
                        page.recycle();
                        done++;
                        if (o.pageNumbers) list.add(numberStamp(pw, done, total));
                        w.addPage(pw, ph, list);
                        if (p != null) p.onProgress(done, total);
                    }
                }
            } catch (SecurityException e) {
                throw new IOException("protected", e);
            }
        }
    }

    private static void pagesInto(Context c, Options o, Level lv, PdfWriter w, Progress p) throws IOException {
        try (ParcelFileDescriptor fd = c.getContentResolver().openFileDescriptor(o.pdfSource, "r");
             PdfRenderer r = new PdfRenderer(fd)) {
            int n = o.pages.size();
            for (int i = 0; i < n; i++) {
                int[] spec = o.pages.get(i);
                Bitmap page = renderPage(r, spec[0], spec[1], lv.maxSide, o.watermark);
                boolean swap = spec[1] % 180 != 0;
                float pw, ph;
                try (PdfRenderer.Page pg = r.openPage(spec[0])) {
                    pw = swap ? pg.getHeight() : pg.getWidth();
                    ph = swap ? pg.getWidth() : pg.getHeight();
                }
                List<PdfWriter.Placement> list = new ArrayList<>();
                list.add(place(Imaging.jpeg(page, lv.jpegQuality), page.getWidth(), page.getHeight(), 0, 0, pw, ph, false));
                page.recycle();
                if (o.pageNumbers) list.add(numberStamp(pw, i + 1, n));
                w.addPage(pw, ph, list);
                if (p != null) p.onProgress(i + 1, n);
            }
        } catch (SecurityException e) {
            throw new IOException("protected", e);
        }
    }

    /** Renders one page to a bitmap whose long side is maxSide, rotated clockwise by rotation degrees. */
    static Bitmap renderPage(PdfRenderer r, int index, int rotation, int maxSide, String watermark) {
        try (PdfRenderer.Page pg = r.openPage(index)) {
            float k = maxSide / (float) Math.max(pg.getWidth(), pg.getHeight());
            Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(pg.getWidth() * k)),
                    Math.max(1, Math.round(pg.getHeight() * k)), Bitmap.Config.ARGB_8888);
            b.eraseColor(0xFFFFFFFF);
            pg.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            if (rotation % 360 != 0) {
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.postRotate(rotation);
                Bitmap rb = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                b.recycle();
                b = rb;
            }
            Bitmap out = Imaging.compose(b, watermark, null);
            b.recycle();
            return out;
        }
    }

    static int pageCount(Context c, Uri u) {
        try (ParcelFileDescriptor fd = c.getContentResolver().openFileDescriptor(u, "r");
             PdfRenderer r = new PdfRenderer(fd)) {
            return r.getPageCount();
        } catch (Exception e) {
            return 0;
        }
    }

    // ---- helpers ----

    private static float[] baseSize(int idx) {
        switch (idx) {
            case 1:
                return new float[]{420f, 595f};
            case 2:
                return new float[]{612f, 792f};
            case 3:
                return new float[]{612f, 1008f};
            default:
                return new float[]{595f, 842f};
        }
    }

    private static PdfWriter.Placement place(byte[] jpeg, int pw, int ph, float x, float y, float w, float h,
                                             boolean border) {
        PdfWriter.Placement p = new PdfWriter.Placement();
        p.jpeg = jpeg;
        p.pw = pw;
        p.ph = ph;
        p.x = x;
        p.y = y;
        p.w = w;
        p.h = h;
        p.border = border;
        return p;
    }

    /** Page number badge rendered as a tiny image so no font is needed in the PDF. */
    private static PdfWriter.Placement numberStamp(float pageW, int n, int total) {
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(36f);
        paint.setColor(0xFF555555);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        String text = n + " / " + total;
        int w = 220, h = 56;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        cv.drawColor(0xFFFFFFFF);
        cv.drawText(text, w / 2f, 40f, paint);
        byte[] jpg = Imaging.jpeg(b, 90);
        b.recycle();
        return place(jpg, w, h, (pageW - 55f) / 2f, 8f, 55f, 14f, false);
    }
}
