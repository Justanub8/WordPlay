package com.example.baitaplon;

import static android.app.PendingIntent.getActivity;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.materialswitch.MaterialSwitch;

/** Màn hình Cài đặt của ứng dụng, hiện mới chỉ có giao diện. */
public class Settings extends AppCompatActivity {

    /** Chạy khi mở màn hình: vẽ tràn viền, nạp giao diện và tránh bàn phím che nội dung. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_settings);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        SharedPreferences sharedPref = getPreferences(Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPref.edit();


        Button btnSettingThemeLight = findViewById(R.id.settings_theme_light);
        Button btnSettingThemeDark = findViewById(R.id.settings_theme_dark);
        Button btnSettingThemeSystem = findViewById(R.id.settings_theme_system);

        btnSettingThemeDark.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editor.putString("theme", "dark");
                editor.apply();
            }
        });

        btnSettingThemeLight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editor.putString("theme", "light");
                editor.apply();
            }
        });

        btnSettingThemeSystem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editor.putString("theme", "dark");
                editor.apply();
            }
        });

        MaterialSwitch swSettingAnimation = findViewById(R.id.settings_animations_switch);
        MaterialSwitch swSettingVibration = findViewById(R.id.settings_vibration_switch);

        boolean setting_vibratation = sharedPref.getBoolean("vibration", true);
        swSettingVibration.setChecked(setting_vibratation);
        swSettingVibration.setOnCheckedChangeListener(((buttonView, isChecked) ->{
                    boolean value = swSettingVibration.isChecked();
                    if(value){
                        editor.putBoolean("vibration", true);
                    }else{
                        editor.putBoolean("vibration", false);
                    }
                    editor.apply();
        }));

        boolean setting_animation = sharedPref.getBoolean("animation", true);
        swSettingVibration.setChecked(setting_animation);
        swSettingVibration.setOnCheckedChangeListener(((buttonView, isChecked) ->{
            boolean value = swSettingAnimation.isChecked();
            if(value){
                editor.putBoolean("animation", true);
            }else{
                editor.putBoolean("animation", false);
            }
            editor.apply();
        }));

        Button btnWordleOneMin = findViewById(R.id.settings_wordle_time_60);
        Button btnWordleTwoMin = findViewById(R.id.settings_wordle_time_120);
        Button btnWordleThreeMin = findViewById(R.id.settings_wordle_time_180);
        Button btnWordleFiveMin = findViewById(R.id.settings_wordle_time_300);

        btnWordleOneMin.setOnClickListener(v -> {

        });


    }
}