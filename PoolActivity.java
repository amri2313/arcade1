package com.example.cableconnect;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class PoolActivity extends Activity {
    private PoolView poolView;
    private TextView turnText;
    private TextView scoreText;
    private SeekBar powerBar;
    private int playerScore = 0;
    private int friendScore = 0;
    private boolean myTurn = true;
    private String playerName = "You";
    private int stickColor = Color.parseColor("#8B4513");
    private int cueBallColor = Color.WHITE;
    private String sticker = "none";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pool);

        playerName = getIntent().getStringExtra("playerName");
        if (playerName == null) playerName = "You";

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        stickColor = prefs.getInt("pool_stick_color", Color.parseColor("#8B4513"));
        cueBallColor = prefs.getInt("pool_cue_color", Color.WHITE);
        sticker = prefs.getString("pool_sticker", "none");

        turnText = findViewById(R.id.poolTurnText);
        scoreText = findViewById(R.id.poolScoreText);
        powerBar = findViewById(R.id.powerBar);
        poolView = findViewById(R.id.poolView);

        poolView.setStickColor(stickColor);
        poolView.setCueColor(cueBallColor);
        poolView.setSticker(sticker);
        poolView.setPowerBar(powerBar);
        poolView.setActivity(this);

        Button back = findViewById(R.id.btnBackPool);
        back.setOnClickListener(v -> finish());

        updateUI();
        Toast.makeText(this, "8-Ball Pool! Drag to aim like an arrow. Ghost line shows path. Adjust power with slider.", Toast.LENGTH_LONG).show();
    }

    public void onShotTaken() {
        myTurn = !myTurn;
        updateUI();
    }

    public void onBallPocketed(boolean isMine) {
        if (isMine) playerScore++;
        else friendScore++;
        updateUI();
    }

    private void updateUI() {
        turnText.setText(myTurn ? playerName + "'s turn" : "Friend's turn");
        scoreText.setText(playerName + ": " + playerScore + "  |  Friend: " + friendScore);
    }
}
