package com.example.cableconnect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class ArcheryView extends View {
    private Paint paint = new Paint();
    private float bowX = 120, bowY = 300;
    private boolean aiming = false;
    private float aimX, aimY;
    private int arrowColor = Color.parseColor("#8B4513");
    private int bowColor = Color.parseColor("#5D4037");
    private String sticker = "none";
    private String feather = "red";
    private int sackColor = Color.parseColor("#795548");
    private ArcheryActivity activity;
    private String mode = "vs";
    private float targetX = 600, targetY = 250;
    private int targetHits = 0;

    public ArcheryView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setAntiAlias(true);
    }

    public void setColors(int arrow, int bow, String sticker, String feather, int sack) {
        this.arrowColor = arrow;
        this.bowColor = bow;
        this.sticker = sticker;
        this.feather = feather;
        this.sackColor = sack;
        invalidate();
    }
    public void setActivity(ArcheryActivity a) { activity = a; }
    public void setMode(String m) { mode = m; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        bowY = h * 0.55f;
        targetX = w * 0.7f;
        targetY = h * 0.45f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        // Background
        canvas.drawColor(Color.parseColor("#87CEEB"));

        // Ground
        paint.setColor(Color.parseColor("#4CAF50"));
        canvas.drawRect(0, h * 0.75f, w, h, paint);

        // Stickman holding bow
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(6);
        paint.setStyle(Paint.Style.STROKE);
        float sx = bowX - 30;
        float sy = bowY - 40;
        canvas.drawCircle(sx, sy - 40, 18, paint); // head
        canvas.drawLine(sx, sy - 22, sx, sy + 40, paint); // body
        canvas.drawLine(sx, sy, sx - 25, sy + 30, paint); // left arm
        canvas.drawLine(sx, sy, sx + 35, sy + 10, paint); // right arm holding bow
        canvas.drawLine(sx, sy + 40, sx - 20, sy + 80, paint); // legs
        canvas.drawLine(sx, sy + 40, sx + 20, sy + 80, paint);
        paint.setStyle(Paint.Style.FILL);

        // Bow
        paint.setColor(bowColor);
        paint.setStrokeWidth(8);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawArc(bowX - 30, bowY - 50, bowX + 30, bowY + 50, 270, 180, false, paint);
        paint.setStyle(Paint.Style.FILL);

        // Sack
        paint.setColor(sackColor);
        canvas.drawRoundRect(bowX - 70, bowY + 20, bowX - 40, bowY + 55, 8, 8, paint);

        // Target
        paint.setColor(Color.WHITE);
        canvas.drawCircle(targetX, targetY, 50, paint);
        paint.setColor(Color.RED);
        canvas.drawCircle(targetX, targetY, 35, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(targetX, targetY, 20, paint);
        paint.setColor(Color.RED);
        canvas.drawCircle(targetX, targetY, 10, paint);

        // Aim ghost + arrow
        if (aiming) {
            float dx = aimX - bowX;
            float dy = aimY - bowY;
            float len = (float) Math.hypot(dx, dy);
            if (len > 5) {
                dx /= len; dy /= len;
                float power = Math.min(len / 8f, 12f);

                // Ghost line
                paint.setColor(Color.argb(140, 255, 255, 255));
                paint.setStrokeWidth(3);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(bowX, bowY, bowX + dx * power * 25, bowY + dy * power * 25, paint);

                // Arrow
                paint.setColor(arrowColor);
                paint.setStrokeWidth(5);
                float endX = bowX + dx * power * 18;
                float endY = bowY + dy * power * 18;
                canvas.drawLine(bowX, bowY, endX, endY, paint);

                // Feathers at end
                paint.setColor(getFeatherColor());
                canvas.drawLine(bowX, bowY, bowX - dx * 12, bowY - dy * 12, paint);

                // Sticker on bow
                if (!"none".equals(sticker)) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextSize(20);
                    paint.setTextAlign(Paint.Align.CENTER);
                    String e = "⭐";
                    if ("tiger".equals(sticker)) e = "🐯";
                    else if ("fire".equals(sticker)) e = "🔥";
                    else if ("skull".equals(sticker)) e = "💀";
                    else if ("heart".equals(sticker)) e = "❤️";
                    else if ("smile".equals(sticker)) e = "😊";
                    else if ("ball".equals(sticker)) e = "🎯";
                    canvas.drawText(e, bowX, bowY - 60, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }
        }

        if ("dino".equals(mode)) {
            paint.setColor(Color.parseColor("#4CAF50"));
            paint.setTextSize(24);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("🦖 Dinos passing...", w * 0.5f, h * 0.3f, paint);
        }
    }

    private int getFeatherColor() {
        if ("blue".equals(feather)) return Color.BLUE;
        if ("green".equals(feather)) return Color.GREEN;
        if ("yellow".equals(feather)) return Color.YELLOW;
        if ("black".equals(feather)) return Color.BLACK;
        return Color.RED;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
            aiming = true;
            aimX = e.getX();
            aimY = e.getY();
            invalidate();
        } else if (e.getAction() == MotionEvent.ACTION_UP && aiming) {
            aiming = false;
            float dx = aimX - bowX;
            float dy = aimY - bowY;
            float distToTarget = (float) Math.hypot(targetX - bowX, targetY - bowY);
            float shotDist = (float) Math.hypot(dx, dy);
            int points = 0;
            if (shotDist > 30 && Math.abs(shotDist - distToTarget) < 80) {
                float accuracy = Math.abs(shotDist - distToTarget);
                if (accuracy < 20) points = 10;
                else if (accuracy < 40) points = 5;
                else points = 2;
            }
            if (activity != null && points > 0) activity.onScore(points, true);
            invalidate();
        }
        return true;
    }
}
