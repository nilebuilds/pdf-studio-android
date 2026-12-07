package com.hasuna.pdfstudio;

import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Split, reorder and export pages of one existing PDF. */
public class PagesActivity extends AppCompatActivity {
    static final String EXTRA_KIND = "kind";
    static final int SPLIT = 0, REORDER = 1, TO_IMAGES = 2;

    private static final class Page {
        int index;
        int rotation;
        boolean selected = true;

        Page(int i) {
            index = i;
        }
    }

    private int kind;
    private final List<Page> pages = new ArrayList<>();
    private Uri source;
    private String sourceName = "";
    private PdfRenderer renderer;
    private ParcelFileDescriptor fd;
    private final ExecutorService renderPool = Executors.newSingleThreadExecutor(); // PdfRenderer is single-threaded
    private final ExecutorService jobPool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<>(80);
    private RecyclerView.Adapter<Holder> adapter;
    private TextView count, empty;
    private OptionsPanel panel;

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) load(uri);
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_list);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.bottom_bar));
        kind = getIntent().getIntExtra(EXTRA_KIND, SPLIT);
        int titleRes = kind == SPLIT ? R.string.split_pdf : kind == REORDER ? R.string.reorder_pdf : R.string.pdf_to_images;
        ((TextView) findViewById(R.id.title)).setText(titleRes);
        count = findViewById(R.id.count);
        empty = findViewById(R.id.empty);
        empty.setText(R.string.empty_pages);
        ((TextView) findViewById(R.id.hint)).setText(kind == REORDER ? R.string.pages_hint_reorder : R.string.pages_hint_select);
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.btn_add)).setText(R.string.pick_pdf);
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.btn_convert)).setText(
                kind == SPLIT ? R.string.btn_split : kind == REORDER ? R.string.btn_save : R.string.btn_export);
        findViewById(R.id.btn_camera).setVisibility(View.GONE);
        if (kind == SPLIT) findViewById(R.id.btn_settings).setVisibility(View.GONE);
        panel = new OptionsPanel(this, PdfEngine.MODE_PAGES, getString(R.string.default_name));
        findViewById(R.id.btn_settings).setOnClickListener(v -> panel.show());
        if (kind == TO_IMAGES) findViewById(R.id.btn_settings).setVisibility(View.GONE);

        RecyclerView rv = findViewById(R.id.list);
        rv.setLayoutManager(new GridLayoutManager(this, Ui.gridSpan(this)));
        adapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new Holder(LayoutInflater.from(PagesActivity.this).inflate(R.layout.item_image, p, false));
            }

            @Override
            public void onBindViewHolder(@NonNull Holder h, int pos) {
                Page pg = pages.get(pos);
                h.badge.setText(String.valueOf(pg.index + 1));
                h.remove.setVisibility(kind == REORDER ? View.VISIBLE : View.GONE);
                h.rotate.setVisibility(kind == REORDER ? View.VISIBLE : View.GONE);
                applySelection(h, pg);
                String key = pg.index + "#" + pg.rotation;
                h.thumb.setTag(key);
                Bitmap c = cache.get(key);
                if (c != null) {
                    h.thumb.setImageBitmap(c);
                } else {
                    h.thumb.setImageDrawable(null);
                    renderPool.execute(() -> {
                        if (renderer == null) return;
                        Bitmap bm;
                        try {
                            bm = PdfEngine.renderPage(renderer, pg.index, pg.rotation, 360, null);
                        } catch (Exception | OutOfMemoryError e) {
                            return;
                        }
                        cache.put(key, bm);
                        main.post(() -> {
                            if (key.equals(h.thumb.getTag())) h.thumb.setImageBitmap(bm);
                        });
                    });
                }
                h.itemView.setOnClickListener(v -> {
                    int p = h.getBindingAdapterPosition();
                    if (p < 0 || kind == REORDER) return;
                    pages.get(p).selected = !pages.get(p).selected;
                    applySelection(h, pages.get(p));
                    refreshCount();
                });
                h.remove.setOnClickListener(v -> {
                    int p = h.getBindingAdapterPosition();
                    if (p < 0) return;
                    pages.remove(p);
                    notifyDataSetChanged();
                    refreshCount();
                });
                h.rotate.setOnClickListener(v -> {
                    int p = h.getBindingAdapterPosition();
                    if (p < 0) return;
                    pages.get(p).rotation = (pages.get(p).rotation + 90) % 360;
                    notifyItemChanged(p);
                });
            }

            @Override
            public int getItemCount() {
                return pages.size();
            }
        };
        rv.setAdapter(adapter);
        if (kind == REORDER) {
            new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                    ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.START | ItemTouchHelper.END, 0) {
                @Override
                public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder f, @NonNull RecyclerView.ViewHolder t) {
                    int a = f.getBindingAdapterPosition(), c = t.getBindingAdapterPosition();
                    pages.add(c, pages.remove(a));
                    adapter.notifyItemMoved(a, c);
                    return true;
                }

                @Override
                public void onSwiped(@NonNull RecyclerView.ViewHolder v, int d) {
                }

                @Override
                public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v) {
                    super.clearView(r, v);
                    adapter.notifyDataSetChanged();
                }
            }).attachToRecyclerView(rv);
        }
        findViewById(R.id.btn_add).setOnClickListener(v -> picker.launch(new String[]{"application/pdf"}));
        findViewById(R.id.btn_convert).setOnClickListener(v -> act());
        refreshCount();
    }

    private static final class Holder extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView badge;
        final View remove, rotate;

        Holder(View v) {
            super(v);
            thumb = v.findViewById(R.id.thumb);
            badge = v.findViewById(R.id.badge);
            remove = v.findViewById(R.id.btn_remove);
            rotate = v.findViewById(R.id.btn_rotate);
        }
    }

    private void applySelection(Holder h, Page pg) {
        boolean on = kind == REORDER || pg.selected;
        h.itemView.setAlpha(on ? 1f : 0.35f);
        if (h.itemView instanceof MaterialCardView) {
            MaterialCardView cv = (MaterialCardView) h.itemView;
            cv.setStrokeWidth(on && kind != REORDER ? 4 : 0);
            cv.setStrokeColor(getColor(R.color.accent));
        }
    }

    private void load(Uri uri) {
        closeRenderer();
        try {
            fd = getContentResolver().openFileDescriptor(uri, "r");
            renderer = new PdfRenderer(fd);
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_protected, Toast.LENGTH_LONG).show();
            return;
        }
        source = uri;
        sourceName = "";
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) sourceName = c.getString(i).replaceAll("(?i)\\.pdf$", "");
            }
        } catch (Exception ignored) {
        }
        cache.evictAll();
        pages.clear();
        for (int i = 0; i < renderer.getPageCount(); i++) pages.add(new Page(i));
        adapter.notifyDataSetChanged();
        refreshCount();
    }

    private void refreshCount() {
        empty.setVisibility(pages.isEmpty() ? View.VISIBLE : View.GONE);
        if (kind == REORDER) {
            count.setText(getString(R.string.n_pages, pages.size()));
        } else {
            int n = 0;
            for (Page p : pages) if (p.selected) n++;
            count.setText(getString(R.string.n_selected, n, pages.size()));
        }
    }

    private List<int[]> chosen() {
        List<int[]> l = new ArrayList<>();
        for (Page p : pages) if (kind == REORDER || p.selected) l.add(new int[]{p.index, p.rotation});
        return l;
    }

    private void act() {
        List<int[]> sel = chosen();
        if (source == null || sel.isEmpty()) {
            Toast.makeText(this, R.string.need_pages, Toast.LENGTH_SHORT).show();
            return;
        }
        String base = sourceName.isEmpty() ? getString(R.string.default_name) : sourceName;
        if (kind == SPLIT) {
            new MaterialAlertDialogBuilder(this)
                    .setItems(new CharSequence[]{getString(R.string.split_as_one), getString(R.string.split_each)}, (d, which) -> {
                        if (which == 0) runOne(sel, base + "_extract");
                        else runEach(sel, base);
                    }).show();
        } else if (kind == REORDER) {
            runOne(sel, panel.fileName(base + "_new"));
        } else {
            runImages(sel, base);
        }
    }

    private void runOne(List<int[]> sel, String name) {
        PdfEngine.Options o;
        try {
            o = kind == REORDER ? panel.read(PdfEngine.MODE_PAGES) : new PdfEngine.Options();
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, R.string.error_password, Toast.LENGTH_LONG).show();
            return;
        }
        o.mode = PdfEngine.MODE_PAGES;
        o.pdfSource = source;
        o.pages = sel;
        o.quality = 100;
        JobRunner.run(this, null, null, o, Storage.safeName(name, getString(R.string.default_name)));
    }

    /** One PDF per page, saved into a sub-folder named after the source file. */
    private void runEach(List<int[]> sel, String base) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_progress, null);
        TextView txt = v.findViewById(R.id.progress_text);
        android.widget.ProgressBar bar = v.findViewById(R.id.progress_bar);
        androidx.appcompat.app.AlertDialog dlg = new MaterialAlertDialogBuilder(this).setView(v).setCancelable(false).create();
        dlg.show();
        jobPool.execute(() -> {
            int done = 0;
            try {
                for (int[] spec : sel) {
                    PdfEngine.Options o = new PdfEngine.Options();
                    o.mode = PdfEngine.MODE_PAGES;
                    o.pdfSource = source;
                    o.pages = new ArrayList<>();
                    o.pages.add(spec);
                    o.quality = 100;
                    File tmp = new File(getCacheDir(), "split_" + System.nanoTime() + ".pdf");
                    try {
                        PdfEngine.run(this, null, null, o, tmp, null);
                        Storage.saveToDownloads(this, Storage.safeName(base + "_p" + (spec[0] + 1), "page"), tmp,
                                "application/pdf", base);
                    } finally {
                        //noinspection ResultOfMethodCallIgnored
                        tmp.delete();
                    }
                    done++;
                    final int d = done;
                    runOnUiThread(() -> {
                        bar.setIndeterminate(false);
                        bar.setMax(sel.size());
                        bar.setProgress(d);
                        txt.setText(getString(R.string.progress_fmt, d, sel.size()));
                    });
                }
                final int total = done;
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, getString(R.string.exported_msg, total), Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, R.string.error_generic, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void runImages(List<int[]> sel, String base) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_progress, null);
        TextView txt = v.findViewById(R.id.progress_text);
        android.widget.ProgressBar bar = v.findViewById(R.id.progress_bar);
        androidx.appcompat.app.AlertDialog dlg = new MaterialAlertDialogBuilder(this).setView(v).setCancelable(false).create();
        dlg.show();
        jobPool.execute(() -> {
            int done = 0;
            try {
                // Own renderer: the thumbnail renderer lives on another thread.
                try (ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(source, "r");
                     PdfRenderer r = new PdfRenderer(pfd)) {
                    for (int[] spec : sel) {
                        Bitmap bm = PdfEngine.renderPage(r, spec[0], spec[1], 2200, null);
                        File tmp = new File(getCacheDir(), "img_" + System.nanoTime() + ".jpg");
                        try (FileOutputStream o = new FileOutputStream(tmp)) {
                            bm.compress(Bitmap.CompressFormat.JPEG, 92, o);
                        }
                        bm.recycle();
                        try {
                            Storage.saveToDownloads(this, base + "_p" + (spec[0] + 1) + ".jpg", tmp, "image/jpeg", base);
                        } finally {
                            //noinspection ResultOfMethodCallIgnored
                            tmp.delete();
                        }
                        done++;
                        final int d = done;
                        runOnUiThread(() -> {
                            bar.setIndeterminate(false);
                            bar.setMax(sel.size());
                            bar.setProgress(d);
                            txt.setText(getString(R.string.progress_fmt, d, sel.size()));
                        });
                    }
                }
                final int total = done;
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, getString(R.string.exported_msg, total), Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, R.string.error_generic, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void closeRenderer() {
        renderPool.execute(() -> { });
        try {
            if (renderer != null) renderer.close();
            if (fd != null) fd.close();
        } catch (Exception ignored) {
        }
        renderer = null;
        fd = null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        closeRenderer();
    }
}
