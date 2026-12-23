package com.example.baitaplon;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.baitaplon.network.ApiCallback;
import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.LeaderboardEntry;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Bảng xếp hạng: chọn trò ở hàng tab trên, lọc theo chế độ ở hàng tab dưới. Mỗi người chơi chỉ
 * xuất hiện một lần với tổng điểm Rank hoặc chuỗi thắng Daily. Extra "game" chọn sẵn tab của trò đang xem.
 */
public class LeaderboardActivity extends AppCompatActivity {

    private static final String[] GAMES = {"wordle", "scramble", "boggle", "sudoku"};
    private static final String[] GAME_NAMES = {"Wordle", "Scramble", "Boggle", "Sudoku"};
    private static final String[] MODES = {"unlimited", "daily"};
    private static final String[] MODE_NAMES = {"Score", "Streak"};
    private static final String[] SCORING = {
            "Win in n guesses = (7 − n) × 100 points",
            "Points for each word found, longer words score more, plus bonus words",
            "Points for each word found, longer words score more",
            "Solving the puzzle = 10 points per empty cell"
    };

    private static final String[] STREAK_RULES = {
            "Days in a row you guessed the Daily word",
            "Days in a row you found half of the Daily words",
            "Days in a row you found 5 words on the Daily board",
            "Days in a row you solved the Daily puzzle"
    };

    private TabLayout gameTabs, modeTabs;
    private TextView subtitle, message;
    private ListView list;
    private final Adapter adapter = new Adapter();
    private Call<List<LeaderboardEntry>> pending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_leaderboard);
        Utils.applySystemBars(findViewById(R.id.main));

        gameTabs = findViewById(R.id.lb_game_tabs);
        modeTabs = findViewById(R.id.lb_mode_tabs);
        subtitle = findViewById(R.id.lb_subtitle);
        message = findViewById(R.id.lb_message);
        list = findViewById(R.id.lb_list);
        list.setAdapter(adapter);

        for (String name : GAME_NAMES) gameTabs.addTab(gameTabs.newTab().setText(name));
        for (String name : MODE_NAMES) modeTabs.addTab(modeTabs.newTab().setText(name));

        int game = savedInstanceState != null ? savedInstanceState.getInt("game") : indexOf(GAMES, getIntent().getStringExtra("game"));
        int mode = savedInstanceState != null ? savedInstanceState.getInt("mode") : 0;
        gameTabs.selectTab(gameTabs.getTabAt(Math.max(game, 0)));
        modeTabs.selectTab(modeTabs.getTabAt(mode));

        TabLayout.OnTabSelectedListener reload = new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { load(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { load(); }
        };
        gameTabs.addOnTabSelectedListener(reload);
        modeTabs.addOnTabSelectedListener(reload);
    }

    /** Gọi API mỗi khi màn hình hiện ra (lần đầu và khi quay lại) để bảng xếp hạng luôn mới. */
    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("game", gameTabs.getSelectedTabPosition());
        outState.putInt("mode", modeTabs.getSelectedTabPosition());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pending != null) pending.cancel();
    }

    private static int indexOf(String[] array, String value) {
        for (int i = 0; i < array.length; i++) if (array[i].equals(value)) return i;
        return -1;
    }

    /** Tải bảng xếp hạng của trò và chế độ đang chọn. */
    private void load() {
        int game = gameTabs.getSelectedTabPosition();
        int mode = modeTabs.getSelectedTabPosition();
        boolean streak = MODES[mode].equals("daily");
        subtitle.setText(streak ? STREAK_RULES[game] : "Total of all Rank games. " + SCORING[game]);
        if (pending != null) pending.cancel();
        adapter.set(new ArrayList<>());
        message.setText("Loading…");
        message.setVisibility(View.VISIBLE);
        pending = ApiClient.api(this).leaderboard(GAMES[game], MODES[mode], Utils.getToday());
        pending.enqueue(new ApiCallback<List<LeaderboardEntry>>() {
            @Override
            public void onOk(List<LeaderboardEntry> entries) {
                adapter.set(entries);
                message.setText("No scores yet. Be the first!");
                message.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String text) {
                message.setText(text);
                message.setVisibility(View.VISIBLE);
            }
        });
    }

    /** Adapter nối dữ liệu xếp hạng với từng dòng item_leaderboard.xml. */
    private class Adapter extends BaseAdapter {
        private List<LeaderboardEntry> data = new ArrayList<>();

        void set(List<LeaderboardEntry> entries) {
            data = entries;
            notifyDataSetChanged();
        }

        @Override public int getCount() { return data.size(); }
        @Override public LeaderboardEntry getItem(int position) { return data.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView
                    : LayoutInflater.from(LeaderboardActivity.this).inflate(R.layout.item_leaderboard, parent, false);
            LeaderboardEntry e = getItem(position);
            ((TextView) row.findViewById(R.id.lb_rank)).setText(String.valueOf(e.rank));
            ((TextView) row.findViewById(R.id.lb_name)).setText(e.username);
            ((TextView) row.findViewById(R.id.lb_plays)).setText(MODES[modeTabs.getSelectedTabPosition()].equals("daily")
                    ? e.plays + (e.plays == 1 ? " day won" : " days won")
                    : e.plays + (e.plays == 1 ? " game" : " games"));
            ((TextView) row.findViewById(R.id.lb_score)).setText(String.valueOf(e.score));
            LetterIcon.show(LeaderboardActivity.this, (ImageView) row.findViewById(R.id.lb_letter), e.username);
            // Tô nhẹ dòng của chính người đang đăng nhập
            boolean me = e.username.equalsIgnoreCase(SessionManager.username(LeaderboardActivity.this));
            row.setBackgroundColor(me ? getColor(R.color.md_primary_container) : Color.TRANSPARENT);
            return row;
        }
    }
}
