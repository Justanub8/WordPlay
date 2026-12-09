package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        KeyboardAvoiding.apply(findViewById(R.id.main));
        MaterialCardView btnToWordle = findViewById(R.id.btn_game_mode_wordle);
        MaterialCardView btnToScramle = findViewById(R.id.btn_game_mode_scramle);
        MaterialCardView btnToBoggle = findViewById(R.id.btn_game_mode_boggle);
        MaterialCardView btnToCrossword = findViewById(R.id.btn_game_mode_crossword);
        MaterialButton btnToSettings = findViewById(R.id.btnAppSetting);

        btnToWordle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, WordleMainScreen.class);
                startActivity(intent);
            }
        });
        btnToBoggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, BoggleMainScreen.class);
                startActivity(intent);
            }
        });
        btnToScramle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, ScramleMainScreen.class);
                startActivity(intent);
            }
        });
        btnToCrossword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, CrosswordMainScreen.class);
                startActivity(intent);
            }
        });
        btnToSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, Settings.class);
                startActivity(intent);
            }
        });
    }
}