package com.NokiaOld.snake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import java.util.Arrays;

/** Animated artwork for the score-60 scene. All shapes are drawn locally. */
final class MilestoneArtView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final long started = SystemClock.uptimeMillis();
    private final RadialGradient glow = new RadialGradient(180, 120, 69,
            new int[]{0x80764CDA, 0x00764CDA}, null, Shader.TileMode.CLAMP);
    private static final int[] RAINBOW = {
            0xFFB5F75C, 0xFF20E8BD, 0xFF24BAFF, 0xFF8A65FF, 0xFFDE62FA, 0xFFFF668E
    };

    MilestoneArtView(Context context) {
        super(context);
        setContentDescription("Classic pixel Snake on the left, a spinning yin-yang in the middle, "
                + "and a colorful 2026–2027 Snake on the right.");
    }

    private void fill(int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }
    private void round(Canvas c, float l, float t, float r, float b, float radius, int color) {
        fill(color);
        c.drawRoundRect(l, t, r, b, radius, radius, p);
    }
    private void circle(Canvas c, float x, float y, float r, int color) {
        fill(color); c.drawCircle(x, y, r, p);
    }
    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float width) {
        fill(color); p.setStrokeWidth(width); c.drawLine(x1, y1, x2, y2, p);
    }
    private void label(Canvas c, String s, float x, float y, float size, int color) {
        fill(color); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        c.drawText(s, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float scale = Math.min(getWidth() / 360f, getHeight() / 240f);
        if (scale <= 0) return;
        float seconds = (SystemClock.uptimeMillis() - started) / 1000f;
        c.save();
        c.translate((getWidth() - 360 * scale) / 2, (getHeight() - 240 * scale) / 2);
        c.scale(scale, scale);
        fill(Color.WHITE); p.setShader(glow); c.drawCircle(180, 120, 69, p); p.setShader(null);
        for (int i = 0; i < 18; i++) {
            float x = 9 + ((i * 73 + 19) % 342);
            float y = 22 + ((i * 47 + 11) % 192);
            circle(c, x, y, 0.8f + 0.4f * (float) Math.sin(seconds * 2 + i), 0x668D9EC8);
        }
        classic(c, seconds);
        modern(c, seconds);
        yinYang(c, seconds);
        label(c, "Classic", 62, 199, 13, 0xFFE2F2B5);
        label(c, "Nokia Snake", 62, 215, 11, 0xFFB5C3DC);
        label(c, "2026–2027", 298, 199, 13, 0xFFBDA3FF);
        label(c, "Nokia Snake", 298, 215, 11, 0xFFB5C3DC);
        c.restore();
        postInvalidateOnAnimation();
    }

    private void yinYang(Canvas c, float seconds) {
        c.save();
        c.translate(180, 120);
        fill(0x667E66D7); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
        c.drawCircle(0, 0, 43, p);
        c.rotate(seconds * 28);
        circle(c, 43, 0, 2.2f, 0xFFBDA3FF);
        c.rotate(seconds * 62);
        circle(c, 0, 0, 35, 0xFFF3F4FF);
        fill(0xFF14172A);
        c.drawArc(-33, -33, 33, 33, -90, 180, true, p);
        circle(c, 0, -16.5f, 16.5f, 0xFF14172A);
        circle(c, 0, 16.5f, 16.5f, 0xFFF3F4FF);
        circle(c, 0, -16.5f, 5.2f, 0xFFF3F4FF);
        circle(c, 0, 16.5f, 5.2f, 0xFF14172A);
        c.restore();
    }

    private void classic(Canvas c, float seconds) {
        round(c, 24, 48, 100, 181, 12, 0xFF3C4960);
        round(c, 26, 50, 98, 177, 10, 0xFF273249);
        round(c, 49, 57, 75, 60, 2, 0xFF8192AA);
        round(c, 30, 67, 94, 128, 5, 0xFF121B25);
        round(c, 33, 70, 91, 125, 3, 0xFFADC57A);
        // A moving, square-pixel snake on a monochrome LCD.
        int head = (int) (seconds * 4) % 20;
        for (int i = 7; i >= 0; i--) {
            int[] cell = perimeter((head - i + 20) % 20, 7, 5);
            float x = 37 + cell[0] * 7, y = 77 + cell[1] * 8;
            fill(0xFF263B26); c.drawRect(x, y, x + 7, y + 8, p);
        }
        fill(0xFF263B26);
        c.drawRect(60, 94, 65, 99, p);
        c.drawRect(58, 96, 67, 98, p);
        for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) {
            round(c, 34 + x * 18, 135 + y * 12, 48 + x * 18, 143 + y * 12,
                    3, 0xFF52617A);
        }
    }

    // Clockwise loop around a rectangular grid.
    private static int[] perimeter(int index, int width, int height) {
        int w = width - 1, h = height - 1;
        if (index < w) return new int[]{index, 0};
        index -= w;
        if (index < h) return new int[]{w, index};
        index -= h;
        if (index < w) return new int[]{w - index, h};
        index -= w;
        return new int[]{0, h - index};
    }

    private void modern(Canvas c, float seconds) {
        round(c, 260, 48, 336, 181, 13, 0xFF59638A);
        round(c, 262, 50, 334, 178, 11, 0xFF151B37);
        round(c, 266, 62, 330, 166, 7, 0xFF20294A);
        round(c, 287, 55, 309, 58, 2, 0xFF697498);
        round(c, 286, 171, 310, 174, 2, 0xFF697498);
        // Project the tile and snake cubes into an isometric view.
        for (int sum = 0; sum <= 8; sum++) for (int x = 0; x < 5; x++) {
            int z = sum - x;
            if (z >= 0 && z < 5) cube(c, x, z, 0, 0xFF344665, 0.94f);
        }
        int tick = (int) (seconds * 4) % 16;
        int[][] body = new int[6][];
        for (int i = 0; i < body.length; i++) body[i] = perimeter((tick - i + 16) % 16, 5, 5);
        Integer[] order = {0, 1, 2, 3, 4, 5};
        Arrays.sort(order, (a, b) -> Integer.compare(body[a][0] + body[a][1], body[b][0] + body[b][1]));
        for (int i : order) {
            int x = body[i][0], z = body[i][1];
            cube(c, x, z, 0.75f, RAINBOW[i], 0.78f);
            if (i == 0) {
                float cx = 298 + (x - z) * 6.4f;
                float cy = 104 + (x + z - 4) * 3.2f;
                circle(c, cx - 1.7f, cy, 1.5f, 0xFFF4FFDD);
                circle(c, cx + 1.7f, cy, 1.5f, 0xFFF4FFDD);
                circle(c, cx - 1.3f, cy, 0.7f, 0xFF17233B);
                circle(c, cx + 2.1f, cy, 0.7f, 0xFF17233B);
            }
        }
        float ax = 298, ay = 113;
        circle(c, ax, ay, 3.5f, 0xFFFF426D);
        circle(c, ax - 1, ay - 1.5f, 1, 0xFFFFB2C3);
    }

    private void polygon(Canvas c, int color, float... points) {
        path.reset(); path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close(); fill(color); c.drawPath(path, p);
    }
    private static int shade(int color, float f) {
        return Color.rgb((int) (Color.red(color) * f), (int) (Color.green(color) * f),
                (int) (Color.blue(color) * f));
    }
    private void cube(Canvas c, int x, int z, float height, int color, float size) {
        float cx = 298 + (x - z) * 6.4f;
        float cy = 108 + (x + z - 4) * 3.2f;
        float w = 6.4f * size, d = 3.2f * size;
        float h = height == 0 ? 1.6f : 6f;
        float top = cy - (height == 0 ? 0 : 3);
        polygon(c, shade(color, 0.55f), cx - w, top, cx, top + d, cx, top + d + h, cx - w, top + h);
        polygon(c, shade(color, 0.76f), cx, top + d, cx + w, top, cx + w, top + h, cx, top + d + h);
        polygon(c, color, cx, top - d, cx + w, top, cx, top + d, cx - w, top);
    }
}
