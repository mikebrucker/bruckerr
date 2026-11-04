package com.mikebrucker.bruckerr;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.DisplayMetrics;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** A custom tab's own icon (Add tab › Custom icon). */
final class TabImage {

    /** 48dp (the page error icon) at xxxhdpi */
    private static final int SIZE = 192;
    /** Draws it 24dp across, like the other icons, at any density */
    private static final int DENSITY = SIZE * DisplayMetrics.DENSITY_DEFAULT / 24;
    private static final String FOLDER = "tab_images";

    private TabImage() {}

    /** Blocking. Upright, fitted into a transparent square (the drawer draws icons square), or null. */
    static Bitmap read(Context context, Uri uri) {
        ContentResolver resolver = context.getContentResolver();
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = resolver.openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            // The largest power-of-two downsample that stays at least SIZE across
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (options.inSampleSize * 2) >= SIZE) {
                options.inSampleSize *= 2;
            }
            Bitmap decoded;
            try (InputStream in = resolver.openInputStream(uri)) {
                decoded = BitmapFactory.decodeStream(in, null, options);
            }
            if (decoded == null) {
                return null;
            }
            Matrix matrix = new Matrix();
            matrix.setRotate(rotation(resolver, uri));
            RectF turned = new RectF(0, 0, decoded.getWidth(), decoded.getHeight());
            matrix.mapRect(turned);
            Matrix fit = new Matrix();
            fit.setRectToRect(turned, new RectF(0, 0, SIZE, SIZE), Matrix.ScaleToFit.CENTER);
            matrix.postConcat(fit);
            Bitmap image = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            new Canvas(image).drawBitmap(decoded, matrix, new Paint(Paint.FILTER_BITMAP_FLAG));
            return image;
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    private static int rotation(ContentResolver resolver, Uri uri) {
        try (InputStream in = resolver.openInputStream(uri)) {
            switch (new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException | IllegalArgumentException e) {
            return 0;
        }
    }

    /** If this fails, the tab falls back to the first Symbol after a restart. */
    static void save(Context context, String key, Bitmap image) {
        File file = file(context, key);
        file.getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(file)) {
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            file.delete();
        }
    }

    static Bitmap load(Context context, String key) {
        return BitmapFactory.decodeFile(file(context, key).getPath());
    }

    static void delete(Context context, String key) {
        file(context, key).delete();
    }

    static Drawable drawable(Context context, Bitmap image) {
        image.setDensity(DENSITY);
        return new BitmapDrawable(context.getResources(), image);
    }

    private static File file(Context context, String key) {
        return new File(new File(context.getFilesDir(), FOLDER), key + ".png");
    }
}
