package com.example.baitaplon;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

/** Màn hình Cài đặt: đọc và ghi vào SharedPreferences chung (AppSettings) mà cả ứng dụng dùng. */
public class Settings extends AppCompatActivity {

    private SharedPreferences prefs;

    /** Chạy khi mở màn hình: nạp giao diện, hiện giá trị đã lưu và gắn các nút với SharedPreferences. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_settings);
        KeyboardAvoiding.apply(findViewById(R.id.main));
        prefs = AppSettings.prefs(this);

        // Giao diện sáng / tối / theo hệ thống
        bindTheme(R.id.settings_theme_light, "light");
        bindTheme(R.id.settings_theme_dark, "dark");
        bindTheme(R.id.settings_theme_system, "system");
        check(R.id.settings_theme_group, themeButton(AppSettings.theme(this)));

        bindSwitch(R.id.settings_animations_switch, AppSettings.ANIMATION);
        bindSwitch(R.id.settings_vibration_switch, AppSettings.VIBRATION);

        bindInts(AppSettings.WORDLE_TIMED, AppSettings.wordleSeconds(this), R.id.settings_wordle_time_group,
                new int[]{R.id.settings_wordle_time_60, R.id.settings_wordle_time_120,
                        R.id.settings_wordle_time_180, R.id.settings_wordle_time_300});
        bindInts(AppSettings.SCRAMBLE_TIMED, AppSettings.scrambleSeconds(this), R.id.settings_scramble_time_group,
                new int[]{R.id.settings_scramble_time_60, R.id.settings_scramble_time_120,
                        R.id.settings_scramble_time_180, R.id.settings_scramble_time_300});
        bindInts(AppSettings.BOGGLE_TIMED, AppSettings.boggleSeconds(this), R.id.settings_boggle_time_group,
                new int[]{R.id.settings_boggle_time_60, R.id.settings_boggle_time_120,
                        R.id.settings_boggle_time_180, R.id.settings_boggle_time_300});
        bindLetters(AppSettings.SCRAMBLE_LETTER, AppSettings.scrambleMinLetters(this), R.id.settings_scramble_min_group,
                R.id.settings_scramble_min_3, R.id.settings_scramble_min_4);
        bindLetters(AppSettings.BOGGLE_LETTER, AppSettings.boggleMinLetters(this), R.id.settings_boggle_min_group,
                R.id.settings_boggle_min_3, R.id.settings_boggle_min_4);
    }

    private int themeButton(String theme) {
        switch (theme) {
            case "light": return R.id.settings_theme_light;
            case "dark": return R.id.settings_theme_dark;
            default: return R.id.settings_theme_system;
        }
    }

    /** Chọn nút trong nhóm (bỏ qua nếu nhóm không có). */
    private void check(int groupId, int buttonId) {
        MaterialButtonToggleGroup group = findViewById(groupId);
        if (group != null) group.check(buttonId);
    }

    /** Bấm nút: lưu giao diện và áp dụng ngay. */
    private void bindTheme(int buttonId, String theme) {
        ((Button) findViewById(buttonId)).setOnClickListener(v -> {
            prefs.edit().putString(AppSettings.THEME, theme).apply();
            AppSettings.applyTheme(theme);
        });
    }

    /** Công tắc bật/tắt: hiện giá trị đã lưu (mặc định bật) và lưu khi đổi. */
    private void bindSwitch(int switchId, String key) {
        MaterialSwitch sw = findViewById(switchId);
        sw.setChecked(prefs.getBoolean(key, true));
        sw.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean(key, checked).apply());
    }

    /** Nhóm nút chọn số giây (60/120/180/300): chọn nút đang lưu và lưu khi bấm. */
    private void bindInts(String key, int current, int groupId, int[] buttonIds) {
        int[] values = {60, 120, 180, 300};
        for (int i = 0; i < buttonIds.length; i++) {
            final int value = values[i];
            ((Button) findViewById(buttonIds[i])).setOnClickListener(v -> prefs.edit().putInt(key, value).apply());
            if (values[i] == current) check(groupId, buttonIds[i]);
        }
    }

    /** Nhóm nút chọn số chữ tối thiểu (3/4). */
    private void bindLetters(String key, int current, int groupId, int btn3, int btn4) {
        ((Button) findViewById(btn3)).setOnClickListener(v -> prefs.edit().putInt(key, 3).apply());
        ((Button) findViewById(btn4)).setOnClickListener(v -> prefs.edit().putInt(key, 4).apply());
        check(groupId, current == 3 ? btn3 : btn4);
    }
}
