package com.example.baitaplon.network;

import com.example.baitaplon.network.ApiModels.*;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Các endpoint của máy chủ FastAPI (thư mục BackendFastAPI). Token được thêm tự động bởi ApiClient. */
public interface ApiService {
    @POST("auth/register")
    Call<AuthResponse> register(@Body Credentials body);

    @POST("auth/login")
    Call<AuthResponse> login(@Body Credentials body);

    @POST("auth/logout")
    Call<ResponseBody> logout();

    @GET("me")
    Call<Me> me();

    @Multipart
    @POST("me/avatar")
    Call<AvatarResponse> uploadAvatar(@Part MultipartBody.Part file);

    @POST("scores")
    Call<ResponseBody> submitScore(@Body ScoreRequest body);

    /** mode = null thì lấy điểm cao nhất ở mọi chế độ. */
    @GET("leaderboard/{game}")
    Call<List<LeaderboardEntry>> leaderboard(@Path("game") String game, @Query("mode") String mode);
}
