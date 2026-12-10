package com.example.baitaplon.network;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/** Các endpoint của API. Đây là ví dụ; thay bằng endpoint thật của bạn. */
public interface ApiService {
    /** GET {BASE_URL}words?count=10 -> danh sách từ. */
    @GET("words")
    Call<List<String>> getWords(@Query("count") int count);
}
