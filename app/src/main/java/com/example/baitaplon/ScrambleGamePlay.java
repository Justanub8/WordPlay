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
 * Scramble game screen.
 *
 * 10 random words are hidden. All of their letters go into one pool, shown as a keyboard:
 * one key per letter with a badge saying how many of that letter are left.
 * Tap letters to spell a word, then press ENTER:
 *  - a hidden word, or a real word using exactly the same letters as one (an anagram),
 *    fills that word's slot and uses up its letters
 *  - any other real word is a bonus word: it scores, but uses up no letters
 * A key fades out for good once no unsolved word needs that letter.
 *
 * Modes (sent from ScramleMainScreen): "daily", "unlimited", "hardmode", "timed".
 */
public class ScrambleGamePlay extends AppCompatActivity {

    private static final int WORD_COUNT = 10;
    private static final String[] KEY_ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    // Views
    private TextView statusText;
    private TextView messageText;
    private LinearLayout targetsContainer;
    private LinearLayout typedContainer;
    private LinearLayout keyboard;
    private MaterialButton btnPlayAgain;
    private ChipGroup bonusGroup;
    private TextView[][] targetTiles;
    private final TextView[] typedTiles = new TextView[10];   // longest word is 10 letters
    private final FrameLayout[] keys = new FrameLayout[26];
    private final TextView[] badges = new TextView[26];
    private final boolean[] keyGone = new boolean[26];   // true once a key has faded out for good

