package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Grid of picture thumbnails with rotate / remove buttons. Reordering is done by the activity. */
final class ThumbAdapter extends RecyclerView.Adapter<ThumbAdapter.VH> {
    interface Listener {
        void onRemove(int pos);

        void onRotate(int pos);

        void onOpen(int pos);
    }

    private final Context ctx;
    private final List<ImageItem> items;
    private final Listener listener;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<>(60);

    ThumbAdapter(Context c, List<ImageItem> items, Listener l) {
        this.ctx = c;
        this.items = items;
        this.listener = l;
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView badge;
        final View remove, rotate;

        VH(View v) {
            super(v);
            thumb = v.findViewById(R.id.thumb);
            badge = v.findViewById(R.id.badge);
            remove = v.findViewById(R.id.btn_remove);
            rotate = v.findViewById(R.id.btn_rotate);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(ctx).inflate(R.layout.item_image, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        ImageItem it = items.get(pos);
        h.badge.setText(String.valueOf(pos + 1));
        String key = it.uri + "#" + it.rotation;
        h.thumb.setTag(key);
        Bitmap cached = cache.get(key);
        if (cached != null) {
            h.thumb.setImageBitmap(cached);
        } else {
            h.thumb.setImageDrawable(null);
            pool.execute(() -> {
                Bitmap b = Imaging.decode(ctx, it.uri, 360, it.rotation);
                if (b == null) return;
                cache.put(key, b);
                main.post(() -> {
                    if (key.equals(h.thumb.getTag())) h.thumb.setImageBitmap(b);
                });
            });
        }
        h.remove.setOnClickListener(v -> listener.onRemove(h.getBindingAdapterPosition()));
        h.rotate.setOnClickListener(v -> {
            int p = h.getBindingAdapterPosition();
            if (p >= 0) listener.onRotate(p);
        });
        h.itemView.setOnClickListener(v -> {
            int p = h.getBindingAdapterPosition();
            if (p >= 0) listener.onOpen(p);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
