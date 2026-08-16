package com.jwerba.checkin.activities;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.jwerba.checkin.R;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Composes the unified calendar marker (a filled {@code primary} circle with
 * the day type's icon inside) for a given {@code iconRef} at runtime. Lives
 * here — not inside {@link com.jwerba.checkin.CalendarUiState}, which stays
 * deliberately {@code Context}-free — because building a real {@link
 * Drawable} needs {@code Resources}/{@code Canvas}/bitmap decoding. See
 * specs/005-configurable-day-types/research.md #6.
 */
public class DayTypeMarkerFactory {

    private static final String PRESET_PREFIX = "preset:";
    private static final String UPLOAD_PREFIX = "upload:";
    private static final String UPLOAD_DIR = "day_type_icons";
    private static final int MARKER_SIZE_DP = 32;
    private static final float ICON_SCALE = 0.6f;

    private static final Map<String, Integer> PRESET_DRAWABLES = new HashMap<>();

    static {
        PRESET_DRAWABLES.put("office", R.drawable.ic_day_type_preset_office);
        PRESET_DRAWABLES.put("holiday", R.drawable.ic_day_type_preset_holiday);
        PRESET_DRAWABLES.put("plane", R.drawable.ic_day_type_preset_plane);
        PRESET_DRAWABLES.put("umbrella", R.drawable.ic_day_type_preset_umbrella);
        PRESET_DRAWABLES.put("wfa", R.drawable.ic_day_type_preset_wfa);
    }

    /** Directory uploaded icons are normalized into — see FormActivity's upload validation. */
    public static File uploadDir(Context context) {
        return new File(context.getFilesDir(), UPLOAD_DIR);
    }

    public Drawable createMarker(Context context, String iconRef) {
        return compose(context, iconRef, R.color.primary, R.color.on_primary);
    }

    /**
     * Muted rendering (surface_variant circle + on_surface_variant icon) —
     * used by the day-marking wheel picker for its unselected rows (mockup
     * .wheel-item .w-marker), so only the centered/selected row shows the
     * "real" primary-colored marker.
     */
    public Drawable createNeutralMarker(Context context, String iconRef) {
        return compose(context, iconRef, R.color.surface_variant, R.color.on_surface_variant);
    }

    private Drawable compose(Context context, String iconRef, int backgroundColorRes, int iconTintColorRes) {
        int sizePx = dpToPx(context, MARKER_SIZE_DP);
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setColor(ContextCompat.getColor(context, backgroundColorRes));
        float radius = sizePx / 2f;
        canvas.drawCircle(radius, radius, radius, circlePaint);

        if (iconRef != null && iconRef.startsWith(UPLOAD_PREFIX)) {
            // A photo covers the whole circle regardless of backgroundColorRes/
            // iconTintColorRes — there's nothing to tint on a real photo.
            boolean drawn = drawUploadedIcon(context, canvas, iconRef.substring(UPLOAD_PREFIX.length()), sizePx, radius);
            if (!drawn) {
                drawPresetIcon(context, canvas, "office", sizePx, iconTintColorRes);
            }
        } else {
            String presetId = iconRef != null && iconRef.startsWith(PRESET_PREFIX)
                    ? iconRef.substring(PRESET_PREFIX.length())
                    : "office";
            drawPresetIcon(context, canvas, presetId, sizePx, iconTintColorRes);
        }

        return new BitmapDrawable(context.getResources(), bitmap);
    }

    private void drawPresetIcon(Context context, Canvas canvas, String presetId, int sizePx, int iconTintColorRes) {
        Integer resId = PRESET_DRAWABLES.get(presetId);
        if (resId == null) {
            resId = R.drawable.ic_day_type_preset_office;
        }
        Drawable icon = ContextCompat.getDrawable(context, resId);
        if (icon == null) {
            return;
        }
        icon = icon.mutate();
        DrawableCompat.setTint(icon, ContextCompat.getColor(context, iconTintColorRes));
        int inset = Math.round(sizePx * (1 - ICON_SCALE) / 2f);
        icon.setBounds(inset, inset, sizePx - inset, sizePx - inset);
        icon.draw(canvas);
    }

    /** @return true if the uploaded file decoded and was drawn; false if it should fall back to a preset. */
    private boolean drawUploadedIcon(Context context, Canvas canvas, String filename, int sizePx, float radius) {
        File file = new File(uploadDir(context), filename);
        Bitmap source = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (source == null) {
            return false;
        }
        Bitmap scaled = Bitmap.createScaledBitmap(source, sizePx, sizePx, true);
        BitmapShader shader = new BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(shader);
        canvas.drawCircle(radius, radius, radius, paint);
        return true;
    }

    private int dpToPx(Context context, int dp) {
        Resources resources = context.getResources();
        return Math.round(dp * resources.getDisplayMetrics().density);
    }
}
