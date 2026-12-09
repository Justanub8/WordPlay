package com.example.baitaplon;

import android.annotation.SuppressLint;
import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Makes a random Boggle board and finds every word hidden in it.
 *
 * How it works:
 *  1. fill()          - hide some real words (5-8 letters) in straight lines, like a word
 *                       search, then fill the other cells with random letters
 *                       (common letters more often).
 *  2. findAllPlaces() - start at every cell and read in a straight line in each of the
 *                       4 allowed directions (see DIRECTIONS). Stop as soon as no dictionary word starts with the
 *                       letters so far, so it stays fast.
 *     removeDuplicates() - change random letters until every word appears only once.
 *  3. generate()      - repeat 1 and 2 until the board has enough words to be fun.
 *
 * The same seed always gives the same board (used for the Daily board and screen rotation).
 * Cells are numbered row * size + col.
 */
public class BoggleBoard {

    // Each letter appears as often as it is common in English, so boards have usable letters
    private static final String LETTER_BAG =
            "EEEEEEEEEEEE" + "AAAAAAAAA" + "IIIIIIIII" + "OOOOOOOO"
            + "NNNNNN" + "RRRRRR" + "TTTTTT" + "LLLL" + "SSSS" + "UUUU" + "DDDD"
            + "GGG" + "BB" + "CC" + "MM" + "PP" + "FF" + "HH" + "VV" + "WW" + "YY"
            + "K" + "J" + "X" + "Q" + "Z";

    // Real words hidden in every board, so there are always long words to find (Hard mode needs 5+)
    private static final int HIDDEN_WORDS = 15;
    private static final int HIDDEN_MIN_LENGTH = 5;
    private static final int HIDDEN_MAX_LENGTH = 8;

    // Safety limits, so a very unlucky seed can't loop forever
    private static final int MAX_FIX_ROUNDS = 200;   // rounds of removeDuplicates per board
    private static final int MAX_BOARDS = 50;        // boards generate() builds before giving up

    private static TreeSet<String> cachedDictionary;   // loaded once, shared by every game
    private static List<String> cachedWordsToHide;      // the hidable words of cachedWordsToHideFrom
    private static TreeSet<String> cachedWordsToHideFrom;

    private final int size;
    private final String[][] grid;   // each cell holds one letter (Q and U are separate cells)
    private final boolean[][] hiddenCell;   // true if the cell is part of a hidden word (never changed later)
    private final Random random;

    public BoggleBoard(int size, long seed) {
        this.size = size;
        this.grid = new String[size][size];
        this.hiddenCell = new boolean[size][size];
        this.random = new Random(seed);
        fill(new ArrayList<>());   // random letters only, until generate() is called
    }

    public int getSize() {
        return size;
    }

    public String getCell(int row, int col) {
        return grid[row][col];
    }

