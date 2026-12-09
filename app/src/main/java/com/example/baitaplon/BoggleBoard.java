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
 * Tạo một bảng chữ Boggle ngẫu nhiên và tìm tất cả các từ có trên bảng.
 * 1. fill(): giấu một số từ thật (5-8 chữ cái) theo đường thẳng, giống trò tìm chữ, rồi điền các
 * ô còn lại bằng chữ ngẫu nhiên (chữ phổ biến xuất hiện nhiều hơn).
 * 2. findAllPlaces(): từ mỗi ô, đọc theo đường thẳng ở 4 hướng cho phép; dừng ngay khi không còn
 * từ nào trong từ điển bắt đầu bằng các chữ đã đọc. removeDuplicates(): đổi chữ ngẫu nhiên cho
 * đến khi mỗi từ chỉ xuất hiện một lần.
 * 3. generate(): lặp lại bước 1 và 2 cho đến khi bảng có đủ từ.
 * Cùng một seed luôn cho cùng một bảng (dùng cho ván Hằng ngày và khi xoay màn hình). Ô được
 * đánh số row * size + col.
 */
public class BoggleBoard {

    // Mỗi chữ xuất hiện nhiều hay ít tùy theo độ phổ biến trong tiếng Anh, để bảng có chữ dễ ghép từ
    private static final String LETTER_BAG =
            "EEEEEEEEEEEE" + "AAAAAAAAA" + "IIIIIIIII" + "OOOOOOOO"
            + "NNNNNN" + "RRRRRR" + "TTTTTT" + "LLLL" + "SSSS" + "UUUU" + "DDDD"
            + "GGG" + "BB" + "CC" + "MM" + "PP" + "FF" + "HH" + "VV" + "WW" + "YY"
            + "K" + "J" + "X" + "Q" + "Z";

    // Số từ thật giấu trong mỗi bảng và độ dài của chúng, để luôn có từ dài để tìm (chế độ Khó cần từ 5 chữ trở lên)
    private static final int HIDDEN_WORDS = 15;
    private static final int HIDDEN_MIN_LENGTH = 5;
    private static final int HIDDEN_MAX_LENGTH = 8;

    // Giới hạn an toàn, để seed xui xẻo cũng không lặp mãi
    private static final int MAX_FIX_ROUNDS = 200;   // số vòng removeDuplicates tối đa cho mỗi bảng
    private static final int MAX_BOARDS = 50;        // số bảng generate() thử tạo trước khi bỏ cuộc

    private static TreeSet<String> cachedDictionary;   // từ điển, chỉ đọc một lần và dùng chung cho mọi ván
    private static List<String> cachedWordsToHide;      // các từ có thể giấu, lấy từ từ điển cachedWordsToHideFrom
    private static TreeSet<String> cachedWordsToHideFrom;

    private final int size;
    private final String[][] grid;   // mỗi ô chứa một chữ cái (Q và U là hai ô riêng)
    private final boolean[][] hiddenCell;   // true nếu ô thuộc một từ giấu (không bao giờ bị đổi chữ)
    private final Random random;

    /**
     * Tạo bảng size x size với bộ sinh số ngẫu nhiên theo seed. Lúc đầu bảng chỉ có chữ ngẫu
     * nhiên; gọi generate() để tạo bảng chơi thật.
     */
    public BoggleBoard(int size, long seed) {
        this.size = size;
        this.grid = new String[size][size];
        this.hiddenCell = new boolean[size][size];
        this.random = new Random(seed);
        fill(new ArrayList<>());   // chỉ có chữ ngẫu nhiên cho đến khi gọi generate()
    }

    /** Trả về kích thước bảng (số hàng = số cột). */
    public int getSize() {
        return size;
    }

    /** Trả về chữ cái ở ô (row, col). */
    public String getCell(int row, int col) {
        return grid[row][col];
    }

