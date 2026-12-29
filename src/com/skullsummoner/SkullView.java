package com.skullsummoner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Shows the pre-rendered 3D skull, decoding frames only as they are needed. */
final class SkullView extends View {
    private static final float ASPECT = 434f / 336f;

    private final int width;
    private final byte[][] frames = new byte[Pose.JAWS * Pose.YAWS][];
    // Frames take turns in three bitmaps, so one is never overwritten while still being drawn.
    private final Bitmap[] buffers = new Bitmap[3];
    private int buffer;
    private int current = -1;
    private float shown = 1;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dst = new RectF();

    SkullView(Context c, int width) {
        super(c);
        this.width = width;
        pose(0, Pose.YAWS / 2, 1);
    }

    static int heightFor(int width) { return Math.round(width * ASPECT); }

    /** @param shown 0 = invisible, 1 = fully formed */
    void pose(int jaw, int yaw, float shown) {
        int frame = jaw * Pose.YAWS + yaw;
        if (frame == current && shown == this.shown) return;
        if (frame != current) {
            if (frames[frame] == null) frames[frame] = read(Pose.asset(jaw, yaw));
            buffer = (buffer + 1) % buffers.length;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inMutable = true;
            o.inScaled = false;
            o.inBitmap = buffers[buffer];
            buffers[buffer] = BitmapFactory.decodeByteArray(frames[frame], 0, frames[frame].length, o);
            current = frame;
        }
        this.shown = shown;
        invalidate();
    }

    private byte[] read(String asset) {
        try {
            InputStream in = getContext().getAssets().open(asset);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toByteArray();
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Missing " + asset, e); // packaged with the app
        }
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(width, heightFor(width));
    }

    @Override protected void onDraw(Canvas canvas) {
        // Fades in while growing to full size.
        float ease = 1 - (1 - shown) * (1 - shown);
        float scale = 0.55f + 0.45f * ease;
        float w = getWidth() * scale, h = getHeight() * scale;
        float x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
        dst.set(x, y, x + w, y + h);
        paint.setAlpha(Math.round(255 * ease));
        canvas.drawBitmap(buffers[buffer], null, dst, paint);
    }
}
