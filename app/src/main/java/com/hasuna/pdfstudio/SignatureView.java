package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Finger-drawing pad. getSignature() returns the strokes cropped on a transparent background. */
public class SignatureView extends View {
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean empty = true;

    public SignatureView(Context c, AttributeSet a) {
        super(c, a);
        paint.setColor(Color.rgb(20, 30, 120));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawPath(path, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                path.moveTo(x, y);
                path.lineTo(x + 0.1f, y + 0.1f);
                empty = false;
                break;
            case MotionEvent.ACTION_MOVE:
                path.lineTo(x, y);
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    void clear() {
        path.reset();
        empty = true;
        invalidate();
    }

    boolean isEmpty() {
        return empty;
    }

    Bitmap getSignature() {
        if (empty) return null;
        RectF r = new RectF();
        path.computeBounds(r, true);
        float pad = 12f;
        int w = Math.max(1, (int) (r.width() + 2 * pad));
        int h = Math.max(1, (int) (r.height() + 2 * pad));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.translate(pad - r.left, pad - r.top);
        c.drawPath(path, paint);
        return b;
    }
}
