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

/** Sinh bảng chữ Boggle 10x10 (giấu tối đa 10 từ thật, phá hết từ thừa) theo seed cố định. */
public class BoggleBoard {

    // Mỗi chữ xuất hiện nhiều hay ít tùy theo độ phổ biến trong tiếng Anh, để bảng có chữ dễ ghép từ
    static final String LETTER_BAG =   // package-private: Scramble cũng dùng để chọn chữ ngẫu nhiên
            "EEEEEEEEEEEE" + "AAAAAAAAA" + "IIIIIIIII" + "OOOOOOOO"
            + "NNNNNN" + "RRRRRR" + "TTTTTT" + "LLLL" + "SSSS" + "UUUU" + "DDDD"
            + "GGG" + "BB" + "CC" + "MM" + "PP" + "FF" + "HH" + "VV" + "WW" + "YY"
            + "K" + "J" + "X" + "Q" + "Z";

    // Số từ tối đa trên mỗi bảng. Bảng chỉ có các từ giấu (tối đa MAX_WORDS từ), mọi từ khác bị phá.
    public static final int MAX_WORDS = 10;

    // Số từ thật giấu trong mỗi bảng và độ dài của chúng, để luôn có từ dài để tìm (chế độ Khó cần từ 5 chữ trở lên)
    private static final int HIDDEN_WORDS = MAX_WORDS;
    private static final int HIDDEN_MIN_LENGTH = 5;
    private static final int HIDDEN_MAX_LENGTH = 8;

    // Chữ dùng để phá từ thừa khi sửa mãi chưa xong: không có nguyên âm nên khó tạo ra từ mới
    private static final String CONSONANTS = "BCDFGHJKLMNPQRSTVWXZ";
    private static final int CONSONANT_ONLY_AFTER_ROUND = 10;

    // Giới hạn an toàn, để seed xui xẻo cũng không lặp mãi
    private static final int MAX_FIX_ROUNDS = 200;   // số vòng removeExtraWords tối đa cho mỗi bảng
    private static final int MAX_BOARDS = 50;        // số bảng generate() thử tạo trước khi bỏ cuộc

    private static TreeSet<String> cachedDictionary;   // từ điển, chỉ đọc một lần và dùng chung cho mọi ván
    private static List<String> cachedWordsToHide;      // các từ có thể giấu, lấy từ từ điển cachedWordsToHideFrom
    private static TreeSet<String> cachedWordsToHideFrom;
    private static int cachedWordsToHideMinLength;

    private final int size;
    private final String[][] grid;   // mỗi ô chứa một chữ cái (Q và U là hai ô riêng)
    private final boolean[][] hiddenCell;   // true nếu ô thuộc một từ giấu (không bao giờ bị đổi chữ)
    private final Set<String> hiddenWords = new TreeSet<>();   // các từ đã giấu trên bảng
    private final Random random;

    /** Tạo bảng size x size theo seed (chỉ có chữ ngẫu nhiên cho đến khi gọi generate()). */
    public BoggleBoard(int size, long seed) {
        this.size = size;
        this.grid = new String[size][size];
        this.hiddenCell = new boolean[size][size];
        this.random = new Random(seed);
        fill(new ArrayList<>(), 0);   // chỉ có chữ ngẫu nhiên cho đến khi gọi generate()
    }

    /** Trả về kích thước bảng (số hàng = số cột). */
    public int getSize() {
        return size;
    }

    /** Trả về chữ cái ở ô (row, col). */
    public String getCell(int row, int col) {
        return grid[row][col];
    }

