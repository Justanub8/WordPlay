package com.example.baitaplon.network;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Tạo một đối tượng Retrofit dùng chung cho cả ứng dụng. Đổi BASE_URL thành địa chỉ API thật (phải kết thúc bằng "/"). */
public final class ApiClient {
    private ApiClient() {}

    public static final String BASE_URL = "https://example.com/api/";

    private static Retrofit retrofit;

    public static synchronized Retrofit get() {
        if (retrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            OkHttpClient client = new OkHttpClient.Builder().addInterceptor(logging).build();
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    /** Tạo dịch vụ từ một interface, ví dụ ApiClient.create(ApiService.class). */
    public static <T> T create(Class<T> service) {
        return get().create(service);
    }
}
