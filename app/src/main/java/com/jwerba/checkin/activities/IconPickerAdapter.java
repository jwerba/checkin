package com.jwerba.checkin.activities;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;

/**
 * Icon-selection grid used by DayTypeFormActivity — preset cells rendered
 * exactly as they compose on the calendar (via {@link DayTypeMarkerFactory})
 * plus a trailing "upload image" cell. specs/005-configurable-day-types/.
 */
public class IconPickerAdapter extends RecyclerView.Adapter<IconPickerAdapter.ViewHolder> {

    public interface Listener {
        void onPresetSelected(String presetId);

        void onUploadCellClicked();
    }

    public static final String[] PRESET_IDS = {"office", "holiday", "plane", "umbrella", "wfa"};

    private final Context context;
    private final Listener listener;
    private final DayTypeMarkerFactory markerFactory = new DayTypeMarkerFactory();

    @Nullable
    private String selectedPresetId;
    private boolean uploadSelected;
    @Nullable
    private Bitmap uploadPreview;

    public IconPickerAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setSelection(@Nullable String presetId, boolean uploadSelected) {
        this.selectedPresetId = presetId;
        this.uploadSelected = uploadSelected;
        notifyDataSetChanged();
    }

    public void setUploadPreview(@Nullable Bitmap bitmap) {
        this.uploadPreview = bitmap;
        notifyItemChanged(PRESET_IDS.length);
    }

    @Override
    public int getItemCount() {
        return PRESET_IDS.length + 1;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_icon_preset, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        boolean isUploadCell = position == PRESET_IDS.length;
        if (isUploadCell) {
            bindUploadCell(holder);
            return;
        }
        String presetId = PRESET_IDS[position];
        holder.icon.setBackground(null);
        holder.icon.setImageDrawable(markerFactory.createMarker(context, "preset:" + presetId));
        holder.ring.setVisibility(presetId.equals(selectedPresetId) ? View.VISIBLE : View.GONE);
        holder.itemView.setOnClickListener(v -> listener.onPresetSelected(presetId));
    }

    private void bindUploadCell(ViewHolder holder) {
        holder.icon.setContentDescription(context.getString(R.string.day_type_form_upload_cell));
        if (uploadPreview != null) {
            holder.icon.setBackground(null);
            holder.icon.setImageBitmap(circularCrop(uploadPreview));
        } else {
            Drawable uploadIcon = ContextCompat.getDrawable(context, R.drawable.ic_upload);
            if (uploadIcon != null) {
                uploadIcon = uploadIcon.mutate();
                DrawableCompat.setTint(uploadIcon, ContextCompat.getColor(context, R.color.on_surface_variant));
            }
            holder.icon.setImageDrawable(uploadIcon);
            holder.icon.setBackground(circleBackground(R.color.surface_variant));
        }
        holder.ring.setVisibility(uploadSelected ? View.VISIBLE : View.GONE);
        holder.itemView.setOnClickListener(v -> listener.onUploadCellClicked());
    }

    private Drawable circleBackground(int colorRes) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(ContextCompat.getColor(context, colorRes));
        return shape;
    }

    private Bitmap circularCrop(Bitmap source) {
        int size = Math.min(source.getWidth(), source.getHeight());
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        return output;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final View ring;

        ViewHolder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.image_view_icon_cell);
            ring = itemView.findViewById(R.id.view_selection_ring);
        }
    }
}
