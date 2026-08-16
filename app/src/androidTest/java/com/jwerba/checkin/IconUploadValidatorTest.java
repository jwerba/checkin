package com.jwerba.checkin;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.jwerba.checkin.activities.IconUploadValidator;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * FR-004/SC-005: an uploaded icon that isn't roughly square (or is outside
 * the size guardrails) must be rejected, never auto-cropped. Writes real
 * PNG files to the app's cache dir and reads them back via a file:// Uri —
 * needs BitmapFactory/ContentResolver, hence androidTest rather than a JVM
 * test (see specs/005-configurable-day-types/research.md #5).
 */
@RunWith(AndroidJUnit4.class)
public class IconUploadValidatorTest {

    private static final int MIN_DIMENSION_PX = 96;
    private static final int MAX_DIMENSION_PX = 4096;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final float MAX_ASPECT_RATIO = 1.15f;

    private final Context context = ApplicationProvider.getApplicationContext();
    private File tempFile;

    @After
    public void cleanUp() {
        if (tempFile != null) {
            tempFile.delete();
        }
    }

    @Test
    public void validate_rejectsANonSquareImage() throws IOException {
        Uri uri = writeBitmap(1600, 900);

        IconUploadValidator.Result result = IconUploadValidator.validate(
                context, uri, MIN_DIMENSION_PX, MAX_DIMENSION_PX, MAX_BYTES, MAX_ASPECT_RATIO);

        assertThat(result.errorMessageRes).isEqualTo(R.string.day_type_form_upload_not_square_error);
        assertThat(result.bitmap).isNull();
    }

    @Test
    public void validate_acceptsAnApproximatelySquareImage() throws IOException {
        Uri uri = writeBitmap(512, 512);

        IconUploadValidator.Result result = IconUploadValidator.validate(
                context, uri, MIN_DIMENSION_PX, MAX_DIMENSION_PX, MAX_BYTES, MAX_ASPECT_RATIO);

        assertThat(result.errorMessageRes).isEqualTo(0);
        assertThat(result.bitmap).isNotNull();
    }

    @Test
    public void validate_rejectsAnImageSmallerThanTheMinimum() throws IOException {
        Uri uri = writeBitmap(40, 40);

        IconUploadValidator.Result result = IconUploadValidator.validate(
                context, uri, MIN_DIMENSION_PX, MAX_DIMENSION_PX, MAX_BYTES, MAX_ASPECT_RATIO);

        assertThat(result.errorMessageRes).isEqualTo(R.string.day_type_form_upload_too_small_error);
    }

    @Test
    public void validate_rejectsAnImageLargerThanTheMaximum() throws IOException {
        Uri uri = writeBitmap(4500, 4500);

        IconUploadValidator.Result result = IconUploadValidator.validate(
                context, uri, MIN_DIMENSION_PX, MAX_DIMENSION_PX, MAX_BYTES, MAX_ASPECT_RATIO);

        assertThat(result.errorMessageRes).isEqualTo(R.string.day_type_form_upload_too_large_error);
    }

    private Uri writeBitmap(int width, int height) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        tempFile = new File(context.getCacheDir(), "icon_upload_validator_test.png");
        try (FileOutputStream out = new FileOutputStream(tempFile)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return Uri.fromFile(tempFile);
    }
}
