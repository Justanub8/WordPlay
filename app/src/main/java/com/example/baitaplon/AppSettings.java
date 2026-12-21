package com.example.baitaplon;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Đọc/ghi Cài đặt của ứng dụng trong một file SharedPreferences chung, để màn hình Cài đặt và
 * mọi màn hình trò chơi dùng cùng một nguồn dữ liệu. Giá trị mặc định lấy từ integers.xml.
 */
public final class AppSettings {
    private AppSettings() {}

    public static final String FILE = "settings";
    public static final String THEME = "theme";                 // "light" | "dark" | "system"
    public static final String ANIMATION = "animation";
    public static final String VIBRATION = "vibration";
    public static final String WORDLE_TIMED = "wordle_timed";   // giây
    public static final String SCRAMBLE_TIMED = "scramble_timed";
    public static final String SCRAMBLE_LETTER = "scramble_letter";
    public static final String BOGGLE_TIMED = "boggle_timed";
    public static final String BOGGLE_LETTER = "boggle_letter";
    public static final String SUDOKU_TIMED = "sudoku_timed";

    public static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String theme(Context c) { return prefs(c).getString(THEME, "system"); }
    public static boolean animationsOn(Context c) { return prefs(c).getBoolean(ANIMATION, true); }
    public static boolean vibrationOn(Context c) { return prefs(c).getBoolean(VIBRATION, true); }

    public static int wordleSeconds(Context c) {
        return prefs(c).getInt(WORDLE_TIMED, c.getResources().getInteger(R.integer.wordle_timed_seconds));
    }
    public static int scrambleSeconds(Context c) {
        return prefs(c).getInt(SCRAMBLE_TIMED, c.getResources().getInteger(R.integer.scramble_round_seconds));
    }
    public static int scrambleMinLetters(Context c) {
        return prefs(c).getInt(SCRAMBLE_LETTER, c.getResources().getInteger(R.integer.scramble_min_word_length));
    }
    public static int boggleSeconds(Context c) {
        return prefs(c).getInt(BOGGLE_TIMED, c.getResources().getInteger(R.integer.boggle_round_seconds));
    }
    public static int boggleMinLetters(Context c) {
        return prefs(c).getInt(BOGGLE_LETTER, c.getResources().getInteger(R.integer.boggle_min_word_length));
    }

    public static int sudokuSeconds(Context c) {
        return prefs(c).getInt(SUDOKU_TIMED, c.getResources().getInteger(R.integer.sudoku_timed_seconds));
    }

    /** Áp dụng giao diện sáng/tối/hệ thống đã lưu cho toàn ứng dụng. */
    public static void applyTheme(Context c) {
        applyTheme(theme(c));
    }

    public static void applyTheme(String theme) {
        switch (theme) {
            case "light": AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); break;
            case "dark": AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES); break;
            default: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }
}
