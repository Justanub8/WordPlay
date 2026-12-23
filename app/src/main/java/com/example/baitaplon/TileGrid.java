package com.example.baitaplon;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;

/**
 * Lưới ô chữ hàng x cột dùng chung cho Wordle và Sudoku: tạo ô theo một style, chừa khoảng cách
 * (có thể dày hơn giữa các khối) và tự co ô cho vừa vùng chứa. Màu và chữ do màn hình chơi lo.
 */
public class TileGrid extends GridLayout {

    private TextView[][] cells = new TextView[0][0];
    private int gap, block, blockGap;
    private int maxCell = Integer.MAX_VALUE;
    private float textRatio;
    private View area;

    public TileGrid(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    /**
     * Tạo lại lưới.
     *
     * @param gap      lề quanh mỗi ô (px)
     * @param block    cứ block ô thì thành một khối; 0 nếu không chia khối
     * @param blockGap lề trái / trên của ô mở đầu một khối (px)
     * @return các ô theo [hàng][cột]
     */
    public TextView[][] build(int rows, int cols, @StyleRes int style, int gap, int block, int blockGap) {
        this.gap = gap;
        this.block = block;
        this.blockGap = blockGap;
        removeAllViews();
        setRowCount(rows);
        setColumnCount(cols);
        cells = new TextView[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                TextView cell = new TextView(getContext(), null, 0, style);
                LayoutParams lp = new LayoutParams(spec(r), spec(c));
                lp.setMargins(startsBlock(c) ? blockGap : gap, startsBlock(r) ? blockGap : gap, gap, gap);
                cells[r][c] = cell;
                addView(cell, lp);
            }
        }
        resize();
        return cells;
    }

    /**
     * Giữ ô vừa khít vùng chứa bảng, kể cả khi vùng đó đổi kích thước.
     *
     * @param area      view bao quanh bảng (đã trừ lề trong space_sm của thẻ)
     * @param maxCell   cỡ ô lớn nhất (px)
     * @param textRatio cỡ chữ so với cạnh ô
     */
    public void fitInto(View area, int maxCell, float textRatio) {
        this.area = area;
        this.maxCell = maxCell;
        this.textRatio = textRatio;
        area.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (b - t != oldB - oldT || r - l != oldR - oldL) v.post(this::resize);
        });
        resize();
    }

    private boolean startsBlock(int index) {
        return block > 0 && index > 0 && index % block == 0;
    }

    /** Tổng lề theo một chiều có count ô. */
    private int margins(int count) {
        int total = 2 * gap * count;
        for (int i = 0; i < count; i++) if (startsBlock(i)) total += blockGap - gap;
        return total;
    }

    /** Cỡ ô theo chiều hẹp hơn của vùng chứa bảng. */
    private void resize() {
        if (area == null || area.getWidth() == 0 || cells.length == 0) return;
        int rows = cells.length, cols = cells[0].length;
        int padding = 2 * getResources().getDimensionPixelSize(R.dimen.space_sm);
        int size = Math.min((area.getWidth() - padding - margins(cols)) / cols,
                (area.getHeight() - padding - margins(rows)) / rows);
        size = Math.max(1, Math.min(size, maxCell));
        for (TextView[] line : cells) {
            for (TextView cell : line) {
                ViewGroup.LayoutParams lp = cell.getLayoutParams();
                if (lp.width == size) continue;
                lp.width = size;
                lp.height = size;
                cell.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * textRatio);
                cell.setLayoutParams(lp);
            }
        }
    }
}
