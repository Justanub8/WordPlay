package com.example.baitaplon;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.LongConsumer;

/** Helpers shared by all the games. */
public class Utils {
    private Utils(){}

    public static void showToast(Context context, String msg){
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
    }

    /** Days since 1970 in the phone's time zone, so it changes at local midnight. */
    public static long getToday(){
        long now = System.currentTimeMillis();
        return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L;
    }

    /** dp to pixels. */
    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    // ===================== Messages and status line =====================

    /** Sets a TextView's text and color (color is a resource, e.g. R.color.success). */
    public static void showMessage(TextView view, String text, int colorRes) {
        view.setText(text);
        view.setTextColor(view.getContext().getColor(colorRes));
    }

    /** "daily" -> "Daily", "hardmode" -> "Hard mode", ... */
    public static String modeName(String mode) {
        switch (mode) {
            case "unlimited": return "Unlimited";
            case "hardmode": return "Hard mode";
            case "timed": return "Timed";
            default: return "Daily";
        }
    }

    /** Seconds left as "m:ss", e.g. 95000 ms -> "1:35". */
    public static String formatTime(long ms) {
        long seconds = (ms + 999) / 1000;
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    /**
     * Shows the status line, e.g. "Timed · 3/10 words · 120 pts · 1:35".
     * details can be null. In Timed mode the time is added and the text turns
     * orange, then red, as time runs out.
     */
    public static void showStatus(TextView view, String mode, String details, long timeLeftMs) {
        Context context = view.getContext();
        String status = modeName(mode);
        if (details != null) status += " · " + details;

        int color = R.color.md_on_surface_variant;
        if (mode.equals("timed")) {
            status += " · " + formatTime(timeLeftMs);
            long seconds = (timeLeftMs + 999) / 1000;
            if (seconds <= context.getResources().getInteger(R.integer.timer_critical_seconds)) {
                color = R.color.timer_critical;
            } else if (seconds <= context.getResources().getInteger(R.integer.timer_warning_seconds)) {
                color = R.color.timer_warning;
            }
        }
        showMessage(view, status, color);
    }

    // ===================== Timer =====================

    /**
     * Starts a countdown that ticks 4 times a second.
     * Example: timer = Utils.startTimer(60000, msLeft -> updateTime(msLeft), () -> endGame());
     */
    public static CountDownTimer startTimer(long ms, LongConsumer onTick, Runnable onFinish) {
        return new CountDownTimer(ms, 250) {
            @Override
            public void onTick(long msLeft) {
                onTick.accept(msLeft);
            }

            @Override
            public void onFinish() {
                onFinish.run();
            }
        }.start();
    }

    /** Stops a timer from startTimer (does nothing if it is null). */
    public static void stopTimer(CountDownTimer timer) {
        if (timer != null) timer.cancel();
    }

    // ===================== Word files =====================

    /** Adds each word (minLength to maxLength letters) from a raw text file, one word per line, uppercase. */
    public static void readWords(Context context, int rawFileId, int minLength, int maxLength,
                                 Collection<String> into) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getResources().openRawResource(rawFileId)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim().toUpperCase();
                if (word.length() >= minLength && word.length() <= maxLength) into.add(word);
            }
        } catch (IOException e) {
            // ignore; whatever was read so far is kept
        }
    }

    // ===================== Daily progress =====================

    /**
     * Saves a list for the daily puzzle of `day`, e.g.
     * Utils.saveDaily(this, "wordle", day, "daily_guesses", guesses).
     */
    public static void saveDaily(Context context, String game, long day, String key, List<String> values) {
        context.getSharedPreferences(game, Context.MODE_PRIVATE).edit()
                .putLong("daily_day", day)
                .putString(key, TextUtils.join(",", values))
                .apply();
    }

    /** The list saved with saveDaily, or an empty list if it was saved on another day. */
    public static List<String> loadDaily(Context context, String game, String key) {
        SharedPreferences prefs = context.getSharedPreferences(game, Context.MODE_PRIVATE);
        String saved = prefs.getString(key, "");
        if (prefs.getLong("daily_day", -1) != getToday() || saved.isEmpty()) return new ArrayList<>();
        return Arrays.asList(saved.split(",", -1));   // -1 keeps empty "" entries
    }
}
