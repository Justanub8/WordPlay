package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.card.MaterialCardView;

/** Màn hình đầu tiên của ứng dụng: chọn trò chơi (Wordle, Scramble, Boggle, Sudoku); ảnh đại diện góc trên bên phải mở Tài khoản và Cài đặt. */
public class MainActivity extends AppCompatActivity {

    private ShapeableImageView avatar;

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
        MaterialCardView btnToSudoku = findViewById(R.id.btn_game_mode_sudoku);
        avatar = findViewById(R.id.main_avatar);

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
        // Bấm thẻ Sudoku: mở màn hình chọn chế độ Sudoku
        btnToSudoku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, SudokuMainScreen.class);
                startActivity(intent);
            }
        });
        // Bấm ảnh đại diện: mở Tài khoản (từ đó vào được Cài đặt, đăng nhập, đăng xuất)
        avatar.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, AccountActivity.class)));
    }

    /** Mỗi lần quay lại màn hình chính, cập nhật ảnh đại diện theo trạng thái đăng nhập. */
    @Override
    protected void onResume() {
        super.onResume();
        AvatarLoader.load(this, avatar, SessionManager.avatar(this), SessionManager.username(this));
    }
}
