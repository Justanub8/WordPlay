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
 * từ nào trong từ điển bắt đầu bằng các chữ đã đọc. removeExtraWords(): đổi chữ ngẫu nhiên cho
 * đến khi trên bảng chỉ còn các từ giấu, mỗi từ đúng một lần (tối đa MAX_WORDS từ).
 * 3. generate(): lặp lại bước 1 và 2 cho đến khi bảng hợp lệ.
 * Cùng một seed luôn cho cùng một bảng (dùng cho ván Hằng ngày và khi xoay màn hình). Ô được
 * đánh số row * size + col.
 */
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

    /**
     * Tạo bảng size x size với bộ sinh số ngẫu nhiên theo seed. Lúc đầu bảng chỉ có chữ ngẫu
     * nhiên; gọi generate() để tạo bảng chơi thật.
     */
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

    /**
     * Bước 1: xóa bảng, giấu tối đa count từ thật theo đường thẳng (các từ được cắt nhau nếu
     * chữ ở chỗ cắt giống nhau), rồi điền chữ ngẫu nhiên vào các ô còn trống.
     */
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

    /**
     * Phá mọi từ không phải từ giấu, và làm cho mỗi từ giấu chỉ xuất hiện đúng một lần, rồi
     * trả về tất cả các từ còn lại trên bảng. Trả về null nếu không sửa được (ví dụ một từ
     * thừa nằm hoàn toàn trên các ô của từ giấu).
     * Mỗi vòng đọc toàn bộ bảng một lần: với từ thừa thì đổi một chữ (không thuộc từ giấu) ở
     * mọi vị trí của nó; với từ giấu xuất hiện từ 2 chỗ thì đổi một chữ ở một chỗ thừa. Chữ
     * mới có thể tạo ra từ mới nên lặp lại cho đến khi không còn từ thừa. Sau
     * CONSONANT_ONLY_AFTER_ROUND vòng chỉ dùng phụ âm để chắc chắn dừng được.
     */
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

    /**
     * Chọn ngẫu nhiên một ô có thể đổi chữ để phá một vị trí của từ giấu bị trùng, hoặc trả
     * về -1 nếu không có. Ô được lấy từ vị trí đầu tiên có ô không thuộc từ giấu, nên vị trí
     * chỉ gồm các ô của từ giấu (chính là từ giấu) sẽ được giữ lại.
     */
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

    /**
     * Đặt vào ô cell một chữ ngẫu nhiên khác với chữ hiện tại; nếu consonantOnly thì chỉ chọn
     * phụ âm.
     */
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
     * Bước 3: tạo bảng nhiều lần cho đến khi có một bảng chỉ chứa các từ giấu (không quá
     * MAX_WORDS từ) và có ít nhất minWords từ. Nếu sau MAX_BOARDS lần vẫn chưa được thì giấu
     * ít từ hơn (không giấu từ nào thì luôn sửa được). Trả về tất cả các từ trên bảng, mỗi từ
     * đúng một lần; bảng không bao giờ có quá MAX_WORDS từ.
     */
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

    /**
     * Trả về danh sách các từ trong từ điển có thể dùng làm từ giấu: dài từ HIDDEN_MIN_LENGTH
     * đến HIDDEN_MAX_LENGTH chữ và không chứa từ nào khác (dài ít nhất minLength) trong chính
     * nó, vì từ con nằm trên các ô của từ giấu sẽ không phá được. Chỉ tính một lần cho mỗi
     * minLength rồi dùng lại.
     */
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
