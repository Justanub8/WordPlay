package com.example.baitaplon;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * View vẽ bảng Boggle và cho người chơi kéo tay qua các chữ cái.
 * Xử lý chạm: vị trí ngón tay (x, y) được đổi thành ô bằng col = x / cellSize, row = y /
 * cellSize. Từ phải nằm trên một đường thẳng, nên khi kéo thì vùng chọn là mọi ô từ ô đầu tiên
 * đến ô dưới ngón tay (trái sang phải, trên xuống dưới, chéo "\" xuống phải hoặc chéo "/" lên
 * phải), được tô màu "đang chọn". Khi nhấc tay, từ được gửi cho Listener.
 */
public class BoggleGridView extends View {

    /** Nơi nhận sự kiện từ bảng (màn hình chơi cài đặt interface này). */
    public interface Listener {
        /** Được gọi trong lúc kéo, với các chữ cái đã chọn đến lúc đó. */
        void onSelectionChanged(String word);

        /**
         * Được gọi khi nhấc tay. path là số thứ tự các ô (row * size + col) theo thứ tự
         * đã kéo.
         */
        void onWordSelected(String word, List<Integer> path);
    }

    private BoggleBoard board;
    private int size;
    private float cellSize;
    private Listener listener;
    private boolean locked = true;   // không nhận chạm khi đang tải hoặc đã hết ván

    private final List<Integer> path = new ArrayList<>();   // các ô ngón tay đang kéo qua
    private int[] cellBackground;    // màu nền của từng ô
    private int[] cellText;          // màu chữ của từng ô