    /**
     * Bước 1: xóa bảng, giấu tối đa HIDDEN_WORDS từ thật theo đường thẳng (các từ được cắt
     * nhau nếu chữ ở chỗ cắt giống nhau), rồi điền chữ ngẫu nhiên vào các ô còn trống.
     */
    private void fill(List<String> wordsToHide) {
        for (String[] row : grid) Arrays.fill(row, null);
        for (boolean[] row : hiddenCell) Arrays.fill(row, false);

        Set<String> hidden = new TreeSet<>();   // để không giấu một từ hai lần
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

    /**
     * Lấy một chữ cái ngẫu nhiên từ LETTER_BAG, nên chữ phổ biến (E, A, I...) ra nhiều hơn
     * chữ hiếm (Q, Z...).
     */
    private String randomLetter() {
        return String.valueOf(LETTER_BAG.charAt(random.nextInt(LETTER_BAG.length())));
    }

    /**
     * Kiểm tra có viết được word bắt đầu từ ô (row, col) theo hướng dir không: không được ra
     * ngoài bảng và chỉ được đè lên ô trống hoặc ô có cùng chữ.
     */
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
     * Bước 2: tìm mọi từ trong từ điển (ít nhất minLength chữ) nằm theo đường thẳng trên
     * bảng, kèm vị trí của nó: từ -> danh sách các vị trí, mỗi vị trí là danh sách ô tạo nên
     * từ đó. Từ có từ 2 vị trí trở lên là từ bị trùng.
     * Mỗi chữ cái chỉ cần tra từ điển một lần: ceiling(letters) là từ đầu tiên >= letters,
     * nên nếu nó không bắt đầu bằng letters thì không có từ nào bắt đầu như vậy (dừng đọc
     * hướng này), còn nếu nó bằng letters thì letters là một từ.
     * Dùng TreeMap (có sắp xếp) để thứ tự kết quả giống nhau trên mọi điện thoại, nhờ đó
     * bảng Hằng ngày giống nhau cho tất cả mọi người.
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
                        if (next == null || !next.startsWith(word)) break;   // không còn từ nào bắt đầu như vậy, dừng sớm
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
     * Làm cho mỗi từ chỉ xuất hiện đúng một lần trên bảng, rồi trả về tất cả các từ trên
     * bảng. Trả về null nếu không sửa được (ví dụ từ bị trùng được tạo hoàn toàn từ các ô
     * của từ giấu).
     * Mỗi vòng đọc toàn bộ bảng một lần, và với mỗi từ có từ 2 vị trí trở lên thì đổi một
     * chữ ngẫu nhiên (không thuộc từ giấu) ở một vị trí thừa. Chữ mới có thể tạo ra từ mới,
     * nên lặp lại cho đến khi không còn từ trùng (thường 2-3 vòng).
     */
    private Set<String> removeDuplicates(TreeSet<String> dictionary, int minLength) {
        for (int round = 0; round < MAX_FIX_ROUNDS; round++) {
            Map<String, List<List<Integer>>> places = findAllPlaces(dictionary, minLength);
            boolean changed = false;
            for (List<List<Integer>> wordPlaces : places.values()) {
                if (wordPlaces.size() < 2) continue;
                int cell = changeableCell(wordPlaces);
                if (cell < 0) return null;   // mọi vị trí đều là ô của từ giấu, không sửa được
                changeLetter(cell);
                changed = true;
            }
            if (!changed) return places.keySet();   // không còn từ trùng
        }
        return null;
    }

    /**
     * Chọn ngẫu nhiên một ô có thể đổi chữ để phá một vị trí của từ bị trùng, hoặc trả về -1
     * nếu không có. Ô được lấy từ vị trí đầu tiên có ô không thuộc từ giấu, nên vị trí chỉ
     * gồm các ô của từ giấu (chính là từ giấu) sẽ được giữ lại.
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

    /** Đặt vào ô cell một chữ ngẫu nhiên khác với chữ hiện tại. */
    private void changeLetter(int cell) {
        String old = grid[cell / size][cell % size];
        do {
            grid[cell / size][cell % size] = randomLetter();
        } while (grid[cell / size][cell % size].equals(old));
    }

    // 4 hướng duy nhất mà từ được viết ({bước hàng, bước cột}):
    //   trái sang phải,  trên xuống dưới,  "\" chéo xuống phải,  "/" chéo lên phải
    // Từ không bao giờ được viết ngược (phải sang trái, hoặc dưới lên trên).
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {-1, 1}};

    /**
     * Kiểm tra một bước đi (stepRow, stepCol) có phải là một trong 4 hướng cho phép không:
     * trái sang phải, trên xuống dưới, chéo xuống phải và chéo lên phải. Từ không bao giờ
     * được viết ngược.
     */
    public static boolean isAllowedDirection(int stepRow, int stepCol) {
        for (int[] dir : DIRECTIONS) {
            if (dir[0] == stepRow && dir[1] == stepCol) return true;
        }
        return false;
    }

    /**
     * Bước 3: tạo bảng nhiều lần cho đến khi có một bảng không có từ trùng và có ít nhất
     * minWords từ (bỏ cuộc sau MAX_BOARDS lần thử và dùng bảng cuối cùng). Trả về tất cả các
     * từ trên bảng: các từ giấu và các từ tình cờ xuất hiện, mỗi từ đúng một lần.
     */
    public Set<String> generate(TreeSet<String> dictionary, int minLength, int minWords) {
        List<String> wordsToHide = getWordsToHide(dictionary);
        for (int tries = 1; ; tries++) {
            fill(wordsToHide);
            Set<String> words = removeDuplicates(dictionary, minLength);
            if (words != null && words.size() >= minWords) return words;
            if (tries == MAX_BOARDS) {
                // Hết lượt thử: vẫn dùng bảng này với những từ nó đang có
                return words != null ? words : findAllPlaces(dictionary, minLength).keySet();
            }
        }
    }

    /**
     * Trả về danh sách các từ trong từ điển có thể dùng làm từ giấu (từ HIDDEN_MIN_LENGTH
     * đến HIDDEN_MAX_LENGTH chữ). Chỉ tính một lần rồi dùng lại cho các ván sau.
     */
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

    /**
     * Tìm các ô (row * size + col) tạo nên word theo một đường thẳng trên bảng; trả về null
     * nếu từ không có trên bảng. Dùng để tô màu lại các từ đã tìm được khi mở lại ván.
     */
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
     * Đọc từ điển (khoảng 125 nghìn từ tiếng Anh, chữ in hoa) từ res/raw/boggle_words.txt,
     * chỉ đọc lần đầu rồi dùng lại. Lần đầu chạy chậm nên phải gọi trên luồng nền.
     */
    public static synchronized TreeSet<String> getDictionary(Context context) {
        if (cachedDictionary != null) return cachedDictionary;
        TreeSet<String> dictionary = new TreeSet<>();
        Utils.readWords(context, R.raw.boggle_words, 1, Integer.MAX_VALUE, dictionary);
        cachedDictionary = dictionary;
        return dictionary;
    }
}
