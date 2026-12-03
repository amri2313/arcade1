package com.example.cableconnect;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class ArcheryActivity extends Activity {
    private ArcheryView archeryView;
    private TextView scoreText;
    private TextView timerText;
    private int myScore = 0;
    private int friendScore = 0;
    private boolean myTurn = true;
    private String playerName = "You";
    private String mode = "vs";
    private CountDownTimer timer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_archery);

        playerName = getIntent().getStringExtra("playerName");
        if (playerName == null) playerName = "You";
        mode = getIntent().getStringExtra("archeryMode");
        if (mode == null) mode = "vs";

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        int arrowColor = prefs.getInt("archery_arrow_color", Color.parseColor("#8B4513"));
        int bowColor = prefs.getInt("archery_bow_color", Color.parseColor("#5D4037"));
        String sticker = prefs.getString("archery_sticker", "none");
        String feather = prefs.getString("archery_feather", "red");
        int sackColor = prefs.getInt("archery_sack_color", Color.parseColor("#795548"));

        scoreText = findViewById(R.id.archeryScore);
        timerText = findViewById(R.id.archeryTimer);
        archeryView = findViewById(R.id.archeryView);
        archeryView.setColors(arrowColor, bowColor, sticker, feather, sackColor);
        archeryView.setActivity(this);
        archeryView.setMode(mode);

        Button back = findViewById(R.id.btnBackArchery);
        back.setOnClickListener(v -> finish());

        startTimer();
        updateUI();
        Toast.makeText(this, "Archery! Drag to aim. Ghost line shows path. 1:30 timer.", Toast.LENGTH_LONG).show();
    }

    private void startTimer() {
        timer = new CountDownTimer(90000, 1000) {
            public void onTick(long millis) {
                long sec = millis / 1000;
                timerText.setText(String.format("%d:%02d", sec / 60, sec % 60));
            }
            public void onFinish() {
                timerText.setText("0:00");
                String winner = myScore > friendScore ? playerName : (friendScore > myScore ? "Friend" : "Tie");
                Toast.makeText(ArcheryActivity.this, "Time up! Winner: " + winner, Toast.LENGTH_LONG).show();
            }
        }.start();
    }

    public void onScore(int points, boolean isMine) {
        if (isMine) myScore += points;
        else friendScore += points;
        updateUI();
    }

    private void updateUI() {
        scoreText.setText(playerName + ": " + myScore + "  |  Friend: " + friendScore);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) timer.cancel();
    }
}
