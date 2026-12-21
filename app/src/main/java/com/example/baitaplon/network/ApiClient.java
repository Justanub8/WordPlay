package com.example.baitaplon.network;

import android.content.Context;

import com.example.baitaplon.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Tạo các đối tượng Retrofit/OkHttp dùng chung. BASE_URL trỏ tới máy chủ FastAPI đang chạy trên
 * máy tính: 10.0.2.2 là địa chỉ của máy tính nhìn từ máy ảo Android (điện thoại thật thì đổi
 * thành IP LAN của máy tính). Phải kết thúc bằng "/".
 */
public final class ApiClient {
    private ApiClient() {}

    public static final String BASE_URL = "http://10.0.2.2:8000/";

    private static OkHttpClient client;
    private static ApiService service;

    /** OkHttpClient dùng chung: tự thêm "Authorization: Bearer token" khi đã đăng nhập. */
    public static synchronized OkHttpClient http(Context context) {
        if (client == null) {
            final Context app = context.getApplicationContext();
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            client = new OkHttpClient.Builder()
                    .connectTimeout(6, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        String token = SessionManager.token(app);
                        okhttp3.Request request = chain.request();
                        if (token != null && request.header("Authorization") == null) {
                            request = request.newBuilder().header("Authorization", "Bearer " + token).build();
                        }
                        return chain.proceed(request);
                    })
                    .addInterceptor(logging)
                    .build();
        }
        return client;
    }

    /** Dịch vụ API dùng chung cho cả ứng dụng. */
    public static synchronized ApiService api(Context context) {
        if (service == null) {
            service = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(http(context))
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ApiService.class);
        }
        return service;
    }

    /** Đổi đường dẫn tương đối của máy chủ ("/avatars/x.png") thành URL đầy đủ; null nếu không có. */
    public static String absoluteUrl(String path) {
        if (path == null || path.isEmpty()) return null;
        return BASE_URL + (path.startsWith("/") ? path.substring(1) : path);
    }
}
