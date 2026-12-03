package com.example.cableconnect;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class CarRaceActivity extends Activity {
    private String mode = "endless";
    private int carColor = Color.RED;
    private String sticker = "none";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        carColor = prefs.getInt("car_color", Color.RED);
        sticker = prefs.getString("car_sticker", "none");

        String gameMode = getIntent().getStringExtra("raceMode");
        if (gameMode != null) mode = gameMode;

        if ("track".equals(mode)) {
            setContentView(R.layout.activity_car_track);
            Toast.makeText(this, "Track Race mode - joystick style controls", Toast.LENGTH_LONG).show();
        } else {
            setContentView(R.layout.activity_car_endless);
            Toast.makeText(this, "Endless mode - 4 buttons, ghost friend car", Toast.LENGTH_LONG).show();
        }

        Button back = findViewById(R.id.btnBackCar);
        if (back != null) back.setOnClickListener(v -> finish());
    }
}
