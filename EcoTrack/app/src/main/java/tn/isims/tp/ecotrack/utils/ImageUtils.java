package tn.isims.tp.ecotrack.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class ImageUtils {

    /** Compresse et redimensionne une image (max 1280px) pour un upload léger. */
    public static File compressImage(Context ctx, Uri source, String fileName) throws Exception {
        InputStream in = ctx.getContentResolver().openInputStream(source);
        Bitmap bmp = BitmapFactory.decodeStream(in);
        if (in != null) in.close();

        // Rotation EXIF
        try (InputStream exifIn = ctx.getContentResolver().openInputStream(source)) {
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                int deg = 0;
                if (orientation == ExifInterface.ORIENTATION_ROTATE_90) deg = 90;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) deg = 180;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) deg = 270;
                if (deg != 0) {
                    Matrix m = new Matrix();
                    m.postRotate(deg);
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                }
            }
        }

        // Redimensionnement
        int maxDim = 1280;
        if (bmp.getWidth() > maxDim || bmp.getHeight() > maxDim) {
            float scale = Math.min((float) maxDim / bmp.getWidth(), (float) maxDim / bmp.getHeight());
            bmp = Bitmap.createScaledBitmap(bmp, (int) (bmp.getWidth() * scale),
                    (int) (bmp.getHeight() * scale), true);
        }

        File outFile = new File(ctx.getCacheDir(), fileName);
        try (OutputStream out = new FileOutputStream(outFile)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
        }
        return outFile;
    }
}
