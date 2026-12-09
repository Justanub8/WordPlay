package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

/** Boggle mode picker: same four modes as Wordle. */
public class BoggleMainScreen extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_boggle_main_screen);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        findViewById(R.id.btn_boggle_daily).setOnClickListener(v -> play("daily"));
        findViewById(R.id.btn_boggle_unlimited).setOnClickListener(v -> play("unlimited"));
        findViewById(R.id.btn_boggle_hard_mode).setOnClickListener(v -> play("hardmode"));
        findViewById(R.id.btn_boggle_timed).setOnClickListener(v -> play("timed"));
    }

    private void play(String mode) {
        Intent intent = new Intent(this, BoggleGamePlay.class);
        intent.putExtra("gamemode", mode);
        startActivity(intent);
    }
}
