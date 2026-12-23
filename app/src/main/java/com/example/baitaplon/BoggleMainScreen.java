package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

/** Màn hình chọn chế độ chơi Boggle: Hằng ngày, Không giới hạn, Khó và Tính giờ (giống Wordle). */
public class BoggleMainScreen extends AppCompatActivity {

    /** Mỗi lần quay lại màn hình: cập nhật tổng điểm Rank và chuỗi thắng Daily. */
    @Override
    protected void onResume() {
        super.onResume();
        ModeStats.show(this, "boggle", R.id.btn_boggle_unlimited, R.id.btn_boggle_daily);
    }

    /** Chạy khi mở màn hình: nạp giao diện và gắn mỗi nút với một chế độ chơi. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_boggle_main_screen);
        Utils.applySystemBars(findViewById(R.id.main));

        findViewById(R.id.btn_boggle_daily).setOnClickListener(v -> play("daily"));
        findViewById(R.id.btn_boggle_unlimited).setOnClickListener(v -> play("unlimited"));
        findViewById(R.id.btn_boggle_hard_mode).setOnClickListener(v -> play("hardmode"));
        findViewById(R.id.btn_boggle_timed).setOnClickListener(v -> play("timed"));

        // Bảng xếp hạng của trò này
        findViewById(R.id.btn_leaderboard).setOnClickListener(v ->
                startActivity(new Intent(BoggleMainScreen.this, LeaderboardActivity.class).putExtra("game", "boggle")));
    }

    /**
     * Mở màn hình chơi với chế độ đã chọn ("daily", "unlimited", "hardmode" hoặc "timed"),
     * gửi kèm chế độ qua Intent với khóa "gamemode".
     */
    private void play(String mode) {
        Intent intent = new Intent(this, BoggleGamePlay.class);
        intent.putExtra("gamemode", mode);
        startActivity(intent);
    }
}
