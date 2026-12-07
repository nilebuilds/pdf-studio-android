package com.hasuna.pdfstudio;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MergeActivity extends AppCompatActivity {

    private static final class PdfItem {
        Uri uri;
        String name;
        int pages = -1;
    }

    private final List<PdfItem> items = new ArrayList<>();
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private RecyclerView.Adapter<Holder> adapter;
    private ItemTouchHelper touch;
    private TextView count, empty;
    private OptionsPanel panel;

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris == null) return;
                for (Uri u : uris) {
                    PdfItem it = new PdfItem();
                    it.uri = u;
                    it.name = displayName(u);
                    items.add(it);
                    pool.execute(() -> {
                        int n = PdfEngine.pageCount(this, u);
                        main.post(() -> {
                            it.pages = n;
                            adapter.notifyDataSetChanged();
                        });
                    });
                }
                refresh();
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_list);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.bottom_bar));
        ((TextView) findViewById(R.id.title)).setText(R.string.merge_pdf);
        count = findViewById(R.id.count);
        empty = findViewById(R.id.empty);
        empty.setText(R.string.empty_pdfs);
        ((TextView) findViewById(R.id.hint)).setText(R.string.drag_hint_pdf);
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.btn_add)).setText(R.string.add_pdfs);
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.btn_convert)).setText(R.string.merge);
        findViewById(R.id.btn_camera).setVisibility(View.GONE);
        panel = new OptionsPanel(this, PdfEngine.MODE_MERGE, getString(R.string.default_merge_name));

        RecyclerView rv = findViewById(R.id.list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new Holder(LayoutInflater.from(MergeActivity.this).inflate(R.layout.item_pdf, p, false));
            }

            @SuppressLint("ClickableViewAccessibility")
            @Override
            public void onBindViewHolder(@NonNull Holder h, int pos) {
                PdfItem it = items.get(pos);
                h.badge.setText(String.valueOf(pos + 1));
                h.name.setText(it.name);
                h.meta.setText(it.pages < 0 ? "…" : getString(R.string.n_pages, it.pages));
                h.remove.setOnClickListener(v -> {
                    int p = h.getBindingAdapterPosition();
                    if (p < 0) return;
                    items.remove(p);
                    notifyDataSetChanged();
                    refresh();
                });
                h.handle.setOnTouchListener((v, e) -> {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) touch.startDrag(h);
                    return false;
                });
            }

            @Override
            public int getItemCount() {
                return items.size();
            }
        };
        rv.setAdapter(adapter);
        touch = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder f, @NonNull RecyclerView.ViewHolder t) {
                int a = f.getBindingAdapterPosition(), c = t.getBindingAdapterPosition();
                items.add(c, items.remove(a));
                adapter.notifyItemMoved(a, c);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder v, int d) {
            }

            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override
            public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v) {
                super.clearView(r, v);
                adapter.notifyDataSetChanged();
            }
        });
        touch.attachToRecyclerView(rv);

        findViewById(R.id.btn_add).setOnClickListener(v -> picker.launch(new String[]{"application/pdf"}));
        findViewById(R.id.btn_settings).setOnClickListener(v -> panel.show());
        findViewById(R.id.btn_convert).setOnClickListener(v -> merge());
        refresh();
    }

    private static final class Holder extends RecyclerView.ViewHolder {
        final TextView badge, name, meta;
        final View handle, remove;

        Holder(View v) {
            super(v);
            badge = v.findViewById(R.id.badge);
            name = v.findViewById(R.id.name);
            meta = v.findViewById(R.id.meta);
            handle = v.findViewById(R.id.handle);
            remove = v.findViewById(R.id.btn_remove);
        }
    }

    private String displayName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (Exception ignored) {
        }
        return "PDF";
    }

    private void refresh() {
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        count.setText(getString(R.string.n_files, items.size()));
    }

    private void merge() {
        if (items.size() < 2) {
            Toast.makeText(this, R.string.error_need_two, Toast.LENGTH_SHORT).show();
            return;
        }
        PdfEngine.Options o;
        try {
            o = panel.read(PdfEngine.MODE_MERGE);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, R.string.error_password, Toast.LENGTH_LONG).show();
            return;
        }
        List<Uri> uris = new ArrayList<>();
        for (PdfItem it : items) uris.add(it.uri);
        JobRunner.run(this, null, uris, o, panel.fileName(getString(R.string.default_merge_name)));
    }
}
