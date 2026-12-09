package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class WordleMainScreen extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_wordle_main_screen);
        KeyboardAvoiding.apply(findViewById(R.id.main));
        MaterialCardView btnWordleDaily = findViewById(R.id.btn_wordle_daily);
        MaterialCardView btnWordleUnlimited = findViewById(R.id.btn_wordle_unlimited);
        MaterialCardView btnWordleHardMode = findViewById(R.id.btn_wordle_hard_mode);
        MaterialCardView btnWordleTimed = findViewById(R.id.btn_wordle_timed);
        MaterialButton btnWordleSetting = findViewById(R.id.btnWordleSetting);

        btnWordleDaily.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "daily");
                startActivity(intent);
            }
        });
        btnWordleUnlimited.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "unlimited");
                startActivity(intent);
            }
        });
        btnWordleHardMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "hardmode");
                startActivity(intent);
            }
        });
        btnWordleTimed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "timed");
                startActivity(intent);
            }
        });
        btnWordleSetting.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });
    }
}