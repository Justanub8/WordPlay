package com.example.baitaplon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.example.baitaplon.network.ApiClient;

import okhttp3.Request;
import okhttp3.Response;

/**
 * Hiện ảnh đại diện vào một ImageView. Chưa đăng nhập hoặc chưa có ảnh thì vẽ hình tròn màu kèm
 * chữ cái đầu của tên. Ảnh tải bằng OkHttp trên luồng nền, thu nhỏ rồi cất trong bộ nhớ đệm.
 */
public final class AvatarLoader {
    private AvatarLoader() {}

    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(24);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** path: đường dẫn tương đối từ máy chủ (có thể null); name: tên để lấy chữ cái đầu. */
    public static void load(Context context, ImageView view, String path, String name) {
        final String url = ApiClient.absoluteUrl(path);
        view.setTag(url);
        view.setImageBitmap(placeholder(context, name));
        if (url == null) return;
        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            Bitmap bitmap = download(app, url);
            if (bitmap == null) return;
            CACHE.put(url, bitmap);
            // Chỉ gán nếu view vẫn đang chờ đúng ảnh này (view có thể đã được tái dùng)
            MAIN.post(() -> {
                if (url.equals(view.getTag())) view.setImageBitmap(bitmap);
            });
        }).start();
    }

    /** Tải ảnh và thu nhỏ còn tối đa khoảng 256px mỗi chiều; trả về null nếu lỗi. */
    private static Bitmap download(Context context, String url) {
        try (Response response = ApiClient.http(context).newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) return null;
            byte[] data = response.body().bytes();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = Math.max(1, Math.max(bounds.outWidth, bounds.outHeight) / 256);
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Exception e) {
            return null;
        }
    }

    /** Hình tròn màu cố định theo tên, chữ cái đầu ở giữa ("?" khi chưa đăng nhập). */
    private static Bitmap placeholder(Context context, String name) {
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
        return bitmap;
    }
}