    /** Bước 1: Xóa bảng, giấu tối đa count từ thật theo đường thẳng rồi rải chữ ngẫu nhiên vào ô trống. */
    private void fill(List<String> wordsToHide, int count) {
        // Xóa trắng toàn bộ bảng và bỏ đánh dấu các ô VIP (hiddenCell) trước khi giấu từ mới
        for (String[] row : grid) Arrays.fill(row, null);
        for (boolean[] row : hiddenCell) Arrays.fill(row, false);

        Set<String> hidden = hiddenWords;   // để không giấu một từ hai lần
        hidden.clear();
        // Thử tối đa 500 lần để đặt đủ count (10) từ thật vào bảng theo 1 trong 4 hướng cho phép
        for (int tries = 0; tries < 500 && hidden.size() < count && !wordsToHide.isEmpty(); tries++) {
            String word = wordsToHide.get(random.nextInt(wordsToHide.size()));
            int[] dir = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
            int row = random.nextInt(size);
            int col = random.nextInt(size);
            if (!hidden.contains(word) && fits(word, row, col, dir)) {
                // Đặt từng chữ cái của từ lên bảng và đánh dấu ô đó là ô VIP (hiddenCell = true -> cấm sửa)
                for (int i = 0; i < word.length(); i++) {
                    int r = row + i * dir[0];
                    int c = col + i * dir[1];
                    grid[r][c] = String.valueOf(word.charAt(i));
                    hiddenCell[r][c] = true; // Đánh dấu mọi ô của 10 từ này (ô VIP cấm sửa)
                }
                hidden.add(word);
            }
        }

        // Lấp đầy tất cả các ô còn trống bằng chữ cái ngẫu nhiên bốc từ LETTER_BAG
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (grid[r][c] == null) grid[r][c] = randomLetter();
            }
        }
    }

    /** Lấy ngẫu nhiên 1 chữ cái từ LETTER_BAG (chữ phổ biến dễ ra hơn chữ hiếm). */
    private String randomLetter() {
        return String.valueOf(LETTER_BAG.charAt(random.nextInt(LETTER_BAG.length())));
    }

    /** Kiểm tra có đặt được word từ (row, col) theo hướng dir mà không tràn biên hay đè khác chữ không. */
    private boolean fits(String word, int row, int col, int[] dir) {
        for (int i = 0; i < word.length(); i++) {
            int r = row + i * dir[0];
            int c = col + i * dir[1];
            if (r < 0 || c < 0 || r >= size || c >= size) return false;
            if (grid[r][c] != null && !grid[r][c].equals(String.valueOf(word.charAt(i)))) return false;
        }
        return true;
    }

    /** Bước 2: Quét toàn bảng theo 4 hướng tìm mọi từ hợp lệ và vị trí của chúng (dùng ceiling() cắt nhánh sớm). */
    private Map<String, List<List<Integer>>> findAllPlaces(TreeSet<String> dictionary, int minLength) {
        // Dùng TreeMap (tự sắp xếp A->Z) để thứ tự duyệt giống hệt nhau trên mọi máy (quan trọng cho Daily)
        Map<String, List<List<Integer>>> places = new TreeMap<>();
        StringBuilder letters = new StringBuilder();
        List<Integer> cells = new ArrayList<>();

        // Đứng ở từng ô (r, c), đọc thẳng theo từng hướng trong 4 hướng cho phép
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                for (int[] dir : DIRECTIONS) {
                    letters.setLength(0);
                    cells.clear();
                    for (int row = r, col = c; row >= 0 && col >= 0 && row < size && col < size;
                         row += dir[0], col += dir[1]) {
                        letters.append(grid[row][col]);
                        cells.add(row * size + col);    // lưu ô dưới dạng 1 số nguyên: row * 10 + col
                        String word = letters.toString();

                        // Mẹo giống tra cuốn từ điển giấy: tìm từ gần nhất đứng sau hoặc bằng 'word'
                        // Nếu từ đó không bắt đầu bằng 'word' -> chắc chắn không có từ nào có đầu này -> dừng sớm!
                        @SuppressLint({"NewApi", "LocalSuppress"}) String next = dictionary.ceiling(word);
                        if (next == null || !next.startsWith(word)) break;

                        // Nếu khớp đúng từ trong từ điển và đủ độ dài tối thiểu -> ghi nhận vị trí của từ này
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

    /** Bước 2b: Phá mọi từ thừa và từ giấu bị lặp (sau vòng 10 chỉ dùng phụ âm); trả null nếu không sửa được. */
    private Set<String> removeExtraWords(TreeSet<String> dictionary, int minLength) {
        // Lặp tối đa 200 vòng để đập bỏ hết từ thừa (vì đổi 1 chữ có thể vô tình đẻ ra từ thừa khác)
        for (int round = 0; round < MAX_FIX_ROUNDS; round++) {
            // Từ vòng 10 trở đi chỉ thay bằng PHỤ ÂM (bỏ A, E, I, O, U, Y) để không tạo thêm từ tiếng Anh mới
            boolean consonantOnly = round >= CONSONANT_ONLY_AFTER_ROUND;
            Map<String, List<List<Integer>>> places = findAllPlaces(dictionary, minLength);
            boolean changed = false;

            for (Map.Entry<String, List<List<Integer>>> entry : places.entrySet()) {
                List<List<Integer>> wordPlaces = entry.getValue();
                if (hiddenWords.contains(entry.getKey())) {
                    // Nếu là từ giấu và chỉ xuất hiện đúng 1 chỗ -> giữ nguyên!
                    if (wordPlaces.size() < 2) continue;
                    // Từ giấu lỡ xuất hiện >= 2 chỗ -> tìm 1 ô không phải ô VIP ở bản sao thừa để đổi chữ
                    int cell = changeableCell(wordPlaces);
                    if (cell < 0) return null;   // mọi vị trí đều là ô VIP -> không sửa được, tạo bảng khác
                    changeLetter(cell, consonantOnly);
                    changed = true;
                } else {
                    // Từ thừa vô tình sinh ra -> đập bỏ bằng cách đổi 1 ô không phải ô VIP ở mọi chỗ nó xuất hiện
                    for (List<Integer> place : wordPlaces) {
                        int cell = changeableCellIn(place);
                        if (cell < 0) return null;   // từ thừa nằm trọn trên ô VIP -> không phá được, tạo bảng khác
                        changeLetter(cell, consonantOnly);
                        changed = true;
                    }
                }
            }
            if (!changed) return places.keySet();   // cả bảng không còn từ thừa nào -> xong!
        }
        return null;                                // quá 200 vòng chưa xong -> bỏ bảng này
    }

    /** Chọn ngẫu nhiên 1 ô không phải ô VIP để phá bản sao thừa của từ giấu (-1 nếu không có). */
    private int changeableCell(List<List<Integer>> wordPlaces) {
        for (List<Integer> place : wordPlaces) {
            int cell = changeableCellIn(place);
            if (cell >= 0) return cell;
        }
        return -1;
    }

    /** Chọn ngẫu nhiên một ô không thuộc từ giấu trong place, hoặc trả về -1 nếu không có. */
    private int changeableCellIn(List<Integer> place) {
        List<Integer> changeable = new ArrayList<>();
        for (int cell : place) {
            if (!hiddenCell[cell / size][cell % size]) changeable.add(cell);
        }
        return changeable.isEmpty() ? -1 : changeable.get(random.nextInt(changeable.size()));
    }

    /** Đổi chữ ở ô cell sang chữ khác (nếu consonantOnly = true thì chỉ chọn phụ âm). */
    private void changeLetter(int cell, boolean consonantOnly) {
        String old = grid[cell / size][cell % size];
        String letter;
        do {
            letter = consonantOnly
                    ? String.valueOf(CONSONANTS.charAt(random.nextInt(CONSONANTS.length())))
                    : randomLetter();
        } while (letter.equals(old));
        grid[cell / size][cell % size] = letter;
    }

    // 4 hướng duy nhất mà từ được viết ({bước hàng, bước cột}):
    //   trái sang phải,  trên xuống dưới,  "\" chéo xuống phải,  "/" chéo lên phải
    // Từ không bao giờ được viết ngược (phải sang trái, hoặc dưới lên trên).
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {-1, 1}};

    /** Kiểm tra hướng kéo (stepRow, stepCol) có thuộc 4 hướng cho phép không (cấm kéo ngược). */
    public static boolean isAllowedDirection(int stepRow, int stepCol) {
        for (int[] dir : DIRECTIONS) {
            if (dir[0] == stepRow && dir[1] == stepCol) return true;
        }
        return false;
    }

    /** Bước 3: Lặp bước 1 & 2 cho đến khi tạo được bảng sạch từ thừa có từ minWords đến 10 từ. */
    public Set<String> generate(TreeSet<String> dictionary, int minLength, int minWords) {
        List<String> wordsToHide = getWordsToHide(dictionary, minLength);
        for (int tries = 1; tries <= MAX_BOARDS; tries++) {
            fill(wordsToHide, HIDDEN_WORDS);
            Set<String> words = removeExtraWords(dictionary, minLength);
            if (words != null && words.size() >= minWords && words.size() <= MAX_WORDS) return words;
        }
        for (int count = HIDDEN_WORDS / 2; count >= 0; count--) {
            fill(wordsToHide, count);
            Set<String> words = removeExtraWords(dictionary, minLength);
            if (words != null && words.size() <= MAX_WORDS) return words;
        }
        return new TreeSet<>();   // gần như không bao giờ xảy ra
    }

    /** Lọc và cache danh sách từ 5-8 chữ không chứa từ con bên trong để dùng làm từ giấu. */
    private static synchronized List<String> getWordsToHide(TreeSet<String> dictionary, int minLength) {
        if (cachedWordsToHideFrom != dictionary || cachedWordsToHideMinLength != minLength) {
            List<String> words = new ArrayList<>();
            for (String word : dictionary) {
                if (word.length() >= HIDDEN_MIN_LENGTH && word.length() <= HIDDEN_MAX_LENGTH
                        && !hasInnerWord(word, dictionary, minLength)) {
                    words.add(word);
                }
            }
            cachedWordsToHide = words;
            cachedWordsToHideFrom = dictionary;
            cachedWordsToHideMinLength = minLength;
        }
        return cachedWordsToHide;
    }

    /** True nếu word chứa một từ khác trong từ điển (dài ít nhất minLength) nằm liền nhau trong nó. */
    private static boolean hasInnerWord(String word, TreeSet<String> dictionary, int minLength) {
        int n = word.length();
        for (int i = 0; i < n; i++) {
            for (int j = i + minLength; j <= n; j++) {
                if (i == 0 && j == n) continue;   // chính từ đó
                if (dictionary.contains(word.substring(i, j))) return true;
            }
        }
        return false;
    }

    /** Tìm danh sách ô tạo nên word trên bảng (dùng để tô màu lại khi mở lại ván Daily/xoay máy). */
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

    /** Đọc từ điển 125k từ từ boggle_words.txt (cache lại để chỉ đọc 1 lần; cần gọi trên luồng nền). */
    public static synchronized TreeSet<String> getDictionary(Context context) {
        if (cachedDictionary != null) return cachedDictionary;
        TreeSet<String> dictionary = new TreeSet<>();
        Utils.readWords(context, R.raw.boggle_words, 1, Integer.MAX_VALUE, dictionary);
        cachedDictionary = dictionary;
        return dictionary;
    }
}
