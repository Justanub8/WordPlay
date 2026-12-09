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
 * Wordle game screen.
 *
 * Flow: onCreate -> startGame -> player types -> submitGuess -> addGuess -> (flip row) -> afterGuess -> endGame
 * Modes (sent from WordleMainScreen): "daily", "unlimited", "hardmode", "timed".
 */
public class WordleGamePlay extends AppCompatActivity {

    // Result of each letter in a guess
    private static final char GREEN = 'G';   // right letter, right spot
    private static final char YELLOW = 'Y';  // letter is in the word, wrong spot
    private static final char GREY = 'X';    // letter is not in the word

    // Views
    private TextView[][] tiles;
    private EditText input;          // hidden text box that receives the keyboard typing
    private TextView statusText;
    private TextView messageText;
    private MaterialButton btnPlayAgain;

    // Game state
    private String mode;
    private int rows;                // max guesses (6)
    private int cols;                // word length (5)
    private final List<String> words = new ArrayList<>();            // possible answers
    private final Set<String> allowedGuesses = new HashSet<>();      // words the player may guess
    private final ArrayList<String> guesses = new ArrayList<>();
    private String answer;
    private boolean gameOver;
    private boolean revealing;       // true while a row is flipping; typing is ignored

    // Hard mode: hints already given that must be reused
    private char[] greenLetters;     // greenLetters[i] = letter that must be at position i (0 = none)
    private String mustContain;      // letters that were green or yellow

    // Timed mode
    private CountDownTimer timer;
    private long timeLeftMs;

    // ===================== Setup =====================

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
        btnPlayAgain.setOnClickListener(v -> startGame(randomWord(), new ArrayList<>(), fullTime()));//set up onClick để chơi lại

