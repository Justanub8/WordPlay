package com.example.baitaplon;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;

import java.util.Random;

/**
 * Trò chơi Ô chữ mini 5x5. Bấm một ô để chọn, bấm lại ô đó (hoặc bấm vào dòng gợi ý) để đổi
 * giữa hàng ngang và hàng dọc, gõ chữ bằng bàn phím trên màn hình. Có nút Kiểm tra, Gợi ý một
 * chữ và Ô chữ mới. Ô chữ Hằng ngày được chọn theo ngày; "New puzzle" chọn ô chữ khác.
 */
public class CrosswordMainScreen extends AppCompatActivity {
    private static final int N = 5;
    private static final String[] KEY_ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    private CrosswordPuzzles.Puzzle puzzle;
    private int puzzleIndex;

    private final TextView[][] cells = new TextView[N][N];
    private final char[][] entries = new char[N][N];   // 0 = trống
    private final boolean[][] wrong = new boolean[N][N];
    private final int[][] numbers = new int[N][N];     // số thứ tự ở góc ô (0 = không có)

    private int selRow, selCol;
    private boolean acrossDir = true;
    private boolean solved;

    private TextView statusText, clueText, messageText;

    // ===================== Khởi tạo =====================

    /** Chạy khi mở màn hình: dựng bàn phím, nút bấm, rồi bắt đầu ô chữ hôm nay hoặc khôi phục ván cũ. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_crossword_main_screen);
        KeyboardAvoiding.apply(findViewById(R.id.main));

        statusText = findViewById(R.id.crossword_status);
        clueText = findViewById(R.id.crossword_clue);
        messageText = findViewById(R.id.crossword_message);

        buildKeyboard();
        clueText.setOnClickListener(v -> toggleDirection());
        findViewById(R.id.btn_crossword_check).setOnClickListener(v -> check());
        findViewById(R.id.btn_crossword_reveal).setOnClickListener(v -> reveal());
        findViewById(R.id.btn_crossword_new).setOnClickListener(v -> {
            int next;
            do {
                next = new Random().nextInt(CrosswordPuzzles.ALL.length);
            } while (next == puzzleIndex && CrosswordPuzzles.ALL.length > 1);
            startPuzzle(next, null);
        });

        if (savedInstanceState != null) {
            startPuzzle(savedInstanceState.getInt("puzzle"), savedInstanceState.getStringArray("entries"));
            selRow = savedInstanceState.getInt("selRow");
            selCol = savedInstanceState.getInt("selCol");
            acrossDir = savedInstanceState.getBoolean("across");
            refresh();
        } else {
            startPuzzle((int) (Utils.getToday() % CrosswordPuzzles.ALL.length), null);
        }
    }

    /** Lưu ô chữ đang chơi và các chữ đã điền trước khi màn hình bị tạo lại (ví dụ khi xoay). */
    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        String[] rows = new String[N];
        for (int r = 0; r < N; r++) {
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < N; c++) sb.append(entries[r][c] == 0 ? '.' : entries[r][c]);
            rows[r] = sb.toString();
        }
        out.putInt("puzzle", puzzleIndex);
        out.putStringArray("entries", rows);
        out.putInt("selRow", selRow);
        out.putInt("selCol", selCol);
        out.putBoolean("across", acrossDir);
    }

    /** Dựng bàn phím chữ cái trên màn hình, kèm nút xóa lùi. */
    private void buildKeyboard() {
        LinearLayout keyboard = findViewById(R.id.crossword_keyboard);
        for (int i = 0; i < KEY_ROWS.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (char ch : KEY_ROWS[i].toCharArray()) {
                row.addView(makeKey(String.valueOf(ch), v -> typeLetter(ch)));
            }
            if (i == KEY_ROWS.length - 1) row.addView(makeKey("⌫", v -> backspace()));
            keyboard.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    private MaterialButton makeKey(String label, View.OnClickListener onClick) {
        MaterialButton key = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        key.setText(label);
        key.setTextSize(15);
        key.setAllCaps(false);
        key.setInsetTop(0);
        key.setInsetBottom(0);
        key.setPadding(0, 0, 0, 0);
        key.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Utils.dp(this, 46), 1f);
        lp.setMargins(Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2), Utils.dp(this, 2));
        key.setLayoutParams(lp);
        return key;
    }

    // ===================== Bắt đầu ván =====================

    /** Bắt đầu ô chữ số index, điền sẵn các chữ trong saved (nếu có, '.' là ô trống). */
    private void startPuzzle(int index, String[] saved) {
        puzzleIndex = index;
        puzzle = CrosswordPuzzles.ALL[index];
        solved = false;
        acrossDir = true;
        selRow = 0;
        selCol = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                entries[r][c] = 0;
                wrong[r][c] = false;
                if (saved != null && saved[r].charAt(c) != '.') entries[r][c] = saved[r].charAt(c);
            }
        }
        computeNumbers();
        buildGrid();
        Utils.showMessage(messageText, "Tap a square, then type", R.color.md_on_surface_variant);
        refresh();
    }

    /** Đánh số các ô bắt đầu một từ ngang hoặc dọc, theo thứ tự từ trên xuống, trái sang phải. */
    private void computeNumbers() {
        int n = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                numbers[r][c] = 0;
                if (!open(r, c)) continue;
                boolean startsAcross = (c == 0 || !open(r, c - 1)) && c + 1 < N && open(r, c + 1);
                boolean startsDown = (r == 0 || !open(r - 1, c)) && r + 1 < N && open(r + 1, c);
                if (startsAcross || startsDown) numbers[r][c] = ++n;
            }
        }
    }

    private boolean open(int r, int c) {
        return puzzle.solution(r, c) != '#';
    }

    /** Dựng lại lưới ô chữ trong GridLayout. */
    private void buildGrid() {
        GridLayout grid = findViewById(R.id.crossword_grid);
        grid.removeAllViews();
        int size = Utils.dp(this, 56);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                TextView cell = new TextView(this);
                cell.setGravity(Gravity.CENTER);
                cell.setTextSize(24);
                cell.setTypeface(Typeface.DEFAULT_BOLD);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(r), GridLayout.spec(c));
                lp.width = size;
                lp.height = size;
                lp.setMargins(1, 1, 1, 1);
                cell.setLayoutParams(lp);
                final int row = r, col = c;
                if (open(r, c)) cell.setOnClickListener(v -> onCellTapped(row, col));
                cells[r][c] = cell;
                grid.addView(cell);
            }
        }
    }

    // ===================== Chọn ô và gõ chữ =====================

    /** Các ô của từ chứa (r, c) theo hướng ngang/dọc, hoặc null nếu ô đó không thuộc từ nào theo hướng đó. */
    private int[][] wordCells(int r, int c, boolean across) {
        int[][] cellsOfWord = new int[N][];
        if (across && r % 2 == 0) {
            for (int i = 0; i < N; i++) cellsOfWord[i] = new int[]{r, i};
            return cellsOfWord;
        }
        if (!across && c % 2 == 0) {
            for (int i = 0; i < N; i++) cellsOfWord[i] = new int[]{i, c};
            return cellsOfWord;
        }
        return null;
    }

    /** Bấm vào một ô: chọn ô đó; bấm lại ô đang chọn thì đổi hướng. */
    private void onCellTapped(int r, int c) {
        if (r == selRow && c == selCol) {
            toggleDirection();
            return;
        }
        selRow = r;
        selCol = c;
        if (wordCells(r, c, acrossDir) == null) acrossDir = !acrossDir;
        refresh();
    }

    /** Đổi giữa hàng ngang và hàng dọc nếu ô hiện tại thuộc từ ở cả hai hướng. */
    private void toggleDirection() {
        if (wordCells(selRow, selCol, !acrossDir) != null) acrossDir = !acrossDir;
        refresh();
    }

    /** Điền một chữ vào ô đang chọn rồi chuyển sang ô trống kế tiếp trong từ. */
    private void typeLetter(char ch) {
        if (solved) return;
        entries[selRow][selCol] = ch;
        wrong[selRow][selCol] = false;
        Utils.showMessage(messageText, "", R.color.md_on_background);
        moveInWord(1);
        refresh();
        if (isFull() && matchesSolution()) win();
    }

    /** Xóa chữ ở ô đang chọn; nếu ô đã trống thì lùi một ô rồi xóa. */
    private void backspace() {
        if (solved) return;
        if (entries[selRow][selCol] == 0) moveInWord(-1);
        entries[selRow][selCol] = 0;
        wrong[selRow][selCol] = false;
        refresh();
    }

    /** Di chuyển ô chọn một bước trong từ hiện tại (không ra ngoài từ). */
    private void moveInWord(int step) {
        int[][] word = wordCells(selRow, selCol, acrossDir);
        if (word == null) return;
        for (int i = 0; i < N; i++) {
            if (word[i][0] == selRow && word[i][1] == selCol) {
                int next = i + step;
                if (next >= 0 && next < N && open(word[next][0], word[next][1])) {
                    selRow = word[next][0];
                    selCol = word[next][1];
                }
                return;
            }
        }
    }

    // ===================== Kiểm tra / gợi ý / thắng =====================

    private boolean isFull() {
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (open(r, c) && entries[r][c] == 0) return false;
        return true;
    }

    private boolean matchesSolution() {
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (open(r, c) && entries[r][c] != puzzle.solution(r, c)) return false;
        return true;
    }

    /** Đánh dấu đỏ những ô đã điền sai. */
    private void check() {
        if (solved) return;
        int bad = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                wrong[r][c] = open(r, c) && entries[r][c] != 0 && entries[r][c] != puzzle.solution(r, c);
                if (wrong[r][c]) bad++;
            }
        }
        if (bad == 0) {
            Utils.showMessage(messageText, isFull() ? "" : "No mistakes so far", R.color.success);
        } else {
            Utils.showMessage(messageText, bad + (bad == 1 ? " square is wrong" : " squares are wrong"), R.color.md_error);
            if (AppSettings.vibrationOn(this)) {
                findViewById(R.id.main).performHapticFeedback(HapticFeedbackConstants.REJECT);
            }
        }
        refresh();
    }

    /** Điền đúng chữ cho ô đang chọn. */
    private void reveal() {
        if (solved) return;
        entries[selRow][selCol] = puzzle.solution(selRow, selCol);
        wrong[selRow][selCol] = false;
        refresh();
        if (isFull() && matchesSolution()) win();
    }

    private void win() {
        solved = true;
        Utils.showMessage(messageText, "Solved! 🎉", R.color.success);
        refresh();
    }

    // ===================== Hiển thị =====================

    /** Vẽ lại các ô, dòng gợi ý và dòng trạng thái. */
    private void refresh() {
        int[][] word = wordCells(selRow, selCol, acrossDir);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                TextView cell = cells[r][c];
                if (!open(r, c)) {
                    cell.setBackground(rect(getColor(R.color.md_on_surface)));
                    cell.setText("");
                    continue;
                }
                boolean selected = r == selRow && c == selCol;
                boolean inWord = false;
                if (word != null) for (int[] w : word) if (w[0] == r && w[1] == c) inWord = true;
                int bg = selected ? R.color.md_primary_container
                        : inWord ? R.color.md_surface_container_highest : R.color.tile_background;
                GradientDrawable d = rect(getColor(bg));
                d.setStroke(Utils.dp(this, selected ? 2 : 1),
                        getColor(selected ? R.color.md_primary : R.color.tile_border_empty));
                cell.setBackground(d);
                cell.setTextColor(getColor(wrong[r][c] ? R.color.md_error
                        : solved ? R.color.success : R.color.tile_text));
                String letter = entries[r][c] == 0 ? "" : String.valueOf(entries[r][c]);
                cell.setText(numbers[r][c] > 0 ? numberedText(numbers[r][c], letter) : letter);
            }
        }
        clueText.setText(currentClue());

        int filled = 0, total = 0;
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                if (open(r, c)) {
                    total++;
                    if (entries[r][c] != 0) filled++;
                }
        statusText.setText("Mini · " + filled + " / " + total + " filled");
    }

    private GradientDrawable rect(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        return d;
    }

    /** Chữ trong ô kèm số thứ tự nhỏ phía trước (số nhỏ ở dạng chỉ số trên). */
    private CharSequence numberedText(int number, String letter) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        String num = String.valueOf(number);
        sb.append(num);
        sb.setSpan(new android.text.style.RelativeSizeSpan(0.4f), 0, num.length(), 0);
        sb.setSpan(new android.text.style.SuperscriptSpan(), 0, num.length(), 0);
        sb.append(letter.isEmpty() ? " " : letter);
        return sb;
    }

    /** Gợi ý của từ đang chọn, ví dụ "1 Across: Keen and enthusiastic". */
    private String currentClue() {
        int[][] word = wordCells(selRow, selCol, acrossDir);
        if (word == null) return "";
        int start = numbers[word[0][0]][word[0][1]];
        if (acrossDir) {
            return start + " Across: " + puzzle.acrossClues[selRow / 2];
        }
        return start + " Down: " + puzzle.downClues[selCol / 2];
    }
}
