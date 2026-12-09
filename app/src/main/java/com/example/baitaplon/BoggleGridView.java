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
 * Draws the Boggle board and lets the player drag a line across letters.
 *
 * Touch handling: the finger position (x, y) is converted to a cell with
 *     col = x / cellSize,  row = y / cellSize
 * Words must be in a straight line, so while dragging the selection is every cell from
 * the first cell to the cell under the finger (left to right, top to bottom, or diagonal
 * "\" down-right / "/" up-right), drawn in the
 * "selected" color.
 * When the finger is lifted, the word is sent to the Listener.
 */
public class BoggleGridView extends View {

    public interface Listener {
        /** Called while dragging, with the letters chosen so far. */
        void onSelectionChanged(String word);

        /** Called when the finger is lifted. path = cell numbers (row * size + col) in order. */
        void onWordSelected(String word, List<Integer> path);
    }

    private BoggleBoard board;
    private int size;
    private float cellSize;
    private Listener listener;
    private boolean locked = true;   // no touches while loading or after the game ends

    private final List<Integer> path = new ArrayList<>();   // cells being dragged over right now
    private int[] cellBackground;    // color of each cell
    private int[] cellText;          // text color of each cell

    private final int normalBackground;
    private final int normalText;
    private final int selectedBackground;
    private final int selectedText;

    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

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

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Shows a new board with every cell in the normal color. */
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

    /** Colors one cell, e.g. when it is part of a found word. */
    public void setCellColor(int cell, int background, int text) {
        cellBackground[cell] = background;
        cellText[cell] = text;
        invalidate();
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
        if (locked) path.clear();
        invalidate();
    }

    /** Always square: as tall as it is wide. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, width);
    }

    // ===================== Drawing =====================

    @Override
    protected void onDraw(Canvas canvas) {
        if (board == null) return;
        cellSize = getWidth() / (float) size;
        float gap = cellSize * 0.06f;
        float corner = cellSize * 0.2f;

        // 1. Cell backgrounds
        for (int cell = 0; cell < size * size; cell++) {
            int row = cell / size;
            int col = cell % size;
            cellPaint.setColor(path.contains(cell) ? selectedBackground : cellBackground[cell]);
            canvas.drawRoundRect(col * cellSize + gap, row * cellSize + gap,
                    (col + 1) * cellSize - gap, (row + 1) * cellSize - gap, corner, corner, cellPaint);
        }

        // 2. The line the finger is drawing
        if (path.size() > 1) {
            Path line = new Path();
            for (int i = 0; i < path.size(); i++) {
                float x = centerX(path.get(i));
                float y = centerY(path.get(i));
                if (i == 0) line.moveTo(x, y);
                else line.lineTo(x, y);
            }
            linePaint.setStrokeWidth(cellSize * 0.25f);
            canvas.drawPath(line, linePaint);
        }

        // 3. Letters
        for (int cell = 0; cell < size * size; cell++) {
            String letter = board.getCell(cell / size, cell % size);
            textPaint.setTextSize(cellSize * 0.55f);
            textPaint.setColor(path.contains(cell) ? selectedText : cellText[cell]);
            // Moves the text down so it is centered vertically in the cell
            float baseline = centerY(cell) - (textPaint.descent() + textPaint.ascent()) / 2;
            canvas.drawText(letter, centerX(cell), baseline, textPaint);
        }
    }

    private float centerX(int cell) {
        return (cell % size + 0.5f) * cellSize;
    }

    private float centerY(int cell) {
        return (cell / size + 0.5f) * cellSize;
    }

    // ===================== Touch =====================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (board == null || locked) return false;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN: {
                // Stop the screen's scroll view from stealing the drag
                getParent().requestDisallowInterceptTouchEvent(true);
                path.clear();
                int cell = cellAt(event.getX(), event.getY(), true);
                if (cell >= 0) path.add(cell);
                selectionChanged();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int cell = cellAt(event.getX(), event.getY(), false);
                if (cell >= 0 && selectLineTo(cell)) selectionChanged();
                return true;
            }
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
     * Converts a touch point to a cell number (row * size + col), or -1 if it is not on a cell.
     * While moving, only the middle of a cell counts, so moving diagonally doesn't
     * accidentally pick up the cells beside the corner.
     */
    private int cellAt(float x, float y, boolean anywhereInCell) {
        if (x < 0 || y < 0) return -1;
        int col = (int) (x / cellSize);
        int row = (int) (y / cellSize);
        if (row >= size || col >= size) return -1;

        int cell = row * size + col;
        if (!anywhereInCell) {
            float distance = (float) Math.hypot(x - centerX(cell), y - centerY(cell));
            if (distance > cellSize * 0.4f) return -1;
        }
        return cell;
    }

    /**
     * Words can only go left to right, top to bottom, "\" down-right or "/" up-right.
     * Selects every cell from the first cell to this one, if they are on one line.
     * If the finger is off the line, the current selection is kept.
     * Moving the finger back towards the start makes the word shorter.
     */
    private boolean selectLineTo(int cell) {
        if (path.isEmpty()) {
            path.add(cell);
            return true;
        }
        int start = path.get(0);
        if (cell == path.get(path.size() - 1)) return false;   // nothing changed

        int rowDiff = cell / size - start / size;
        int colDiff = cell % size - start % size;
        boolean straight = rowDiff == 0 || colDiff == 0 || Math.abs(rowDiff) == Math.abs(colDiff);
        if (!straight) return false;

        // One step along the line: -1, 0 or +1 for row and column
        int stepRow = Integer.signum(rowDiff);
        int stepCol = Integer.signum(colDiff);
        if (!BoggleBoard.isAllowedDirection(stepRow, stepCol)) return false;   // e.g. right to left
        int steps = Math.max(Math.abs(rowDiff), Math.abs(colDiff));

        path.clear();
        for (int i = 0; i <= steps; i++) {
            path.add(start + i * (stepRow * size + stepCol));
        }
        return true;
    }

    private String currentWord() {
        StringBuilder word = new StringBuilder();
        for (int cell : path) word.append(board.getCell(cell / size, cell % size));
        return word.toString();
    }

    private void selectionChanged() {
        invalidate();
        if (listener != null) listener.onSelectionChanged(currentWord());
    }
}
