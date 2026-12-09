package com.example.baitaplon;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

/** Màn hình Cài đặt của ứng dụng, hiện mới chỉ có giao diện. */
public class Settings extends AppCompatActivity {

    /** Chạy khi mở màn hình: vẽ tràn viền, nạp giao diện và tránh bàn phím che nội dung. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_settings);
        KeyboardAvoiding.apply(findViewById(R.id.main));
    }
}