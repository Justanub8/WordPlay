package com.example.baitaplon;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

/**
 * Màn hình chọn chế độ dùng chung cho cả bốn trò: Hằng ngày, Rank, Khó và Tính giờ. Trò nào
 * được chọn thì gửi qua Intent với khóa "game".
 */
public class ModeSelectActivity extends AppCompatActivity {

    /** Phần khác nhau giữa các trò. */
    private enum Game {
        WORDLE("W O R D L E", WordleGamePlay.class,
                "Guess the word every day to build a streak",
                "Any revealed hints must be used in later guesses",
                "Solve as many as possible before time runs out"),
        SCRAMBLE("S C R A M B L E", ScrambleGamePlay.class,
                "Find half the words every day to build a streak",
                "Only 5+ letter words",
                "Find all 10 words before time runs out"),
        BOGGLE("B O G G L E", BoggleGamePlay.class,
                "Find 5 words every day to build a streak",
                "Only words with 5 or more letters count",
                "Find as many words as you can in 3 minutes"),
        SUDOKU("S U D O K U", SudokuGamePlay.class,
                "Solve it every day to build a streak",
                "No Check or Hint help",
                "Solve the grid before time runs out");

        final String title, daily, hard, timed;
        final Class<?> play;

        Game(String title, Class<?> play, String daily, String hard, String timed) {
            this.title = title;
            this.play = play;
            this.daily = daily;
            this.hard = hard;
            this.timed = timed;
        }

        /** Mã trò dùng với máy chủ và bảng xếp hạng, ví dụ "wordle". */
        String key() {
            return name().toLowerCase(java.util.Locale.US);
        }
    }

    private Game game;

    /** Mở màn hình chọn chế độ của trò game ("wordle", "scramble", "boggle" hoặc "sudoku"). */
    public static void open(Context context, String game) {
        context.startActivity(new Intent(context, ModeSelectActivity.class).putExtra("game", game));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_mode_select);
        Utils.applySystemBars(findViewById(R.id.main));
        game = Game.valueOf(getIntent().getStringExtra("game").toUpperCase(java.util.Locale.US));

        ((TextView) findViewById(R.id.mode_screen_title)).setText(game.title);
        bind(R.id.mode_daily, "daily", game.daily);
        bind(R.id.mode_rank, "unlimited", null);
        bind(R.id.mode_hard, "hardmode", game.hard);
        bind(R.id.mode_timed, "timed", game.timed);

        // Bảng xếp hạng của trò này
        findViewById(R.id.btn_leaderboard).setOnClickListener(v ->
                startActivity(new Intent(this, LeaderboardActivity.class).putExtra("game", game.key())));
    }

    /** Mỗi lần quay lại màn hình: cập nhật tổng điểm Rank và chuỗi thắng Daily. */
    @Override
    protected void onResume() {
        super.onResume();
        ModeStats.show(this, game.key(), R.id.mode_rank, R.id.mode_daily);
    }

    /** Gắn một thẻ với chế độ mode; description = null thì giữ mô tả trong XML. */
    private void bind(int cardId, String mode, String description) {
        ModeCardView card = findViewById(cardId);
        if (description != null) card.setDescription(description);
        card.setOnClickListener(v -> startActivity(new Intent(this, game.play).putExtra("gamemode", mode)));
    }
}
