package com.example.baitaplon;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.baitaplon.network.ApiCallback;
import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.AvatarResponse;
import com.example.baitaplon.network.ApiModels.GameStat;
import com.example.baitaplon.network.ApiModels.Me;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Thông tin tài khoản. Khách: nút Đăng nhập/Đăng ký. Đã đăng nhập: ảnh đại diện (bấm để đổi), điểm
 * cao nhất từng trò và nút Đăng xuất. Cả hai trạng thái đều có nút vào Cài đặt.
 */
public class AccountActivity extends AppCompatActivity {

    private ImageView avatar;
    private TextView nameText, hintText;
    private View statsSection;
    private MaterialButton changeAvatar, primary;

    // Hộp chọn ảnh hệ thống (Photo Picker): không cần xin quyền đọc bộ nhớ
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::uploadAvatar);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_account);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        avatar = findViewById(R.id.account_avatar);
        nameText = findViewById(R.id.account_name);
        hintText = findViewById(R.id.account_hint);
        statsSection = findViewById(R.id.account_stats_section);
        changeAvatar = findViewById(R.id.account_change_avatar);
        primary = findViewById(R.id.account_primary);

        findViewById(R.id.account_settings).setOnClickListener(
                v -> startActivity(new Intent(this, Settings.class)));
        View.OnClickListener choosePhoto = v -> pickImage.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        avatar.setOnClickListener(v -> {
            if (SessionManager.isLoggedIn(this)) choosePhoto.onClick(v);
        });
        changeAvatar.setOnClickListener(choosePhoto);
    }

    /** Làm mới giao diện mỗi lần quay lại (ví dụ sau khi đăng nhập xong). */
    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean in = SessionManager.isLoggedIn(this);
        String name = SessionManager.username(this);
        AvatarLoader.load(this, avatar, SessionManager.avatar(this), name);
        nameText.setText(in ? name : "Guest");
        hintText.setText(in ? "Logged in" : "Log in to save your scores online");
        changeAvatar.setVisibility(in ? View.VISIBLE : View.GONE);
        statsSection.setVisibility(in ? View.VISIBLE : View.GONE);
        if (in) {
            primary.setText("Log out");
            primary.setOnClickListener(v -> confirmLogout());
            loadStats();
        } else {
            primary.setText("Log in / Register");
            primary.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
        }
    }

    /** Hỏi lại trước khi đăng xuất. */
    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Log out?")
                .setMessage("Your scores stay saved on your account.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out", (d, which) -> logout())
                .show();
    }

    /** Báo máy chủ hủy token (bỏ qua nếu lỗi mạng) rồi xóa phiên trên máy. */
    private void logout() {
        ApiClient.api(this).logout().enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) { }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) { }
        });
        SessionManager.clear(this);
        Utils.showToast(this, "Logged out");
        refresh();
    }

    /** Điểm cao nhất của từng trò lấy từ GET /me. */
    private void loadStats() {
        ApiClient.api(this).me().enqueue(new ApiCallback<Me>() {
            @Override
            public void onOk(Me me) {
                if (isFinishing() || me.stats == null) return;
                setStat(R.id.account_stat_wordle, "Wordle", me.stats.get("wordle"));
                setStat(R.id.account_stat_scramble, "Scramble", me.stats.get("scramble"));
                setStat(R.id.account_stat_boggle, "Boggle", me.stats.get("boggle"));
                setStat(R.id.account_stat_sudoku, "Sudoku", me.stats.get("sudoku"));
            }

            @Override
            public void onUnauthorized() {   // token hết hạn hoặc đã bị hủy: quay về trạng thái khách
                SessionManager.clear(AccountActivity.this);
                refresh();
            }

            @Override
            public void onError(String message) { }
        });
    }

    private void setStat(int id, String game, GameStat stat) {
        TextView row = findViewById(id);
        row.setText(stat == null || stat.plays == 0 ? game + ":  no scores yet"
                : game + ":  " + stat.best + " pts  (" + stat.plays + (stat.plays == 1 ? " game)" : " games)"));
    }

    /** Thu nhỏ ảnh đã chọn (tối đa 512px, nén JPEG) rồi tải lên; nền tảng có thể trả về ảnh rất lớn. */
    private void uploadAvatar(Uri uri) {
        if (uri == null) return;
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            byte[] jpeg = scaleToJpeg(uri);
            runOnUiThread(() -> {
                if (jpeg == null) {
                    Utils.showToast(this, "Couldn't read that image");
                    return;
                }
                RequestBody body = RequestBody.create(jpeg, MediaType.parse("image/jpeg"));
                MultipartBody.Part part = MultipartBody.Part.createFormData("file", "avatar.jpg", body);
                ApiClient.api(app).uploadAvatar(part).enqueue(new ApiCallback<AvatarResponse>() {
                    @Override
                    public void onOk(AvatarResponse result) {
                        SessionManager.setAvatar(app, result.avatar);
                        Utils.showToast(app, "Photo updated");
                        if (!isFinishing()) refresh();
                    }

                    @Override
                    public void onError(String message) {
                        Utils.showToast(app, message);
                    }
                });
            });
        }).start();
    }

    private byte[] scaleToJpeg(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = Math.max(1, Math.max(bounds.outWidth, bounds.outHeight) / 512);
            Bitmap bitmap;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                bitmap = BitmapFactory.decodeStream(in, null, options);
            }
            if (bitmap == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out);
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }
}
