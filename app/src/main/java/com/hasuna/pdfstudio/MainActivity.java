package com.hasuna.pdfstudio;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        Ui.edgeToEdge(findViewById(R.id.root), findViewById(R.id.header), findViewById(R.id.footer));
        TextView footer = findViewById(R.id.footer);
        footer.setText(getString(R.string.offline_note) + "\n\n" + getString(R.string.about));
        footer.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
        bind(R.id.card_images, R.drawable.ic_image, R.string.images_to_pdf, R.string.images_to_pdf_desc,
                new Intent(this, ImagesActivity.class).putExtra(ImagesActivity.EXTRA_MODE, PdfEngine.MODE_IMAGES));
        bind(R.id.card_scan, R.drawable.ic_camera, R.string.scan_docs, R.string.scan_docs_desc,
                new Intent(this, ImagesActivity.class).putExtra(ImagesActivity.EXTRA_MODE, ImagesActivity.MODE_SCAN));
        bind(R.id.card_idcard, R.drawable.ic_id, R.string.id_card, R.string.id_card_desc,
                new Intent(this, ImagesActivity.class).putExtra(ImagesActivity.EXTRA_MODE, PdfEngine.MODE_ID));
        bind(R.id.card_merge, R.drawable.ic_merge, R.string.merge_pdf, R.string.merge_pdf_desc,
                new Intent(this, MergeActivity.class));
        bind(R.id.card_split, R.drawable.ic_split, R.string.split_pdf, R.string.split_pdf_desc,
                new Intent(this, PagesActivity.class).putExtra(PagesActivity.EXTRA_KIND, PagesActivity.SPLIT));
        bind(R.id.card_reorder, R.drawable.ic_drag, R.string.reorder_pdf, R.string.reorder_pdf_desc,
                new Intent(this, PagesActivity.class).putExtra(PagesActivity.EXTRA_KIND, PagesActivity.REORDER));
        bind(R.id.card_toimg, R.drawable.ic_image, R.string.pdf_to_images, R.string.pdf_to_images_desc,
                new Intent(this, PagesActivity.class).putExtra(PagesActivity.EXTRA_KIND, PagesActivity.TO_IMAGES));
        bind(R.id.card_library, R.drawable.ic_pdf, R.string.library, R.string.library_desc,
                new Intent(this, LibraryActivity.class));
    }

    private void bind(int cardId, int icon, int title, int desc, Intent target) {
        View card = findViewById(cardId);
        ((ImageView) card.findViewById(R.id.tool_icon)).setImageResource(icon);
        ((TextView) card.findViewById(R.id.tool_title)).setText(title);
        ((TextView) card.findViewById(R.id.tool_desc)).setText(desc);
        card.setOnClickListener(v -> startActivity(target));
    }
}
