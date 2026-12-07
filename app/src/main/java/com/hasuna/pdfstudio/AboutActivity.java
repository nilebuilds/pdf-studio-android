package com.hasuna.pdfstudio;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        t.setPadding(p, p * 2, p, p);
        t.setTextSize(16f);
        t.setLineSpacing(0f, 1.3f);
        t.setTextColor(getColor(R.color.ink));
        String v = "";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            v = getString(R.string.version_fmt, pi.versionName);
        } catch (Exception ignored) {
        }
        t.setText(getString(R.string.app_name) + "\n" + v + "\n\n" + getString(R.string.about_body));
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(t);
        setContentView(sv);
        Ui.edgeToEdge(sv, t, null);
    }
}
