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

/**
 * Boggle game screen: a 10 x 10 board, drag across letters to make words.
 *
 * Modes (sent from BoggleMainScreen): "daily", "unlimited", "hardmode", "timed".
 *  - daily:     same board for everyone today, words found are saved
 *  - unlimited: no timer, new board any time
 *  - hardmode:  only words with 5+ letters count
 *  - timed:     find as many words as possible before time runs out
 */
public class BoggleGamePlay extends AppCompatActivity implements BoggleGridView.Listener {

    private static final int MIN_WORDS_ON_BOARD = 20;

    // Views
    private BoggleGridView grid;
    private TextView statusText;
    private TextView currentWordText;
    private TextView messageText;
    private MaterialButton btnPlayAgain;
    private ChipGroup foundWordsGroup;

    // Game state
    private String mode;
    private int size;
    private int minLength;
    private long seed;                                      // same seed = same board
    private BoggleBoard board;
    private Set<String> allWords = new HashSet<>();         // every word hidden on the board
    private final ArrayList<String> found = new ArrayList<>();
    private ArrayList<String> wordsToRestore = new ArrayList<>();
    private boolean loading;
    private boolean gameOver;

    // Timed mode
    private CountDownTimer timer;
    private long timeLeftMs;

    private final ExecutorService background = Executors.newSingleThreadExecutor();

    // ===================== Setup =====================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_boggle_game_play);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        mode = getIntent().getStringExtra("gamemode");
        if (mode == null) mode = "daily";

        size = getResources().getInteger(R.integer.boggle_grid_size);
        minLength = mode.equals("hardmode") ? 5 : getResources().getInteger(R.integer.boggle_min_word_length);

        grid = findViewById(R.id.boggle_grid);
        statusText = findViewById(R.id.boggle_status);
        currentWordText = findViewById(R.id.boggle_current_word);
        messageText = findViewById(R.id.boggle_message);
        btnPlayAgain = findViewById(R.id.btn_boggle_play_again);
        foundWordsGroup = findViewById(R.id.boggle_found_words);

        grid.setListener(this);
        btnPlayAgain.setOnClickListener(v -> startGame(new Random().nextLong(), new ArrayList<>(), fullTime()));

        if (savedInstanceState != null) {
            // Screen was rotated: rebuild the same board from its seed
            startGame(savedInstanceState.getLong("seed"),
                    savedInstanceState.getStringArrayList("found"),
                    savedInstanceState.getLong("timeLeft"));
        } else if (mode.equals("daily")) {
            startGame(Utils.getToday(), loadDailyFound(), fullTime());
        } else {
            startGame(new Random().nextLong(), new ArrayList<>(), fullTime());
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("seed", seed);
        outState.putStringArrayList("found", loading ? wordsToRestore : found);
        outState.putLong("timeLeft", timeLeftMs);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        background.shutdownNow();
    }

    // ===================== Game flow =====================

    /** Builds the board on a background thread, then shows it and re-adds any words already found. */
    private void startGame(long newSeed, List<String> oldFound, long timeMs) {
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

        background.execute(() -> {
            TreeSet<String> dictionary = BoggleBoard.getDictionary(getApplicationContext());
            BoggleBoard newBoard = new BoggleBoard(size, newSeed);
            Set<String> words = newBoard.generate(dictionary, minLength, MIN_WORDS_ON_BOARD);

            runOnUiThread(() -> {
                if (isDestroyed() || newSeed != seed) return;   // screen closed, or a newer board was asked for
                showBoard(newBoard, words);
            });
        });
    }

    private void showBoard(BoggleBoard newBoard, Set<String> words) {
        board = newBoard;
        allWords = words;
        loading = false;
        grid.setBoard(board);

        for (String word : wordsToRestore) {
            List<Integer> path = board.findPath(word);
            if (allWords.contains(word) && path != null && !found.contains(word)) addFoundWord(word, path);
        }

        Utils.showMessage(messageText, "Drag across the letters to make words", R.color.md_on_surface_variant);
        if (mode.equals("timed")) {
            startTimer();
        } else if (!mode.equals("daily")) {
            btnPlayAgain.setText("New board");
            btnPlayAgain.setVisibility(View.VISIBLE);
        }
        grid.setLocked(false);
        updateStatus();
    }

