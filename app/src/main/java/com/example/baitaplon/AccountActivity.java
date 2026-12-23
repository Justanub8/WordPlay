package com.example.baitaplon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.baitaplon.network.ApiCallback;
import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.GameStat;
import com.example.baitaplon.network.ApiModels.Me;
import com.google.android.material.button.MaterialButton;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Thông tin tài khoản. Khách: nút Đăng nhập/Đăng ký. Đã đăng nhập: tổng điểm Rank và chuỗi thắng Daily của từng trò và nút Đăng xuất. Cả hai trạng thái đều có nút vào Cài đặt.
 */
public class AccountActivity extends AppCompatActivity {

    private ImageView letterIcon;
    private TextView nameText, hintText;
    private View statsSection;
    private MaterialButton primary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_account);
        Utils.applySystemBars(findViewById(R.id.main));

        letterIcon = findViewById(R.id.account_letter);
        nameText = findViewById(R.id.account_name);
        hintText = findViewById(R.id.account_hint);
        statsSection = findViewById(R.id.account_stats_section);
        primary = findViewById(R.id.account_primary);

        findViewById(R.id.account_settings).setOnClickListener(
                v -> startActivity(new Intent(this, Settings.class)));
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
        LetterIcon.show(this, letterIcon, name);
        nameText.setText(in ? name : "Guest");
        hintText.setText(in ? "Logged in" : "Log in to save your scores online");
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

    /** Tổng điểm Rank và chuỗi thắng của từng trò, lấy từ GET /me. */
    private void loadStats() {
        ApiClient.api(this).me(Utils.getToday()).enqueue(new ApiCallback<Me>() {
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
        int total = stat == null ? 0 : stat.total;
        int streak = stat == null ? 0 : stat.streak;
        row.setText(game + ":  " + total + " pts"
                + "  ·  streak " + streak);
    }
}
