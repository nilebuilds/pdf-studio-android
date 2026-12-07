package com.hasuna.pdfstudio;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;

/** The shared settings sheet. Reads current values on demand. */
final class OptionsPanel {
    private final Activity activity;
    private final BottomSheetDialog dialog;
    private final View root;
    private final ChipGroup size, orient, margin;
    private final Slider quality;
    private final TextView qualityLabel;
    private final MaterialSwitch swTarget, swSig, swSigAll, swNumbers;
    private final TextInputEditText editName, editTarget, editWatermark, editPassword, editFolder;
    private Bitmap signature;

    OptionsPanel(Activity a, int mode, String defaultName) {
        activity = a;
        root = LayoutInflater.from(a).inflate(R.layout.sheet_options, null);
        dialog = new BottomSheetDialog(a);
        dialog.setContentView(root);
        size = root.findViewById(R.id.group_size);
        orient = root.findViewById(R.id.group_orient);
        margin = root.findViewById(R.id.group_margin);
        quality = root.findViewById(R.id.slider_quality);
        qualityLabel = root.findViewById(R.id.quality_label);
        swTarget = root.findViewById(R.id.sw_target);
        swSig = root.findViewById(R.id.sw_sig);
        swSigAll = root.findViewById(R.id.sw_sig_all);
        swNumbers = root.findViewById(R.id.sw_numbers);
        editName = root.findViewById(R.id.edit_name);
        editTarget = root.findViewById(R.id.edit_target);
        editWatermark = root.findViewById(R.id.edit_watermark);
        editPassword = root.findViewById(R.id.edit_password);
        editFolder = root.findViewById(R.id.edit_folder);
        editName.setText(defaultName);

        if (mode != PdfEngine.MODE_IMAGES) {
            root.findViewById(R.id.sec_page).setVisibility(View.GONE);
            root.findViewById(R.id.sec_sig).setVisibility(View.GONE);
        }
        if (mode == PdfEngine.MODE_ID) {
            root.findViewById(R.id.edit_watermark).setVisibility(View.GONE);
            ((View) root.findViewById(R.id.edit_watermark).getParent().getParent()).setVisibility(View.GONE);
            swNumbers.setVisibility(View.GONE);
        }
        signature = SignatureStore.load(a);
        swSig.setChecked(false);
        quality.addOnChangeListener((s, v, user) -> updateQualityLabel());
        updateQualityLabel();
        swSig.setOnCheckedChangeListener((b, checked) -> {
            if (checked && signature == null) drawSignature();
        });
        ((MaterialButton) root.findViewById(R.id.btn_draw_sig)).setOnClickListener(v -> drawSignature());
        root.findViewById(R.id.btn_sheet_done).setOnClickListener(v -> dialog.dismiss());
    }

    void show() {
        dialog.show();
    }

    String fileName(String fallback) {
        CharSequence t = editName.getText();
        return Storage.safeName(t == null ? "" : t.toString(), fallback);
    }

    /** @throws IllegalArgumentException when the password has characters PDF cannot store. */
    PdfEngine.Options read(int mode) {
        PdfEngine.Options o = new PdfEngine.Options();
        o.mode = mode;
        int sid = size.getCheckedChipId();
        o.pageSize = sid == R.id.size_a5 ? 1 : sid == R.id.size_letter ? 2 : sid == R.id.size_legal ? 3
                : sid == R.id.size_fit ? 4 : 0;
        int oid = orient.getCheckedChipId();
        o.orientation = oid == R.id.orient_portrait ? 1 : oid == R.id.orient_landscape ? 2 : 0;
        int mid = margin.getCheckedChipId();
        o.margin = mid == R.id.margin_none ? 0 : mid == R.id.margin_large ? 36 : 18;
        o.quality = Math.round(quality.getValue());
        o.watermark = text(editWatermark);
        o.pageNumbers = swNumbers.isChecked();
        o.folder = text(editFolder);
        if (swSig.isChecked() && signature != null) {
            o.signature = signature;
            o.signatureAllPages = swSigAll.isChecked();
        }
        String pw = text(editPassword);
        if (!pw.matches("[\\x20-\\x7E]*")) throw new IllegalArgumentException("password");
        o.password = pw;
        if (swTarget.isChecked()) {
            try {
                long kb = Long.parseLong(text(editTarget));
                if (kb > 0) o.targetBytes = kb * 1024L;
            } catch (NumberFormatException ignored) {
            }
        }
        return o;
    }

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private void updateQualityLabel() {
        int q = Math.round(quality.getValue());
        int tag = q >= 85 ? R.string.q_high : q >= 60 ? R.string.q_medium : R.string.q_small;
        qualityLabel.setText(activity.getString(R.string.quality_value, q, activity.getString(tag)));
    }

    private void drawSignature() {
        View v = LayoutInflater.from(activity).inflate(R.layout.dialog_signature, null);
        SignatureView pad = v.findViewById(R.id.sigview);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.signature_title)
                .setView(v)
                .setPositiveButton(R.string.save, (d, w) -> {
                    Bitmap b = pad.getSignature();
                    if (b != null) {
                        signature = b;
                        SignatureStore.save(activity, b);
                        swSig.setChecked(true);
                    } else if (signature == null) {
                        swSig.setChecked(false);
                    }
                })
                .setNeutralButton(R.string.clear, null)
                .setNegativeButton(R.string.cancel, (d, w) -> {
                    if (signature == null) swSig.setChecked(false);
                })
                .show()
                .getButton(android.content.DialogInterface.BUTTON_NEUTRAL)
                .setOnClickListener(x -> pad.clear());
    }
}