    @Override
    public void onSelectionChanged(String word) {
        currentWordText.setText(word);
    }

    /** The player lifted their finger: check the word. */
    @Override
    public void onWordSelected(String word, List<Integer> path) {
        currentWordText.setText("");
        if (loading || gameOver || path.size() < 2) return;   // a single tap is not a word

        if (word.length() < minLength) {
            Utils.showMessage(messageText, "Words need at least " + minLength + " letters", R.color.md_error);
        } else if (found.contains(word)) {
            Utils.showMessage(messageText, word + " is already found", R.color.md_on_surface_variant);
        } else if (!allWords.contains(word)) {
            Utils.showMessage(messageText, word + " is not in the word list", R.color.md_error);
        } else {
            addFoundWord(word, path);
            Utils.showMessage(messageText, "+" + points(word) + "  " + word, R.color.success);
            if (mode.equals("daily")) saveDailyFound();
            updateStatus();
        }
    }

    /** Colors the word's cells and adds it to the found list, both in the word's own color. */
    private void addFoundWord(String word, List<Integer> path) {
        int number = found.size();
        found.add(word);

        int background = wordBackground(number);
        int text = wordText(number);
        for (int cell : path) grid.setCellColor(cell, background, text);

        Chip chip = new Chip(this);
        chip.setText(word + "  +" + points(word));
        chip.setTextColor(text);
        chip.setChipBackgroundColor(ColorStateList.valueOf(background));
        chip.setChipStrokeWidth(0);
        // Tap a word to show it on the board again (another word may have covered its cells)
        chip.setOnClickListener(v -> {
            for (int cell : path) grid.setCellColor(cell, background, text);
        });
        foundWordsGroup.addView(chip, 0);   // newest word first
    }

    private void endGame() {
        gameOver = true;
        stopTimer();
        grid.setLocked(true);
        currentWordText.setText("");
        Utils.showMessage(messageText, "Time's up! You found " + found.size() + " of " + allWords.size()
                + " words for " + score() + " points", R.color.md_error);
        btnPlayAgain.setText("Play again");
        btnPlayAgain.setVisibility(View.VISIBLE);
        updateStatus();
    }

    // ===================== Score =====================

    /** Longer words are worth more: 3-4 letters = 1, 5 = 2, 6 = 3, 7 = 5, 8+ = 11. */
    private int points(String word) {
        int length = word.length();
        if (length <= 4) return 1;
        if (length == 5) return 2;
        if (length == 6) return 3;
        if (length == 7) return 5;
        return 11;
    }

    private int score() {
        int total = 0;
        for (String word : found) total += points(word);
        return total;
    }

    // ===================== Word colors =====================

    /*
     * Every found word gets its own hue. Moving 137.5 degrees around the color wheel
     * each time (the "golden angle") keeps words that are found one after another
     * clearly different. The cell and the word in the list use the same two colors:
     * a soft background and a strong text color of the same hue.
     */
    private float wordHue(int number) {
        return (number * 137.5f) % 360f;
    }

    private int wordBackground(int number) {
        if (isDarkMode()) return Color.HSVToColor(new float[]{wordHue(number), 0.55f, 0.35f});
        return Color.HSVToColor(new float[]{wordHue(number), 0.30f, 1.0f});
    }

    private int wordText(int number) {
        if (isDarkMode()) return Color.HSVToColor(new float[]{wordHue(number), 0.35f, 1.0f});
        return Color.HSVToColor(new float[]{wordHue(number), 0.90f, 0.50f});
    }

    private boolean isDarkMode() {
        int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    // ===================== Timed mode =====================

    private long fullTime() {
        return getResources().getInteger(R.integer.boggle_round_seconds) * 1000L;
    }

    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            endGame();
        });
    }

    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Daily save =====================

    private List<String> loadDailyFound() {
        return Utils.loadDaily(this, "boggle", "daily_found");
    }

    private void saveDailyFound() {
        Utils.saveDaily(this, "boggle", seed, "daily_found", found);   // the daily seed is today's date
    }

    // ===================== UI =====================

    /** Status line, e.g. "Timed · 12/340 words · 25 pts · 2:35". */
    private void updateStatus() {
        String details = loading ? null
                : found.size() + "/" + allWords.size() + " words · " + score() + " pts";
        Utils.showStatus(statusText, mode, details, timeLeftMs);
    }

}
