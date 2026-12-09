package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

/** Scramble mode picker: same four modes as Wordle. */
public class ScramleMainScreen extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_scramle_main_screen);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        findViewById(R.id.btn_scramble_daily).setOnClickListener(v -> play("daily"));
        findViewById(R.id.btn_scramble_unlimited).setOnClickListener(v -> play("unlimited"));
        findViewById(R.id.btn_scramble_hard_mode).setOnClickListener(v -> play("hardmode"));
        findViewById(R.id.btn_scramble_timed).setOnClickListener(v -> play("timed"));
    }

    private void play(String mode) {
        Intent intent = new Intent(this, ScrambleGamePlay.class);
        intent.putExtra("gamemode", mode);
        startActivity(intent);
    }
}
