package com.skullsummoner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

final class SkullView extends View {
    private final int cell;
    private final Paint paint = new Paint(); // no anti-aliasing: hard pixel edges
    private int jaw;
    private boolean bright = true;
    private float shown = 1;

    SkullView(Context c, int cell) {
        super(c);
        this.cell = cell;
    }

    void pose(int jaw, boolean bright, float shown) {
        if (jaw == this.jaw && bright == this.bright && shown == this.shown) return;
        this.jaw = jaw;
        this.bright = bright;
        this.shown = shown;
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Skull.W * cell, Skull.H * cell);
    }

    @Override protected void onDraw(Canvas canvas) {
        for (int y = 0; y < Skull.H; y++) {
            for (int x = 0; x < Skull.W; x++) {
                int color = Skull.pixel(x, y, jaw, bright, shown);
                if (color == 0) continue;
                paint.setColor(color);
                canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint);
            }
        }
    }
}
