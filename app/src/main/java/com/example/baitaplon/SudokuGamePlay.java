package com.example.baitaplon;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Màn hình chơi Sudoku 9x9. Bấm một ô để chọn rồi bấm số 1-9 trên bàn phím để điền.
 * Các chế độ (nhận từ ModeSelectActivity): "daily", "unlimited", "hardmode", "timed".
 * - daily: ván của hôm nay (cùng một ván cho mọi người), tiến độ được lưu trong ngày.
 * - unlimited: ván ngẫu nhiên, chơi lại không giới hạn.
 * - hardmode: nhiều ô trống hơn và không có nút Kiểm tra, Gợi ý.
 * - timed: ván ngẫu nhiên, phải giải xong trước khi hết giờ.
 */
public class SudokuGamePlay extends AppCompatActivity {
    private static final int N = SudokuGenerator.N;
    private static final int BLANKS_NORMAL = 45;
    private static final int BLANKS_HARD = 54;

    private String mode;

    private long seed;
    private SudokuGenerator.Puzzle puzzle;

    private final TextView[][] cells = new TextView[N][N];
    private final int[][] entries = new int[N][N];      // 0 = trống (gồm cả ô cho sẵn)
    private final boolean[][] wrong = new boolean[N][N];

    private int selRow, selCol;
    private boolean solved;
    private boolean gameOver;
    private boolean scoreSent;          // đã gửi điểm của ván này lên bảng xếp hạng

    private TextView statusText, messageText;
    private MaterialButton btnPlayAgain;

    // Chế độ Tính giờ
    private CountDownTimer timer;
    private long timeLeftMs;

    // ===================== Khởi tạo =====================

