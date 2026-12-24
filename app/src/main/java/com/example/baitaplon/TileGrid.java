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
     * SUDOKU:
     * Tạo 81 TextView. Ô nào mở đầu khối 3×3 (index > 0 && index % 3 == 0) thì đặt lề trái/trên dày 3dp,
     * các ô khác 1dp. Vì bọc ngoài là MaterialCardView màu xám đậm, các khe hở này tự tạo thành viền mảnh 1dp và viền khối
     */
    public TextView[][] build(int rows, int cols, @StyleRes int style, int gap, int block, int blockGap) {
        // Lưu lại thông số khoảng cách để lát nữa hàm resize() tính kích thước ô cho chuẩn
        this.gap = gap;
        this.block = block;
        this.blockGap = blockGap;

        // Xóa sạch các ô cũ (khi bấm chơi ván mới) và đặt lại số hàng x cột
        removeAllViews();
        setRowCount(rows);
        setColumnCount(cols);
        cells = new TextView[rows][cols];

        // Tạo từng ô TextView và chừa khe hở: đầu mỗi khối 3x3 (cột 3, 6 và hàng 3, 6) chừa khe dày hơn
        // để lộ màu nền tối của MaterialCardView bọc ngoài -> tự tạo thành đường kẻ đậm chia khối 3x3!
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                TextView cell = new TextView(getContext(), null, 0, style);
                LayoutParams lp = new LayoutParams(spec(r), spec(c));
                lp.setMargins(startsBlock(c) ? blockGap : gap, startsBlock(r) ? blockGap : gap, gap, gap);
                cells[r][c] = cell;
                addView(cell, lp);
            }
        }
        // Co giãn các ô cho vừa khít màn hình ngay sau khi dựng xong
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
        // Lắng nghe mỗi khi khung bao quanh đổi kích thước (lúc mới vẽ xong hoặc khi xoay màn hình)
        area.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (b - t != oldB - oldT || r - l != oldR - oldL) v.post(this::resize);
        });
        resize();
    }

    /** Trả về true nếu chỉ số hàng/cột này là ô mở đầu một khối mới (ví dụ cột 3, 6 ở Sudoku). */
    private boolean startsBlock(int index) {
        return block > 0 && index > 0 && index % block == 0;
    }

    /** Tính tổng bề dày của tất cả các khe hở theo một chiều có count ô. */
    private int margins(int count) {
        int total = 2 * gap * count;
        for (int i = 0; i < count; i++) if (startsBlock(i)) total += blockGap - gap;
        return total;
    }

    /** Tính kích thước cạnh ô vuông sao cho cả lưới vừa khít 1 màn hình (lấy theo chiều hẹp hơn). */
    private void resize() {
        // Nếu khung chứa chưa đo xong kích thước hoặc chưa tạo ô nào thì bỏ qua
        if (area == null || area.getWidth() == 0 || cells.length == 0) return;
        int rows = cells.length, cols = cells[0].length;
        int padding = 2 * getResources().getDimensionPixelSize(R.dimen.space_sm);

        // Lấy phần không gian trống trừ đi lề và khe hở rồi chia cho số hàng/cột, chọn giá trị nhỏ hơn để không bị tràn
        int size = Math.min((area.getWidth() - padding - margins(cols)) / cols,
                (area.getHeight() - padding - margins(rows)) / rows);
        size = Math.max(1, Math.min(size, maxCell));

        // Áp dụng chiều rộng = chiều cao = size và cỡ chữ tỉ lệ theo size cho mọi ô
        for (TextView[] line : cells) {
            for (TextView cell : line) {
                ViewGroup.LayoutParams lp = cell.getLayoutParams();
                if (lp.width == size) continue;     // kích thước không đổi thì khỏi cập nhật lại
                lp.width = size;
                lp.height = size;
                cell.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * textRatio);
                cell.setLayoutParams(lp);
            }
        }
    }
}
