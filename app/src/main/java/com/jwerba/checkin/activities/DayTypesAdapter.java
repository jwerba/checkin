package com.jwerba.checkin.activities;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.storage.DayTypeEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Backs the "Tipos de día" list: one row per {@link DayTypeEntity} (core and
 * custom alike — one source of truth, see
 * specs/005-configurable-day-types/research.md #2) plus a trailing
 * "+ Agregar" row. Edit/delete actions are wired up incrementally by US2/US3
 * — see the "gone" visibility on their views in item_day_type.xml.
 */
public class DayTypesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_DAY_TYPE = 0;
    private static final int VIEW_TYPE_ADD = 1;

    public interface Listener {
        void onEditClicked(DayTypeEntity entity);

        void onDeleteClicked(DayTypeEntity entity);

        void onAddClicked();
    }

    private final Context context;
    private final Listener listener;
    private final DayTypeMarkerFactory markerFactory = new DayTypeMarkerFactory();
    private List<DayTypeEntity> dayTypes = new ArrayList<>();

    public DayTypesAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void submitList(List<DayTypeEntity> newDayTypes) {
        this.dayTypes = newDayTypes;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return position == dayTypes.size() ? VIEW_TYPE_ADD : VIEW_TYPE_DAY_TYPE;
    }

    @Override
    public int getItemCount() {
        return dayTypes.size() + 1;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_ADD) {
            return new AddViewHolder(inflater.inflate(R.layout.item_day_type_add, parent, false));
        }
        return new DayTypeViewHolder(inflater.inflate(R.layout.item_day_type, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof AddViewHolder) {
            holder.itemView.setOnClickListener(v -> listener.onAddClicked());
            return;
        }
        DayTypeEntity entity = dayTypes.get(position);
        DayTypeViewHolder viewHolder = (DayTypeViewHolder) holder;
        viewHolder.marker.setImageDrawable(markerFactory.createMarker(context, entity.iconRef));
        viewHolder.name.setText(DayTypeNames.resolve(context, entity));

        // US2 (T037): every row is editable — core rows included, only their
        // icon actually changes (DayTypeFormActivity disables the name field
        // itself when !entity.deletable).
        viewHolder.editButton.setVisibility(View.VISIBLE);
        viewHolder.editButton.setOnClickListener(v -> listener.onEditClicked(entity));

        // US3 (T040): only custom (deletable) rows ever offer delete — Office
        // and Holiday never do, regardless of how many custom types exist.
        viewHolder.deleteButton.setVisibility(entity.deletable ? View.VISIBLE : View.GONE);
        viewHolder.deleteButton.setOnClickListener(v -> listener.onDeleteClicked(entity));
    }

    private static class DayTypeViewHolder extends RecyclerView.ViewHolder {
        final ImageView marker;
        final TextView name;
        final ImageButton editButton;
        final ImageButton deleteButton;

        DayTypeViewHolder(View itemView) {
            super(itemView);
            marker = itemView.findViewById(R.id.image_view_marker);
            name = itemView.findViewById(R.id.text_view_name);
            editButton = itemView.findViewById(R.id.button_edit);
            deleteButton = itemView.findViewById(R.id.button_delete);
        }
    }

    private static class AddViewHolder extends RecyclerView.ViewHolder {
        AddViewHolder(View itemView) {
            super(itemView);
        }
    }
}
