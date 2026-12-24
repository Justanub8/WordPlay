package com.example.baitaplon;

import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Màn hình chơi Boggle 10x10 (4 chế độ: daily, unlimited/Rank, hardmode, timed). */
public class BoggleGamePlay extends AppCompatActivity implements BoggleGridView.Listener {

    private static final int DAILY_WIN_WORDS = 5;      // tìm đủ số từ này là thắng ngày hôm đó
    private static final int MIN_WORDS_ON_BOARD = 5;   // mỗi bảng có từ 5 đến BoggleBoard.MAX_WORDS (10) từ

    // Các view
    private BoggleGridView grid;
    private TextView statusText;
    private TextView currentWordText;
    private TextView messageText;
    private MaterialButton btnPlayAgain;
    private ChipGroup foundWordsGroup;

    // Trạng thái ván chơi
    private String mode;
    private int size;
    private int minLength;
    private long seed;                                      // cùng seed = cùng bảng
    private BoggleBoard board;
    private Set<String> allWords = new HashSet<>();         // mọi từ có trên bảng
    private final ArrayList<String> found = new ArrayList<>();
    private ArrayList<String> wordsToRestore = new ArrayList<>();
    private boolean loading;
    private boolean gameOver;
    private boolean scoreSent;          // đã gửi điểm của ván này lên bảng xếp hạng

    // Chế độ Tính giờ
    private CountDownTimer timer;
    private long timeLeftMs;

    private final ExecutorService background = Executors.newSingleThreadExecutor();

    // ===================== Khởi tạo =====================