    /**
     * Step 1: hide up to HIDDEN_WORDS real words in straight lines (they may cross where
     * the letters match), then fill every empty cell with a random letter.
     */
    private void fill(List<String> wordsToHide) {
        for (String[] row : grid) Arrays.fill(row, null);
        for (boolean[] row : hiddenCell) Arrays.fill(row, false);

        Set<String> hidden = new TreeSet<>();   // so the same word is never hidden twice
        for (int tries = 0; tries < 500 && hidden.size() < HIDDEN_WORDS && !wordsToHide.isEmpty(); tries++) {
            String word = wordsToHide.get(random.nextInt(wordsToHide.size()));
            int[] dir = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
            int row = random.nextInt(size);
            int col = random.nextInt(size);
            if (!hidden.contains(word) && fits(word, row, col, dir)) {
                for (int i = 0; i < word.length(); i++) {
                    int r = row + i * dir[0];
                    int c = col + i * dir[1];
                    grid[r][c] = String.valueOf(word.charAt(i));
                    hiddenCell[r][c] = true;
                }
                hidden.add(word);
            }
        }

        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (grid[r][c] == null) grid[r][c] = randomLetter();
            }
        }
    }

    private String randomLetter() {
        return String.valueOf(LETTER_BAG.charAt(random.nextInt(LETTER_BAG.length())));
    }

    /** True if word can be written from (row, col) in direction dir: stays on the board, only crosses matching letters. */
    private boolean fits(String word, int row, int col, int[] dir) {
        for (int i = 0; i < word.length(); i++) {
            int r = row + i * dir[0];
            int c = col + i * dir[1];
            if (r < 0 || c < 0 || r >= size || c >= size) return false;
            if (grid[r][c] != null && !grid[r][c].equals(String.valueOf(word.charAt(i)))) return false;
        }
        return true;
    }

    /**
     * Step 2: finds every dictionary word (at least minLength letters) written in a straight line,
     * and where it is: word -> list of places, each place = the cells (row * size + col) that spell it.
     * A word with more than one place is a duplicate.
     *
     * From every cell, read letters in each of the 4 allowed directions. One dictionary lookup per
     * letter tells us both things we need: ceiling(letters) is the first word >= letters, so
     *  - if it doesn't start with letters, no word does: dead end, stop reading this line
     *  - if it equals letters, letters is a word
     * A TreeMap (sorted) keeps the result in the same order on every phone, so the Daily board
     * comes out the same for everyone.
     */
    private Map<String, List<List<Integer>>> findAllPlaces(TreeSet<String> dictionary, int minLength) {
        Map<String, List<List<Integer>>> places = new TreeMap<>();
        StringBuilder letters = new StringBuilder();
        List<Integer> cells = new ArrayList<>();
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                for (int[] dir : DIRECTIONS) {
                    letters.setLength(0);
                    cells.clear();
                    for (int row = r, col = c; row >= 0 && col >= 0 && row < size && col < size;
                         row += dir[0], col += dir[1]) {
                        letters.append(grid[row][col]);
                        cells.add(row * size + col);
                        String word = letters.toString();
                        @SuppressLint({"NewApi", "LocalSuppress"}) String next = dictionary.ceiling(word);
                        if (next == null || !next.startsWith(word)) break;   // dead end, stop early
                        if (next.equals(word) && word.length() >= minLength) {
                            if (!places.containsKey(word)) places.put(word, new ArrayList<>());
                            places.get(word).add(new ArrayList<>(cells));
                        }
                    }
                }
            }
        }
        return places;
    }

    /**
     * Makes every word appear only once on the board, then returns every word on it.
     * Returns null if it can't be fixed (e.g. the duplicate is made only of hidden letters).
     *
     * Each round looks at the whole board once and, for every word found in 2+ places, changes
     * one random (not hidden) letter in an extra place. The new letters can make new words,
     * so repeat until a round finds no duplicates (usually 2-3 rounds).
     */
    private Set<String> removeDuplicates(TreeSet<String> dictionary, int minLength) {
        for (int round = 0; round < MAX_FIX_ROUNDS; round++) {
            Map<String, List<List<Integer>>> places = findAllPlaces(dictionary, minLength);
            boolean changed = false;
            for (List<List<Integer>> wordPlaces : places.values()) {
                if (wordPlaces.size() < 2) continue;
                int cell = changeableCell(wordPlaces);
                if (cell < 0) return null;   // every place is made of hidden letters
                changeLetter(cell);
                changed = true;
            }
            if (!changed) return places.keySet();   // no duplicates left
        }
        return null;
    }

    /**
     * A random cell that may be changed to break one place of a duplicate word, or -1 if none.
     * Takes it from the first place that has a not-hidden cell, so a place made only of
     * hidden letters (the hidden word itself) is the one that is kept.
     */
    private int changeableCell(List<List<Integer>> wordPlaces) {
        for (List<Integer> place : wordPlaces) {
            List<Integer> changeable = new ArrayList<>();
            for (int cell : place) {
                if (!hiddenCell[cell / size][cell % size]) changeable.add(cell);
            }
            if (!changeable.isEmpty()) return changeable.get(random.nextInt(changeable.size()));
        }
        return -1;
    }

    /** Puts a different random letter in cell. */
    private void changeLetter(int cell) {
        String old = grid[cell / size][cell % size];
        do {
            grid[cell / size][cell % size] = randomLetter();
        } while (grid[cell / size][cell % size].equals(old));
    }

    // The only 4 directions words can go ({row step, column step}):
    //   left to right,  top to bottom,  "\" down-right,  "/" up-right
    // Words are never written backwards (right to left, or bottom to top).
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {-1, 1}};

    /** True if one step of (stepRow, stepCol) is one of the 4 allowed directions. */
    public static boolean isAllowedDirection(int stepRow, int stepCol) {
        for (int[] dir : DIRECTIONS) {
            if (dir[0] == stepRow && dir[1] == stepCol) return true;
        }
        return false;
    }

    /**
     * Step 3: builds boards until one has no duplicate words and at least minWords words
     * (gives up after MAX_BOARDS tries). Returns every word on the board: the hidden ones plus
     * any that formed by chance. Each of them appears exactly once.
     */
    public Set<String> generate(TreeSet<String> dictionary, int minLength, int minWords) {
        List<String> wordsToHide = getWordsToHide(dictionary);
        for (int tries = 1; ; tries++) {
            fill(wordsToHide);
            Set<String> words = removeDuplicates(dictionary, minLength);
            if (words != null && words.size() >= minWords) return words;
            if (tries == MAX_BOARDS) {
                // Out of tries: use this board anyway, with whatever words it has
                return words != null ? words : findAllPlaces(dictionary, minLength).keySet();
            }
        }
    }

    /** Dictionary words that can be hidden (HIDDEN_MIN_LENGTH to HIDDEN_MAX_LENGTH letters), worked out once. */
    private static synchronized List<String> getWordsToHide(TreeSet<String> dictionary) {
        if (cachedWordsToHideFrom != dictionary) {
            List<String> words = new ArrayList<>();
            for (String word : dictionary) {
                if (word.length() >= HIDDEN_MIN_LENGTH && word.length() <= HIDDEN_MAX_LENGTH) words.add(word);
            }
            cachedWordsToHide = words;
            cachedWordsToHideFrom = dictionary;
        }
        return cachedWordsToHide;
    }

    /** The cells (row * size + col) that spell word in a straight line, or null if it isn't on the board. */
    public List<Integer> findPath(String word) {
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                for (int[] dir : DIRECTIONS) {
                    List<Integer> path = new ArrayList<>();
                    int row = r, col = c;
                    for (int i = 0; i < word.length(); i++) {
                        if (row < 0 || col < 0 || row >= size || col >= size) break;
                        if (!grid[row][col].equals(String.valueOf(word.charAt(i)))) break;
                        path.add(row * size + col);
                        row += dir[0];
                        col += dir[1];
                    }
                    if (path.size() == word.length()) return path;
                }
            }
        }
        return null;
    }

    /**
     * res/raw/boggle_words.txt (ENABLE words, 3-10 letters, uppercase), loaded the first time only.
     * Slow the first time (~125k words): call it from a background thread.
     */
    public static synchronized TreeSet<String> getDictionary(Context context) {
        if (cachedDictionary != null) return cachedDictionary;
        TreeSet<String> dictionary = new TreeSet<>();
        Utils.readWords(context, R.raw.boggle_words, 1, Integer.MAX_VALUE, dictionary);
        cachedDictionary = dictionary;
        return dictionary;
    }
}