        //Lấy ra dữ liệu được lưu của màn chơi hiện tại được lưu vào quan onSaveInstanceState()
        if (savedInstanceState != null) {
            // Screen was rotated: continue the same game
            startGame(savedInstanceState.getString("answer"),
                    savedInstanceState.getStringArrayList("guesses"),
                    savedInstanceState.getLong("timeLeft"));
        } else if (mode.equals("daily")) {
            startGame(dailyAnswer(), loadDailyGuesses(), fullTime());
        } else {
            startGame(randomWord(), new ArrayList<>(), fullTime());
        }
    }

    //Lưu dữ liệu màn chơi hiện tại: đáp án, các từ người chơi đã đoán, thời gian còn lại(timed_mode)
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("answer", answer);
        outState.putStringArrayList("guesses", guesses);
        outState.putLong("timeLeft", timeLeftMs);
    }
    //Khi thoát thì dừng bộ đếm thời gian (timed_mode) nếu không sẽ tiếp tục chạy ngầm
    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
    }

    // ===================== Game flow =====================

    /** Clears the board and starts a game. oldGuesses are replayed without animation. */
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
        //?
        for (String g : new ArrayList<>(oldGuesses)) {
            if (!gameOver) addGuess(g, false);
        }

        if (!gameOver) {
            if (mode.equals("timed")) startTimer();
            input.post(this::showKeyboard);
        }
        updateStatus();
    }

    /** Called when the player presses Done / Enter. */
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
        //hard_mode
        if (mode.equals("hardmode")) {
            String problem = checkHardMode(guess);//check điều kiện của hardmode fail
            if (problem != null) {
                reject(problem);
                return;
            }
        }
        addGuess(guess, true);//hàm từ thêm vào danh sách những từ đã đoán
    }

    /** Puts a guess on the board, colors it, and checks for a win or loss. */
    private void addGuess(String guess, boolean animate) {
        int row = guesses.size();//Thứ tự của từ vừa đoán
        guesses.add(guess);//Thêm vào danh sách từ đã đoán
        if (mode.equals("daily")) saveDailyGuesses();//nếu là mode daily thì lưu vào danh sách những từ đã đoán hôm nay

        String result = score(guess);//Tính điểm cho lần đoán
        rememberHints(guess, result);

        boolean won = guess.equals(answer);//Biến check nếu thắng
        boolean lost = !won && guesses.size() == rows;//Thua khi đáp án không đúng và đã hết số lần đoán
        if (won || lost) {//Khi game kết thúc thì
            gameOver = true;   // stop input right away, even before the flip finishes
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
    /**Sau khi lần đoán kết thúc thì gọi hàm để hiển thị tin nhắn */
    private void afterGuess(boolean won, boolean lost) {
        if (won) {
            endGame(true, false);
        } else if (lost) {
            endGame(false, false);
        } else {
            Utils.showMessage(messageText, "", R.color.md_on_background);
            showTyping();   // show anything typed while the row was flipping
            updateStatus();
        }
        messageText.post(this::scrollToCurrentRow);
    }

    /**Sau khi lượt chơi kết thúc thì in ra tin nhắn cho người chơi */
    private void endGame(boolean won, boolean timeUp) {
        gameOver = true;
        stopTimer();
        hideKeyboard();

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
     * Compares a guess with the answer.
     * Returns one char per letter: G = green, Y = yellow, X = grey.
     * Example: answer "CRANE", guess "REACT" -> "YYGYX"
     */
    private String score(String guess) {
        char[] result = new char[cols]; //Tạo list kí tự mới
        StringBuilder leftover = new StringBuilder();   // answer letters not matched as green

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

    // ===================== Hard mode =====================

    /** Saves green letters and the letters found so far, for hard mode checks. */
    private void rememberHints(String guess, String result) {
        for (int i = 0; i < cols; i++) {
            char letter = guess.charAt(i);
            if (result.charAt(i) == GREEN) greenLetters[i] = letter;
            if (result.charAt(i) != GREY && mustContain.indexOf(letter) < 0) mustContain += letter;
        }
    }

    /** Returns why a guess breaks hard mode rules, or null if it is allowed. */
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

    // ===================== Timed mode =====================

    private long fullTime() {
        return getResources().getInteger(R.integer.wordle_timed_seconds) * 1000L;
    }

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

    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Typing =====================

    private void setupInput() {
        // Only A-Z, uppercase, at most one row of letters
        InputFilter lettersOnly = (source, start, end, dest, dstart, dend) -> {
            String text = source.subSequence(start, end).toString().toUpperCase().replaceAll("[^A-Z]", "");
            return text.length() == end - start ? null : text;
        };
        input.setFilters(new InputFilter[]{
                new InputFilter.AllCaps(), lettersOnly, new InputFilter.LengthFilter(cols)});

        // Copy typing into the tiles
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (gameOver || revealing) return;
                showTyping();
                if (s.length() > 0) Utils.showMessage(messageText, "", R.color.md_on_background);
            }
        });

        // Done / Enter submits the guess
        input.setOnEditorActionListener((v, actionId, event) -> {
            // A hardware Enter key sends key-down and key-up; only react once
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) submitGuess();
            return true;   // keep the keyboard open
        });
    }

    /** Shows what is typed in the hidden input on the current row. */
    private void showTyping() {
        int row = guesses.size();
        if (row >= rows) return;
        String text = input.getText().toString();
        for (int c = 0; c < cols; c++) {
            setTileLetter(row, c, c < text.length() ? String.valueOf(text.charAt(c)) : "");
        }
    }

    /**Hàm để hiển thị bàn phím để nhập */
    private void showKeyboard() {
        if (gameOver) return;
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }
    /**Hàm để ẩn bàn phím*/
    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    // ===================== Words =====================

    /**
     * Answers come from res/raw/wordle_answers.txt.
     * Allowed guesses come from res/raw/wordle_guesses.txt (5-letter words from the ENABLE word list).
     */
    private void loadWords() {
        Utils.readWords(this, R.raw.wordle_answers, cols, cols, words);
        if (words.isEmpty()) words.add("FEAST");

        Utils.readWords(this, R.raw.wordle_guesses, cols, cols, allowedGuesses);
        allowedGuesses.addAll(words);   // every answer is always a valid guess
    }

    private String randomWord() {
        return words.get(new Random().nextInt(words.size()));
    }

    /** Same word for everyone on the same day. */
    private String dailyAnswer() {
        int index = (int) ((Utils.getToday() * 7919L) % words.size());
        return words.get(index);
    }

    /** Today's saved guesses, so the daily game can't be restarted. */
    private List<String> loadDailyGuesses() {
        return Utils.loadDaily(this, "wordle", "daily_guesses");
    }

    private void saveDailyGuesses() {
        Utils.saveDaily(this, "wordle", Utils.getToday(), "daily_guesses", guesses);
    }

    // ===================== Board UI =====================

    /** Puts a letter in a tile ("" clears it). */
    private void setTileLetter(int row, int col, String letter) {
        tiles[row][col].setText(letter);
        tiles[row][col].setBackgroundResource(letter.isEmpty()
                ? R.drawable.bg_wordle_tile_empty
                : R.drawable.bg_wordle_tile_filled);
    }

    /** Colors a tile green, yellow or grey. */
    private void colorTile(int row, int col, char result) {
        int background;
        if (result == GREEN) background = R.drawable.bg_wordle_tile_correct;
        else if (result == YELLOW) background = R.drawable.bg_wordle_tile_present;
        else background = R.drawable.bg_wordle_tile_absent;

        tiles[row][col].setBackgroundResource(background);
        tiles[row][col].setTextColor(getColor(R.color.tile_text_on_state));
    }

    /** Status line, e.g. "Timed · 4 guesses left · 1:35". */
    private void updateStatus() {
        int left = rows - guesses.size();
        Utils.showStatus(statusText, mode, left + (left == 1 ? " guess left" : " guesses left"), timeLeftMs);
    }

    /** Keeps the row being typed (or the end message) visible above the keyboard. */
    private void scrollToCurrentRow() {
        if (tiles == null || messageText == null) return;   // called before setup finished
        View target;
        if (gameOver || guesses.size() >= rows) {
            target = btnPlayAgain.getVisibility() == View.VISIBLE ? btnPlayAgain : messageText;
        } else {
            target = tiles[guesses.size()][0];
        }
        target.requestRectangleOnScreen(new Rect(0, 0, target.getWidth(), target.getHeight()));
    }

    /** Shakes the current row and shows why the guess was not accepted. */
    private void reject(String reason) {
        int row = guesses.size();
        float d = getResources().getDisplayMetrics().density;
        for (int c = 0; c < cols; c++) {
            ObjectAnimator shake = ObjectAnimator.ofFloat(tiles[row][c], View.TRANSLATION_X,
                    0, -10 * d, 10 * d, -6 * d, 6 * d, 0);
            shake.setDuration(getResources().getInteger(R.integer.anim_shake));
            shake.start();
        }
        Snackbar.make(findViewById(R.id.main), reason, Snackbar.LENGTH_SHORT).show();
    }

    /** Flips each tile one after another and colors it halfway through the flip. */
    private void flipRow(int row, String result, Runnable onDone) {
        int flip = getResources().getInteger(R.integer.anim_tile_flip);
        int delay = getResources().getInteger(R.integer.anim_tile_flip_stagger);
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
}
