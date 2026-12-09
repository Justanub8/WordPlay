package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/** Màn hình chọn chế độ chơi Wordle: Hằng ngày, Không giới hạn, Khó và Tính giờ. */
public class WordleMainScreen extends AppCompatActivity {

    /** Chạy khi mở màn hình: nạp giao diện và gắn mỗi nút với một chế độ chơi. */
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

        // Hằng ngày: mọi người cùng đoán một từ trong ngày
        btnWordleDaily.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "daily");
                startActivity(intent);
            }
        });
        // Không giới hạn: chơi bao nhiêu ván tùy thích, mỗi ván một từ ngẫu nhiên
        btnWordleUnlimited.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "unlimited");
                startActivity(intent);
            }
        });
        // Chế độ Khó: phải dùng lại các gợi ý đã tìm được trong những lần đoán sau
        btnWordleHardMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "hardmode");
                startActivity(intent);
            }
        });
        // Tính giờ: phải đoán ra từ trước khi hết giờ
        btnWordleTimed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(WordleMainScreen.this, WordleGamePlay.class);
                intent.putExtra("gamemode", "timed");
                startActivity(intent);
            }
        });
        // Nút cài đặt Wordle: chưa làm gì
        btnWordleSetting.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });
    }
}