package com.example.baitaplon;

import android.graphics.Rect;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsAnimationCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * Giữ nội dung màn hình không bị thanh hệ thống và bàn phím che (giống KeyboardAvoidingView
 * của React Native). Vì ứng dụng vẽ tràn viền nên Android không tự thu nhỏ màn hình khi bàn
 * phím mở; lớp này thêm khoảng đệm theo chiều cao bàn phím, chạy theo hiệu ứng bàn phím trượt
 * lên/xuống và cuộn ô nhập đang chọn vào vùng nhìn thấy.
 */
public final class KeyboardAvoiding {

    /** Không cho tạo đối tượng: lớp này chỉ có hàm tĩnh. */
    private KeyboardAvoiding() {}

    /** Bật tính năng tránh bàn phím cho view gốc của màn hình (không cần làm gì thêm khi bàn phím đổi). */
    public static void apply(@NonNull View root) {
        apply(root, null);
    }

    /**
     * Bật tính năng tránh bàn phím cho view gốc của màn hình.
     * onKeyboardChanged (có thể null) chạy sau khi bàn phím mở hoặc đóng xong,
     * ví dụ để cuộn bảng chơi sao cho hàng đang nhập vẫn nhìn thấy được.
     */
    public static void apply(@NonNull View root, @Nullable Runnable onKeyboardChanged) {
        final boolean[] animating = {false};

        // Vị trí cuối cùng: mỗi khi vùng bị che thay đổi (mở/đóng bàn phím, xoay màn hình...)
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            if (!animating[0]) {
                applyPadding(v, insets);
                v.post(() -> afterKeyboardChange(v, onKeyboardChanged));
            }
            return insets;
        });

        // Mượt: đệm theo bàn phím từng khung hình trong lúc nó trượt lên/xuống
        ViewCompat.setWindowInsetsAnimationCallback(root,
                new WindowInsetsAnimationCompat.Callback(
                        WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP) {
                    // Trước khi hiệu ứng bắt đầu: đánh dấu là bàn phím đang chuyển động
                    @Override
                    public void onPrepare(@NonNull WindowInsetsAnimationCompat animation) {
                        if (isIme(animation)) animating[0] = true;
                    }

                    // Mỗi khung hình của hiệu ứng: cập nhật khoảng đệm theo vị trí bàn phím
                    @NonNull
                    @Override
                    public WindowInsetsCompat onProgress(@NonNull WindowInsetsCompat insets,
                            @NonNull List<WindowInsetsAnimationCompat> running) {
                        if (animating[0]) applyPadding(root, insets);
                        return insets;
                    }

                    // Hiệu ứng kết thúc: đặt khoảng đệm cuối cùng rồi cuộn ô nhập vào vùng nhìn thấy
                    @Override
                    public void onEnd(@NonNull WindowInsetsAnimationCompat animation) {
                        if (!isIme(animation)) return;
                        animating[0] = false;
                        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
                        if (insets != null) applyPadding(root, insets);
                        root.post(() -> afterKeyboardChange(root, onKeyboardChanged));
                    }
                });

        ViewCompat.requestApplyInsets(root);
    }

    /** Trả về true nếu hiệu ứng này là của bàn phím (IME), không phải thanh hệ thống. */
    private static boolean isIme(WindowInsetsAnimationCompat animation) {
        return (animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0;
    }

    /**
     * Thêm khoảng đệm cho view bằng kích thước thanh trạng thái/thanh điều hướng/tai thỏ;
     * cạnh dưới lấy giá trị lớn hơn giữa thanh điều hướng và chiều cao bàn phím.
     */
    private static void applyPadding(View v, WindowInsetsCompat insets) {
        Insets bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
        v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
    }

    /** Sau khi bàn phím đổi xong: cuộn ô đang nhập vào vùng nhìn thấy, rồi gọi onKeyboardChanged (nếu có). */
    private static void afterKeyboardChange(View root, @Nullable Runnable onKeyboardChanged) {
        View focused = root.findFocus();
        if (focused != null && focused.getWidth() > 1 && focused.getHeight() > 1) {
            // Nhờ ScrollView / NestedScrollView gần nhất cuộn ô nhập vào vùng nhìn thấy
            Rect rect = new Rect(0, 0, focused.getWidth(), focused.getHeight());
            focused.requestRectangleOnScreen(rect, false);
        }
        if (onKeyboardChanged != null) onKeyboardChanged.run();
    }
}
