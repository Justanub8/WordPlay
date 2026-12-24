package com.example.baitaplon;

import android.content.Context;

import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.ScoreRequest;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Gửi kết quả lên máy chủ khi đã đăng nhập; lỗi mạng bị bỏ qua vì trò chơi phải chạy bình
 * thường khi không có mạng hoặc khi chơi với tư cách khách. Chỉ Rank Mode (điểm) và Daily
 * (chuỗi thắng) được gửi.
 */
public final class ScoreReporter {
    private ScoreReporter() {}

    /** Điểm của một ván Rank Mode. Các chế độ khác không gửi điểm. */
    public static void report(Context context, String game, String mode, int score) {
        if (mode.equals("unlimited") && score > 0) send(context, game, mode, score, null);
    }

    /** Kết quả ván Daily để tính chuỗi thắng: score > 0 là thắng, 0 là thua.
     * Gửi kèm mã ngày day (Utils.getToday()) để server tính chuỗi thắng Daily.*/
    public static void reportDaily(Context context, String game, long day, int score) {
        send(context, game, "daily", score, day);
    }
    /**Nếu chưa đăng nhập (!SessionManager.isLoggedIn) thì thôi không gửi.
     * Nếu server trả 401 (token hết hạn) thì tự gọi SessionManager.clear().
     * Nếu mất mạng (onFailure) thì âm thầm bỏ qua để game không bị crash.*/
    private static void send(final Context context, String game, String mode, int score, Long day) {
        if (!SessionManager.isLoggedIn(context)) return;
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
