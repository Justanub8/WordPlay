package com.example.baitaplon;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Màn hình chơi Scramble.
 * 10 từ ngẫu nhiên được giấu đi. Tất cả chữ cái của chúng được gom chung, hiện dưới dạng bàn
 * phím: mỗi chữ một phím, góc phím có số cho biết còn bao nhiêu chữ đó. Bấm các chữ để ghép từ
 * rồi bấm ENTER:
 * - nếu là một từ giấu, hoặc một từ thật dùng đúng các chữ của một từ giấu (đảo chữ), thì từ đó
 *     điền vào ô của từ giấu và dùng hết các chữ của nó
 * - nếu là một từ thật khác thì là từ thưởng: được cộng điểm nhưng không dùng chữ nào
 * Một phím mờ đi hẳn khi không còn từ chưa giải nào cần chữ đó.
 * Các chế độ (nhận từ ScramleMainScreen): "daily", "unlimited", "hardmode", "timed".
 */
public class ScrambleGamePlay extends AppCompatActivity {

    private static final int WORD_COUNT = 10;
    private static final String[] KEY_ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    // Các view
    private TextView statusText;
    private TextView messageText;
    private LinearLayout targetsContainer;
    private LinearLayout typedContainer;
    private LinearLayout keyboard;
    private MaterialButton btnPlayAgain;
    private ChipGroup bonusGroup;
    private TextView[][] targetTiles;
    private final TextView[] typedTiles = new TextView[10];   // từ dài nhất có 10 chữ
    private final FrameLayout[] keys = new FrameLayout[26];
    private final TextView[] badges = new TextView[26];
    private final boolean[] keyGone = new boolean[26];   // true khi phím đã mờ đi hẳn

    // Trạng thái ván chơi
    private String mode;
    private int minLength;
    private int maxLength;
    private long seed;                                  // cùng seed = cùng bộ từ
    private TreeSet<String> dictionary = new TreeSet<>();
    private List<String> targets = new ArrayList<>();   // các từ giấu, từ ngắn đứng trước
    private String[] solved = new String[0];            // solved[i] = từ đã gõ để giải từ giấu i, hoặc null
    private final ArrayList<String> bonus = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private final int[] needed = new int[26];           // số chữ còn cần cho các từ giấu chưa giải
    private boolean loading;
    private boolean gameOver;

    // Chế độ Tính giờ
    private CountDownTimer timer;
    private long timeLeftMs;

    private final ExecutorService background = Executors.newSingleThreadExecutor();

    // ===================== Khởi tạo =====================