    private final int normalBackground;
    private final int normalText;
    private final int selectedBackground;
    private final int selectedText;

    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * Tạo view từ file layout: lấy màu theo giao diện và chuẩn bị các bút vẽ (ô, chữ, đường
     * kéo).
     */
    public BoggleGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        normalBackground = context.getColor(R.color.md_surface_container_highest);
        normalText = context.getColor(R.color.md_on_surface);
        selectedBackground = context.getColor(R.color.md_primary);
        selectedText = context.getColor(R.color.md_on_primary);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setColor(selectedBackground);
        linePaint.setAlpha(110);
    }

    /** Đặt nơi nhận sự kiện chọn từ. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Hiện một bảng mới, mọi ô đều ở màu bình thường. */
    public void setBoard(BoggleBoard board) {
        this.board = board;
        this.size = board.getSize();
        cellBackground = new int[size * size];
        cellText = new int[size * size];
        Arrays.fill(cellBackground, normalBackground);
        Arrays.fill(cellText, normalText);
        path.clear();
        invalidate();
    }

    /** Tô màu nền và màu chữ cho một ô, ví dụ khi ô thuộc một từ đã tìm được. */
    public void setCellColor(int cell, int background, int text) {
        cellBackground[cell] = background;
        cellText[cell] = text;
        invalidate();
    }

    /**
     * Khóa hoặc mở khóa bảng. Khi khóa (đang tải hoặc đã hết ván), bảng không nhận chạm và
     * bỏ vùng đang chọn.
     */
    public void setLocked(boolean locked) {
        this.locked = locked;
        if (locked) path.clear();
        invalidate();
    }

    /** Luôn là hình vuông: chiều cao bằng chiều rộng. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, width);
    }

    // ===================== Vẽ =====================

    /** Vẽ bảng theo 3 lớp chồng lên nhau như vẽ tranh: 1. nền các ô -> 2. đường nối kéo tay -> 3. chữ cái. */
    @Override
    protected void onDraw(Canvas canvas) {
        if (board == null) return;
        // Tính kích thước 1 ô vuông, khe hở và độ bo góc tỉ lệ theo kích thước màn hình
        cellSize = getWidth() / (float) size;
        float gap = cellSize * 0.06f;
        float corner = cellSize * 0.2f;

        // Lớp 1 (dưới cùng): Vẽ nền 100 ô bo góc; ô nào đang bị ngón tay kéo qua thì tô màu nổi bật
        for (int cell = 0; cell < size * size; cell++) {
            int row = cell / size;                  // đổi số ô (0..99) sang hàng (0..9)
            int col = cell % size;                  // đổi số ô (0..99) sang cột (0..9)
            cellPaint.setColor(path.contains(cell) ? selectedBackground : cellBackground[cell]);
            canvas.drawRoundRect(col * cellSize + gap, row * cellSize + gap,
                    (col + 1) * cellSize - gap, (row + 1) * cellSize - gap, corner, corner, cellPaint);
        }

        // Lớp 2 (ở giữa): Nếu đang kéo qua từ 2 ô trở lên -> vẽ đường thẳng mờ nối tâm các ô trong path
        if (path.size() > 1) {
            Path line = new Path();
            for (int i = 0; i < path.size(); i++) {
                float x = centerX(path.get(i));
                float y = centerY(path.get(i));
                if (i == 0) line.moveTo(x, y);      // đặt bút ở tâm ô đầu tiên
                else line.lineTo(x, y);             // kẻ thẳng tới tâm các ô tiếp theo
            }
            linePaint.setStrokeWidth(cellSize * 0.25f);
            canvas.drawPath(line, linePaint);
        }

        // Lớp 3 (trên cùng): Viết 100 chữ cái lên sau cùng để đường nối không che mất chữ
        for (int cell = 0; cell < size * size; cell++) {
            String letter = board.getCell(cell / size, cell % size);
            textPaint.setTextSize(cellSize * 0.55f);
            textPaint.setColor(path.contains(cell) ? selectedText : cellText[cell]);
            // Công thức căn chữ chuẩn giữa ô theo chiều dọc
            float baseline = centerY(cell) - (textPaint.descent() + textPaint.ascent()) / 2;
            canvas.drawText(letter, centerX(cell), baseline, textPaint);
        }
    }

    /** Tọa độ x của tâm ô cell. */
    private float centerX(int cell) {
        return (cell % size + 0.5f) * cellSize;
    }

    /** Tọa độ y của tâm ô cell. */
    private float centerY(int cell) {
        return (cell / size + 0.5f) * cellSize;
    }

    // ===================== Chạm =====================

    /**
     * Xử lý chạm: đặt tay xuống thì bắt đầu chọn, kéo thì chọn các ô theo đường thẳng, nhấc
     * tay thì gửi từ cho Listener, bị hủy thì bỏ vùng chọn.
     */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (board == null || locked) return false;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN: {
                // Không cho ScrollView của màn hình cướp thao tác kéo
                // Gọi getParent().requestDisallowInterceptTouchEvent(true) để NestedScrollView không cướp thao tác kéo dọc;
                // lưu ô đầu tiên vào path
                getParent().requestDisallowInterceptTouchEvent(true);
                path.clear();
                int cell = cellAt(event.getX(), event.getY(), true);
                if (cell >= 0) path.add(cell);
                selectionChanged();
                return true;
            }
            // chỉ nhận ô khi ngón tay cách tâm ô <= 0.4 * cellSize (tránh kéo chéo bị dính nhầm ô bên cạnh);
             // selectLineTo(cell) ép vùng chọn thành đường thẳng theo đúng 4 hướng cho phép
            case MotionEvent.ACTION_MOVE: {
                int cell = cellAt(event.getX(), event.getY(), false);
                if (cell >= 0 && selectLineTo(cell)) selectionChanged();
                return true;
            }
            // Gửi từ và path sang BoggleGamePlay qua listener.onWordSelected(...).
            case MotionEvent.ACTION_UP: {
                if (!path.isEmpty() && listener != null) {
                    listener.onWordSelected(currentWord(), new ArrayList<>(path));
                }
                path.clear();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                path.clear();
                selectionChanged();
                return true;
        }
        return false;
    }

    /**
     * Đổi điểm chạm thành số thứ tự ô (row * size + col), hoặc -1 nếu không nằm trên ô nào.
     * Khi đang kéo chỉ tính phần giữa của ô, để kéo chéo không vô tình chọn các ô bên cạnh
     * góc.
     */
    private int cellAt(float x, float y, boolean anywhereInCell) {
        if (x < 0 || y < 0) return -1;
        // Đổi tọa độ pixel (x, y) sang chỉ số cột và hàng
        int col = (int) (x / cellSize);
        int row = (int) (y / cellSize);
        if (row >= size || col >= size) return -1;

        int cell = row * size + col;                // đánh số 100 ô từ 0..99
        if (!anywhereInCell) {
            // Lúc đang kéo: tính khoảng cách từ ngón tay tới tâm ô, xa hơn 40% cạnh ô thì bỏ qua (tránh dính góc)
            float distance = (float) Math.hypot(x - centerX(cell), y - centerY(cell));
            if (distance > cellSize * 0.4f) return -1;
        }
        return cell;
    }

    /**
     * Chọn mọi ô từ ô đầu tiên đến ô cell nếu chúng nằm trên một đường thẳng theo hướng cho
     * phép (trái sang phải, trên xuống dưới, chéo "\" xuống phải hoặc chéo "/" lên phải).
     * Nếu ngón tay lệch khỏi đường thì giữ vùng chọn cũ; kéo ngược về phía ô đầu thì từ ngắn
     * lại. Trả về true nếu vùng chọn thay đổi.
     */
    private boolean selectLineTo(int cell) {
        if (path.isEmpty()) {
            path.add(cell);
            return true;
        }
        int start = path.get(0);                    // luôn lấy ô đầu tiên làm gốc
        if (cell == path.get(path.size() - 1)) return false;   // ngón tay vẫn ở ô cũ -> không cần vẽ lại

        // Kiểm tra từ ô gốc đến ô hiện tại có thẳng hàng ngang, dọc, hoặc chéo 45 độ không
        int rowDiff = cell / size - start / size;
        int colDiff = cell % size - start % size;
        boolean straight = rowDiff == 0 || colDiff == 0 || Math.abs(rowDiff) == Math.abs(colDiff);
        if (!straight) return false;

        // Tính vector bước đi (-1, 0, +1) và kiểm tra có nằm trong 4 hướng cho phép không (cấm kéo ngược)
        int stepRow = Integer.signum(rowDiff);
        int stepCol = Integer.signum(colDiff);
        if (!BoggleBoard.isAllowedDirection(stepRow, stepCol)) return false;
        int steps = Math.max(Math.abs(rowDiff), Math.abs(colDiff));

        // Điền lại toàn bộ danh sách các ô nằm liên tiếp từ start đến cell
        path.clear();
        for (int i = 0; i <= steps; i++) {
            path.add(start + i * (stepRow * size + stepCol));
        }
        return true;
    }

    /** Ghép các chữ cái của những ô đang chọn thành một từ. */
    private String currentWord() {
        StringBuilder word = new StringBuilder();
        for (int cell : path) word.append(board.getCell(cell / size, cell % size));
        return word.toString();
    }

    /** Vẽ lại bảng và báo cho Listener biết từ đang chọn đã thay đổi. */
    private void selectionChanged() {
        invalidate();
        if (listener != null) listener.onSelectionChanged(currentWord());
    }
}
