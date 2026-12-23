package com.example.baitaplon;

import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.ViewCompat;
import androidx.core.graphics.Insets;
import android.view.View;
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

/**
 * Các hàm tiện ích dùng chung cho tất cả trò chơi: thông báo, thời gian, bộ đếm giờ, đọc file từ
 * và lưu tiến độ ván Hằng ngày.
 */
public class Utils {
    /** Không cho tạo đối tượng: lớp này chỉ có hàm tĩnh. */
    private Utils(){}

    /** Hiện một thông báo ngắn (Toast) ở cuối màn hình. */
    public static void showToast(Context context, String msg){
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
    }

    /**
     * Trả về số ngày tính từ 1/1/1970 theo múi giờ của điện thoại. Giá trị đổi lúc nửa đêm
     * và được dùng làm "mã" của ván Hằng ngày.
     */
    public static long getToday(){
        long now = System.currentTimeMillis();
        return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L;
    }

    /**
     * Ứng dụng vẽ tràn viền nên phải tự chừa chỗ cho thanh trạng thái, thanh điều hướng và
     * tai thỏ. Không tính bàn phím.
     */
    public static void applySystemBars(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    /** Đổi đơn vị dp sang pixel theo mật độ điểm ảnh của màn hình. */
    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    // ===================== Thông báo và dòng trạng thái =====================

    /**
     * Đặt nội dung và màu chữ cho một TextView (màu là id tài nguyên, ví dụ
     * R.color.success).
     */
    public static void showMessage(TextView view, String text, int colorRes) {
        view.setText(text);
        view.setTextColor(view.getContext().getColor(colorRes));
    }

    /** Đổi mã chế độ chơi sang tên hiển thị, ví dụ "hardmode" -> "Hard mode". */
    public static String modeName(String mode) {
        switch (mode) {
            case "unlimited": return "Rank";
            case "hardmode": return "Hard mode";
            case "timed": return "Timed";
            default: return "Daily";
        }
    }

    /** Đổi số mili giây còn lại thành chuỗi "phút:giây", ví dụ 95000 -> "1:35". */
    public static String formatTime(long ms) {
        long seconds = (ms + 999) / 1000;
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    /**
     * Hiện dòng trạng thái của ván chơi (chế độ, chi tiết, thời gian còn lại). Ở chế độ Tính
     * giờ, chữ chuyển sang màu cam rồi đỏ khi sắp hết giờ.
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

    // ===================== Bộ đếm giờ =====================

    /**
     * Bắt đầu đếm ngược ms mili giây, cập nhật 4 lần mỗi giây: gọi onTick với thời gian còn
     * lại, và gọi onFinish khi hết giờ. Trả về bộ đếm để có thể dừng sau này.
     */
    public static CountDownTimer startTimer(long ms, LongConsumer onTick, Runnable onFinish) {
        return new CountDownTimer(ms, 250) {
            /** Gọi mỗi 250 ms: báo thời gian còn lại. */
            @Override
            public void onTick(long msLeft) {
                onTick.accept(msLeft);
            }

            /** Gọi khi hết giờ. */
            @Override
            public void onFinish() {
                onFinish.run();
            }
        }.start();
    }

    /** Dừng bộ đếm giờ tạo bởi startTimer (không làm gì nếu nó là null). */
    public static void stopTimer(CountDownTimer timer) {
        if (timer != null) timer.cancel();
    }

    // ===================== File danh sách từ =====================

    /**
     * Đọc file từ trong res/raw (mỗi dòng một từ), đổi sang chữ in hoa và thêm vào into
     * những từ có độ dài từ minLength đến maxLength.
     */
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
        }
    }

    // ===================== Tiến độ ván Hằng ngày =====================

    /**
     * Lưu một danh sách (ví dụ các lượt đoán) của ván Hằng ngày vào SharedPreferences, kèm
     * ngày chơi để biết nó thuộc ngày nào.
     */
    public static void saveDaily(Context context, String game, long day, String key, List<String> values) {
        context.getSharedPreferences(game, Context.MODE_PRIVATE).edit()
                .putLong("daily_day", day)
                .putString(key, TextUtils.join(",", values))
                .apply();
    }

    /**
     * Đọc danh sách đã lưu bằng saveDaily. Trả về danh sách rỗng nếu nó được lưu vào một
     * ngày khác (ván hôm nay chưa chơi).
     */
    public static List<String> loadDaily(Context context, String game, String key) {
        SharedPreferences prefs = context.getSharedPreferences(game, Context.MODE_PRIVATE);
        String saved = prefs.getString(key, "");
        if (prefs.getLong("daily_day", -1) != getToday() || saved.isEmpty()) return new ArrayList<>();
        return Arrays.asList(saved.split(",", -1));   // -1 keeps empty "" entries
    }
}
