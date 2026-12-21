package com.example.baitaplon;

import android.content.Context;

import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.ScoreRequest;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Gửi điểm của ván vừa xong lên máy chủ. Chỉ gửi khi đã đăng nhập và điểm > 0; lỗi mạng bị bỏ
 * qua vì trò chơi phải chạy bình thường khi không có mạng hoặc khi chơi với tư cách khách.
 * Ván Hằng ngày kèm mã ngày để máy chủ chỉ giữ điểm cao nhất mỗi ngày, gửi lại không bị tính đôi.
 */
public final class ScoreReporter {
    private ScoreReporter() {}

    public static void report(final Context context, String game, String mode, int score) {
        if (score <= 0 || !SessionManager.isLoggedIn(context)) return;
        Long day = mode.equals("daily") ? Utils.getToday() : null;
        ApiClient.api(context).submitScore(new ScoreRequest(game, mode, score, day))
                .enqueue(new Callback<ResponseBody>() {
                    @Override
                    public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                        // Phiên đã hết hạn hoặc bị hủy: xóa để lần sau ứng dụng hiện đúng trạng thái khách
                        if (response.code() == 401) SessionManager.clear(context.getApplicationContext());
                    }

                    @Override
                    public void onFailure(Call<ResponseBody> call, Throwable t) {
                        // Mất mạng: bỏ qua, điểm của ván này không lên bảng xếp hạng
                    }
                });
    }
}
