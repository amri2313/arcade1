package com.example.cableconnect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.SeekBar;
import java.util.ArrayList;
import java.util.List;

public class PoolView extends View {
    private Paint paint = new Paint();
    private float cueX = 200, cueY = 300;
    private float vx = 0, vy = 0;
    private boolean moving = false;
    private boolean aiming = false;
    private float aimX, aimY;
    private int stickColor = Color.parseColor("#8B4513");
    private int cueColor = Color.WHITE;
    private String sticker = "none";
    private SeekBar powerBar;
    private PoolActivity activity;
    private List<Ball> balls = new ArrayList<>();
    private int tableWidth, tableHeight;

    private class Ball {
        float x, y, vx, vy;
        int color;
        boolean pocketed = false;
        Ball(float x, float y, int color) { this.x = x; this.y = y; this.color = color; }
    }

    public PoolView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setAntiAlias(true);
        // Proper triangle rack (simplified 8-ball style)
        balls.clear();
        float rackX = getWidth() * 0.65f;
        float rackY = getHeight() * 0.5f;
        float spacing = 32;
        int[] colors = {Color.YELLOW, Color.BLUE, Color.RED, Color.MAGENTA, Color.GREEN, Color.BLACK, Color.CYAN};
        int idx = 0;
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col <= row; col++) {
                float x = rackX + row * spacing * 0.866f;
                float y = rackY + (col - row / 2f) * spacing;
                balls.add(new Ball(x, y, colors[idx % colors.length]));
                idx++;
                if (idx >= 15) break;
            }
            if (idx >= 15) break;
        }
        // Place 8-ball in center-ish
        if (balls.size() > 4) balls.get(4).color = Color.BLACK;
    }

    public void setStickColor(int c) { stickColor = c; invalidate(); }
    public void setCueColor(int c) { cueColor = c; invalidate(); }
    public void setSticker(String s) { sticker = s; invalidate(); }
    public void setPowerBar(SeekBar b) { powerBar = b; }
    public void setActivity(PoolActivity a) { activity = a; }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        tableWidth = w;
        tableHeight = h;
        cueX = w * 0.25f;
        cueY = h * 0.5f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        // Table felt
        paint.setColor(Color.parseColor("#0B6E4F"));
        canvas.drawRect(40, 40, w - 40, h - 40, paint);

        // Rails
        paint.setColor(Color.parseColor("#5D4037"));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(20);
        canvas.drawRect(30, 30, w - 30, h - 30, paint);
        paint.setStyle(Paint.Style.FILL);

        // Pockets
        paint.setColor(Color.BLACK);
        float r = 22;
        canvas.drawCircle(50, 50, r, paint);
        canvas.drawCircle(w - 50, 50, r, paint);
        canvas.drawCircle(50, h - 50, r, paint);
        canvas.drawCircle(w - 50, h - 50, r, paint);
        canvas.drawCircle(w / 2, 40, r, paint);
        canvas.drawCircle(w / 2, h - 40, r, paint);

        // Object balls
        for (Ball b : balls) {
            if (!b.pocketed) {
                paint.setColor(b.color);
                canvas.drawCircle(b.x, b.y, 14, paint);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(b.x, b.y, 6, paint);
            }
        }

        // Cue ball
        paint.setColor(cueColor);
        canvas.drawCircle(cueX, cueY, 15, paint);
        paint.setColor(Color.GRAY);
        canvas.drawCircle(cueX, cueY, 5, paint);

        // Aim ghost line + arrow
        if (aiming && !moving) {
            float power = (powerBar != null) ? powerBar.getProgress() / 100f : 0.5f;
            float dx = aimX - cueX;
            float dy = aimY - cueY;
            float len = (float) Math.hypot(dx, dy);
            if (len > 1) {
                dx /= len; dy /= len;
                float shotLen = 80 + power * 180;

                // Ghost trajectory
                paint.setColor(Color.argb(160, 255, 255, 255));
                paint.setStrokeWidth(3);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(cueX, cueY, cueX + dx * shotLen, cueY + dy * shotLen, paint);

                // Arrow
                paint.setColor(stickColor);
                paint.setStrokeWidth(8);
                float endX = cueX + dx * shotLen;
                float endY = cueY + dy * shotLen;
                canvas.drawLine(cueX, cueY, endX, endY, paint);

                // Arrow head
                float angle = (float) Math.atan2(dy, dx);
                float as = 18;
                canvas.drawLine(endX, endY, endX - as * (float)Math.cos(angle - 0.5), endY - as * (float)Math.sin(angle - 0.5), paint);
                canvas.drawLine(endX, endY, endX - as * (float)Math.cos(angle + 0.5), endY - as * (float)Math.sin(angle + 0.5), paint);

                // Sticker on stick
                if (!"none".equals(sticker)) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextSize(22);
                    paint.setTextAlign(Paint.Align.CENTER);
                    String e = "⭐";
                    if ("heart".equals(sticker)) e = "❤️";
                    else if ("smile".equals(sticker)) e = "😊";
                    else if ("fire".equals(sticker)) e = "🔥";
                    else if ("skull".equals(sticker)) e = "💀";
                    else if ("ball".equals(sticker)) e = "🎱";
                    canvas.drawText(e, (cueX + endX) / 2, (cueY + endY) / 2, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }
        }

        if (moving) {
            postInvalidateDelayed(16);
            updatePhysics();
        }
    }

    private void updatePhysics() {
        cueX += vx;
        cueY += vy;
        vx *= 0.985f;
        vy *= 0.985f;

        // Bounce off rails
        if (cueX < 60 || cueX > getWidth() - 60) vx = -vx * 0.8f;
        if (cueY < 60 || cueY > getHeight() - 60) vy = -vy * 0.8f;

        // Better ball-ball collisions
        for (int i = 0; i < balls.size(); i++) {
            Ball a = balls.get(i);
            if (a.pocketed) continue;
            for (int j = i + 1; j < balls.size(); j++) {
                Ball b = balls.get(j);
                if (b.pocketed) continue;
                float dx = a.x - b.x;
                float dy = a.y - b.y;
                float dist = (float) Math.hypot(dx, dy);
                if (dist < 28 && dist > 0) {
                    float nx = dx / dist;
                    float ny = dy / dist;
                    float overlap = 28 - dist;
                    a.x += nx * overlap * 0.5f;
                    a.y += ny * overlap * 0.5f;
                    b.x -= nx * overlap * 0.5f;
                    b.y -= ny * overlap * 0.5f;
                    // Simple velocity exchange
                    float tempVx = a.vx;
                    float tempVy = a.vy;
                    a.vx = b.vx * 0.9f;
                    a.vy = b.vy * 0.9f;
                    b.vx = tempVx * 0.9f;
                    b.vy = tempVy * 0.9f;
                }
            }
            // Cue ball vs object ball
            float dx = cueX - a.x;
            float dy = cueY - a.y;
            float dist = (float) Math.hypot(dx, dy);
            if (dist < 30 && dist > 0) {
                float nx = dx / dist;
                float ny = dy / dist;
                float overlap = 30 - dist;
                cueX += nx * overlap * 0.6f;
                cueY += ny * overlap * 0.6f;
                a.x -= nx * overlap * 0.4f;
                a.y -= ny * overlap * 0.4f;
                a.vx = nx * 5;
                a.vy = ny * 5;
                vx -= nx * 2.5f;
                vy -= ny * 2.5f;
            }
        }

        if (Math.abs(vx) < 0.2 && Math.abs(vy) < 0.2) {
            moving = false;
            vx = vy = 0;
            if (activity != null) activity.onShotTaken();
        }
    }

    private boolean checkPocket(float x, float y) {
        float w = getWidth(), h = getHeight();
        float[] px = {50, w-50, 50, w-50, w/2, w/2};
        float[] py = {50, 50, h-50, h-50, 40, h-40};
        for (int i = 0; i < 6; i++) {
            if (Math.hypot(x - px[i], y - py[i]) < 28) return true;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (moving) return true;
        if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
            aiming = true;
            aimX = e.getX();
            aimY = e.getY();
            invalidate();
        } else if (e.getAction() == MotionEvent.ACTION_UP && aiming) {
            aiming = false;
            float power = (powerBar != null) ? (powerBar.getProgress() / 100f) * 12f + 2f : 6f;
            float dx = aimX - cueX;
            float dy = aimY - cueY;
            float len = (float) Math.hypot(dx, dy);
            if (len > 10) {
                vx = (dx / len) * power;
                vy = (dy / len) * power;
                moving = true;
            }
            invalidate();
        }
        return true;
    }
}
