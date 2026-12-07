package com.hasuna.pdfstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Shows a bitmap with four draggable corners (tl, tr, br, bl) in bitmap coordinates. */
public class CropView extends View {
    private Bitmap bmp;
    private float[] quad = new float[8];
    private final Matrix toView = new Matrix(), toBmp = new Matrix();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG),
            dotFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int active = -1;

    public CropView(Context c, AttributeSet a) {
        super(c, a);
        line.setColor(0xFF00E5C0);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(4f);
        dot.setColor(0xFFFFFFFF);
        dotFill.setColor(0xFF5B4BFF);
    }

    void set(Bitmap b, float[] q) {
        bmp = b;
        quad = q.clone();
        layoutMatrix();
        invalidate();
    }

    float[] getQuad() {
        return quad.clone();
    }

    private void layoutMatrix() {
        if (bmp == null || getWidth() == 0) return;
        float pad = 36f;
        RectF src = new RectF(0, 0, bmp.getWidth(), bmp.getHeight());
        RectF dst = new RectF(pad, pad, getWidth() - pad, getHeight() - pad);
        toView.setRectToRect(src, dst, Matrix.ScaleToFit.CENTER);
        toView.invert(toBmp);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        layoutMatrix();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (bmp == null) return;
        c.drawBitmap(bmp, toView, null);
        float[] p = new float[8];
        toView.mapPoints(p, quad);
        Path poly = new Path();
        poly.moveTo(p[0], p[1]);
        for (int i = 1; i < 4; i++) poly.lineTo(p[i * 2], p[i * 2 + 1]);
        poly.close();
        c.save();
        c.clipOutPath(poly);
        c.drawColor(0x99000000);
        c.restore();
        c.drawPath(poly, line);
        for (int i = 0; i < 4; i++) {
            c.drawCircle(p[i * 2], p[i * 2 + 1], 22f, dot);
            c.drawCircle(p[i * 2], p[i * 2 + 1], 15f, dotFill);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bmp == null) return false;
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN: {
                float[] p = new float[8];
                toView.mapPoints(p, quad);
                float best = 90f;
                active = -1;
                for (int i = 0; i < 4; i++) {
                    float d = (float) Math.hypot(p[i * 2] - e.getX(), p[i * 2 + 1] - e.getY());
                    if (d < best) {
                        best = d;
                        active = i;
                    }
                }
                return active >= 0;
            }
            case MotionEvent.ACTION_MOVE:
                if (active >= 0) {
                    float[] pt = {e.getX(), e.getY()};
                    toBmp.mapPoints(pt);
                    quad[active * 2] = Math.max(0, Math.min(bmp.getWidth(), pt[0]));
                    quad[active * 2 + 1] = Math.max(0, Math.min(bmp.getHeight(), pt[1]));
                    invalidate();
                }
                return true;
            default:
                active = -1;
                return true;
        }
    }
}
