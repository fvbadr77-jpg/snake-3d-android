package com.NokiaOld.snake;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Licensed handset photographs with a live, locally rendered game on each display. */
final class PhoneArt {
    private final Bitmap classic, color;
    private final Paint p = new Paint();
    private final Path clip = new Path();
    private final RectF dest = new RectF();

    PhoneArt(Context context) {
        classic = BitmapFactory.decodeResource(context.getResources(), R.drawable.classic_3310);
        color = BitmapFactory.decodeResource(context.getResources(), R.drawable.color_3310);
    }
    static int directionAt(RectF bounds, boolean modern, float touchX, float touchY) {
        float l = modern ? 180 : 0, t = modern ? 28 : 0;
        float r = modern ? 1000 : 272, b = modern ? 1890 : 588;
        float scale = Math.min(bounds.width() / (r - l), bounds.height() / (b - t));
        if (scale <= 0) return -1;
        float x = (touchX - bounds.centerX()) / scale + (l + r) / 2;
        float y = (touchY - bounds.centerY()) / scale + (t + b) / 2;
        float[] xs = modern ? new float[]{580, 805, 580, 365} : new float[]{127, 196, 127, 55};
        float[] ys = modern ? new float[]{1420, 1510, 1675, 1510} : new float[]{390, 425, 475, 425};
        float dx = modern ? 95 : 32, dy = modern ? 55 : 19;
        for (int d = 0; d < 4; d++)
            if (Math.abs(x - xs[d]) <= dx && Math.abs(y - ys[d]) <= dy) return d;
        return -1;
    }
    private void paint(int color) {
        p.reset();
        p.setColor(color);
        p.setAntiAlias(true);
    }
    private void rect(Canvas c, float l, float t, float r, float b, int color) {
        paint(color); c.drawRect(l, t, r, b, p);
    }
    private void label(Canvas c, String s, float x, float y, float size, int color, boolean centered) {
        paint(color);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(size);
        p.setTextAlign(centered ? Paint.Align.CENTER : Paint.Align.LEFT);
        c.drawText(s, x, y, p);
    }

    void phone(Canvas c, RectF bounds, boolean modern, PhoneGame game) {
        // Coordinates below are in the original photograph's pixel space.
        float l = modern ? 180 : 0, t = modern ? 28 : 0;
        float r = modern ? 1000 : 272, b = modern ? 1890 : 588;
        float scale = Math.min(bounds.width() / (r - l), bounds.height() / (b - t));
        if (scale <= 0) return;
        c.save();
        c.translate(bounds.centerX() - (l + r) * scale / 2, bounds.centerY() - (t + b) * scale / 2);
        c.scale(scale, scale);
        c.clipRect(l, t, r, b);
        paint(0xFFFFFFFF);
        p.setFilterBitmap(true);
        dest.set(0, 0, modern ? 1152 : 272, modern ? 1920 : 588);
        c.drawBitmap(modern ? color : classic, null, dest, p);
        float sl = modern ? 270 : 45, st = modern ? 210 : 157;
        float sr = modern ? 930 : 205, sb = modern ? 1060 : 268;
        float sw = modern ? 240 : 168, sh = modern ? 320 : 112;
        c.translate(sl, st);
        c.scale((sr - sl) / sw, (sb - st) / sh);
        clip.reset();
        clip.addRoundRect(0, 0, sw, sh, modern ? 8 : 4, modern ? 8 : 4, Path.Direction.CW);
        c.clipPath(clip);
        screen(c, modern, game);
        c.restore();
    }

    private void screen(Canvas c, boolean modern, PhoneGame game) {
        int ink = 0xFF263C27;
        if (modern) {
            rect(c, 0, 0, 240, 320, 0xFF172442);
            rect(c, 0, 0, 240, 64, 0xFF263E62);
            label(c, "SNAKE", 120, 29, 20, 0xFFF0F7FF, true);
            label(c, "Score " + game.score, 120, 51, 11, 0xFFB7D7F6, true);
        } else {
            rect(c, 0, 0, 168, 112, 0xFF9BB275);
            rect(c, 0, 0, 168, 2, 0xFF879F62);
            label(c, String.format(java.util.Locale.ROOT, "%04d", game.score), 5, 13, 10, ink, false);
            label(c, "SNAKE II", 137, 13, 9, ink, true);
        }
        float left = modern ? 10 : 5, top = modern ? 78 : 18;
        float width = modern ? 220 : 158, height = modern ? 128 : 90;
        float unit = Math.min(width / PhoneGame.WIDTH, height / PhoneGame.HEIGHT);
        float ox = left + (width - unit * PhoneGame.WIDTH) / 2;
        float oy = top + (height - unit * PhoneGame.HEIGHT) / 2;
        rect(c, ox - 1, oy - 1, ox + unit * PhoneGame.WIDTH + 1,
                oy + unit * PhoneGame.HEIGHT + 1, modern ? 0xFF52789A : ink);
        rect(c, ox, oy, ox + unit * PhoneGame.WIDTH, oy + unit * PhoneGame.HEIGHT,
                modern ? 0xFF203454 : 0xFF9BB275);
        if (modern) {
            for (int x = 1; x < PhoneGame.WIDTH; x++)
                rect(c, ox + x * unit, oy, ox + x * unit + 0.45f, oy + unit * PhoneGame.HEIGHT, 0xFF29415F);
            for (int y = 1; y < PhoneGame.HEIGHT; y++)
                rect(c, ox, oy + y * unit, ox + unit * PhoneGame.WIDTH, oy + y * unit + 0.45f, 0xFF29415F);
        }
        if (game.boss.active()) {
            float x = ox + PhoneGame.x(game.boss.cell()) * unit;
            float y = oy + PhoneGame.y(game.boss.cell()) * unit;
            rect(c, x, y, x + unit, y + unit, modern ? 0xFFDE3654 : ink);
            label(c, "X", x + unit / 2, y + unit * .84f, unit * .75f,
                    modern ? 0xFFFFFFFF : 0xFF9BB275, true);
        }
        int[] body = game.cells();
        for (int i = body.length - 1; i >= 0; i--) {
            float x = ox + PhoneGame.x(body[i]) * unit, y = oy + PhoneGame.y(body[i]) * unit;
            int col = modern ? (i == 0 ? 0xFFB9F75D : 0xFF38D4AE) : ink;
            float inset = modern ? unit * 0.06f : 0;
            rect(c, x + inset, y + inset, x + unit - inset, y + unit - inset, col);
            if (modern && i == 0) {
                rect(c, x + unit * .24f, y + unit * .2f, x + unit * .4f, y + unit * .38f, 0xFF17302E);
                rect(c, x + unit * .62f, y + unit * .2f, x + unit * .78f, y + unit * .38f, 0xFF17302E);
            }
        }
        if (game.food >= 0) {
            float x = ox + PhoneGame.x(game.food) * unit, y = oy + PhoneGame.y(game.food) * unit;
            if (modern) {
                paint(0xFFFF5773); c.drawCircle(x + unit / 2, y + unit * .58f, unit * .36f, p);
                rect(c, x + unit * .48f, y + unit * .08f, x + unit * .66f, y + unit * .3f, 0xFFA5EF64);
            } else {
                rect(c, x + unit * .2f, y + unit * .36f, x + unit * .8f, y + unit * .78f, ink);
                rect(c, x + unit * .4f, y + unit * .16f, x + unit * .6f, y + unit * .4f, ink);
            }
        }
        if (modern) label(c, "Move to steer", 120, 285, 12, 0xFFB7D7F6, true);
    }
}
