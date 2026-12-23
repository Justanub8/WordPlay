package com.example.baitaplon;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import java.util.function.Consumer;

/**
 * Bàn phím QWERTY trên màn hình, dùng chung cho Wordle và Scramble: hàng cuối có thêm ENTER và phím xóa
 * (giữ phím xóa để xóa cả từ). Màu từng phím do màn chơi đặt.
 */
public final class QwertyKeyboard {

    private static final String[] KEY_ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    private final TextView[] keys = new TextView[26];

    /** Dựng bàn phím vào container (LinearLayout dọc). */
    public QwertyKeyboard(LinearLayout container, Consumer<Character> onLetter, Runnable onEnter,
                          Runnable onDelete, Runnable onClear) {
        Context context = container.getContext();
        int rowGap = context.getResources().getDimensionPixelSize(R.dimen.key_row_gap);
        for (int r = 0; r < KEY_ROWS.length; r++) {
            LinearLayout row = new LinearLayout(context);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowParams.topMargin = rowGap;
            row.setLayoutParams(rowParams);

            if (r == 1) row.addView(spacer(context, 0.5f));
            if (r == 2) row.addView(key(context, "ENTER", 1.5f, true, v -> onEnter.run()));
            for (char letter : KEY_ROWS[r].toCharArray()) {
                TextView key = key(context, String.valueOf(letter), 1f, false, v -> onLetter.accept(letter));
                keys[letter - 'A'] = key;
                row.addView(key);
            }
            if (r == 1) row.addView(spacer(context, 0.5f));
            if (r == 2) {
                TextView delete = key(context, "⌫", 1.5f, true, v -> onDelete.run());
                delete.setOnLongClickListener(v -> {
                    onClear.run();
                    return true;
                });
                row.addView(delete);
            }
            container.addView(row);
        }
    }

    /** Đưa phím chữ letter về bình thường. */
    public void reset(char letter) {
        paint(letter, R.color.key_background, R.color.key_text, 1f);
    }

    /** Tô phím chữ letter bằng màu colorRes (chữ trắng). */
    public void highlight(char letter, int colorRes) {
        paint(letter, colorRes, R.color.tile_text_on_state, 1f);
    }

    /** Làm mờ phím chữ letter; phím vẫn bấm được. */
    public void dim(char letter) {
        paint(letter, R.color.key_background, R.color.key_text, 0.35f);
    }

    /** Bật / tắt phím chữ letter; phím tắt thì mờ đi và không bấm được. */
    public void setAvailable(char letter, boolean available) {
        TextView key = keys[letter - 'A'];
        key.setEnabled(available);
        key.setAlpha(available ? 1f : 0.35f);
    }

    private void paint(char letter, int backgroundRes, int textRes, float alpha) {
        TextView key = keys[letter - 'A'];
        ((GradientDrawable) key.getBackground().mutate()).setColor(key.getContext().getColor(backgroundRes));
        key.setTextColor(key.getContext().getColor(textRes));
        key.setAlpha(alpha);
    }

    private static Space spacer(Context context, float weight) {
        Space space = new Space(context);
        space.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return space;
    }

    private static TextView key(Context context, String label, float weight, boolean action,
                                View.OnClickListener onClick) {
        int gap = context.getResources().getDimensionPixelSize(R.dimen.key_gap) / 2;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, context.getResources().getDimensionPixelSize(R.dimen.key_height), weight);
        params.setMargins(gap, 0, gap, 0);

        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getColor(action ? R.color.key_action_background : R.color.key_background));
        background.setCornerRadius(context.getResources().getDimension(R.dimen.key_corner));

        TypedValue ripple = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);

        TextView key = new TextView(context);
        key.setLayoutParams(params);
        key.setBackground(background);
        key.setForeground(context.getDrawable(ripple.resourceId));
        key.setText(label);
        key.setGravity(Gravity.CENTER);
        key.setTextColor(context.getColor(action ? R.color.key_action_text : R.color.key_text));
        key.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.getResources().getDimension(
                label.equals("ENTER") ? R.dimen.text_key_action : R.dimen.text_key));
        key.setTypeface(key.getTypeface(), Typeface.BOLD);
        key.setOnClickListener(onClick);
        return key;
    }
}
