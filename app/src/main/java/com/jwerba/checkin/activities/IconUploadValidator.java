package com.jwerba.checkin.activities;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.StringRes;

import com.jwerba.checkin.R;

import java.io.IOException;
import java.io.InputStream;

/**
 * Validates an uploaded day-type icon before it's accepted — FR-004:
 * rejected (never auto-cropped) if it isn't roughly square or falls outside
 * a reasonable size range. See specs/005-configurable-day-types/research.md
 * #5. Reads only the image bounds first (inJustDecodeBounds) so a huge file
 * can be rejected without decoding its full pixel data.
 */
public final class IconUploadValidator {

    private IconUploadValidator() {
    }

    public static final class Result {
        @StringRes
        public final int errorMessageRes;
        public final Bitmap bitmap;

        private Result(@StringRes int errorMessageRes, Bitmap bitmap) {
            this.errorMessageRes = errorMessageRes;
            this.bitmap = bitmap;
        }

        static Result error(@StringRes int messageRes) {
            return new Result(messageRes, null);
        }

        static Result success(Bitmap bitmap) {
            return new Result(0, bitmap);
        }
    }

    public static Result validate(Context context, Uri uri, int minDimensionPx, int maxDimensionPx,
                                   long maxBytes, float maxAspectRatio) {
        long sizeBytes = querySizeBytes(context, uri);
        if (sizeBytes > 0 && sizeBytes > maxBytes) {
            return Result.error(R.string.day_type_form_upload_too_large_error);
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return Result.error(R.string.day_type_form_upload_invalid_error);
            }
            BitmapFactory.decodeStream(input, null, bounds);
        } catch (IOException e) {
            return Result.error(R.string.day_type_form_upload_invalid_error);
        }

        int width = bounds.outWidth;
        int height = bounds.outHeight;
        if (width <= 0 || height <= 0) {
            return Result.error(R.string.day_type_form_upload_invalid_error);
        }
        if (width < minDimensionPx || height < minDimensionPx) {
            return Result.error(R.string.day_type_form_upload_too_small_error);
        }
        if (width > maxDimensionPx || height > maxDimensionPx) {
            return Result.error(R.string.day_type_form_upload_too_large_error);
        }
        float ratio = Math.max(width, height) / (float) Math.min(width, height);
        if (ratio > maxAspectRatio) {
            return Result.error(R.string.day_type_form_upload_not_square_error);
        }

        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return Result.error(R.string.day_type_form_upload_invalid_error);
            }
            Bitmap bitmap = BitmapFactory.decodeStream(input);
            if (bitmap == null) {
                return Result.error(R.string.day_type_form_upload_invalid_error);
            }
            return Result.success(bitmap);
        } catch (IOException e) {
            return Result.error(R.string.day_type_form_upload_invalid_error);
        }
    }

    /** @return the file size in bytes, or -1 if the content provider doesn't expose it. */
    private static long querySizeBytes(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    return cursor.getLong(sizeIndex);
                }
            }
        } catch (RuntimeException ignored) {
            // Some content providers don't support this query at all — fall
            // back to skipping the size check rather than blocking upload.
        }
        return -1;
    }
}