    // Game state
    private String mode;
    private int minLength;
    private int maxLength;
    private long seed;                                  // same seed = same words
    private TreeSet<String> dictionary = new TreeSet<>();
    private List<String> targets = new ArrayList<>();   // the hidden words, shortest first
    private String[] solved = new String[0];            // solved[i] = word typed for target i, or null
    private final ArrayList<String> bonus = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private final int[] needed = new int[26];           // letters still needed by unsolved targets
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
            // Screen was rotated: rebuild the same words from the seed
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

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("seed", seed);
        outState.putStringArrayList("solved", solvedAsList());
        outState.putStringArrayList("bonus", bonus);
        outState.putLong("timeLeft", timeLeftMs);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        background.shutdownNow();
    }

    // ===================== Game flow =====================

    /** Picks the words on a background thread, then shows them and restores any earlier progress. */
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
        updateKeys(false);   // nothing needed yet: every key hidden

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
                if (isDestroyed() || newSeed != seed) return;   // screen closed, or a newer puzzle was asked for
                showPuzzle(dict, words, restoreSolved, restoreBonus);
            });
        });
    }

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

        // All keys start visible, then the ones nobody needs are hidden straight away
        Arrays.fill(keyGone, false);
        for (FrameLayout key : keys) {
            key.setAlpha(1f);
            key.setVisibility(View.VISIBLE);
        }
        updateKeys(false);

        if (solvedCount() == targets.size()) {
            endGame(false);   // the daily puzzle was already finished earlier today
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

    /** WORD_COUNT different random words, minLength to maxLength letters, sorted shortest first. */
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

    // ===================== Typing =====================

    private void typeLetter(char letter) {
        if (loading || gameOver || typed.length() >= maxLength) return;
        if (available(letter - 'A') <= 0) return;
        typed.append(letter);
        Utils.showMessage(messageText, "", R.color.md_on_background);
        updateTyped();
        updateKeys(true);
    }

    private void backspace() {
        if (typed.length() == 0) return;
        typed.setLength(typed.length() - 1);
        updateTyped();
        updateKeys(true);
    }

    private void clearTyped() {
        typed.setLength(0);
        updateTyped();
        updateKeys(true);
    }

    /**
     * ENTER pressed. Checks, in this order:
     *  1. already found (as a hidden word or a bonus word)  -> nothing happens
     *  2. a hidden word, or a real anagram of one            -> fills its slot, uses up the letters
     *  3. any other real word                                -> bonus word, letters are kept
     *  4. otherwise                                          -> not a word
     */
    private void submit() {
        if (loading || gameOver || typed.length() == 0) return;
        String word = typed.toString();

        if (word.length() < minLength) {
            Utils.showMessage(messageText, "Words need at least " + minLength + " letters", R.color.md_error);
            return;   // keep the letters so the player can add more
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
        updateKeys(true);   // letters no word needs any more fade out here
        if (mode.equals("daily")) saveDaily();
        updateStatus();

        if (solvedCount() == targets.size()) endGame(false);
    }

    /** The unsolved target this word fills: an exact match first, then any target with the same letters. */
    private int findSlot(String word) {
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] == null && targets.get(i).equals(word)) return i;
        }
        if (!dictionary.contains(word)) return -1;   // an anagram must be a real word
        String letters = sortLetters(word);
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] == null && sortLetters(targets.get(i)).equals(letters)) return i;
        }
        return -1;
    }

    private boolean isSolvedWord(String word) {
        for (String s : solved) {
            if (word.equals(s)) return true;
        }
        return false;
    }

    private static String sortLetters(String word) {
        char[] letters = word.toCharArray();
        Arrays.sort(letters);
        return new String(letters);
    }

    private void endGame(boolean timeUp) {
        gameOver = true;
        stopTimer();
        typed.setLength(0);
        updateTyped();
        for (int i = 0; i < targets.size(); i++) showTarget(i);   // reveals the words not found
        keyboard.setVisibility(View.GONE);   // gives the results room on small screens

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

    // ===================== Letters =====================

    /** needed[letter] = how many of that letter the unsolved targets still use. */
    private void countNeededLetters() {
        Arrays.fill(needed, 0);
        for (int i = 0; i < targets.size(); i++) {
            if (solved[i] != null) continue;
            for (char letter : targets.get(i).toCharArray()) needed[letter - 'A']++;
        }
    }

    /** How many of a letter can still be tapped: needed, minus the ones already typed. */
    private int available(int letter) {
        int inTyped = 0;
        for (int i = 0; i < typed.length(); i++) {
            if (typed.charAt(i) - 'A' == letter) inTyped++;
        }
        return needed[letter] - inTyped;
    }

    /**
     * Updates every key:
     *  - no unsolved word needs it          -> fades out for good (INVISIBLE, so other keys don't move)
     *  - all of it is in the typed word     -> greyed out until backspace gives it back
     *  - otherwise                          -> normal, badge shows how many are left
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

    // ===================== Score =====================

    private int points(String word) {
        return word.length() * getResources().getInteger(R.integer.scramble_points_per_letter);
    }

    /** Bonus words are worth half. */
    private int bonusPoints(String word) {
        return points(word) / 2;
    }

    private int score() {
        int total = 0;
        for (String word : solved) {
            if (word != null) total += points(word);
        }
        for (String word : bonus) total += bonusPoints(word);
        return total;
    }

    private int solvedCount() {
        int count = 0;
        for (String word : solved) {
            if (word != null) count++;
        }
        return count;
    }

    // ===================== Timed mode =====================

    private long fullTime() {
        return getResources().getInteger(R.integer.scramble_round_seconds) * 1000L;
    }

    private void startTimer() {
        timer = Utils.startTimer(timeLeftMs, msLeft -> {
            timeLeftMs = msLeft;
            updateStatus();
        }, () -> {
            timeLeftMs = 0;
            if (!gameOver) endGame(true);
        });
    }

    private void stopTimer() {
        Utils.stopTimer(timer);
        timer = null;
    }

    // ===================== Daily save =====================

    /** solved as a list; "" for words not found yet. */
    private ArrayList<String> solvedAsList() {
        ArrayList<String> list = new ArrayList<>();
        for (String word : solved) list.add(word == null ? "" : word);
        return list;
    }

    private void saveDaily() {
        // the daily seed is today's date
        Utils.saveDaily(this, "scramble", seed, "daily_solved", solvedAsList());
        Utils.saveDaily(this, "scramble", seed, "daily_bonus", bonus);
    }

    private List<String> loadDaily(String key) {
        return Utils.loadDaily(this, "scramble", key);
    }

    // ===================== Building the views =====================

    /** A Wordle-style tile (the TileSet style), sizeDp square. */
    private TextView makeTile(int sizeDp, float textSp) {
        TextView tile = new TextView(this, null, 0, R.style.TileSet);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Utils.dp(this, sizeDp), Utils.dp(this, sizeDp));
        params.setMargins(Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2));
        tile.setLayoutParams(params);
        tile.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        return tile;
    }

    /** One row of empty tiles per hidden word. */
    private void buildTargetRows() {
        targetsContainer.removeAllViews();
        targetTiles = new TextView[targets.size()][];
        for (int i = 0; i < targets.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            targetTiles[i] = new TextView[targets.get(i).length()];
            for (int c = 0; c < targetTiles[i].length; c++) {
                targetTiles[i][c] = makeTile(26, 14);   // 10 letters fit a 360dp phone
                row.addView(targetTiles[i][c]);
            }
            targetsContainer.addView(row);
            showTarget(i);
        }
    }

    /** Solved: green with the word typed. Game over and not solved: grey with the answer. Otherwise empty. */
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

    /** Tiles that show the word being typed. */
    private void buildTypedTiles() {
        for (int i = 0; i < typedTiles.length; i++) {
            typedTiles[i] = makeTile(30, 18);
            typedTiles[i].setBackgroundResource(R.drawable.bg_wordle_tile_filled);
            typedContainer.addView(typedTiles[i]);
        }
    }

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
     * QWERTY keyboard. Rows have 10, 9 and 7 letters, and the middle row is pushed in by
     * half a key on each side, so the rows are staggered like a real keyboard.
     */
    private void buildKeyboard() {
        keyboard = findViewById(R.id.scramble_keyboard);
        int rowGap = getResources().getDimensionPixelSize(R.dimen.key_row_gap);
        for (int r = 0; r < KEY_ROWS.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setBaselineAligned(false);   // keep all keys at the same height
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowParams.topMargin = rowGap;
            row.setLayoutParams(rowParams);

            if (r == 1) row.addView(spacer(0.5f));
            if (r == 2) row.addView(actionKey("ENTER", v -> submit(), null));
            for (char letter : KEY_ROWS[r].toCharArray()) row.addView(letterKey(letter));
            if (r == 1) row.addView(spacer(0.5f));
            if (r == 2) row.addView(actionKey("⌫", v -> backspace(), v -> {
                clearTyped();   // hold backspace to clear the whole word
                return true;
            }));
            keyboard.addView(row);
        }
    }

    private Space spacer(float weight) {
        Space space = new Space(this);
        space.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return space;
    }

    private GradientDrawable keyBackground(int colorRes) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(colorRes));
        background.setCornerRadius(getResources().getDimension(R.dimen.key_corner));
        return background;
    }

    private LinearLayout.LayoutParams keyParams(float weight) {
        int gap = getResources().getDimensionPixelSize(R.dimen.key_gap) / 2;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, getResources().getDimensionPixelSize(R.dimen.key_height), weight);
        params.setMargins(gap, 0, gap, 0);
        return params;
    }

    /** A letter key: the letter in the middle and a count badge in the top-right corner. */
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

    /** ENTER and backspace: 1.5 keys wide, in the action color. */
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

    /** The theme's standard touch ripple. */
    private int rippleId() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

    // ===================== Status, messages, bonus list =====================

    private void addBonusWord(String word) {
        if (bonus.contains(word)) return;
        bonus.add(word);
        Chip chip = new Chip(this);
        chip.setText(word + "  +" + bonusPoints(word));
        chip.setTextColor(getColor(R.color.md_on_secondary_container));
        chip.setChipBackgroundColor(ColorStateList.valueOf(getColor(R.color.md_secondary_container)));
        chip.setChipStrokeWidth(0);
        bonusGroup.addView(chip, 0);   // newest first
    }

    /** Status line, e.g. "Timed · 3/10 words · 120 pts · 2:35". */
    private void updateStatus() {
        String details = loading ? null
                : solvedCount() + "/" + targets.size() + " words · " + score() + " pts";
        Utils.showStatus(statusText, mode, details, timeLeftMs);
    }

}
