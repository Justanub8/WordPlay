package com.example.baitaplon.network;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Callback Retrofit gọn hơn: chỉ cần viết onOk (thành công) và onError (lỗi kèm thông báo người
 * dùng đọc được). Cả hai chạy trên luồng giao diện. Lỗi mạng và lỗi của máy chủ đều không làm
 * ứng dụng sập.
 */
public abstract class ApiCallback<T> implements Callback<T> {
    public abstract void onOk(T body);

    public abstract void onError(String message);

    /** Máy chủ trả 401 (token sai, hết hạn hoặc đã bị hủy). Mặc định không làm gì; màn hình cần thì ghi đè. */
    public void onUnauthorized() { }

    @Override
    public void onResponse(Call<T> call, Response<T> response) {
        if (response.isSuccessful()) {
            onOk(response.body());
        } else {
            if (response.code() == 401) onUnauthorized();
            onError(errorMessage(response));
        }
    }

    @Override
    public void onFailure(Call<T> call, Throwable t) {
        if (call.isCanceled()) return;   // đã hủy chủ động (ví dụ đổi tab): không báo lỗi
        onError("Can't reach the server. Is the backend running?");
    }

    /** Lấy chữ trong trường "detail" của lỗi FastAPI; không đọc được thì trả thông báo chung. */
    private static String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) {
                JsonElement detail = JsonParser.parseString(response.errorBody().string())
                        .getAsJsonObject().get("detail");
                if (detail != null && detail.isJsonPrimitive()) return detail.getAsString();
            }
        } catch (Exception ignored) {
            // rơi xuống thông báo chung bên dưới
        }
        if (response.code() == 401) return "Please log in again";
        return "Request failed (" + response.code() + ")";
    }
}