    /**
     * Chạy khi mở màn hình: đọc chế độ chơi, dựng bàn phím số và nút bấm, rồi bắt đầu ván:
     * tiếp tục ván cũ nếu màn hình vừa xoay, ván của hôm nay nếu là chế độ Hằng ngày, hoặc
     * một ván ngẫu nhiên.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Bật vẽ tràn viền rồi gọi applySystemBars để tự chừa chỗ cho tai thỏ và thanh điều hướng
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sudoku_game_play);
        Utils.applySystemBars(findViewById(R.id.main));

        // Đọc chế độ chơi được truyền từ ModeSelectActivity (nếu thiếu thì mặc định là daily)
        mode = getIntent().getStringExtra("gamemode");
        if (mode == null) mode = "daily";

        statusText = findViewById(R.id.sudoku_status);
        messageText = findViewById(R.id.sudoku_message);
        btnPlayAgain = findViewById(R.id.btn_sudoku_play_again);

        // Dựng động bàn phím số 1-9 + phím xóa
        buildKeyboard();
        // Bảo TileGrid: tự co giãn 81 ô sao cho vừa khít khung sudoku_board_area, cỡ chữ = 55% cạnh ô
        ((TileGrid) findViewById(R.id.sudoku_grid))
                .fitInto(findViewById(R.id.sudoku_board_area), Integer.MAX_VALUE, 0.55f);

        // Gắn sự kiện cho các nút Kiểm tra, Gợi ý và Chơi ván mới
        findViewById(R.id.btn_sudoku_check).setOnClickListener(v -> check());
        findViewById(R.id.btn_sudoku_hint).setOnClickListener(v -> hint());
        btnPlayAgain.setOnClickListener(v -> {
            scoreSent = false;                      // reset cờ để ván mới được phép gửi điểm
            startPuzzle(new Random().nextLong(), null, fullTime());
        });
        // Chế độ Khó: ẩn hoàn toàn 2 nút Check và Hint
        if (mode.equals("hardmode")) findViewById(R.id.sudoku_help_buttons).setVisibility(View.GONE);

        // Chọn nguồn dữ liệu để bắt đầu ván (3 trường hợp: xoay màn hình / Daily / ván mới ngẫu nhiên)
        if (savedInstanceState != null) {
            scoreSent = savedInstanceState.getBoolean("scoreSent");
            // Màn hình vừa xoay: chơi tiếp ván cũ từ seed và các số đã điền
            startPuzzle(savedInstanceState.getLong("seed"), savedInstanceState.getStringArray("entries"),
                    savedInstanceState.getLong("timeLeft"));
            selRow = savedInstanceState.getInt("selRow");
            selCol = savedInstanceState.getInt("selCol");
            refresh();
        } else if (mode.equals("daily")) {
            // Chế độ Daily: dùng mã ngày hôm nay làm seed -> mọi người nhận cùng 1 đề, và nạp tiến độ hôm nay
            startPuzzle(Utils.getToday(), loadDailyEntries(), fullTime());
        } else {
            // Rank / Hard / Timed: sinh đề ngẫu nhiên mới
            startPuzzle(new Random().nextLong(), null, fullTime());
        }
    }

    /** Lưu ván đang chơi, các số đã điền và thời gian còn lại trước khi màn hình bị tạo lại. */
    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("seed", seed);
        out.putStringArray("entries", entriesAsRows());
        out.putInt("selRow", selRow);
        out.putInt("selCol", selCol);
        out.putLong("timeLeft", timeLeftMs);
        out.putBoolean("scoreSent", scoreSent);
    }

    /** Khi thoát thì dừng bộ đếm thời gian, nếu không nó sẽ tiếp tục chạy ngầm. */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
    }

    // ===================== Bàn phím số =====================

    /** Dựng bàn phím số: hàng 1-5 và hàng 6-9 kèm phím xóa. */
    private void buildKeyboard() {
        LinearLayout keyboard = findViewById(R.id.sudoku_keyboard);
        int rowGap = getResources().getDimensionPixelSize(R.dimen.key_row_gap);
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowParams.topMargin = rowGap;
            row.setLayoutParams(rowParams);

//           Hàng 0 (r == 0): Tạo 5 phím số 1, 2, 3, 4, 5 → bấm vào gọi typeDigit(digit).
//           Hàng 1 (r == 1): Tạo 4 phím số 6, 7, 8, 9 + 1 phím xóa "⌫" → bấm vào gọi erase()
            int from = r == 0 ? 1 : 6, to = r == 0 ? 5 : 9;
            for (int d = from; d <= to; d++) {
                final int digit = d;
                row.addView(makeKey(String.valueOf(d), false, v -> typeDigit(digit)));
            }
            if (r == 1) row.addView(makeKey("⌫", true, v -> erase()));
            keyboard.addView(row);
        }
    }

    /** Tạo một phím: phím số (action = false) hoặc phím chức năng xóa (action = true). */
    private TextView makeKey(String label, boolean action, View.OnClickListener onClick) {
        int gap = getResources().getDimensionPixelSize(R.dimen.key_gap) / 2;
        // width = 0, weight = 1f -> 5 phím trên cùng 1 hàng tự chia đều 100% chiều ngang
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, getResources().getDimensionPixelSize(R.dimen.touch_target_min), 1f);
        params.setMargins(gap, 0, gap, 0);

        // Vẽ nền bo góc (phím số màu sáng, phím xóa màu nổi hơn) và lấy hiệu ứng gợn sóng khi bấm
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(action ? R.color.key_action_background : R.color.key_background));
        background.setCornerRadius(getResources().getDimension(R.dimen.key_corner));

        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);

        TextView key = new TextView(this);
        key.setLayoutParams(params);
        key.setBackground(background);
        key.setForeground(getDrawable(ripple.resourceId));
        key.setText(label);
        key.setGravity(Gravity.CENTER);
        key.setTextColor(getColor(action ? R.color.key_action_text : R.color.key_text));
        key.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_key));
        key.setTypeface(key.getTypeface(), Typeface.BOLD);
        key.setOnClickListener(onClick);
        return key;
    }

    // ===================== Bắt đầu ván =====================

    /**
     * Bắt đầu ván sinh từ seed, điền sẵn các số trong saved (nếu có, '.' là ô trống) và đặt
     * thời gian còn lại là timeMs. Nếu bảng đã giải xong thì kết thúc ván ngay.
     */
    private void startPuzzle(long newSeed, String[] saved, long timeMs) {
        stopTimer();
        seed = newSeed;
        // Gọi SudokuGenerator sinh đề: Hard Mode đục 54 ô trống, các chế độ khác đục 45 ô
        puzzle = SudokuGenerator.generate(seed, mode.equals("hardmode") ? BLANKS_HARD : BLANKS_NORMAL);
        solved = false;
        gameOver = false;
        timeLeftMs = timeMs;
        selRow = 0;
        selCol = 0;

        // Nạp số đề cho sẵn vào mảng entries[][]; nếu có tiến độ cũ (xoay máy hoặc Daily) thì khôi phục luôn
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                wrong[r][c] = false;
                entries[r][c] = puzzle.givens[r][c];
                if (!isGiven(r, c) && saved != null && saved[r].charAt(c) != '.') {
                    entries[r][c] = saved[r].charAt(c) - '0';   // đổi ký tự '1'..'9' sang số nguyên 1..9
                }
            }
        }
        buildGrid();
        btnPlayAgain.setVisibility(View.GONE);
        Utils.showMessage(messageText, "Tap a cell, then pick a number", R.color.md_on_surface_variant);
        refresh();

        // Nếu mở lại ván Daily đã giải xong từ trước -> báo thắng ngay; ngược lại nếu là Timed thì bật đồng hồ
        if (isFull() && matchesSolution()) {
            win();
        } else if (mode.equals("timed")) {
            startTimer();
        }
    }

    /** Trả về true nếu ô (r, c) là số đề bài cho sẵn (người chơi không được sửa/xóa). */
    private boolean isGiven(int r, int c) {
        return puzzle.givens[r][c] != 0;
    }

    /** Dựng lại lưới 9x9 bằng TileGrid (khe ô thường 1dp, khe chia khối 3x3 dày 3dp) và gắn click cho 81 ô. */
    private void buildGrid() {
        TileGrid grid = findViewById(R.id.sudoku_grid);
        TextView[][] built = grid.build(N, N, R.style.TileSudoku, Utils.dp(this, 1), 3, Utils.dp(this, 3));
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                final int row = r, col = c;
                built[r][c].setOnClickListener(v -> onCellTapped(row, col));
                cells[r][c] = built[r][c];
            }
        }
    }

    // ===================== Chọn ô và điền số =====================

    /** Khi người chơi chạm vào ô (r, c): lưu lại tọa độ ô đang chọn rồi tô sáng lại cả bảng. */
    private void onCellTapped(int r, int c) {
        if (gameOver) return;
        selRow = r;
        selCol = c;
        refresh();
    }

    /** Điền số vào ô đang chọn (bỏ qua nếu hết ván hoặc là ô đề cho sẵn). */
    private void typeDigit(int digit) {
        if (gameOver || isGiven(selRow, selCol)) return;
        entries[selRow][selCol] = digit;            // ghi số mới vào mảng dữ liệu
        wrong[selRow][selCol] = false;              // xóa dấu đỏ báo sai (nếu trước đó bấm Check bị sai)
        Utils.showMessage(messageText, "", R.color.md_on_background);
        saveDailyEntries();                         // nếu là Daily thì lưu ngay tiến độ vào máy
        refresh();                                  // vẽ lại bảng để hiện số vừa điền
        if (isFull() && matchesSolution()) win();   // đã điền kín 81 ô và đúng hết -> THẮNG!
    }

    /** Xóa số ở ô đang chọn về 0 (bỏ qua ô đề cho sẵn). */
    private void erase() {
        if (gameOver || isGiven(selRow, selCol)) return;
        entries[selRow][selCol] = 0;
        wrong[selRow][selCol] = false;
        saveDailyEntries();
        refresh();
    }

    // ===================== Kiểm tra / gợi ý / kết thúc =====================

    private boolean isFull() {
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (entries[r][c] == 0) return false;
        return true;
    }

    private boolean matchesSolution() {
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (entries[r][c] != puzzle.solution[r][c]) return false;
        return true;
    }

    /** Đánh dấu đỏ những ô đã điền sai. Không dùng được ở chế độ Khó. */
    private void check() {
        if (gameOver || mode.equals("hardmode")) return;
        // Quét cả 81 ô: ô nào đã điền (!= 0) mà khác đáp án -> đánh dấu sai và đếm số lỗi
        int bad = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                wrong[r][c] = entries[r][c] != 0 && entries[r][c] != puzzle.solution[r][c];
                if (wrong[r][c]) bad++;
            }
        }
        if (bad == 0) {
            Utils.showMessage(messageText, "No mistakes so far", R.color.success);
        } else {
            Utils.showMessage(messageText, bad + (bad == 1 ? " cell is wrong" : " cells are wrong"), R.color.md_error);
            // Nếu bật rung trong Cài đặt thì rung nhẹ báo hiệu có ô sai
            if (AppSettings.vibrationOn(this)) {
                findViewById(R.id.main).performHapticFeedback(HapticFeedbackConstants.REJECT);
            }
        }
        refresh();                                  // vẽ lại bảng để tô đỏ chữ ở các ô sai
    }

    /** Điền đúng số cho ô đang chọn. Không dùng được ở chế độ Khó. */
    private void hint() {
        if (gameOver || mode.equals("hardmode") || isGiven(selRow, selCol)) return;
        entries[selRow][selCol] = puzzle.solution[selRow][selCol]; // lấy thẳng số đúng từ lời giải
        wrong[selRow][selCol] = false;
        saveDailyEntries();
        refresh();
        if (isFull() && matchesSolution()) win();   // nếu gợi ý trúng ô cuối cùng thì thắng luôn
    }

    /**
     * Thắng: dừng đồng hồ và hiện thông báo. Chế độ Hằng ngày hẹn quay lại ngày mai, các chế
     * độ khác hiện nút ván mới.
     */
    private void win() {
        solved = true;
        gameOver = true;
        reportScore(countBlank() * 10);   // 10 điểm cho mỗi ô trống đã giải, nếu là Rank Mode -> gửi 450 điểm lên server
        if (mode.equals("daily")) ScoreReporter.reportDaily(this, "sudoku", seed, countBlank() * 10); // nếu là Daily -> báo server hôm nay đã thắng để +1 streak!
        stopTimer();
        String message = "Solved! 🎉";
        if (mode.equals("daily")) {
            message += "\nCome back tomorrow for a new puzzle.";
        } else {
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        Utils.showMessage(messageText, message, R.color.success);
        refresh();
    }

    /** Hết giờ (chế độ Tính giờ): kết thúc ván, báo số ô đã điền và hiện nút ván mới. */
    private void timeUp() {
        gameOver = true;
        stopTimer();
        Utils.showMessage(messageText, "Time's up! You filled " + countFilled() + " of "
                + countBlank() + " cells", R.color.md_error);
        btnPlayAgain.setVisibility(View.VISIBLE);
        refresh();
    }

    // ===================== Chế độ Tính giờ =====================

    /** Thời gian của một ván Tính giờ, tính bằng mili giây. */
    private long fullTime() {
        return AppSettings.sudokuSeconds(this) * 1000L;
    }

    /** Bắt đầu đếm ngược: cập nhật dòng trạng thái mỗi lần đếm và kết thúc ván khi hết giờ. */
    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            updateStatus();
            if (!gameOver) timeUp();
        });
    }

    /** Dừng bộ đếm giờ (nếu đang chạy). */
    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Ván Hằng ngày =====================

    /** Các hàng số đã điền dưới dạng chuỗi, '.' là ô trống. */
    private String[] entriesAsRows() {
        String[] rows = new String[N];
        for (int r = 0; r < N; r++) {
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < N; c++) sb.append(entries[r][c] == 0 ? '.' : (char) ('0' + entries[r][c]));
            rows[r] = sb.toString();
        }
        return rows;
    }

    /** Lưu các số đã điền của ván hôm nay (chỉ ở chế độ Hằng ngày). */
    private void saveDailyEntries() {
        if (!mode.equals("daily")) return;
        List<String> rows = new ArrayList<>();
        for (String row : entriesAsRows()) rows.add(row);
        Utils.saveDaily(this, "sudoku", Utils.getToday(), "daily_entries", rows);
    }

    /** Đọc các số đã điền hôm nay, hoặc null nếu chưa có ván nào được lưu hôm nay. */
    private String[] loadDailyEntries() {
        List<String> rows = Utils.loadDaily(this, "sudoku", "daily_entries");
        if (rows.size() != N) return null;
        for (String row : rows) {
            if (row.length() != N) return null;
        }
        return rows.toArray(new String[0]);
    }

    // ===================== Hiển thị =====================

    private int countBlank() {
        int total = 0;
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (!isGiven(r, c)) total++;
        return total;
    }

    private int countFilled() {
        int filled = 0;
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (!isGiven(r, c) && entries[r][c] != 0) filled++;
        return filled;
    }

    /** Cập nhật dòng trạng thái, ví dụ "Timed · 12/45 filled · 3:41". */
    private void updateStatus() {
        Utils.showStatus(statusText, mode, countFilled() + "/" + countBlank() + " filled", timeLeftMs);
    }

    /** Vẽ lại cả 81 ô: tô sáng ô chọn, các ô cùng số, các ô đồng hàng/cột/khối 3x3; rồi cập nhật trạng thái. */
    private void refresh() {
        int stroke = getResources().getDimensionPixelSize(R.dimen.wordle_tile_stroke);
        int selValue = entries[selRow][selCol];     // chữ số nằm trong ô đang chọn (0 nếu đang chọn ô trống)
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                TextView cell = cells[r][c];
                boolean selected = !gameOver && r == selRow && c == selCol;
                // peer = ô nằm cùng hàng, cùng cột, hoặc cùng khối 3x3 với ô đang chọn
                boolean peer = !gameOver && (r == selRow || c == selCol
                        || (r / 3 == selRow / 3 && c / 3 == selCol / 3));
                // sameDigit = ô có cùng chữ số với ô đang chọn (giúp nhìn nhanh vị trí các số giống nhau)
                boolean sameDigit = !gameOver && selValue != 0 && entries[r][c] == selValue;

                // Thứ tự ưu tiên màu nền: Ô đang chọn -> Ô cùng số -> Ô cùng hàng/cột/khối -> Ô thường
                int bg = selected ? R.color.md_primary_container
                        : sameDigit ? R.color.mode_sudoku_container
                        : peer ? R.color.md_surface_container_highest : R.color.tile_background;
                cell.setBackground(tileShape(getColor(bg), getColor(R.color.md_primary), selected ? stroke : 0));

                // Thứ tự ưu tiên màu chữ: Sai (đỏ) -> Thắng (xanh lá) -> Số đề cho (màu thường) -> Số mình điền (màu chính)
                int textColor = wrong[r][c] ? R.color.md_error
                        : solved ? R.color.success
                        : isGiven(r, c) ? R.color.tile_text : R.color.md_primary;
                cell.setTextColor(getColor(textColor));
                cell.setText(entries[r][c] == 0 ? "" : String.valueOf(entries[r][c]));
            }
        }
        updateStatus();
    }

    private GradientDrawable tileShape(int color, int strokeColor, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(getResources().getDimension(R.dimen.wordle_tile_corner));
        if (strokePx > 0) d.setStroke(strokePx, strokeColor);
        return d;
    }

    /** Gửi điểm lên bảng xếp hạng đúng một lần cho mỗi ván (cờ scoreSent được giữ lại khi xoay màn hình). */
    private void reportScore(int points) {
        if (scoreSent) return;
        scoreSent = true;
        ScoreReporter.report(this, "sudoku", mode, points);
    }
}
