package com.example.cableconnect;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class DinoGameActivity extends Activity {
    private TextView scoreText;
    private TextView highscoreText;
    private int score = 0;
    private int highscore = 0;
    private boolean running = true;
    private Handler handler = new Handler();
    private int dinoColor = Color.GREEN;
    private String playerName = "You";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dino);

        playerName = getIntent().getStringExtra("playerName");
        if (playerName == null) playerName = "You";

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        highscore = prefs.getInt("dino_highscore", 0);
        dinoColor = prefs.getInt("dino_color", Color.GREEN);

        scoreText = findViewById(R.id.scoreText);
        highscoreText = findViewById(R.id.highscoreText);
        highscoreText.setText("Highscore: " + highscore);

        Button jumpBtn = findViewById(R.id.jumpButton);
        Button backBtn = findViewById(R.id.backDino);

        jumpBtn.setOnClickListener(v -> {
            if (running) {
                score += 10;
                scoreText.setText("Score: " + score);
                // Simple simulation - in real version would jump over obstacles
                if (Math.random() < 0.05) {
                    die();
                }
            }
        });

        backBtn.setOnClickListener(v -> finish());

        // Auto score increase to simulate running
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (running) {
                    score++;
                    scoreText.setText("Score: " + score);
                    if (score > highscore) {
                        highscore = score;
                        highscoreText.setText("Highscore: " + highscore);
                        prefs.edit().putInt("dino_highscore", highscore).apply();
                    }
                    handler.postDelayed(this, 200);
                }
            }
        }, 200);

        Toast.makeText(this, "Dino Runner! Tap Jump. Endless until crash. Horizontal.", Toast.LENGTH_LONG).show();
    }

    private void die() {
        running = false;
        Toast.makeText(this, playerName + " crashed! Final score: " + score, Toast.LENGTH_LONG).show();
        scoreText.setText("GAME OVER - " + score);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        running = false;
        handler.removeCallbacksAndMessages(null);
    }
}
