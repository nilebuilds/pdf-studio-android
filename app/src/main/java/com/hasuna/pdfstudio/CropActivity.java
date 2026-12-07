package com.hasuna.pdfstudio;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Two steps: outline the page (perspective crop), then pick a lighting filter. */
public class CropActivity extends AppCompatActivity {
    static final String EXTRA_URI = "uri";
    static final String EXTRA_OUT = "out";

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private CropView cropView;
    private ImageView preview;
    private View busy;
    private ChipGroup filters;
    private MaterialButton next, rot, auto;
    private TextView title;
    private Bitmap source, warped, result;
    private boolean step2;
    private int renderToken;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_crop);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.crop_title), findViewById(R.id.crop_bar));
        cropView = findViewById(R.id.crop_view);
        preview = findViewById(R.id.preview);
        busy = findViewById(R.id.busy);
        filters = findViewById(R.id.group_filter);
        next = findViewById(R.id.btn_next);
        rot = findViewById(R.id.btn_rot);
        auto = findViewById(R.id.btn_auto);
        title = findViewById(R.id.crop_title);

        Uri uri = Uri.parse(getIntent().getStringExtra(EXTRA_URI));
        busy.setVisibility(View.VISIBLE);
        pool.execute(() -> {
            Bitmap bmp = Imaging.decode(this, uri, 2200, 0);
            float[] q = bmp == null ? null : Imaging.detectQuad(bmp);
            main.post(() -> {
                busy.setVisibility(View.GONE);
                if (bmp == null) {
                    Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                source = bmp;
                cropView.set(bmp, q);
            });
        });

        rot.setOnClickListener(v -> {
            if (source == null) return;
            Matrix m = new Matrix();
            m.postRotate(90);
            source = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), m, true);
            cropView.set(source, Imaging.detectQuad(source));
        });
        auto.setOnClickListener(v -> {
            if (source != null) cropView.set(source, Imaging.detectQuad(source));
        });
        next.setOnClickListener(v -> {
            if (!step2) goStep2(); else save();
        });
        filters.setOnCheckedStateChangeListener((g, ids) -> render());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (step2) {
                    setStep(false);
                } else {
                    setResult(RESULT_CANCELED);
                    finish();
                }
            }
        });
    }

    private void goStep2() {
        if (source == null) return;
        busy.setVisibility(View.VISIBLE);
        float[] q = cropView.getQuad();
        pool.execute(() -> {
            Bitmap w = Imaging.warp(source, q);
            main.post(() -> {
                warped = w;
                setStep(true);
                render();
            });
        });
    }

    private void setStep(boolean two) {
        step2 = two;
        cropView.setVisibility(two ? View.GONE : View.VISIBLE);
        preview.setVisibility(two ? View.VISIBLE : View.GONE);
        filters.setVisibility(two ? View.VISIBLE : View.GONE);
        rot.setVisibility(two ? View.GONE : View.VISIBLE);
        auto.setVisibility(two ? View.GONE : View.VISIBLE);
        next.setText(two ? R.string.apply : R.string.next);
        title.setText(two ? R.string.f_magic : R.string.crop_title);
        if (!two) busy.setVisibility(View.GONE);
    }

    private int selectedFilter() {
        int id = filters.getCheckedChipId();
        return id == R.id.f_bw ? Imaging.FILTER_BW : id == R.id.f_orig ? Imaging.FILTER_ORIGINAL : Imaging.FILTER_MAGIC;
    }

    private void render() {
        if (warped == null) return;
        final int token = ++renderToken;
        final int mode = selectedFilter();
        busy.setVisibility(View.VISIBLE);
        pool.execute(() -> {
            Bitmap r = Imaging.enhance(warped, mode);
            main.post(() -> {
                if (token != renderToken) return;
                result = r;
                preview.setImageBitmap(r);
                busy.setVisibility(View.GONE);
            });
        });
    }

    private void save() {
        if (result == null) return;
        busy.setVisibility(View.VISIBLE);
        pool.execute(() -> {
            try {
                File f = new File(getCacheDir(), "scan_" + System.currentTimeMillis() + ".jpg");
                try (FileOutputStream o = new FileOutputStream(f)) {
                    result.compress(Bitmap.CompressFormat.JPEG, 92, o);
                }
                main.post(() -> {
                    setResult(RESULT_OK, new Intent().putExtra(EXTRA_OUT, Uri.fromFile(f).toString()));
                    finish();
                });
            } catch (Exception e) {
                main.post(() -> {
                    busy.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
}
