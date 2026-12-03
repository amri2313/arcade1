package com.example.cableconnect;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class MiniGolfActivity extends Activity {
    private GolfView golfView;
    private TextView turnText;
    private TextView scoreText;
    private int currentPlayer = 1;
    private int player1Strokes = 0;
    private int player2Strokes = 0;
    private int mapIndex = 0;
    private int clubColor = Color.WHITE;
    private float clubSize = 1.0f;
    private String playerName = "You";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_minigolf);

        playerName = getIntent().getStringExtra("playerName");
        if (playerName == null) playerName = "You";

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        clubColor = prefs.getInt("golf_club_color", Color.WHITE);
        clubSize = prefs.getFloat("golf_club_size", 1.0f);
        String sticker = prefs.getString("golf_sticker", "none");

        turnText = findViewById(R.id.turnText);
        scoreText = findViewById(R.id.scoreText);
        golfView = findViewById(R.id.golfView);
        golfView.setClubColor(clubColor);
        golfView.setClubSize(clubSize);
        golfView.setSticker(sticker);

        Button nextMap = findViewById(R.id.btnNextMap);
        Button back = findViewById(R.id.btnBackGolf);

        nextMap.setOnClickListener(v -> {
            mapIndex = (mapIndex + 1) % 3;
            golfView.setMap(mapIndex);
            resetRound();
            Toast.makeText(this, "Map " + (mapIndex + 1), Toast.LENGTH_SHORT).show();
        });

        back.setOnClickListener(v -> finish());

        updateUI();
        Toast.makeText(this, "Mini Golf! Drag back from your ball like an arrow to aim and set power.", Toast.LENGTH_LONG).show();
    }

    private void resetRound() {
        player1Strokes = 0;
        player2Strokes = 0;
        currentPlayer = 1;
        golfView.resetBalls();
        updateUI();
    }

    private void updateUI() {
        turnText.setText((currentPlayer == 1 ? playerName : "Friend") + "'s turn");
        scoreText.setText(playerName + ": " + player1Strokes + "  |  Friend: " + player2Strokes);
    }

    public void onBallHit(int player, int strokes) {
        if (player == 1) player1Strokes = strokes;
        else player2Strokes = strokes;
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
        updateUI();
    }

    public void onHole(int player) {
        Toast.makeText(this, (player == 1 ? playerName : "Friend") + " holed!", Toast.LENGTH_SHORT).show();
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
        updateUI();
    }
}
