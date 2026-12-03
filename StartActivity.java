package com.example.cableconnect;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

public class StartActivity extends Activity {
    private EditText nameInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_start);

        nameInput = findViewById(R.id.nameInput);
        Button hostButton = findViewById(R.id.hostButton);
        Button joinButton = findViewById(R.id.joinButton);

        hostButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame("host");
            }
        });

        joinButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame("join");
            }
        });
    }

    private void startGame(String mode) {
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            name = "Player";
            Toast.makeText(this, "No name entered, using 'Player'", Toast.LENGTH_SHORT).show();
        }

        Intent intent = new Intent(this, LobbyActivity.class);
        intent.putExtra("playerName", name);
        intent.putExtra("gameMode", mode);
        startActivity(intent);
    }
}
