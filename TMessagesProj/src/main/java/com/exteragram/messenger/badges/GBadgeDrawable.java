package com.exteragram.messenger.badges;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;

/**
 * Local badge: a blue "verified" seal with a white letter G.
 * Does not depend on any Telegram custom emoji.
 */
public class GBadgeDrawable extends Drawable {

    private static final int SEAL_COLOR = 0xFF3390EC;
    private static final int BUMPS = 8;

    private final Paint sealPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path sealPath = new Path();
    private final Rect lastBounds = new Rect();
    private int alpha = 255;

    public GBadgeDrawable() {
        sealPaint.setStyle(Paint.Style.FILL);
        sealPaint.setColor(SEAL_COLOR);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void rebuildPath(Rect b) {
        lastBounds.set(b);
        sealPath.reset();
        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float r = Math.min(b.width(), b.height()) / 2f;
        final int steps = 96;
        for (int i = 0; i <= steps; i++) {
            double a = 2 * Math.PI * i / steps;
            float rr = (float) (r * (0.92 + 0.08 * Math.cos(BUMPS * a)));
            float x = cx + (float) (rr * Math.cos(a));
            float y = cy + (float) (rr * Math.sin(a));
            if (i == 0) {
                sealPath.moveTo(x, y);
            } else {
                sealPath.lineTo(x, y);
            }
        }
        sealPath.close();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        if (!b.equals(lastBounds)) {
            rebuildPath(b);
        }
        sealPaint.setAlpha(alpha);
        textPaint.setAlpha(alpha);
        canvas.drawPath(sealPath, sealPaint);

        float size = Math.min(b.width(), b.height());
        textPaint.setTextSize(size * 0.64f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float y = b.exactCenterY() - (fm.ascent + fm.descent) / 2f;
        canvas.drawText("G", b.exactCenterX(), y, textPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
    }

    // The badge keeps its own colors, tint from the host view is ignored.
    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
