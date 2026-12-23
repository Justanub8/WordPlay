package com.example.baitaplon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.widget.ImageView;

/** Hiện hình tròn màu kèm chữ cái đầu của tên người chơi vào một ImageView. */
public final class LetterIcon {
    private LetterIcon() {}

    /** Màu cố định theo tên; hiện "?" khi chưa đăng nhập. */
    public static void show(Context context, ImageView view, String name) {
        int size = Utils.dp(context, 96);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean guest = name == null || name.isEmpty();
        int[] palette = {0xFF5B4BDB, 0xFFC8435A, 0xFF00796B, 0xFFE08A00, 0xFF3B7DD8};
        paint.setColor(guest ? 0xFF787680 : palette[Math.abs(name.toLowerCase().hashCode()) % palette.length]);
        canvas.drawRect(0, 0, size, size, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(size * 0.5f);
        String letter = guest ? "?" : name.substring(0, 1).toUpperCase();
        canvas.drawText(letter, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2f, paint);
        view.setImageBitmap(bitmap);
    }
}
