package com.hasuna.pdfstudio;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Images to PDF, document scanner and ID card, depending on the mode extra. */
public class ImagesActivity extends AppCompatActivity {
    static final String EXTRA_MODE = "mode";
    static final int MODE_SCAN = 10; // behaves like MODE_IMAGES but every new picture is cropped first

    private int mode;          // engine mode
    private boolean scan;      // crop every new picture first
    private final List<ImageItem> items = new ArrayList<>();
    private final Deque<Uri> cropQueue = new ArrayDeque<>();
    private ThumbAdapter adapter;
    private TextView count, empty;
    private OptionsPanel panel;
    private int editIndex = -1;
    private Uri pendingCapture;

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null) return;
                for (Uri u : uris) accept(u);
            });

    private final ActivityResultLauncher<Uri> camera = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), ok -> {
                if (ok != null && ok && pendingCapture != null) accept(pendingCapture);
                pendingCapture = null;
            });

    private final ActivityResultLauncher<Intent> cropper = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), res -> {
                String out = res.getData() == null ? null : res.getData().getStringExtra(CropActivity.EXTRA_OUT);
                if (editIndex >= 0) {
                    if (res.getResultCode() == RESULT_OK && out != null && editIndex < items.size()) {
                        items.get(editIndex).uri = Uri.parse(out);
                        items.get(editIndex).rotation = 0;
                        adapter.notifyItemChanged(editIndex);
                    }
                    editIndex = -1;
                } else {
                    if (res.getResultCode() == RESULT_OK && out != null) items.add(new ImageItem(Uri.parse(out)));
                    refresh();
                    nextCrop();
                }
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_list);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.bottom_bar));
        int extra = getIntent().getIntExtra(EXTRA_MODE, PdfEngine.MODE_IMAGES);
        scan = extra == MODE_SCAN || extra == PdfEngine.MODE_ID;
        mode = extra == MODE_SCAN ? PdfEngine.MODE_IMAGES : extra;

        int titleRes = extra == MODE_SCAN ? R.string.scan_docs : mode == PdfEngine.MODE_ID ? R.string.id_card
                : R.string.images_to_pdf;
        ((TextView) findViewById(R.id.title)).setText(titleRes);
        count = findViewById(R.id.count);
        empty = findViewById(R.id.empty);
        empty.setText(R.string.empty_images);
        ((TextView) findViewById(R.id.hint)).setText(mode == PdfEngine.MODE_ID ? R.string.id_hint : R.string.drag_hint);
        panel = new OptionsPanel(this, mode, getString(R.string.default_name));

        RecyclerView rv = findViewById(R.id.list);
        rv.setLayoutManager(new GridLayoutManager(this, Ui.gridSpan(this)));
        adapter = new ThumbAdapter(this, items, new ThumbAdapter.Listener() {
            @Override
            public void onRemove(int pos) {
                if (pos < 0) return;
                items.remove(pos);
                adapter.notifyItemRemoved(pos);
                adapter.notifyItemRangeChanged(pos, items.size() - pos);
                refresh();
            }

            @Override
            public void onRotate(int pos) {
                items.get(pos).rotation = (items.get(pos).rotation + 90) % 360;
                adapter.notifyItemChanged(pos);
            }

            @Override
            public void onOpen(int pos) {
                editIndex = pos;
                cropper.launch(new Intent(ImagesActivity.this, CropActivity.class)
                        .putExtra(CropActivity.EXTRA_URI, items.get(pos).uri.toString()));
            }
        });
        rv.setAdapter(adapter);
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.START | ItemTouchHelper.END, 0) {
            @Override
            public boolean onMove(RecyclerView r, RecyclerView.ViewHolder from, RecyclerView.ViewHolder to) {
                int f = from.getBindingAdapterPosition(), t = to.getBindingAdapterPosition();
                items.add(t, items.remove(f));
                adapter.notifyItemMoved(f, t);
                return true;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder v, int d) {
            }

            @Override
            public void clearView(RecyclerView r, RecyclerView.ViewHolder v) {
                super.clearView(r, v);
                adapter.notifyDataSetChanged(); // refresh page numbers
            }
        }).attachToRecyclerView(rv);

        findViewById(R.id.btn_add).setOnClickListener(v -> picker.launch("image/*"));
        findViewById(R.id.btn_camera).setOnClickListener(v -> {
            File f = new File(getCacheDir(), "cap_" + System.currentTimeMillis() + ".jpg");
            pendingCapture = FileProvider.getUriForFile(this, getPackageName() + ".files", f);
            try {
                camera.launch(pendingCapture);
            } catch (Exception e) {
                Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
            }
        });
        findViewById(R.id.btn_settings).setOnClickListener(v -> panel.show());
        findViewById(R.id.btn_convert).setOnClickListener(v -> convert());
        refresh();
    }

    private int limit() {
        return mode == PdfEngine.MODE_ID ? 2 : Integer.MAX_VALUE;
    }

    private void accept(Uri u) {
        if (items.size() + cropQueue.size() >= limit()) return;
        if (scan) {
            cropQueue.add(u);
            if (cropQueue.size() == 1 && editIndex < 0) nextCrop();
        } else {
            items.add(new ImageItem(u));
            refresh();
        }
    }

    private void nextCrop() {
        Uri u = cropQueue.poll();
        if (u == null) return;
        editIndex = -1;
        cropper.launch(new Intent(this, CropActivity.class).putExtra(CropActivity.EXTRA_URI, u.toString()));
    }

    private void refresh() {
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        count.setText(getString(R.string.n_images, items.size()));
    }

    private void convert() {
        if (items.isEmpty()) {
            Toast.makeText(this, R.string.error_need_items, Toast.LENGTH_SHORT).show();
            return;
        }
        if (mode == PdfEngine.MODE_ID && items.size() != 2) {
            Toast.makeText(this, R.string.error_id_two, Toast.LENGTH_SHORT).show();
            return;
        }
        PdfEngine.Options o;
        try {
            o = panel.read(mode);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, R.string.error_password, Toast.LENGTH_LONG).show();
            return;
        }
        JobRunner.run(this, new ArrayList<>(items), null, o, panel.fileName(getString(R.string.default_name)));
    }
}
