package com.example.baitaplon;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.baitaplon.network.ApiModels.AuthResponse;

/** Lưu phiên đăng nhập (token, tên, ảnh đại diện) trong SharedPreferences "session". */
public final class SessionManager {
    private SessionManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    /** Token của phiên hiện tại, hoặc null nếu chưa đăng nhập. */
    public static String token(Context context) {
        return prefs(context).getString("token", null);
    }

    public static boolean isLoggedIn(Context context) {
        return token(context) != null;
    }

    public static String username(Context context) {
        return prefs(context).getString("username", null);
    }

    /** Đường dẫn tương đối của ảnh đại diện trên máy chủ, hoặc null. */
    public static String avatar(Context context) {
        return prefs(context).getString("avatar", null);
    }

    /** Ghi lại kết quả đăng nhập / đăng ký. */
    public static void save(Context context, AuthResponse user) {
        prefs(context).edit()
                .putString("token", user.token)
                .putString("username", user.username)
                .putString("avatar", user.avatar)
                .apply();
    }

    public static void setAvatar(Context context, String avatar) {
        prefs(context).edit().putString("avatar", avatar).apply();
    }

    /** Xóa phiên (đăng xuất). */
    public static void clear(Context context) {
        prefs(context).edit().clear().apply();
    }
}