    /** Khởi tạo màn hình, đọc chế độ chơi và bắt đầu ván (xoay máy / Daily / ván mới). */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_boggle_game_play);
        Utils.applySystemBars(findViewById(R.id.main));

        mode = getIntent().getStringExtra("gamemode");
        if (mode == null) mode = "daily";

        size = getResources().getInteger(R.integer.boggle_grid_size);
        // Hard: 5 chữ. Rank (unlimited): cố định 4 chữ cho công bằng. Còn lại theo Cài đặt.
        minLength = mode.equals("hardmode") ? 5
                : mode.equals("unlimited") ? 4 : AppSettings.boggleMinLetters(this);

        grid = findViewById(R.id.boggle_grid);
        statusText = findViewById(R.id.boggle_status);
        currentWordText = findViewById(R.id.boggle_current_word);
        messageText = findViewById(R.id.boggle_message);
        btnPlayAgain = findViewById(R.id.btn_boggle_play_again);
        foundWordsGroup = findViewById(R.id.boggle_found_words);

        grid.setListener(this);
        btnPlayAgain.setOnClickListener(v -> {
            if (!gameOver && !loading) reportScore(score());   // điểm của ván đang chơi dở vẫn được cộng
            scoreSent = false;
            startGame(new Random().nextLong(), new ArrayList<>(), fullTime());
        });

        if (savedInstanceState != null) {
            scoreSent = savedInstanceState.getBoolean("scoreSent");
            // Màn hình vừa xoay: dựng lại đúng bảng cũ từ seed của nó
            startGame(savedInstanceState.getLong("seed"),
                    savedInstanceState.getStringArrayList("found"),
                    savedInstanceState.getLong("timeLeft"));
        } else if (mode.equals("daily")) {
            startGame(Utils.getToday(), loadDailyFound(), fullTime());
        } else {
            startGame(new Random().nextLong(), new ArrayList<>(), fullTime());
        }
    }

    /** Lưu seed, từ đã tìm và thời gian còn lại trước khi xoay màn hình. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("seed", seed);
        outState.putStringArrayList("found", loading ? wordsToRestore : found);
        outState.putLong("timeLeft", timeLeftMs);
        outState.putBoolean("scoreSent", scoreSent);
    }

    /** Chạy khi đóng màn hình: dừng bộ đếm giờ và luồng nền. */
    /** Rời ván khi chưa tìm hết từ: vẫn gửi số điểm đang có lên bảng xếp hạng. */
    @Override
    protected void onPause() {
        super.onPause();
        if (isFinishing() && !gameOver) reportScore(score());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        background.shutdownNow();
    }

    // ===================== Diễn biến ván chơi =====================

    /** Bắt đầu ván mới: khóa bảng, sinh bảng trên luồng nền rồi quay về UI hiển thị. */

    private void startGame(long newSeed, List<String> oldFound, long timeMs) {
        // Bước 1 (Main Thread): xóa dữ liệu ván cũ, khóa bảng và hiện "Shuffling letters…" để không đơ UI
        stopTimer();
        seed = newSeed;
        found.clear();
        wordsToRestore = new ArrayList<>(oldFound);
        foundWordsGroup.removeAllViews();
        timeLeftMs = timeMs;
        loading = true;
        gameOver = false;

        grid.setLocked(true);
        btnPlayAgain.setVisibility(View.GONE);
        currentWordText.setText("");
        Utils.showMessage(messageText, "Shuffling letters…", R.color.md_on_surface_variant);
        updateStatus();

        // Bước 2 (Luồng nền ExecutorService): đọc từ điển 125k từ và sinh bảng 10x10 sạch từ thừa
        background.execute(() -> {
            TreeSet<String> dictionary = BoggleBoard.getDictionary(getApplicationContext());
            BoggleBoard newBoard = new BoggleBoard(size, newSeed);
            Set<String> words = newBoard.generate(dictionary, minLength, MIN_WORDS_ON_BOARD);

            // Bước 3 (Quay về Main Thread): bỏ qua nếu màn hình đã đóng hoặc người chơi vừa bấm tạo bảng mới hơn
            runOnUiThread(() -> {
                if (isDestroyed() || newSeed != seed) return;
                showBoard(newBoard, words);
            });
        });
    }

    /** Hiển thị bảng vừa tạo, khôi phục các từ đã tìm và mở khóa cho người chơi. */
    private void showBoard(BoggleBoard newBoard, Set<String> words) {
        board = newBoard;
        allWords = words;
        loading = false;
        grid.setBoard(board);

        // Khôi phục lại các từ đã tìm (khi xoay màn hình hoặc mở lại ván Daily) bằng cách tìm lại path trên bảng
        for (String word : wordsToRestore) {
            List<Integer> path = board.findPath(word);
            if (allWords.contains(word) && path != null && !found.contains(word)) addFoundWord(word, path);
        }

        reportDailyWin();   // tiến độ khôi phục đã đủ thắng 5 từ Daily (ví dụ đăng nhập sau khi chơi)

        if (!allWords.isEmpty() && found.size() == allWords.size()) {
            endGame(false);   // ván Hằng ngày đã tìm đủ hết từ từ trước trong hôm nay
            return;
        }
        Utils.showMessage(messageText, "Drag across the letters to make words", R.color.md_on_surface_variant);
        if (mode.equals("timed")) {
            startTimer();
        } else if (!mode.equals("daily")) {
            btnPlayAgain.setText("New board");
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        grid.setLocked(false);                      // mở khóa bảng cho người chơi kéo tay
        updateStatus();
    }

    //Chỉ cần tìm đủ DAILY_WIN_WORDS = 5 từ là gọi ngay ScoreReporter.reportDaily(...) tính thắng ngày hôm đó!
    private void reportDailyWin() {
        if (mode.equals("daily") && found.size() >= DAILY_WIN_WORDS) {
            ScoreReporter.reportDaily(this, "boggle", seed, score());
        }
    }

    /** Trong lúc kéo: hiện các chữ đang chọn phía trên bảng. */
    @Override
    public void onSelectionChanged(String word) {
        currentWordText.setText(word);
    }

    /** Khi nhấc tay: kiểm tra từ vừa kéo, cộng điểm nếu đúng và cập nhật màn hình. */
    @Override
    public void onWordSelected(String word, List<Integer> path) {
        currentWordText.setText("");
        if (loading || gameOver || path.size() < 2) return;   // chạm 1 ô đơn lẻ không tính là kéo từ

        // Kiểm tra lần lượt 4 trường hợp: quá ngắn -> đã tìm rồi -> không có trên bảng -> hợp lệ!
        if (word.length() < minLength) {
            Utils.showMessage(messageText, "Words need at least " + minLength + " letters", R.color.md_error);
        } else if (found.contains(word)) {
            Utils.showMessage(messageText, word + " is already found", R.color.md_on_surface_variant);
        } else if (!allWords.contains(word)) {
            Utils.showMessage(messageText, word + " is not in the word list", R.color.md_error);
        } else {
            // Từ hợp lệ -> tô màu trên bảng, thêm thẻ Chip bên dưới và cộng điểm
            addFoundWord(word, path);
            Utils.showMessage(messageText, "+" + points(word) + "  " + word, R.color.success);
            if (mode.equals("daily")) {
                saveDailyFound();                   // lưu danh sách từ đã tìm hôm nay vào SharedPreferences
                reportDailyWin();                   // đủ 5 từ thì báo thắng Daily Streak
            }
            updateStatus();
            if (found.size() == allWords.size()) endGame(false);   // đã tìm hết mọi từ trên bảng -> THẮNG!
        }
    }

    /** Tô màu các ô của từ trên bảng và thêm thẻ Chip cùng màu vào danh sách đã tìm. */
    private void addFoundWord(String word, List<Integer> path) {
        int number = found.size();                  // số thứ tự của từ (0, 1, 2...) để tính màu không bị trùng
        found.add(word);

        // Lấy cặp màu (nền nhạt + chữ đậm) xoay theo góc vàng 137.5 độ rồi tô lên các ô của từ
        int background = wordBackground(number);
        int text = wordText(number);
        for (int cell : path) grid.setCellColor(cell, background, text);

        // Tạo thẻ Chip cùng màu gắn vào đầu danh sách Words found
        Chip chip = new Chip(this);
        chip.setText(word + "  +" + points(word));
        chip.setTextColor(text);
        chip.setChipBackgroundColor(ColorStateList.valueOf(background));
        chip.setChipStrokeWidth(0);
        // Chạm vào Chip để tô lại màu từ đó trên bảng (hữu ích khi 2 từ cắt nhau và từ sau tô đè lên)
        chip.setOnClickListener(v -> {
            for (int cell : path) grid.setCellColor(cell, background, text);
        });
        foundWordsGroup.addView(chip, 0);   // chèn vào vị trí 0 để từ mới nhất luôn đứng đầu
    }

    /** Kết thúc ván (hết giờ hoặc tìm đủ từ): gửi điểm, khóa bảng và hiện kết quả. */
    private void endGame(boolean timeUp) {
        gameOver = true;
        reportScore(score());
        stopTimer();
        grid.setLocked(true);
        currentWordText.setText("");
        if (timeUp) {
            Utils.showMessage(messageText, "Time's up! You found " + found.size() + " of " + allWords.size()
                    + " words for " + score() + " points", R.color.md_error);
        } else {
            String message = "You found all " + allWords.size() + " words for " + score() + " points!";
            if (mode.equals("daily")) message += "\nCome back tomorrow for a new board.";
            Utils.showMessage(messageText, message, R.color.success);
        }
        if (!timeUp && mode.equals("daily")) {
            btnPlayAgain.setVisibility(View.GONE);
        } else {
            btnPlayAgain.setText("Play again");
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        updateStatus();
    }

    // ===================== Điểm =====================

    /** Điểm của 1 từ theo độ dài: 3-4 chữ = 1, 5 = 2, 6 = 3, 7 = 5, từ 8 chữ = 11. */
    private int points(String word) {
        int length = word.length();
        if (length <= 4) return 1;
        if (length == 5) return 2;
        if (length == 6) return 3;
        if (length == 7) return 5;
        return 11;
    }

    /** Tổng điểm của tất cả các từ đã tìm. */
    private int score() {
        int total = 0;
        for (String word : found) total += points(word);
        return total;
    }

    // ===================== Màu của từ =====================

    /** Tính góc màu riêng cho từng từ bằng góc vàng 137.5° để các từ liên tiếp không trùng màu. */
    private float wordHue(int number) {
        return (number * 137.5f) % 360f;
    }

    /** Màu nền (nhạt) cho từ thứ number, chỉnh theo giao diện sáng hoặc tối. */
    private int wordBackground(int number) {
        if (isDarkMode()) return Color.HSVToColor(new float[]{wordHue(number), 0.55f, 0.35f});
        return Color.HSVToColor(new float[]{wordHue(number), 0.30f, 1.0f});
    }

    /** Màu chữ (đậm) cho từ thứ number, chỉnh theo giao diện sáng hoặc tối. */
    private int wordText(int number) {
        if (isDarkMode()) return Color.HSVToColor(new float[]{wordHue(number), 0.35f, 1.0f});
        return Color.HSVToColor(new float[]{wordHue(number), 0.90f, 0.50f});
    }

    /** Trả về true nếu điện thoại đang dùng giao diện tối. */
    private boolean isDarkMode() {
        int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    // ===================== Chế độ Tính giờ =====================

    /** Thời gian của một ván Tính giờ, tính bằng mili giây. */
    private long fullTime() {
        return AppSettings.boggleSeconds(this) * 1000L;
    }

    /** Bắt đầu đếm ngược (Timed Mode), hết giờ thì kết thúc ván. */
    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            endGame(true);
        });
    }

    /** Dừng bộ đếm giờ (nếu đang chạy). */
    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Lưu ván Hằng ngày =====================

    /** Đọc các từ đã tìm được trong ván Hằng ngày hôm nay (rỗng nếu hôm nay chưa chơi). */
    private List<String> loadDailyFound() {
        return Utils.loadDaily(this, "boggle", "daily_found");
    }

    /** Lưu các từ đã tìm được trong ván Hằng ngày hôm nay. */
    private void saveDailyFound() {
        Utils.saveDaily(this, "boggle", seed, "daily_found", found);   // seed của ván Hằng ngày chính là ngày hôm nay
    }

    // ===================== Giao diện =====================

    /** Cập nhật dòng trạng thái, ví dụ "Timed · 12/340 words · 25 pts · 2:35". */
    private void updateStatus() {
        String details = loading ? null
                : found.size() + "/" + allWords.size() + " words · " + score() + " pts";
        Utils.showStatus(statusText, mode, details, timeLeftMs);
    }


    /** Gửi điểm lên bảng xếp hạng đúng một lần cho mỗi ván (cờ scoreSent được giữ lại khi xoay màn hình). */
    private void reportScore(int points) {
        if (scoreSent) return;
        scoreSent = true;
        ScoreReporter.report(this, "boggle", mode, points);
    }
}
