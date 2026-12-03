package com.example.cableconnect;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class MapsActivity extends Activity {
    private String playerName;
    private String gameMode;
    private String selectedGame = "tictactoe";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maps);

        playerName = getIntent().getStringExtra("playerName");
        gameMode = getIntent().getStringExtra("gameMode");

        Button ttt = findViewById(R.id.btnTicTacToe);
        Button dino = findViewById(R.id.btnDino);
        Button golf = findViewById(R.id.btnGolf);
        Button carEndless = findViewById(R.id.btnCarEndless);
        Button carTrack = findViewById(R.id.btnCarTrack);
        Button pool = findViewById(R.id.btnPool);
        Button archeryVs = findViewById(R.id.btnArcheryVs);
        Button archeryDino = findViewById(R.id.btnArcheryDino);
        Button back = findViewById(R.id.btnBackMaps);

        ttt.setOnClickListener(v -> {
            selectedGame = "tictactoe";
            startGame();
        });

        dino.setOnClickListener(v -> {
            selectedGame = "dino";
            startGame();
        });

        golf.setOnClickListener(v -> {
            selectedGame = "golf";
            startGame();
        });

        carEndless.setOnClickListener(v -> {
            selectedGame = "car_endless";
            startGame();
        });

        carTrack.setOnClickListener(v -> {
            selectedGame = "car_track";
            startGame();
        });

        pool.setOnClickListener(v -> {
            selectedGame = "pool";
            startGame();
        });

        archeryVs.setOnClickListener(v -> {
            selectedGame = "archery_vs";
            startGame();
        });

        archeryDino.setOnClickListener(v -> {
            selectedGame = "archery_dino";
            startGame();
        });

        back.setOnClickListener(v -> finish());
    }

    private void startGame() {
        Intent intent;
        if (selectedGame.equals("dino")) {
            intent = new Intent(this, DinoGameActivity.class);
        } else if (selectedGame.equals("golf")) {
            intent = new Intent(this, MiniGolfActivity.class);
        } else if (selectedGame.equals("car_endless")) {
            intent = new Intent(this, CarRaceActivity.class);
            intent.putExtra("raceMode", "endless");
        } else if (selectedGame.equals("car_track")) {
            intent = new Intent(this, CarRaceActivity.class);
            intent.putExtra("raceMode", "track");
        } else if (selectedGame.equals("pool")) {
            intent = new Intent(this, PoolActivity.class);
        } else if (selectedGame.equals("archery_vs")) {
            intent = new Intent(this, ArcheryActivity.class);
            intent.putExtra("archeryMode", "vs");
        } else if (selectedGame.equals("archery_dino")) {
            intent = new Intent(this, ArcheryActivity.class);
            intent.putExtra("archeryMode", "dino");
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        intent.putExtra("playerName", playerName);
        intent.putExtra("gameMode", gameMode);
        startActivity(intent);
    }
}
