package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.card.MaterialCardView;

/** Màn hình đầu tiên của ứng dụng: chọn trò chơi (Wordle, Scramble, Boggle, Sudoku); nút chữ cái đầu ở góc trên bên phải mở Tài khoản và Cài đặt. */
public class MainActivity extends AppCompatActivity {

    private ShapeableImageView accountButton;

    /** Chạy khi mở ứng dụng: nạp giao diện và gắn mỗi thẻ trò chơi với màn hình của nó. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppSettings.applyTheme(this);
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        Utils.applySystemBars(findViewById(R.id.main));
        MaterialCardView btnToWordle = findViewById(R.id.btn_game_mode_wordle);
        MaterialCardView btnToScramle = findViewById(R.id.btn_game_mode_scramle);
        MaterialCardView btnToBoggle = findViewById(R.id.btn_game_mode_boggle);
        MaterialCardView btnToSudoku = findViewById(R.id.btn_game_mode_sudoku);
        accountButton = findViewById(R.id.main_account);

        // Bấm thẻ Wordle: mở màn hình chọn chế độ Wordle
        btnToWordle.setOnClickListener(v -> ModeSelectActivity.open(this, "wordle"));
        // Bấm thẻ Boggle: mở màn hình chọn chế độ Boggle
        btnToBoggle.setOnClickListener(v -> ModeSelectActivity.open(this, "boggle"));
        // Bấm thẻ Scramble: mở màn hình chọn chế độ Scramble
        btnToScramle.setOnClickListener(v -> ModeSelectActivity.open(this, "scramble"));
        // Bấm thẻ Sudoku: mở màn hình chọn chế độ Sudoku
        btnToSudoku.setOnClickListener(v -> ModeSelectActivity.open(this, "sudoku"));
        // Bấm nút chữ cái đầu: mở Tài khoản (từ đó vào được Cài đặt, đăng nhập, đăng xuất)
        accountButton.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, AccountActivity.class)));
    }

    /** Mỗi lần quay lại màn hình chính, cập nhật chữ cái đầu theo trạng thái đăng nhập. */
    @Override
    protected void onResume() {
        super.onResume();
        LetterIcon.show(this, accountButton, SessionManager.username(this));
    }
}
