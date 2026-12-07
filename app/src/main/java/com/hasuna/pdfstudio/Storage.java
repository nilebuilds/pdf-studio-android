package com.hasuna.pdfstudio;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/** Saves finished files into Downloads/PDF Studio through MediaStore (no permissions needed). */
final class Storage {
    static final String FOLDER = "PDF Studio";

    private Storage() {
    }

    static Uri saveToDownloads(Context c, String name, File src, String mime) throws IOException {
        return saveToDownloads(c, name, src, mime, "");
    }

    static Uri saveToDownloads(Context c, String name, File src, String mime, String sub) throws IOException {
        ContentResolver cr = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER
                + (sub == null || sub.trim().isEmpty() ? "" : "/" + sub.trim().replaceAll("[\\\\/:*?\"<>|]", "_")));
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("insert");
        try (InputStream in = new FileInputStream(src); OutputStream out = cr.openOutputStream(uri)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException e) {
            cr.delete(uri, null, null);
            throw e;
        }
        ContentValues done = new ContentValues();
        done.put(MediaStore.MediaColumns.IS_PENDING, 0);
        cr.update(uri, done, null, null);
        return uri;
    }

    static String humanSize(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.0f KB", b / 1024f);
        return String.format(Locale.US, "%.2f MB", b / 1048576f);
    }

    static String safeName(String raw, String fallback) {
        String s = raw == null ? "" : raw.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (s.isEmpty()) s = fallback;
        if (!s.toLowerCase(Locale.ROOT).endsWith(".pdf")) s += ".pdf";
        return s;
    }
}
