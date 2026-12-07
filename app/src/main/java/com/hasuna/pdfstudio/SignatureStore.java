package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;

/** Keeps one saved signature (transparent PNG) in private app storage for one-tap reuse. */
final class SignatureStore {
    private SignatureStore() {
    }

    private static File file(Context c) {
        return new File(c.getFilesDir(), "signature.png");
    }

    static Bitmap load(Context c) {
        File f = file(c);
        return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    static void save(Context c, Bitmap b) {
        try (FileOutputStream o = new FileOutputStream(file(c))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        } catch (Exception ignored) {
        }
    }
}
