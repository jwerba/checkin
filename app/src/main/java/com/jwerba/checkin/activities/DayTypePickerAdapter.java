package com.jwerba.checkin.activities;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.storage.DayTypeEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Backs the infinite-wheel day-marking picker (activity_day_type.xml) —
 * specs/005-configurable-day-types/, the mockup's wheel variant (5b),
 * replacing the flat tap-to-select list per explicit product decision. A
 * "Clear" sentinel row is always first (real index 0), followed by every
 * day type (core + custom). Reports a huge item count and maps
 * {@code position % realItemCount()} back to the real list so
 * DayTypeActivity's LinearLayoutManager can scroll in either direction
 * indefinitely. Binding only ever sets the neutral (unselected) look —
 * DayTypeActivity's scroll listener applies the bigger/tinted "selected"
 * style to whichever row is centered via {@link #applySelectedStyle}/
 * {@link #applyNeutralStyle}.
 */
public class DayTypePickerAdapter extends RecyclerView.Adapter<DayTypePickerAdapter.ViewHolder> {

    /** Loops in each direction — large enough to feel infinite, small enough to stay well within int range. */
    public static final int LOOPS = 2_000;

    public interface Listener {
        void onDayTypeSelected(String stableId);

        void onClearSelected();
    }

    private final Context context;
    private final Listener listener;
    private final DayTypeMarkerFactory markerFactory = new DayTypeMarkerFactory();
    private List<DayTypeEntity> dayTypes = new ArrayList<>();

    public DayTypePickerAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void submitList(List<DayTypeEntity> newDayTypes) {
        this.dayTypes = newDayTypes;
        notifyDataSetChanged();
    }

    /** Real (non-looped) item count: the Clear row + one per day type. */
    public int realItemCount() {
        return dayTypes.size() + 1;
    }

    /** @return the real-list index of {@code stableId} (Clear is always 0), or 0 if not found/null. */
    public int realIndexOf(@Nullable String stableId) {
        if (stableId != null) {
            for (int i = 0; i < dayTypes.size(); i++) {
                if (dayTypes.get(i).stableId.equals(stableId)) {
                    return i + 1;
                }
            }
        }
        return 0;
    }

    @Override
    public int getItemCount() {
        int real = realItemCount();
        return real == 0 ? 0 : real * LOOPS;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_day_type_picker, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        int realCount = realItemCount();
        int realIndex = realCount == 0 ? 0 : position % realCount;
        holder.realIndex = realIndex;
        holder.stableId = realIndex == 0 ? null : dayTypes.get(realIndex - 1).stableId;
        holder.isSelected = false;

        holder.name.setText(nameFor(realIndex));
        holder.marker.setImageDrawable(neutralIconFor(realIndex));
        holder.marker.setBackground(null);
        resizeMarker(holder, 26);
        styleText(holder, R.color.on_surface_variant, Typeface.NORMAL, 12.5f);

        holder.itemView.setOnClickListener(v -> {
            if (holder.stableId == null) {
                listener.onClearSelected();
            } else {
                listener.onDayTypeSelected(holder.stableId);
            }
        });
    }

    /** Called by DayTypeActivity's scroll listener for the row now centered in the selection band. Idempotent. */
    public void applySelectedStyle(ViewHolder holder) {
        if (holder.isSelected) {
            return;
        }
        holder.isSelected = true;
        resizeMarker(holder, 34);
        styleText(holder, R.color.on_surface, Typeface.BOLD, 14.5f);
        if (holder.realIndex == 0) {
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            int dashPx = dp(3);
            ring.setStroke(dp(2), ContextCompat.getColor(context, R.color.outline), dashPx, dashPx);
            holder.marker.setBackground(ring);
            holder.marker.setImageDrawable(tintedClearIcon(R.color.on_surface_variant));
        } else {
            holder.marker.setBackground(null);
            holder.marker.setImageDrawable(markerFactory.createMarker(context, dayTypes.get(holder.realIndex - 1).iconRef));
        }
    }

    /** Called by DayTypeActivity's scroll listener for any row leaving the selection band. Idempotent. */
    public void applyNeutralStyle(ViewHolder holder) {
        if (!holder.isSelected) {
            return;
        }
        holder.isSelected = false;
        resizeMarker(holder, 26);
        styleText(holder, R.color.on_surface_variant, Typeface.NORMAL, 12.5f);
        holder.marker.setBackground(null);
        holder.marker.setImageDrawable(neutralIconFor(holder.realIndex));
    }

    private String nameFor(int realIndex) {
        if (realIndex == 0) {
            return context.getString(R.string.day_type_clear);
        }
        return DayTypeNames.resolve(context, dayTypes.get(realIndex - 1));
    }

    private Drawable neutralIconFor(int realIndex) {
        if (realIndex == 0) {
            return tintedClearIcon(R.color.on_surface_variant);
        }
        return markerFactory.createNeutralMarker(context, dayTypes.get(realIndex - 1).iconRef);
    }

    private Drawable tintedClearIcon(int colorRes) {
        Drawable icon = ContextCompat.getDrawable(context, R.drawable.ic_day_type_clear);
        if (icon == null) {
            return null;
        }
        icon = icon.mutate();
        DrawableCompat.setTint(icon, ContextCompat.getColor(context, colorRes));
        return icon;
    }

    private void resizeMarker(ViewHolder holder, int sizeDp) {
        ViewGroup.LayoutParams params = holder.frameMarker.getLayoutParams();
        params.width = dp(sizeDp);
        params.height = dp(sizeDp);
        holder.frameMarker.setLayoutParams(params);
    }

    private void styleText(ViewHolder holder, int colorRes, int typefaceStyle, float sizeSp) {
        holder.name.setTextColor(ContextCompat.getColor(context, colorRes));
        holder.name.setTypeface(Typeface.DEFAULT, typefaceStyle);
        holder.name.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final FrameLayout frameMarker;
        final ImageView marker;
        final TextView name;
        int realIndex;
        String stableId;
        boolean isSelected;

        ViewHolder(View itemView) {
            super(itemView);
            frameMarker = itemView.findViewById(R.id.frame_marker);
            marker = itemView.findViewById(R.id.image_view_picker_marker);
            name = itemView.findViewById(R.id.text_view_picker_name);
        }
    }
}
