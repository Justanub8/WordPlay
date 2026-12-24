package com.example.baitaplon;

import android.app.Activity;

import com.example.baitaplon.network.ApiCallback;
import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.GameStat;
import com.example.baitaplon.network.ApiModels.Me;

/** Hiện tổng điểm Rank và chuỗi thắng Daily lên hai thẻ chế độ tương ứng ở màn hình chọn chế độ. */
public final class ModeStats {
    private ModeStats() {}

    public static void show(Activity activity, String game, int rankCardId, int dailyCardId) {
        ModeCardView rank = activity.findViewById(rankCardId);
        ModeCardView daily = activity.findViewById(dailyCardId);
        if (!SessionManager.isLoggedIn(activity)) { // chưa đăng nhập -> không hiện điểm streak
            rank.setStat(null);
            daily.setStat(null);
            return;
        }
        // Đã đăng nhập -> gọi API GET /me?today=... lấy thống kê từ server
        ApiClient.api(activity).me(Utils.getToday()).enqueue(new ApiCallback<Me>() {
            @Override
            public void onOk(Me me) {
                GameStat stat = me.stats == null ? null : me.stats.get(game); // lấy riêng thống kê của "sudoku" hoặc "boggle"
                if (stat == null) return;
                rank.setStat("Your score: " + stat.total + " pts");
                daily.setStat("Your streak: " + stat.streak + (stat.streak == 1 ? " day" : " days"));
            }

            @Override
            public void onUnauthorized() {
                SessionManager.clear(activity);
            }

            @Override
            public void onError(String message) { }   // mất mạng: giữ nguyên mô tả
        });
    }
}
