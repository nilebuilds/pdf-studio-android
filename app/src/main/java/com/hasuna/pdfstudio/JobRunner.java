package com.hasuna.pdfstudio;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs a PDF job off the main thread with a progress dialog and a result dialog. */
final class JobRunner {
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    private JobRunner() {
    }

    static void run(Activity a, List<ImageItem> images, List<Uri> pdfs, PdfEngine.Options o, String fileName) {
        View v = LayoutInflater.from(a).inflate(R.layout.dialog_progress, null);
        TextView txt = v.findViewById(R.id.progress_text);
        ProgressBar bar = v.findViewById(R.id.progress_bar);
        AlertDialog dlg = new MaterialAlertDialogBuilder(a).setView(v).setCancelable(false).create();
        dlg.show();
        POOL.execute(() -> {
            File tmp = new File(a.getCacheDir(), "job_" + System.nanoTime() + ".pdf");
            try {
                PdfEngine.Result r = PdfEngine.run(a, images, pdfs, o, tmp, (done, total) -> a.runOnUiThread(() -> {
                    bar.setIndeterminate(false);
                    bar.setMax(total);
                    bar.setProgress(done);
                    txt.setText(a.getString(R.string.progress_fmt, done, total));
                }));
                Uri saved = Storage.saveToDownloads(a, fileName, tmp, "application/pdf", o.folder);
                a.runOnUiThread(() -> {
                    dlg.dismiss();
                    showResult(a, fileName, r, saved, !o.password.isEmpty());
                });
            } catch (Exception e) {
                boolean prot = e.getMessage() != null && e.getMessage().contains("protected");
                a.runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(a, prot ? R.string.error_protected : R.string.error_generic, Toast.LENGTH_LONG).show();
                });
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        });
    }

    private static void showResult(Activity a, String name, PdfEngine.Result r, Uri uri, boolean locked) {
        StringBuilder msg = new StringBuilder(a.getString(R.string.saved_msg, name, Storage.humanSize(r.size)));
        if (locked) msg.append('\n').append(a.getString(R.string.saved_locked));
        if (!r.targetReached) msg.append("\n\n").append(a.getString(R.string.target_missed));
        new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.saved_title)
                .setMessage(msg)
                .setPositiveButton(R.string.open, (d, w) -> {
                    try {
                        a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(a, R.string.no_viewer, Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton(R.string.share, (d, w) -> a.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("application/pdf")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)))
                .setNegativeButton(R.string.close, null)
                .show();
    }
}
