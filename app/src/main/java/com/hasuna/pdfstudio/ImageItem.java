package com.hasuna.pdfstudio;

import android.net.Uri;

/** One picture in the list: the source plus a manual rotation in degrees. */
final class ImageItem {
    Uri uri;
    int rotation;

    ImageItem(Uri uri) {
        this.uri = uri;
    }
}
