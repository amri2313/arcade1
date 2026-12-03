package com.example.cableconnect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class StickmanView extends View {
    private Paint paint;
    private String name = "Player";

    public StickmanView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint = new Paint();
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(8);
        paint.setStyle(Paint.Style.STROKE);
        paint.setAntiAlias(true);
    }

    public void setName(String name) {
        this.name = name;
        invalidate();
    }

    private String hat = "none";
    private String shirt = "none";

    public void setClothes(String hat, String shirt) {
        this.hat = hat;
        this.shirt = shirt;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float headR = w * 0.15f;

        // Shirt
        if (!"none".equals(shirt)) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(shirt.equals("red") ? Color.RED : shirt.equals("blue") ? Color.BLUE : Color.GREEN);
            canvas.drawRect(cx - 20, headR * 2 + 15, cx + 20, h * 0.55f, paint);
        }

        // Head
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, headR + 10, headR, paint);
        // Body
        canvas.drawLine(cx, headR * 2 + 10, cx, h * 0.6f, paint);
        // Arms
        canvas.drawLine(cx, h * 0.35f, cx - w * 0.25f, h * 0.5f, paint);
        canvas.drawLine(cx, h * 0.35f, cx + w * 0.25f, h * 0.5f, paint);
        // Legs
        canvas.drawLine(cx, h * 0.6f, cx - w * 0.2f, h * 0.95f, paint);
        canvas.drawLine(cx, h * 0.6f, cx + w * 0.2f, h * 0.95f, paint);

        // Hat
        if (!"none".equals(hat)) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            canvas.drawRect(cx - 15, headR - 5, cx + 15, headR + 8, paint);
        }

        // Name
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTextSize(24);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(name, cx, h - 10, paint);
        paint.setStyle(Paint.Style.STROKE);
    }
}
