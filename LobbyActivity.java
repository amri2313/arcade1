package com.example.cableconnect;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class LobbyActivity extends Activity {
    private String playerName;
    private String gameMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lobby);

        playerName = getIntent().getStringExtra("playerName");
        gameMode = getIntent().getStringExtra("gameMode");
        if (playerName == null) playerName = "You";
        if (gameMode == null) gameMode = "host";

        StickmanView myStickman = findViewById(R.id.myStickman);
        StickmanView friendStickman = findViewById(R.id.friendStickman);
        myStickman.setName(playerName);
        friendStickman.setName(gameMode.equals("host") ? "Waiting..." : "Friend");

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        String hat = prefs.getString("hat", "none");
        String shirt = prefs.getString("shirt", "none");
        myStickman.setClothes(hat, shirt);

        Button playButton = findViewById(R.id.playButton);
        Button mapsButton = findViewById(R.id.mapsButton);
        Button cosmeticsButton = findViewById(R.id.cosmeticsButton);

        playButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LobbyActivity.this, MainActivity.class);
                intent.putExtra("playerName", playerName);
                intent.putExtra("gameMode", gameMode);
                startActivity(intent);
            }
        });

        mapsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LobbyActivity.this, MapsActivity.class);
                intent.putExtra("playerName", playerName);
                intent.putExtra("gameMode", gameMode);
                startActivity(intent);
            }
        });

        cosmeticsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LobbyActivity.this, CosmeticsActivity.class);
                intent.putExtra("playerName", playerName);
                startActivity(intent);
            }
        });
    }
}
