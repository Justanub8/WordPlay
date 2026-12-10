package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/** Màn hình đầu tiên của ứng dụng: chọn trò chơi (Wordle, Scramble, Boggle, Ô chữ) hoặc mở Cài đặt. */
public class MainActivity extends AppCompatActivity {

    /** Chạy khi mở ứng dụng: nạp giao diện và gắn mỗi thẻ trò chơi với màn hình của nó. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppSettings.applyTheme(this);
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        KeyboardAvoiding.apply(findViewById(R.id.main));
        MaterialCardView btnToWordle = findViewById(R.id.btn_game_mode_wordle);
        MaterialCardView btnToScramle = findViewById(R.id.btn_game_mode_scramle);
        MaterialCardView btnToBoggle = findViewById(R.id.btn_game_mode_boggle);
        MaterialCardView btnToCrossword = findViewById(R.id.btn_game_mode_crossword);
        MaterialButton btnToSettings = findViewById(R.id.btnAppSetting);

        // Bấm thẻ Wordle: mở màn hình chọn chế độ Wordle
        btnToWordle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, WordleMainScreen.class);
                startActivity(intent);
            }
        });
        // Bấm thẻ Boggle: mở màn hình chọn chế độ Boggle
        btnToBoggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, BoggleMainScreen.class);
                startActivity(intent);
            }
        });
        // Bấm thẻ Scramble: mở màn hình chọn chế độ Scramble
        btnToScramle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, ScramleMainScreen.class);
                startActivity(intent);
            }
        });
        // Bấm thẻ Ô chữ: mở màn hình Ô chữ
        btnToCrossword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, CrosswordMainScreen.class);
                startActivity(intent);
            }
        });
        // Bấm nút Cài đặt: mở màn hình Cài đặt
        btnToSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, Settings.class);
                startActivity(intent);
            }
        });
    }
}