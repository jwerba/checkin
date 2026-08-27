package com.jwerba.checkin.plugins.geodetection;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Backs the geofences list: one row per {@link GeofencePayload} plus a
 * trailing "+ Agregar" row — mismo patrón que {@code DayTypesAdapter}
 * (spec 005). Sin edición (spec.md Clarifications), solo eliminar.
 */
public class GeofencesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_GEOFENCE = 0;
    private static final int VIEW_TYPE_ADD = 1;

    public interface Listener {
        void onDeleteClicked(GeofencePayload geofence);

        void onAddClicked();
    }

    private final Context context;
    private final Listener listener;
    private List<GeofencePayload> geofences = new ArrayList<>();

    public GeofencesAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void submitList(List<GeofencePayload> newGeofences) {
        this.geofences = newGeofences;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return position == geofences.size() ? VIEW_TYPE_ADD : VIEW_TYPE_GEOFENCE;
    }

    @Override
    public int getItemCount() {
        return geofences.size() + 1;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_ADD) {
            return new AddViewHolder(inflater.inflate(R.layout.item_geofence_add, parent, false));
        }
        return new GeofenceViewHolder(inflater.inflate(R.layout.item_geofence, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof AddViewHolder) {
            holder.itemView.setOnClickListener(v -> listener.onAddClicked());
            return;
        }
        GeofencePayload geofence = geofences.get(position);
        GeofenceViewHolder viewHolder = (GeofenceViewHolder) holder;
        viewHolder.label.setText(labelFor(geofence));
        viewHolder.deleteButton.setOnClickListener(v -> listener.onDeleteClicked(geofence));
    }

    private String labelFor(GeofencePayload geofence) {
        if (geofence.name != null && !geofence.name.trim().isEmpty()) {
            return context.getString(R.string.geofence_label_with_name, geofence.name);
        }
        return context.getString(R.string.geofence_label_without_name,
                geofence.lat, geofence.lng, geofence.radiusMeters);
    }

    private static class GeofenceViewHolder extends RecyclerView.ViewHolder {
        final TextView label;
        final ImageButton deleteButton;

        GeofenceViewHolder(View itemView) {
            super(itemView);
            label = itemView.findViewById(R.id.text_view_geofence_label);
            deleteButton = itemView.findViewById(R.id.button_delete_geofence);
        }
    }

    private static class AddViewHolder extends RecyclerView.ViewHolder {
        AddViewHolder(View itemView) {
            super(itemView);
        }
    }
}
