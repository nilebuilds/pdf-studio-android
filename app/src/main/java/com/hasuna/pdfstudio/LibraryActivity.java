package com.hasuna.pdfstudio;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lists what this app saved in Downloads/PDF Studio, with name search and sub-folder filter. */
public class LibraryActivity extends AppCompatActivity {

    private static final class Entry {
        Uri uri;
        String name, folder, mime;
        long size, modified;
    }

    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private RecyclerView.Adapter<Holder> adapter;
    private TextView empty;
    private ChipGroup folders;
    private String folderFilter = null; // null = all
    private String query = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_library);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.list));
        empty = findViewById(R.id.empty);
        folders = findViewById(R.id.folders);
        RecyclerView rv = findViewById(R.id.list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new Holder(LayoutInflater.from(LibraryActivity.this).inflate(R.layout.item_pdf, p, false));
            }

            @Override
            public void onBindViewHolder(@NonNull Holder h, int pos) {
                Entry e = shown.get(pos);
                h.badge.setVisibility(View.GONE);
                h.handle.setVisibility(View.GONE);
                h.name.setText(e.name);
                h.meta.setText(Storage.humanSize(e.size) + "  ·  "
                        + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(e.modified * 1000L))
                        + (e.folder.isEmpty() ? "" : "  ·  " + e.folder));
                h.itemView.setOnClickListener(v -> open(e));
                h.itemView.setOnLongClickListener(v -> {
                    share(e);
                    return true;
                });
                h.remove.setOnClickListener(v -> new MaterialAlertDialogBuilder(LibraryActivity.this)
                        .setMessage(R.string.delete_confirm)
                        .setPositiveButton(R.string.delete, (d, w) -> delete(e))
                        .setNegativeButton(R.string.cancel, null).show());
            }

            @Override
            public int getItemCount() {
                return shown.size();
            }
        };
        rv.setAdapter(adapter);
        ((TextInputEditText) findViewById(R.id.search)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b2, int c) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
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

    private void load() {
        all.clear();
        String base = "Download/" + Storage.FOLDER + "/";
        String[] proj = {MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.MIME_TYPE};
        try (Cursor c = getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj,
                MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?", new String[]{base + "%"},
                MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
            while (c != null && c.moveToNext()) {
                Entry e = new Entry();
                e.uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0));
                e.name = c.getString(1);
                e.size = c.getLong(2);
                e.modified = c.getLong(3);
                String rel = c.getString(4);
                e.folder = rel == null || rel.length() <= base.length() ? "" : rel.substring(base.length()).replaceAll("/$", "");
                e.mime = c.getString(5);
                all.add(e);
            }
        } catch (Exception ignored) {
        }
        Set<String> names = new LinkedHashSet<>();
        for (Entry e : all) if (!e.folder.isEmpty()) names.add(e.folder);
        folders.setOnCheckedStateChangeListener(null);
        folders.removeAllViews();
        folders.addView(chip(getString(R.string.all_folders), null, true));
        for (String n : names) folders.addView(chip(n, n, false));
        folderFilter = null;
        folders.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            Chip ch = g.findViewById(ids.get(0));
            folderFilter = ch == null ? null : (String) ch.getTag();
            applyFilter();
        });
        applyFilter();
    }

    private Chip chip(String label, String tag, boolean checked) {
        Chip c = new Chip(this, null, com.google.android.material.R.attr.chipStyle);
        c.setId(View.generateViewId());
        c.setText(label);
        c.setTag(tag);
        c.setCheckable(true);
        c.setChecked(checked);
        return c;
    }

    private void applyFilter() {
        shown.clear();
        for (Entry e : all) {
            if (folderFilter != null && !folderFilter.equals(e.folder)) continue;
            if (!query.isEmpty() && !e.name.toLowerCase(Locale.ROOT).contains(query)) continue;
            shown.add(e);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void open(Entry e) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(e.uri, e.mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (Exception ex) {
            Toast.makeText(this, R.string.no_viewer, Toast.LENGTH_LONG).show();
        }
    }

    private void share(Entry e) {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType(e.mime)
                .putExtra(Intent.EXTRA_STREAM, e.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null));
    }

    private void delete(Entry e) {
        try {
            getContentResolver().delete(e.uri, null, null);
        } catch (Exception ex) {
            Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
        }
        load();
    }
}
