package com.example.baitaplon;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Random;

/**
 * Màn hình chơi Wordle: đoán một từ tiếng Anh 5 chữ cái trong tối đa 6 lần.
 * Luồng chạy: onCreate -> startGame -> người chơi gõ -> submitGuess -> addGuess -> (lật hàng) ->
 * afterGuess -> endGame
 * Các chế độ (nhận từ WordleMainScreen): "daily", "unlimited", "hardmode", "timed".
 */
public class WordleGamePlay extends AppCompatActivity {

    // Kết quả của mỗi chữ trong một lần đoán
    private static final char GREEN = 'G';   // đúng chữ, đúng vị trí
    private static final char YELLOW = 'Y';  // có chữ này trong từ, nhưng sai vị trí
    private static final char GREY = 'X';    // không có chữ này trong từ

    // Các view
    private TextView[][] tiles;
    private EditText input;          // ô nhập ẩn nhận chữ gõ từ bàn phím
    private TextView statusText;
    private TextView messageText;
    private MaterialButton btnPlayAgain;

    // Trạng thái ván chơi
    private String mode;
    private int rows;                // số lần đoán tối đa (6)
    private int cols;                // độ dài từ (5)
    private final List<String> words = new ArrayList<>();            // các đáp án có thể
    private final Set<String> allowedGuesses = new HashSet<>();      // các từ người chơi được phép đoán
    private final ArrayList<String> guesses = new ArrayList<>();
    private String answer;
    private boolean gameOver;
    private boolean scoreSent;          // đã gửi điểm của ván này lên bảng xếp hạng
    private boolean revealing;       // true khi một hàng đang lật; bỏ qua chữ gõ vào

    // Chế độ Khó: các gợi ý đã có phải được dùng lại
    private char[] greenLetters;     // greenLetters[i] = chữ bắt buộc ở vị trí i (0 = không có)
    private String mustContain;      // các chữ đã từng được tô xanh hoặc vàng

    // Chế độ Tính giờ
    private CountDownTimer timer;
    private long timeLeftMs;

    // ===================== Khởi tạo =====================

