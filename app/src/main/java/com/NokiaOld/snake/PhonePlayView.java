package com.NokiaOld.snake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

final class PhonePlayView extends View {
    interface Steering { void turn(int direction); }
    private final PhoneArt art;
    private final PhoneGame game;
    private final boolean modern;
    private final Steering steering;
    private final RectF bounds = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient glow;
    private float downX, downY;
    private boolean moved;

    PhonePlayView(Context context, PhoneArt art, PhoneGame game, boolean modern, Steering steering) {
        super(context);
        this.art = art; this.game = game; this.modern = modern; this.steering = steering;
        setContentDescription("Snake on a Nokia 3310. Swipe, tap keypad 2, 4, 6, 8, or use the arrow buttons.");
    }
    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w > 0 && h > 0) glow = new RadialGradient(w / 2f, h / 2f,
                Math.max(w, h) * .48f, modern ? 0x806B4DB5 : 0x804F775C,
                0x000B1023, Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (glow != null) {
            paint.setShader(glow);
            c.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setShader(null);
        }
        bounds.set(getWidth() * .08f, getHeight() * .025f, getWidth() * .92f, getHeight() * .975f);
        art.phone(c, bounds, modern, game);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); moved = false; return true;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (!moved && Math.max(Math.abs(dx), Math.abs(dy)) > 22 * getResources().getDisplayMetrics().density) {
                    steering.turn(Math.abs(dx) > Math.abs(dy)
                            ? (dx > 0 ? Game.RIGHT : Game.LEFT) : (dy > 0 ? Game.DOWN : Game.UP));
                    moved = true;
                }
                if (e.getActionMasked() == MotionEvent.ACTION_UP && !moved) {
                    int direction = PhoneArt.directionAt(bounds, modern, e.getX(), e.getY());
                    if (direction >= 0) steering.turn(direction);
                    performClick();
                }
                return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
