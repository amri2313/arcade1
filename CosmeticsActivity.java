package com.example.cableconnect;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.Toast;

public class CosmeticsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cosmetics);

        String[] clothes = {"Hats", "Shirts", "Leggings", "Boots", "Gloves"};

        for (int i = 0; i < clothes.length; i++) {
            final String item = clothes[i];
            Button btn = findViewById(getResources().getIdentifier("btn" + item, "id", getPackageName()));
            if (btn != null) {
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Toast.makeText(CosmeticsActivity.this, "Choose " + item + " (coming soon)", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }

        Button backBtn = findViewById(R.id.backButton);
        backBtn.setOnClickListener(v -> finish());

        // Dino colors
        SharedPreferences prefs = getSharedPreferences("game", MODE_PRIVATE);
        findViewById(R.id.btnDinoGreen).setOnClickListener(v -> {
            prefs.edit().putInt("dino_color", Color.GREEN).apply();
            Toast.makeText(this, "Dino color set to Green", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnDinoRed).setOnClickListener(v -> {
            prefs.edit().putInt("dino_color", Color.RED).apply();
            Toast.makeText(this, "Dino color set to Red", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnDinoBlue).setOnClickListener(v -> {
            prefs.edit().putInt("dino_color", Color.BLUE).apply();
            Toast.makeText(this, "Dino color set to Blue", Toast.LENGTH_SHORT).show();
        });

        // Golf club
        findViewById(R.id.btnClubWhite).setOnClickListener(v -> {
            prefs.edit().putInt("golf_club_color", Color.WHITE).apply();
            Toast.makeText(this, "Club color: White", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnClubRed).setOnClickListener(v -> {
            prefs.edit().putInt("golf_club_color", Color.RED).apply();
            Toast.makeText(this, "Club color: Red", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnClubBlue).setOnClickListener(v -> {
            prefs.edit().putInt("golf_club_color", Color.BLUE).apply();
            Toast.makeText(this, "Club color: Blue", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnClubSmall).setOnClickListener(v -> {
            prefs.edit().putFloat("golf_club_size", 0.7f).apply();
            Toast.makeText(this, "Club size: Small", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnClubLarge).setOnClickListener(v -> {
            prefs.edit().putFloat("golf_club_size", 1.5f).apply();
            Toast.makeText(this, "Club size: Large", Toast.LENGTH_SHORT).show();
        });

        // Stickers
        findViewById(R.id.btnStickerNone).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "none").apply();
            Toast.makeText(this, "Sticker removed", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnStickerStar).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "star").apply();
            Toast.makeText(this, "Sticker: Star", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnStickerHeart).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "heart").apply();
            Toast.makeText(this, "Sticker: Heart", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnStickerSmile).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "smile").apply();
            Toast.makeText(this, "Sticker: Smile", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnStickerFire).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "fire").apply();
            Toast.makeText(this, "Sticker: Fire", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnStickerBall).setOnClickListener(v -> {
            prefs.edit().putString("golf_sticker", "ball").apply();
            Toast.makeText(this, "Sticker: Ball", Toast.LENGTH_SHORT).show();
        });

        // Car colors
        findViewById(R.id.btnCarRed).setOnClickListener(v -> {
            prefs.edit().putInt("car_color", Color.RED).apply();
            Toast.makeText(this, "Car color: Red", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarBlue).setOnClickListener(v -> {
            prefs.edit().putInt("car_color", Color.BLUE).apply();
            Toast.makeText(this, "Car color: Blue", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarGreen).setOnClickListener(v -> {
            prefs.edit().putInt("car_color", Color.GREEN).apply();
            Toast.makeText(this, "Car color: Green", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarYellow).setOnClickListener(v -> {
            prefs.edit().putInt("car_color", Color.YELLOW).apply();
            Toast.makeText(this, "Car color: Yellow", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarBlack).setOnClickListener(v -> {
            prefs.edit().putInt("car_color", Color.BLACK).apply();
            Toast.makeText(this, "Car color: Black", Toast.LENGTH_SHORT).show();
        });

        // Car stickers
        findViewById(R.id.btnCarStickerNone).setOnClickListener(v -> {
            prefs.edit().putString("car_sticker", "none").apply();
            Toast.makeText(this, "Car sticker removed", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarStickerFlame).setOnClickListener(v -> {
            prefs.edit().putString("car_sticker", "flame").apply();
            Toast.makeText(this, "Car sticker: Flame", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarStickerStar).setOnClickListener(v -> {
            prefs.edit().putString("car_sticker", "star").apply();
            Toast.makeText(this, "Car sticker: Star", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarStickerSkull).setOnClickListener(v -> {
            prefs.edit().putString("car_sticker", "skull").apply();
            Toast.makeText(this, "Car sticker: Skull", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCarStickerLightning).setOnClickListener(v -> {
            prefs.edit().putString("car_sticker", "lightning").apply();
            Toast.makeText(this, "Car sticker: Lightning", Toast.LENGTH_SHORT).show();
        });

        // Pool stick colors
        findViewById(R.id.btnPoolStickBrown).setOnClickListener(v -> {
            prefs.edit().putInt("pool_stick_color", Color.parseColor("#8B4513")).apply();
            Toast.makeText(this, "Pool stick: Brown", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickBlack).setOnClickListener(v -> {
            prefs.edit().putInt("pool_stick_color", Color.BLACK).apply();
            Toast.makeText(this, "Pool stick: Black", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickRed).setOnClickListener(v -> {
            prefs.edit().putInt("pool_stick_color", Color.RED).apply();
            Toast.makeText(this, "Pool stick: Red", Toast.LENGTH_SHORT).show();
        });

        // Cue ball colors
        findViewById(R.id.btnCueWhite).setOnClickListener(v -> {
            prefs.edit().putInt("pool_cue_color", Color.WHITE).apply();
            Toast.makeText(this, "Cue ball: White", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCueYellow).setOnClickListener(v -> {
            prefs.edit().putInt("pool_cue_color", Color.YELLOW).apply();
            Toast.makeText(this, "Cue ball: Yellow", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCueBlue).setOnClickListener(v -> {
            prefs.edit().putInt("pool_cue_color", Color.CYAN).apply();
            Toast.makeText(this, "Cue ball: Blue", Toast.LENGTH_SHORT).show();
        });

        // Pool stickers
        findViewById(R.id.btnPoolStickerNone).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "none").apply();
            Toast.makeText(this, "Pool sticker: None", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerStar).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "star").apply();
            Toast.makeText(this, "Pool sticker: Star", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerHeart).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "heart").apply();
            Toast.makeText(this, "Pool sticker: Heart", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerSmile).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "smile").apply();
            Toast.makeText(this, "Pool sticker: Smile", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerFire).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "fire").apply();
            Toast.makeText(this, "Pool sticker: Fire", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerSkull).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "skull").apply();
            Toast.makeText(this, "Pool sticker: Skull", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnPoolStickerBall).setOnClickListener(v -> {
            prefs.edit().putString("pool_sticker", "ball").apply();
            Toast.makeText(this, "Pool sticker: Ball", Toast.LENGTH_SHORT).show();
        });

        // Archery
        findViewById(R.id.btnArcheryTiger).setOnClickListener(v -> {
            prefs.edit().putInt("archery_arrow_color", Color.parseColor("#D2691E")).putInt("archery_bow_color", Color.parseColor("#8B4513")).apply();
            Toast.makeText(this, "Tiger Fur style", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnArcheryZebra).setOnClickListener(v -> {
            prefs.edit().putInt("archery_arrow_color", Color.WHITE).putInt("archery_bow_color", Color.BLACK).apply();
            Toast.makeText(this, "Zebra style", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnArcheryCamo).setOnClickListener(v -> {
            prefs.edit().putInt("archery_arrow_color", Color.parseColor("#556B2F")).putInt("archery_bow_color", Color.parseColor("#3E2723")).apply();
            Toast.makeText(this, "Camo style", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnArcheryGold).setOnClickListener(v -> {
            prefs.edit().putInt("archery_arrow_color", Color.parseColor("#FFD700")).putInt("archery_bow_color", Color.parseColor("#B8860B")).apply();
            Toast.makeText(this, "Gold style", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnArcheryStickerNone).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "none").apply());
        findViewById(R.id.btnArcheryStickerTiger).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "tiger").apply());
        findViewById(R.id.btnArcheryStickerFire).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "fire").apply());
        findViewById(R.id.btnArcheryStickerSkull).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "skull").apply());
        findViewById(R.id.btnArcheryStickerHeart).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "heart").apply());
        findViewById(R.id.btnArcheryStickerSmile).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "smile").apply());
        findViewById(R.id.btnArcheryStickerTarget).setOnClickListener(v -> prefs.edit().putString("archery_sticker", "target").apply());

        findViewById(R.id.btnFeatherRed).setOnClickListener(v -> prefs.edit().putString("archery_feather", "red").apply());
        findViewById(R.id.btnFeatherBlue).setOnClickListener(v -> prefs.edit().putString("archery_feather", "blue").apply());
        findViewById(R.id.btnFeatherGreen).setOnClickListener(v -> prefs.edit().putString("archery_feather", "green").apply());
        findViewById(R.id.btnFeatherYellow).setOnClickListener(v -> prefs.edit().putString("archery_feather", "yellow").apply());
        findViewById(R.id.btnFeatherBlack).setOnClickListener(v -> prefs.edit().putString("archery_feather", "black").apply());

        findViewById(R.id.btnSackBrown).setOnClickListener(v -> prefs.edit().putInt("archery_sack_color", Color.parseColor("#795548")).apply());
        findViewById(R.id.btnSackBlack).setOnClickListener(v -> prefs.edit().putInt("archery_sack_color", Color.BLACK).apply());
        findViewById(R.id.btnSackGreen).setOnClickListener(v -> prefs.edit().putInt("archery_sack_color", Color.parseColor("#388E3C")).apply());
        findViewById(R.id.btnSackRed).setOnClickListener(v -> prefs.edit().putInt("archery_sack_color", Color.RED).apply());
        findViewById(R.id.btnSackBlue).setOnClickListener(v -> prefs.edit().putInt("archery_sack_color", Color.BLUE).apply());
    }
}
