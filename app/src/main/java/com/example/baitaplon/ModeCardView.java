package com.example.baitaplon;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;

/**
 * Thẻ chọn chế độ chơi dùng chung cho các màn hình Wordle, Scramble và Boggle:
 * ô chữ cái màu, tiêu đề, mô tả và mũi tên "›". Khai báo trong XML bằng các thuộc tính
 * modeColor, modeContainerColor, modeLetter, modeTitle, modeSubtitle.
 */
public class ModeCardView extends MaterialCardView {

    private CharSequence description;   // mô tả khai báo trong XML

    public ModeCardView(Context context) {
        this(context, null);
    }

    public ModeCardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setClickable(true);
        setFocusable(true);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mode_card_height));
        setRadius(getResources().getDimension(R.dimen.mode_card_corner_radius));
        setCardElevation(getResources().getDimension(R.dimen.elevation_level0));
        setStrokeWidth(0);

        LayoutInflater.from(context).inflate(R.layout.view_mode_card, this, true);
        TextView letter = findViewById(R.id.mode_letter);
        TextView arrow = findViewById(R.id.mode_arrow);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.ModeCardView);
        try {
            int color = a.getColor(R.styleable.ModeCardView_modeColor, 0);
            setCardBackgroundColor(a.getColor(R.styleable.ModeCardView_modeContainerColor, 0));
            letter.setBackgroundTintList(ColorStateList.valueOf(color));
            arrow.setTextColor(color);
            letter.setText(a.getString(R.styleable.ModeCardView_modeLetter));
            ((TextView) findViewById(R.id.mode_title)).setText(a.getString(R.styleable.ModeCardView_modeTitle));
            description = a.getString(R.styleable.ModeCardView_modeSubtitle);
            ((TextView) findViewById(R.id.mode_subtitle)).setText(description);
        } finally {
            a.recycle();
        }
    }

    /** Đổi mô tả của thẻ. */
    public void setDescription(CharSequence text) {
        description = text;
        setStat(null);
    }

    /** Thêm một dòng thống kê dưới mô tả (tổng điểm, chuỗi thắng); null thì chỉ còn mô tả. */
    public void setStat(@Nullable String stat) {
        ((TextView) findViewById(R.id.mode_subtitle)).setText(stat == null ? description : description + "\n" + stat);
    }
}