    /**
     * Chạy khi mở màn hình: đọc chế độ chơi, lấy các view, dựng bàn phím, rồi bắt đầu ván:
     * dựng lại ván cũ nếu màn hình vừa xoay, ván của hôm nay nếu là chế độ Hằng ngày, hoặc
     * một bộ từ ngẫu nhiên mới.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_scramble_game_play);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        mode = getIntent().getStringExtra("gamemode");
        if (mode == null) mode = "daily";
        minLength = mode.equals("hardmode") ? 5 : getResources().getInteger(R.integer.scramble_min_word_length);
        maxLength = getResources().getInteger(R.integer.scramble_max_word_length);

        statusText = findViewById(R.id.scramble_status);
        messageText = findViewById(R.id.scramble_message);
        targetsContainer = findViewById(R.id.scramble_targets);
        typedContainer = findViewById(R.id.scramble_typed);
        btnPlayAgain = findViewById(R.id.btn_scramble_play_again);
        bonusGroup = findViewById(R.id.scramble_bonus_words);

        buildTypedTiles();
        buildKeyboard();
        btnPlayAgain.setOnClickListener(v -> startGame(new Random().nextLong(),
                new ArrayList<>(), new ArrayList<>(), fullTime()));

        if (savedInstanceState != null) {
            // Màn hình vừa xoay: dựng lại đúng bộ từ cũ từ seed
            startGame(savedInstanceState.getLong("seed"),
                    savedInstanceState.getStringArrayList("solved"),
                    savedInstanceState.getStringArrayList("bonus"),
                    savedInstanceState.getLong("timeLeft"));
        } else if (mode.equals("daily")) {
            startGame(Utils.getToday(), loadDaily("daily_solved"), loadDaily("daily_bonus"), fullTime());
        } else {
            startGame(new Random().nextLong(), new ArrayList<>(), new ArrayList<>(), fullTime());
        }
    }

    /**
     * Lưu seed, các từ đã giải, các từ thưởng và thời gian còn lại trước khi màn hình bị tạo
     * lại (ví dụ khi xoay), để dựng lại đúng ván đó.
     */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("seed", seed);
        outState.putStringArrayList("solved", solvedAsList());
        outState.putStringArrayList("bonus", bonus);
        outState.putLong("timeLeft", timeLeftMs);
    }

    /** Chạy khi đóng màn hình: dừng bộ đếm giờ và luồng nền. */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        background.shutdownNow();
    }

    // ===================== Diễn biến ván chơi =====================

    /**
     * Bắt đầu một ván với seed cho trước: xóa trạng thái cũ, chọn các từ trên luồng nền (vì
     * phải đọc từ điển), rồi quay về luồng giao diện để hiện câu đố và khôi phục tiến độ
     * trước đó (oldSolved, oldBonus).
     */
    private void startGame(long newSeed, List<String> oldSolved, List<String> oldBonus, long timeMs) {
        stopTimer();
        seed = newSeed;
        loading = true;
        gameOver = false;
        timeLeftMs = timeMs;
        typed.setLength(0);
        bonus.clear();
        bonusGroup.removeAllViews();
        targetsContainer.removeAllViews();
        Arrays.fill(needed, 0);
        updateTyped();
        updateKeys(false);   // chưa cần chữ nào: ẩn mọi phím

        btnPlayAgain.setVisibility(View.GONE);
        keyboard.setVisibility(View.VISIBLE);
        Utils.showMessage(messageText, "Mixing letters…", R.color.md_on_surface_variant);
        updateStatus();

        final List<String> restoreSolved = new ArrayList<>(oldSolved);
        final List<String> restoreBonus = new ArrayList<>(oldBonus);
        background.execute(() -> {
            TreeSet<String> dict = BoggleBoard.getDictionary(getApplicationContext());
            List<String> words = pickWords(dict, newSeed);
            runOnUiThread(() -> {
                if (isDestroyed() || newSeed != seed) return;   // màn hình đã đóng, hoặc đã yêu cầu một câu đố mới hơn
                showPuzzle(dict, words, restoreSolved, restoreBonus);
            });
        });
    }

    /**
     * Hiện câu đố vừa tạo: khôi phục các từ đã giải và từ thưởng, dựng các hàng ô của từ
     * giấu, đếm các chữ còn cần và ẩn những phím không cần. Nếu ván Hằng ngày đã giải xong
     * từ trước thì kết thúc ngay.
     */
    private void showPuzzle(TreeSet<String> dict, List<String> words,
                            List<String> restoreSolved, List<String> restoreBonus) {
        dictionary = dict;
        targets = words;
        solved = new String[targets.size()];
        for (int i = 0; i < restoreSolved.size() && i < solved.length; i++) {
            String word = restoreSolved.get(i);
            if (!word.isEmpty() && sortLetters(word).equals(sortLetters(targets.get(i)))) solved[i] = word;
        }
        for (String word : restoreBonus) addBonusWord(word);

        buildTargetRows();
        countNeededLetters();
        loading = false;

        // Ban đầu hiện mọi phím, rồi ẩn ngay những phím không ai cần
        Arrays.fill(keyGone, false);
        for (FrameLayout key : keys) {
            key.setAlpha(1f);
            key.setVisibility(View.VISIBLE);
        }
        updateKeys(false);

        if (solvedCount() == targets.size()) {
            endGame(false);   // câu đố Hằng ngày đã giải xong từ trước trong hôm nay
            return;
        }
        Utils.showMessage(messageText, "Tap letters to spell the hidden words", R.color.md_on_surface_variant);
        if (mode.equals("timed")) {
            startTimer();
        } else if (!mode.equals("daily")) {
            btnPlayAgain.setText("New puzzle");
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        updateStatus();
    }

    /**
     * Chọn WORD_COUNT từ ngẫu nhiên khác nhau theo seed, dài từ minLength đến maxLength chữ,
     * sắp xếp từ ngắn đến dài.
     */
    private List<String> pickWords(TreeSet<String> dict, long seed) {
        List<String> pool = new ArrayList<>();
        for (String word : dict) {
            if (word.length() >= minLength && word.length() <= maxLength) pool.add(word);
        }
        Random random = new Random(seed);
        TreeSet<String> picked = new TreeSet<>(
                Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        while (picked.size() < WORD_COUNT) {
            picked.add(pool.get(random.nextInt(pool.size())));
        }
        return new ArrayList<>(picked);
    }

    // ===================== Nhập chữ =====================

    /** Thêm một chữ vào từ đang gõ (nếu chữ đó vẫn còn và từ chưa quá dài). */
    private void typeLetter(char letter) {
        if (loading || gameOver || typed.length() >= maxLength) return;
        if (available(letter - 'A') <= 0) return;
        typed.append(letter);
        Utils.showMessage(messageText, "", R.color.md_on_background);
        updateTyped();
        updateKeys(true);
    }

    /** Xóa chữ cuối của từ đang gõ và trả lại chữ đó cho bàn phím. */
    private void backspace() {
        if (typed.length() == 0) return;
        typed.setLength(typed.length() - 1);
        updateTyped();
        updateKeys(true);
    }

    /** Xóa toàn bộ từ đang gõ. */
    private void clearTyped() {
        typed.setLength(0);
        updateTyped();
        updateKeys(true);
    }

    /**
     * Bấm ENTER: kiểm tra từ đang gõ theo thứ tự sau:
     * 1. đã tìm rồi (là từ giấu hoặc từ thưởng) -> không có gì xảy ra
     * 2. là một từ giấu, hoặc một từ thật đảo chữ của nó -> điền vào ô của từ giấu, dùng hết
     * các chữ
     * 3. là một từ thật khác -> từ thưởng, giữ nguyên các chữ
     * 4. còn lại -> không phải là từ
     * Sau đó lưu tiến độ (chế độ Hằng ngày) và kết thúc ván nếu đã giải hết.
     */
    private void submit() {
        if (loading || gameOver || typed.length() == 0) return;
        String word = typed.toString();

        if (word.length() < minLength) {
            Utils.showMessage(messageText, "Words need at least " + minLength + " letters", R.color.md_error);
            return;   // giữ các chữ để người chơi gõ thêm
        }

        int slot = findSlot(word);
        if (isSolvedWord(word) || bonus.contains(word)) {
            Utils.showMessage(messageText, word + " is already found", R.color.md_on_surface_variant);
        } else if (slot >= 0) {
            solved[slot] = word;
            countNeededLetters();
            showTarget(slot);
            Utils.showMessage(messageText, "+" + points(word) + "  " + word, R.color.success);
        } else if (dictionary.contains(word)) {
            addBonusWord(word);
            Utils.showMessage(messageText, "Bonus word! +" + bonusPoints(word) + "  " + word, R.color.success);
        } else {
            Utils.showMessage(messageText, word + " is not in the word list", R.color.md_error);
        }

        typed.setLength(0);
        updateTyped();
        updateKeys(true);   // các chữ không còn từ nào cần sẽ mờ đi ở đây
        if (mode.equals("daily")) saveDaily();
        updateStatus();

        if (solvedCount() == targets.size()) endGame(false);
    }

    /**
     * Tìm từ giấu chưa giải mà word điền vào được: ưu tiên từ trùng khớp hoàn toàn, sau đó
     * đến bất kỳ từ nào có cùng các chữ cái. Trả về -1 nếu không có.
     */
    private int findSlot(String word) {
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] == null && targets.get(i).equals(word)) return i;
        }
        if (!dictionary.contains(word)) return -1;   // từ đảo chữ phải là một từ thật
        String letters = sortLetters(word);
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] == null && sortLetters(targets.get(i)).equals(letters)) return i;
        }
        return -1;
    }

    /** Trả về true nếu word đã được dùng để giải một từ giấu. */
    private boolean isSolvedWord(String word) {
        for (String s : solved) {
            if (word.equals(s)) return true;
        }
        return false;
    }

    /**
     * Sắp xếp các chữ cái của từ theo thứ tự abc. Hai từ có cùng kết quả là đảo chữ của
     * nhau.
     */
    private static String sortLetters(String word) {
        char[] letters = word.toCharArray();
        Arrays.sort(letters);
        return new String(letters);
    }

    /**
     * Kết thúc ván (giải hết hoặc hết giờ): hiện đáp án của các từ chưa tìm được, ẩn bàn
     * phím và báo kết quả. Ở chế độ Hằng ngày thì hẹn quay lại ngày mai, còn các chế độ khác
     * thì hiện nút chơi lại.
     */
    private void endGame(boolean timeUp) {
        gameOver = true;
        stopTimer();
        typed.setLength(0);
        updateTyped();
        for (int i = 0; i < targets.size(); i++) showTarget(i);   // hiện đáp án các từ chưa tìm được
        keyboard.setVisibility(View.GONE);   // nhường chỗ cho kết quả trên màn hình nhỏ

        String message;
        if (timeUp) {
            message = "Time's up! You found " + solvedCount() + " of " + targets.size() + " words";
        } else {
            message = "You found all " + targets.size() + " words!";
        }
        if (!bonus.isEmpty()) message += "\n+" + bonus.size() + " bonus " + (bonus.size() == 1 ? "word" : "words");

        if (mode.equals("daily")) {
            message += "\nCome back tomorrow for new words.";
            btnPlayAgain.setVisibility(View.GONE);
        } else {
            btnPlayAgain.setText("Play again");
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        Utils.showMessage(messageText, message, timeUp ? R.color.md_error : R.color.success);
        updateStatus();
    }

    // ===================== Chữ cái =====================

    /** Đếm lại needed[chữ] = số lần chữ đó còn được dùng trong các từ giấu chưa giải. */
    private void countNeededLetters() {
        Arrays.fill(needed, 0);
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] != null) continue;
            for (char letter : targets.get(i).toCharArray()) needed[letter - 'A']++;
        }
    }

    /** Số chữ letter còn bấm được: số chữ còn cần trừ đi số chữ đó đã có trong từ đang gõ. */
    private int available(int letter) {
        int inTyped = 0;
        for (int i = 0; i < typed.length(); i++) {
            if (typed.charAt(i) - 'A' == letter) inTyped++;
        }
        return needed[letter] - inTyped;
    }

    /**
     * Cập nhật mọi phím:
     * - không còn từ chưa giải nào cần chữ đó -> mờ đi hẳn (INVISIBLE, để các phím khác
     *     không bị xô lệch)
     * - mọi chữ đó đều đang nằm trong từ đang gõ -> làm xám cho đến khi xóa bớt chữ
     * - còn lại -> bình thường, số ở góc cho biết còn bao nhiêu chữ
     */
    private void updateKeys(boolean animate) {
        for (int i = 0; i < 26; i++) {
            FrameLayout key = keys[i];
            if (loading || needed[i] == 0) {
                if (keyGone[i]) continue;
                keyGone[i] = true;
                key.setEnabled(false);
                if (animate) {
                    key.animate().alpha(0f).setDuration(200)
                            .withEndAction(() -> key.setVisibility(View.INVISIBLE)).start();
                } else {
                    key.setAlpha(0f);
                    key.setVisibility(View.INVISIBLE);
                }
            } else {
                int left = available(i);
                keyGone[i] = false;
                key.animate().cancel();
                key.setVisibility(View.VISIBLE);
                key.setEnabled(left > 0);
                key.setAlpha(left > 0 ? 1f : 0.35f);
                badges[i].setText(String.valueOf(Math.max(left, 0)));
            }
        }
    }

    // ===================== Điểm =====================

    /** Điểm của một từ giấu: số chữ cái nhân với số điểm mỗi chữ. */
    private int points(String word) {
        return word.length() * getResources().getInteger(R.integer.scramble_points_per_letter);
    }

    /** Điểm của từ thưởng: bằng một nửa từ thường. */
    private int bonusPoints(String word) {
        return points(word) / 2;
    }

    /** Tổng điểm của các từ đã giải và các từ thưởng. */
    private int score() {
        int total = 0;
        for (String word : solved) {
            if (word != null) total += points(word);
        }
        for (String word : bonus) total += bonusPoints(word);
        return total;
    }

    /** Số từ giấu đã giải được. */
    private int solvedCount() {
        int count = 0;
        for (String word : solved) {
            if (word != null) count++;
        }
        return count;
    }

    // ===================== Chế độ Tính giờ =====================

    /** Thời gian của một ván Tính giờ, tính bằng mili giây. */
    private long fullTime() {
        return getResources().getInteger(R.integer.scramble_round_seconds) * 1000L;
    }

    /**
     * Bắt đầu đếm ngược thời gian còn lại: cập nhật dòng trạng thái mỗi lần đếm và kết thúc
     * ván khi hết giờ.
     */
    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            if (!gameOver) endGame(true);
        });
    }

    /** Dừng bộ đếm giờ (nếu đang chạy). */
    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Lưu ván Hằng ngày =====================

    /** Chuyển mảng solved thành danh sách để lưu; từ chưa giải được ghi là "". */
    private ArrayList<String> solvedAsList() {
        ArrayList<String> list = new ArrayList<>();
        for (String word : solved) list.add(word == null ? "" : word);
        return list;
    }

    /** Lưu các từ đã giải và các từ thưởng của ván Hằng ngày hôm nay. */
    private void saveDaily() {
        // seed của ván Hằng ngày chính là ngày hôm nay
        Utils.saveDaily(this, "scramble", seed, "daily_solved", solvedAsList());
        Utils.saveDaily(this, "scramble", seed, "daily_bonus", bonus);
    }

    /** Đọc một danh sách đã lưu của ván Hằng ngày hôm nay (rỗng nếu hôm nay chưa chơi). */
    private List<String> loadDaily(String key) {
        return Utils.loadDaily(this, "scramble", key);
    }

    // ===================== Dựng giao diện =====================

    /** Tạo một ô chữ kiểu Wordle (style TileSet), hình vuông cạnh sizeDp, cỡ chữ textSp. */
    private TextView makeTile(int sizeDp, float textSp) {
        TextView tile = new TextView(this, null, 0, R.style.TileSet);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Utils.dp(this, sizeDp), Utils.dp(this, sizeDp));
        params.setMargins(Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2));
        tile.setLayoutParams(params);
        tile.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        return tile;
    }

    /** Dựng mỗi từ giấu thành một hàng ô trống. */
    private void buildTargetRows() {
        targetsContainer.removeAllViews();
        targetTiles = new TextView[targets.size()][];
        for (int i = 0; i < targets.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            targetTiles[i] = new TextView[targets.get(i).length()];
            for (int c = 0; c < targetTiles[i].length; c++) {
                targetTiles[i][c] = makeTile(26, 14);   // vừa 10 chữ trên điện thoại rộng 360dp
                row.addView(targetTiles[i][c]);
            }
            targetsContainer.addView(row);
            showTarget(i);
        }
    }

    /**
     * Hiện hàng của từ giấu thứ i: đã giải thì màu xanh với từ đã gõ; hết ván mà chưa giải
     * thì màu xám với đáp án; còn lại thì để trống.
     */
    private void showTarget(int i) {
        for (int c = 0; c < targetTiles[i].length; c++) {
            TextView tile = targetTiles[i][c];
            if (solved[i] != null) {
                tile.setText(String.valueOf(solved[i].charAt(c)));
                tile.setBackgroundResource(R.drawable.bg_wordle_tile_correct);
                tile.setTextColor(getColor(R.color.tile_text_on_state));
            } else if (gameOver) {
                tile.setText(String.valueOf(targets.get(i).charAt(c)));
                tile.setBackgroundResource(R.drawable.bg_wordle_tile_absent);
                tile.setTextColor(getColor(R.color.tile_text_on_state));
            } else {
                tile.setText("");
                tile.setBackgroundResource(R.drawable.bg_wordle_tile_empty);
                tile.setTextColor(getColor(R.color.tile_text));
            }
        }
    }

    /** Tạo các ô hiện từ đang gõ. */
    private void buildTypedTiles() {
        for (int i = 0; i < typedTiles.length; i++) {
            typedTiles[i] = makeTile(30, 18);
            typedTiles[i].setBackgroundResource(R.drawable.bg_wordle_tile_filled);
            typedContainer.addView(typedTiles[i]);
        }
    }

    /** Hiện từ đang gõ lên các ô: mỗi chữ một ô, ẩn các ô thừa. */
    private void updateTyped() {
        for (int i = 0; i < typedTiles.length; i++) {
            if (i < typed.length()) {
                typedTiles[i].setText(String.valueOf(typed.charAt(i)));
                typedTiles[i].setVisibility(View.VISIBLE);
            } else {
                typedTiles[i].setVisibility(View.GONE);
            }
        }
    }

    /**
     * Dựng bàn phím QWERTY. Các hàng có 10, 9 và 7 chữ; hàng giữa thụt vào nửa phím mỗi bên
     * nên các hàng so le giống bàn phím thật. Hàng cuối có thêm phím ENTER và phím xóa.
     */
    private void buildKeyboard() {
        keyboard = findViewById(R.id.scramble_keyboard);
        int rowGap = getResources().getDimensionPixelSize(R.dimen.key_row_gap);
        for (int r = 0; r < KEY_ROWS.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setBaselineAligned(false);   // giữ mọi phím cùng chiều cao
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowParams.topMargin = rowGap;
            row.setLayoutParams(rowParams);

            if (r == 1) row.addView(spacer(0.5f));
            if (r == 2) row.addView(actionKey("ENTER", v -> submit(), null));
            for (char letter : KEY_ROWS[r].toCharArray()) row.addView(letterKey(letter));
            if (r == 1) row.addView(spacer(0.5f));
            if (r == 2) row.addView(actionKey("⌫", v -> backspace(), v -> {
                clearTyped();   // giữ phím xóa để xóa cả từ
                return true;
            }));
            keyboard.addView(row);
        }
    }

    /** Tạo khoảng trống rộng weight phím, dùng để thụt hàng phím giữa. */
    private Space spacer(float weight) {
        Space space = new Space(this);
        space.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return space;
    }

    /** Tạo nền bo góc cho phím với màu colorRes. */
    private GradientDrawable keyBackground(int colorRes) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(colorRes));
        background.setCornerRadius(getResources().getDimension(R.dimen.key_corner));
        return background;
    }

    /** Kích thước và khoảng cách của một phím rộng weight phím. */
    private LinearLayout.LayoutParams keyParams(float weight) {
        int gap = getResources().getDimensionPixelSize(R.dimen.key_gap) / 2;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, getResources().getDimensionPixelSize(R.dimen.key_height), weight);
        params.setMargins(gap, 0, gap, 0);
        return params;
    }

    /**
     * Tạo phím chữ: chữ cái ở giữa và số đếm ở góc trên bên phải. Bấm phím để thêm chữ vào
     * từ đang gõ.
     */
    private FrameLayout letterKey(char letter) {
        FrameLayout key = new FrameLayout(this);
        key.setLayoutParams(keyParams(1f));
        key.setBackground(keyBackground(R.color.key_background));
        key.setForeground(getDrawable(rippleId()));
        key.setClickable(true);
        key.setOnClickListener(v -> typeLetter(letter));

        TextView label = new TextView(this);
        label.setText(String.valueOf(letter));
        label.setTextColor(getColor(R.color.key_text));
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_key));
        label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
        key.addView(label, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        TextView badge = new TextView(this);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        badge.setTextColor(getColor(R.color.md_on_primary));
        badge.setGravity(Gravity.CENTER);
        badge.setMinWidth(Utils.dp(this, 14));
        badge.setPadding(Utils.dp(this, 3), 0, Utils.dp(this, 3), 0);
        GradientDrawable badgeBackground = new GradientDrawable();
        badgeBackground.setColor(getColor(R.color.md_primary));
        badgeBackground.setCornerRadius(Utils.dp(this, 7));
        badge.setBackground(badgeBackground);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, Utils.dp(this, 14), Gravity.TOP | Gravity.END);
        badgeParams.setMargins(0, Utils.dp(this, 2), Utils.dp(this, 2), 0);
        key.addView(badge, badgeParams);

        keys[letter - 'A'] = key;
        badges[letter - 'A'] = badge;
        return key;
    }

    /**
     * Tạo phím ENTER hoặc phím xóa: rộng 1.5 phím, màu của phím chức năng. onLongClick (có
     * thể null) chạy khi giữ phím.
     */
    private TextView actionKey(String label, View.OnClickListener onClick, View.OnLongClickListener onLongClick) {
        TextView key = new TextView(this);
        key.setLayoutParams(keyParams(1.5f));
        key.setBackground(keyBackground(R.color.key_action_background));
        key.setForeground(getDrawable(rippleId()));
        key.setText(label);
        key.setGravity(Gravity.CENTER);
        key.setTextColor(getColor(R.color.key_action_text));
        key.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(
                label.equals("ENTER") ? R.dimen.text_key_action : R.dimen.text_key));
        key.setTypeface(key.getTypeface(), android.graphics.Typeface.BOLD);
        key.setOnClickListener(onClick);
        if (onLongClick != null) key.setOnLongClickListener(onLongClick);
        return key;
    }

    /** Id hiệu ứng gợn sóng khi chạm theo giao diện hiện tại. */
    private int rippleId() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

    // ===================== Trạng thái, tin nhắn, danh sách từ thưởng =====================

    /** Thêm một từ thưởng vào danh sách (nếu chưa có) và hiện nó thành một chip. */
    private void addBonusWord(String word) {
        if (bonus.contains(word)) return;
        bonus.add(word);
        Chip chip = new Chip(this);
        chip.setText(word + "  +" + bonusPoints(word));
        chip.setTextColor(getColor(R.color.md_on_secondary_container));
        chip.setChipBackgroundColor(ColorStateList.valueOf(getColor(R.color.md_secondary_container)));
        chip.setChipStrokeWidth(0);
        bonusGroup.addView(chip, 0);   // từ mới nhất đứng đầu
    }

    /** Cập nhật dòng trạng thái, ví dụ "Timed · 3/10 words · 120 pts · 2:35". */
    private void updateStatus() {
        String details = loading ? null
                : solvedCount() + "/" + targets.size() + " words · " + score() + " pts";
        Utils.showStatus(statusText, mode, details, timeLeftMs);
    }

}