    /**
     * Chạy khi mở màn hình: đọc chế độ chơi, lấy các ô chữ và view, nạp danh sách từ, rồi
     * bắt đầu ván: tiếp tục ván cũ nếu màn hình vừa xoay, ván của hôm nay nếu là chế độ Hằng
     * ngày, hoặc một từ ngẫu nhiên mới.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_wordle_game_play);
        KeyboardAvoiding.apply(findViewById(R.id.main), this::scrollToCurrentRow);

        //Lấy dữ liệu gamemode được truyền từ screen wordle_main_screen vào, fallback mặc định là chế độ daily
        mode = getIntent().getStringExtra("gamemode");
        if (mode == null) mode = "daily";

        //lấy số hàng số cột, trường hợp sau này muốn mở rộng chế độ mới
        rows = getResources().getInteger(R.integer.wordle_max_guesses);
        cols = getResources().getInteger(R.integer.wordle_word_length);
        //khai báo các components trên màn hình
        input = findViewById(R.id.wordle_input);//ô nhập guess(ẩn khỏi màn hình chính)
        statusText = findViewById(R.id.wordle_status);
        messageText = findViewById(R.id.wordle_message);
        btnPlayAgain = findViewById(R.id.btn_wordle_play_again);

        //khai báo ma trận 2 chiều các Tile text
        GridLayout grid = findViewById(R.id.wordle_grid);
        tiles = new TextView[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                tiles[r][c] = (TextView) grid.getChildAt(r * cols + c);
            }
        }

        loadWords();//lấy ra danh sách các từ từ có 5 chữ từ file raw
        setupInput();

        findViewById(R.id.wordle_board_card).setOnClickListener(v -> showKeyboard());//set up onClick để mở keyboard cho GridLayout
        btnPlayAgain.setOnClickListener(v -> {
            scoreSent = false;
            startGame(randomWord(), new ArrayList<>(), fullTime());
        });//set up onClick để chơi lại

        //Lấy ra dữ liệu được lưu của màn chơi hiện tại được lưu vào quan onSaveInstanceState()
        if (savedInstanceState != null) {
            // Màn hình vừa xoay: chơi tiếp ván cũ
            scoreSent = savedInstanceState.getBoolean("scoreSent");
            startGame(savedInstanceState.getString("answer"),
                    savedInstanceState.getStringArrayList("guesses"),
                    savedInstanceState.getLong("timeLeft"));
        } else if (mode.equals("daily")) {
            startGame(dailyAnswer(), loadDailyGuesses(), fullTime());
        } else {
            startGame(randomWord(), new ArrayList<>(), fullTime());
        }
    }

    /**
     * Lưu dữ liệu màn chơi hiện tại (đáp án, các từ người chơi đã đoán, thời gian còn lại ở
     * chế độ Tính giờ) trước khi màn hình bị tạo lại, ví dụ khi xoay.
     */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("answer", answer);
        outState.putStringArrayList("guesses", guesses);
        outState.putLong("timeLeft", timeLeftMs);
        outState.putBoolean("scoreSent", scoreSent);
    }

    /**
     * Khi thoát thì dừng bộ đếm thời gian (chế độ Tính giờ), nếu không nó sẽ tiếp tục chạy
     * ngầm.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
    }

    // ===================== Diễn biến ván chơi =====================

    /**
     * Xóa bảng và bắt đầu ván mới với đáp án newAnswer. Các lượt đoán cũ (oldGuesses) được
     * đặt lại lên bảng mà không có hiệu ứng.
     */
    private void startGame(String newAnswer, List<String> oldGuesses, long timeMs) {
        stopTimer();
        answer = newAnswer; //lấy từ mới làm đáp án
        guesses.clear();//reset list từ đã đoán
        gameOver = false;//reset trạng thái màn chơi
        revealing = false;
        greenLetters = new char[cols];//reset danh sách chữ đúng trong hard_mode
        mustContain = "";
        timeLeftMs = timeMs;//reset thời gian còn lại timed_mode

        //Xoá sạch dữ liệu đang render trên GridLayout
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                setTileLetter(r, c, "");
                tiles[r][c].setTextColor(getColor(R.color.tile_text));
            }
        }
        //Xoá dữ liệu ô nhập input
        input.setText("");
        btnPlayAgain.setVisibility(View.GONE);//Tắt hiển thị chữ chơi lại
        Utils.showMessage(messageText, "Tap the board and type your guess, then press Done", R.color.md_on_surface_variant);
        // Đặt lại các lượt đoán cũ lên bảng (không có hiệu ứng lật)
        for (String g : new ArrayList<>(oldGuesses)) {
            if (!gameOver) addGuess(g, false);
        }

        if (!gameOver) {
            if (mode.equals("timed")) startTimer();
            input.post(this::showKeyboard);
        }
        updateStatus();
    }

    /**
     * Gọi khi người chơi bấm Done / Enter: kiểm tra từ đoán (đủ chữ, có trong danh sách từ,
     * đúng luật chế độ Khó) rồi đưa lên bảng; nếu sai thì lắc hàng và báo lý do.
     */
    private void submitGuess() {
        if (gameOver || revealing) return;
        String guess = input.getText().toString();//Lấy text từ input
        //chưa đủ kí tự fail
        if (guess.length() < cols) {
            reject("Not enough letters");
            return;
        }
        //từ không tồn tại fail
        if (!allowedGuesses.contains(guess)) {
            reject("Not in word list");
            return;
        }
        // chế độ Khó
        if (mode.equals("hardmode")) {
            String problem = checkHardMode(guess);//check điều kiện của hardmode fail
            if (problem != null) {
                reject(problem);
                return;
            }
        }
        addGuess(guess, true);//hàm từ thêm vào danh sách những từ đã đoán
    }

    /**
     * Đặt từ đoán lên bảng, tô màu từng chữ (có hiệu ứng lật nếu animate) và kiểm tra thắng
     * hay thua.
     */
    private void addGuess(String guess, boolean animate) {
        int row = guesses.size();//Thứ tự của từ vừa đoán
        guesses.add(guess);//Thêm vào danh sách từ đã đoán
        if (mode.equals("daily")) saveDailyGuesses();//nếu là mode daily thì lưu vào danh sách những từ đã đoán hôm nay

        String result = score(guess);//Tính điểm cho lần đoán
        rememberHints(guess, result);

        boolean won = guess.equals(answer);//Biến check nếu thắng
        boolean lost = !won && guesses.size() == rows;//Thua khi đáp án không đúng và đã hết số lần đoán
        if (won || lost) {//Khi game kết thúc thì
            gameOver = true;   // chặn nhập ngay lập tức, kể cả trước khi hàng lật xong
            stopTimer();
        }

        for (int c = 0; c < cols; c++) {
            setTileLetter(row, c, String.valueOf(guess.charAt(c)));//Điền Kí tự vào các Tileset
        }

        revealing = animate;//Animation trả về kết quả
        input.setText("");//Reset cho lượt đoán tiếp theo

        if (animate) {
            flipRow(row, result, () -> {
                revealing = false;
                afterGuess(won, lost);
            });
        } else {
            for (int c = 0; c < cols; c++) colorTile(row, c, result.charAt(c));
            afterGuess(won, lost);
        }
    }
    /**
     * Sau khi hàng vừa đoán đã hiện xong: kết thúc ván nếu thắng hoặc thua, nếu không thì
     * chuẩn bị cho lượt đoán tiếp theo.
     */
    private void afterGuess(boolean won, boolean lost) {
        if (won) {
            endGame(true, false);
        } else if (lost) {
            endGame(false, false);
        } else {
            Utils.showMessage(messageText, "", R.color.md_on_background);
            showTyping();   // hiện những chữ đã gõ trong lúc hàng đang lật
            updateStatus();
        }
        messageText.post(this::scrollToCurrentRow);
    }

    /**
     * Kết thúc ván: dừng bộ đếm giờ, ẩn bàn phím và in ra tin nhắn cho người chơi (thắng,
     * thua hoặc hết giờ, kèm đáp án). Ở chế độ Hằng ngày thì hẹn quay lại ngày mai, còn các
     * chế độ khác thì hiện nút chơi lại.
     */
    private void endGame(boolean won, boolean timeUp) {
        gameOver = true;
        stopTimer();
        hideKeyboard();
        if (won) reportScore((rows + 1 - guesses.size()) * 100);   // đoán càng sớm điểm càng cao

        String message;
        if (won) {
            message = "You got it in " + guesses.size() + "/" + rows + "!";
        } else if (timeUp) {
            message = "Time's up! The word was " + answer;
        } else {
            message = "The word was " + answer;
        }

        if (mode.equals("daily")) {
            message += "\nCome back tomorrow for a new word.";
        } else {
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        Utils.showMessage(messageText, message, won ? R.color.success : R.color.md_error);
        updateStatus();
    }

    /**
     * So sánh từ đoán với đáp án, trả về một ký tự cho mỗi chữ: G = xanh (đúng chữ, đúng vị
     * trí), Y = vàng (có trong từ nhưng sai vị trí), X = xám (không có trong từ).
     * Ví dụ: đáp án "CRANE", đoán "REACT" -> "YYGYX".
     * Lượt 1 đánh dấu các chữ xanh; lượt 2 mới xét chữ vàng trong số các chữ của đáp án chưa
     * được khớp, để một chữ lặp lại không bị tính vàng quá số lần nó có trong đáp án.
     */
    private String score(String guess) {
        char[] result = new char[cols]; //Tạo list kí tự mới
        StringBuilder leftover = new StringBuilder();   // các chữ của đáp án chưa được khớp là chữ xanh

        // Check từ đúng, vị trí đúng
        for (int i = 0; i < cols; i++) {
            if (guess.charAt(i) == answer.charAt(i)) {
                result[i] = GREEN;
            } else {
                result[i] = GREY;
                leftover.append(answer.charAt(i));//thêm vào danh sách chữ màu vàng
            }
        }
        // Check từ đúng, vị trí sai
        for (int i = 0; i < cols; i++) {
            if (result[i] == GREEN) continue;
            int pos = leftover.indexOf(String.valueOf(guess.charAt(i)));
            if (pos >= 0) {
                result[i] = YELLOW;
                leftover.deleteCharAt(pos);
            }
        }
        return new String(result);
    }

    // ===================== Chế độ Khó =====================

    /**
     * Ghi nhớ các gợi ý đã có (chữ xanh ở vị trí nào, những chữ nào có trong từ) để kiểm tra
     * luật chế độ Khó.
     */
    private void rememberHints(String guess, String result) {
        for (int i = 0; i < cols; i++) {
            char letter = guess.charAt(i);
            if (result.charAt(i) == GREEN) greenLetters[i] = letter;
            if (result.charAt(i) != GREY && mustContain.indexOf(letter) < 0) mustContain += letter;
        }
    }

    /**
     * Kiểm tra luật chế độ Khó: chữ xanh phải giữ nguyên vị trí và mọi chữ đã biết có trong
     * từ phải được dùng lại. Trả về lý do vi phạm, hoặc null nếu từ đoán hợp lệ.
     */
    private String checkHardMode(String guess) {
        for (int i = 0; i < cols; i++) {
            if (greenLetters[i] != 0 && guess.charAt(i) != greenLetters[i]) {
                return "Letter " + (i + 1) + " must be " + greenLetters[i];
            }
        }
        for (char letter : mustContain.toCharArray()) {
            if (guess.indexOf(letter) < 0) return "Guess must contain " + letter;
        }
        return null;
    }

    // ===================== Chế độ Tính giờ =====================

    /** Thời gian của một ván Tính giờ, tính bằng mili giây. */
    private long fullTime() {
        return AppSettings.wordleSeconds(this) * 1000L;
    }

    /**
     * Bắt đầu đếm ngược thời gian còn lại: cập nhật dòng trạng thái mỗi lần đếm và kết thúc
     * ván (thua) khi hết giờ.
     */
    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            updateStatus();
            if (!gameOver) endGame(false, true);
        });
    }

    /** Dừng bộ đếm giờ (nếu đang chạy). */
    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Nhập chữ =====================

    /**
     * Cài đặt ô nhập ẩn: chỉ cho gõ chữ A-Z in hoa, tối đa một hàng; chép chữ đang gõ lên
     * các ô của hàng hiện tại; bấm Done / Enter để gửi từ đoán.
     */
    private void setupInput() {
        // Chỉ cho gõ A-Z, in hoa, tối đa một hàng chữ
        InputFilter lettersOnly = (source, start, end, dest, dstart, dend) -> {
            String text = source.subSequence(start, end).toString().toUpperCase().replaceAll("[^A-Z]", "");
            return text.length() == end - start ? null : text;
        };
        input.setFilters(new InputFilter[]{
                new InputFilter.AllCaps(), lettersOnly, new InputFilter.LengthFilter(cols)});

        // Chép chữ đang gõ lên các ô
        input.addTextChangedListener(new TextWatcher() {
            /** Không dùng (bắt buộc phải có vì TextWatcher là interface). */
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            /** Không dùng (bắt buộc phải có vì TextWatcher là interface). */
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            /**
             * Sau khi chữ trong ô nhập thay đổi: hiện chữ lên hàng hiện tại và xóa
             * tin nhắn cũ.
             */
            @Override
            public void afterTextChanged(Editable s) {
                if (gameOver || revealing) return;
                showTyping();
                if (s.length() > 0) Utils.showMessage(messageText, "", R.color.md_on_background);
            }
        });

        // Bấm Done / Enter để gửi từ đoán
        input.setOnEditorActionListener((v, actionId, event) -> {
            // Phím Enter thật gửi cả sự kiện nhấn và nhả; chỉ xử lý một lần
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) submitGuess();
            return true;   // giữ bàn phím mở
        });
    }

    /** Hiện những chữ đang gõ trong ô nhập ẩn lên hàng hiện tại của bảng. */
    private void showTyping() {
        int row = guesses.size();
        if (row >= rows) return;
        String text = input.getText().toString();
        for (int c = 0; c < cols; c++) {
            setTileLetter(row, c, c < text.length() ? String.valueOf(text.charAt(c)) : "");
        }
    }

    /** Hiện bàn phím để người chơi nhập từ đoán (không hiện nếu ván đã kết thúc). */
    private void showKeyboard() {
        if (gameOver) return;
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }
    /** Ẩn bàn phím. */
    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    // ===================== Danh sách từ =====================

    /**
     * Nạp danh sách từ: đáp án lấy từ res/raw/wordle_answers.txt, các từ được phép đoán lấy
     * từ res/raw/wordle_guesses.txt (các từ 5 chữ cái trong danh sách ENABLE). Mọi đáp án
     * cũng luôn là từ đoán hợp lệ.
     */
    private void loadWords() {
        Utils.readWords(this, R.raw.wordle_answers, cols, cols, words);
        if (words.isEmpty()) words.add("FEAST");

        Utils.readWords(this, R.raw.wordle_guesses, cols, cols, allowedGuesses);
        allowedGuesses.addAll(words);   // mọi đáp án đều luôn là từ đoán hợp lệ
    }

    /** Chọn ngẫu nhiên một đáp án. */
    private String randomWord() {
        return words.get(new Random().nextInt(words.size()));
    }

    /**
     * Đáp án của ván Hằng ngày: tính từ ngày hôm nay, nên mọi người có cùng một từ trong
     * cùng một ngày.
     */
    private String dailyAnswer() {
        int index = (int) ((Utils.getToday() * 7919L) % words.size());
        return words.get(index);
    }

    /** Đọc các lượt đoán đã lưu của hôm nay, để ván Hằng ngày không thể chơi lại từ đầu. */
    private List<String> loadDailyGuesses() {
        return Utils.loadDaily(this, "wordle", "daily_guesses");
    }

    /** Lưu các lượt đoán của ván Hằng ngày hôm nay. */
    private void saveDailyGuesses() {
        Utils.saveDaily(this, "wordle", Utils.getToday(), "daily_guesses", guesses);
    }

    // ===================== Giao diện bảng =====================

    /** Đặt một chữ vào ô (row, col); chuỗi rỗng "" sẽ xóa ô. */
    private void setTileLetter(int row, int col, String letter) {
        tiles[row][col].setText(letter);
        tiles[row][col].setBackgroundResource(letter.isEmpty()
                ? R.drawable.bg_wordle_tile_empty
                : R.drawable.bg_wordle_tile_filled);
    }

    /** Tô ô (row, col) màu xanh, vàng hoặc xám theo kết quả của chữ đó. */
    private void colorTile(int row, int col, char result) {
        int background;
        if (result == GREEN) background = R.drawable.bg_wordle_tile_correct;
        else if (result == YELLOW) background = R.drawable.bg_wordle_tile_present;
        else background = R.drawable.bg_wordle_tile_absent;

        tiles[row][col].setBackgroundResource(background);
        tiles[row][col].setTextColor(getColor(R.color.tile_text_on_state));
    }

    /** Cập nhật dòng trạng thái, ví dụ "Timed · 4 guesses left · 1:35". */
    private void updateStatus() {
        int left = rows - guesses.size();
        Utils.showStatus(statusText, mode, left + (left == 1 ? " guess left" : " guesses left"), timeLeftMs);
    }

    /** Cuộn màn hình để hàng đang gõ (hoặc tin nhắn cuối ván) luôn nằm trên bàn phím. */
    private void scrollToCurrentRow() {
        if (tiles == null || messageText == null) return;   // được gọi trước khi khởi tạo xong
        View target;
        if (gameOver || guesses.size() >= rows) {
            target = btnPlayAgain.getVisibility() == View.VISIBLE ? btnPlayAgain : messageText;
        } else {
            target = tiles[guesses.size()][0];
        }
        target.requestRectangleOnScreen(new Rect(0, 0, target.getWidth(), target.getHeight()));
    }

    /** Lắc hàng hiện tại và hiện lý do từ đoán không được chấp nhận. */
    private void reject(String reason) {
        int row = guesses.size();
        float d = getResources().getDisplayMetrics().density;
        if (AppSettings.vibrationOn(this)) {
            findViewById(R.id.main).performHapticFeedback(android.view.HapticFeedbackConstants.REJECT);
        }
        boolean animate = AppSettings.animationsOn(this);
        for (int c = 0; animate && c < cols; c++) {
            ObjectAnimator shake = ObjectAnimator.ofFloat(tiles[row][c], View.TRANSLATION_X,
                    0, -10 * d, 10 * d, -6 * d, 6 * d, 0);
            shake.setDuration(getResources().getInteger(R.integer.anim_shake));
            shake.start();
        }
        Snackbar.make(findViewById(R.id.main), reason, Snackbar.LENGTH_SHORT).show();
    }

    /**
     * Lật lần lượt từng ô trong hàng và tô màu ô khi lật được nửa chừng. Gọi onDone khi ô
     * cuối cùng lật xong.
     */
    private void flipRow(int row, String result, Runnable onDone) {
        int flip = getResources().getInteger(R.integer.anim_tile_flip);
        int delay = getResources().getInteger(R.integer.anim_tile_flip_stagger);
        if (!AppSettings.animationsOn(this)) {
            for (int c = 0; c < cols; c++) colorTile(row, c, result.charAt(c));
            onDone.run();
            return;
        }
        for (int c = 0; c < cols; c++) {
            final int col = c;
            final TextView tile = tiles[row][col];
            tile.animate()
                    .setStartDelay((long) col * delay)
                    .setDuration(flip / 2)
                    .scaleY(0f)
                    .withEndAction(() -> {
                        colorTile(row, col, result.charAt(col));
                        tile.animate()
                                .setStartDelay(0)
                                .setDuration(flip / 2)
                                .scaleY(1f)
                                .withEndAction(col == cols - 1 ? onDone : () -> { })
                                .start();
                    })
                    .start();
        }
    }

    /** Gửi điểm lên bảng xếp hạng đúng một lần cho mỗi ván (cờ scoreSent được giữ lại khi xoay màn hình). */
    private void reportScore(int points) {
        if (scoreSent) return;
        scoreSent = true;
        ScoreReporter.report(this, "wordle", mode, points);
    }
}
