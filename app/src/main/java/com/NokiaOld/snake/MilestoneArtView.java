package com.NokiaOld.snake;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

final class MilestoneArtView extends View {
    private final PhoneArt art;
    private final PhoneGame demo = new PhoneGame(new java.util.Random(12));
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF left = new RectF(10, 14, 114, 230);
    private final RectF right = new RectF(246, 14, 350, 230);
    private final RadialGradient glow = new RadialGradient(180, 120, 66,
            new int[]{0x80764CDA, 0x00764CDA}, null, Shader.TileMode.CLAMP);
    private final long start = SystemClock.uptimeMillis();
    private long lastTick = start;
    private Bitmap phones;
    private Canvas phoneCanvas;
    private boolean phonesDirty = true;
    private final RectF phoneFrame = new RectF(0, 0, 360, 280);

    MilestoneArtView(Context context, PhoneArt art) {
        super(context);
        this.art = art;
        demo.toggle();
        setContentDescription("Two Nokia 3310 handsets playing Snake, with a rotating yin-yang between them.");
    }
    private void fill(int color) {
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color);
    }
    private void circle(Canvas c, float x, float y, float r, int color) {
        fill(color); c.drawCircle(x, y, r, p);
    }
    private void label(Canvas c, String s, float x, float y, float size, int color) {
        fill(color); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.drawText(s, x, y, p);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        long now = SystemClock.uptimeMillis();
        if (now - lastTick >= 250) { demo.autoTick(); lastTick = now; phonesDirty = true; }
        float scale = Math.min(getWidth() / 360f, getHeight() / 280f);
        if (scale <= 0) return;
        float cacheScale = Math.min(3f, Math.max(1f, scale));
        int cacheWidth = Math.round(360 * cacheScale), cacheHeight = Math.round(280 * cacheScale);
        if (phones == null || phones.getWidth() != cacheWidth || phones.getHeight() != cacheHeight) {
            phones = Bitmap.createBitmap(cacheWidth, cacheHeight, Bitmap.Config.ARGB_8888);
            phoneCanvas = new Canvas(phones);
            phonesDirty = true;
        }
        if (phonesDirty) {
            phones.eraseColor(0);
            phoneCanvas.save();
            phoneCanvas.scale(cacheScale, cacheScale);
            art.phone(phoneCanvas, left, false, demo);
            art.phone(phoneCanvas, right, true, demo);
            phoneCanvas.restore();
            phonesDirty = false;
        }
        c.save();
        c.translate((getWidth() - 360 * scale) / 2, (getHeight() - 280 * scale) / 2);
        c.scale(scale, scale);
        fill(0xFFFFFFFF); p.setShader(glow); c.drawCircle(180, 120, 66, p); p.setShader(null);
        fill(0xFFFFFFFF); p.setFilterBitmap(true);
        c.drawBitmap(phones, null, phoneFrame, p);
        c.save();
        c.translate(180, 120);
        fill(0x667E66D7); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
        c.drawCircle(0, 0, 43, p);
        c.rotate((now - start) * .025f);
        circle(c, 43, 0, 2, 0xFFBDA3FF);
        c.rotate((now - start) * .055f);
        circle(c, 0, 0, 35, 0xFFF3F4FF);
        fill(0xFF14172A); c.drawArc(-33, -33, 33, 33, -90, 180, true, p);
        circle(c, 0, -16.5f, 16.5f, 0xFF14172A);
        circle(c, 0, 16.5f, 16.5f, 0xFFF3F4FF);
        circle(c, 0, -16.5f, 5.2f, 0xFFF3F4FF);
        circle(c, 0, 16.5f, 5.2f, 0xFF14172A);
        c.restore();
        label(c, "3310 · 2000", 62, 247, 13, 0xFFE2F2B5);
        label(c, "Classic game", 62, 263, 11, 0xFFB5C3DC);
        label(c, "3310 · 2017", 298, 247, 13, 0xFFBDA3FF);
        label(c, "Color game", 298, 263, 11, 0xFFB5C3DC);
        c.restore();
        postInvalidateDelayed(33);
    }
}
