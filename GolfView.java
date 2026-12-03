package com.example.cableconnect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class GolfView extends View {
    private Paint paint = new Paint();
    private float ball1X = 100, ball1Y = 300;
    private float ball2X = 100, ball2Y = 400;
    private float holeX = 800, holeY = 300;
    private int map = 0;
    private int clubColor = Color.WHITE;
    private String sticker = "none";

    public void setSticker(String s) { this.sticker = s; invalidate(); }
    private boolean aiming = false;
    private float aimX, aimY;
    private int currentPlayer = 1;
    private int strokes1 = 0, strokes2 = 0;
    private MiniGolfActivity activity;

    public GolfView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setAntiAlias(true);
        if (context instanceof MiniGolfActivity) {
            activity = (MiniGolfActivity) context;
        }
    }

    public void setClubColor(int color) { this.clubColor = color; invalidate(); }
    public void setClubSize(float size) { this.clubSize = size; invalidate(); }
    public void setMap(int m) { this.map = m; resetBalls(); invalidate(); }

    public void resetBalls() {
        ball1X = 80; ball1Y = getHeight() * 0.6f;
        ball2X = 80; ball2Y = getHeight() * 0.75f;
        strokes1 = 0; strokes2 = 0;
        currentPlayer = 1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        // Sky
        canvas.drawColor(Color.parseColor("#87CEEB"));

        // Terrain based on map
        paint.setColor(Color.parseColor("#8B4513"));
        paint.setStyle(Paint.Style.FILL);
        Path ground = new Path();
        ground.moveTo(0, h * 0.7f);
        if (map == 0) {
            ground.quadTo(w * 0.3f, h * 0.55f, w * 0.6f, h * 0.65f);
            ground.quadTo(w * 0.8f, h * 0.5f, w, h * 0.6f);
        } else if (map == 1) {
            ground.lineTo(w * 0.4f, h * 0.55f);
            ground.lineTo(w * 0.7f, h * 0.45f);
            ground.lineTo(w, h * 0.55f);
        } else {
            ground.quadTo(w * 0.25f, h * 0.5f, w * 0.5f, h * 0.65f);
            ground.quadTo(w * 0.75f, h * 0.4f, w, h * 0.5f);
        }
        ground.lineTo(w, h);
        ground.lineTo(0, h);
        ground.close();
        canvas.drawPath(ground, paint);

        // Grass on top
        paint.setColor(Color.parseColor("#228B22"));
        canvas.drawPath(ground, paint);

        // Hole
        paint.setColor(Color.BLACK);
        canvas.drawCircle(holeX, holeY, 18, paint);
        paint.setColor(Color.RED);
        canvas.drawRect(holeX - 2, holeY - 50, holeX + 2, holeY, paint);
        canvas.drawCircle(holeX, holeY - 55, 8, paint);

        // Balls
        paint.setColor(Color.WHITE);
        canvas.drawCircle(ball1X, ball1Y, 12, paint);
        paint.setColor(Color.YELLOW);
        canvas.drawCircle(ball2X, ball2Y, 12, paint);

        // Aim arrow if aiming (drag back from ball)
        if (aiming) {
            paint.setColor(clubColor);
            paint.setStrokeWidth(6 * clubSize);
            paint.setStyle(Paint.Style.STROKE);
            float bx = (currentPlayer == 1) ? ball1X : ball2X;
            float by = (currentPlayer == 1) ? ball1Y : ball2Y;

            // Draw arrow shaft from ball to drag point
            canvas.drawLine(bx, by, aimX, aimY, paint);

            // Arrow head at the drag point
            float angle = (float) Math.atan2(aimY - by, aimX - bx);
            float arrowSize = 20 * clubSize;
            float x1 = aimX - arrowSize * (float) Math.cos(angle - Math.PI / 6);
            float y1 = aimY - arrowSize * (float) Math.sin(angle - Math.PI / 6);
            float x2 = aimX - arrowSize * (float) Math.cos(angle + Math.PI / 6);
            float y2 = aimY - arrowSize * (float) Math.sin(angle + Math.PI / 6);
            canvas.drawLine(aimX, aimY, x1, y1, paint);
            canvas.drawLine(aimX, aimY, x2, y2, paint);

            // Draw sticker near the middle of the arrow
            if (!"none".equals(sticker)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(28 * clubSize);
                paint.setTextAlign(Paint.Align.CENTER);
                String emoji = "⭐";
                if ("heart".equals(sticker)) emoji = "❤️";
                else if ("smile".equals(sticker)) emoji = "😊";
                else if ("fire".equals(sticker)) emoji = "🔥";
                else if ("ball".equals(sticker)) emoji = "⚽";
                float midX = (bx + aimX) / 2f;
                float midY = (by + aimY) / 2f;
                canvas.drawText(emoji, midX, midY, paint);
            }

            paint.setStyle(Paint.Style.FILL);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            aiming = true;
            aimX = event.getX();
            aimY = event.getY();
            invalidate();
        } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
            aimX = event.getX();
            aimY = event.getY();
            invalidate();
        } else if (event.getAction() == MotionEvent.ACTION_UP && aiming) {
            aiming = false;
            hitBall(aimX, aimY);
            invalidate();
        }
        return true;
    }

    private void hitBall(float tx, float ty) {
        float bx = (currentPlayer == 1) ? ball1X : ball2X;
        float by = (currentPlayer == 1) ? ball1Y : ball2Y;

        // Opposite direction of the drag (arrow style)
        float dx = (bx - tx) * 0.25f;
        float dy = (by - ty) * 0.25f;

        // Limit power
        float power = (float) Math.hypot(dx, dy);
        if (power > 80) {
            dx = dx / power * 80;
            dy = dy / power * 80;
        }

        if (currentPlayer == 1) {
            ball1X += dx;
            ball1Y += dy;
            strokes1++;
            if (activity != null) activity.onBallHit(1, strokes1);
            if (Math.hypot(ball1X - holeX, ball1Y - holeY) < 30) {
                if (activity != null) activity.onHole(1);
            }
        } else {
            ball2X += dx;
            ball2Y += dy;
            strokes2++;
            if (activity != null) activity.onBallHit(2, strokes2);
            if (Math.hypot(ball2X - holeX, ball2Y - holeY) < 30) {
                if (activity != null) activity.onHole(2);
            }
        }
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
    }
}
