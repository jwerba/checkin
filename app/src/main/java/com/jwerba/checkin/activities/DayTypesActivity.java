package com.jwerba.checkin.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;
import com.jwerba.checkin.storage.RoomIo;

/**
 * Lists every day type (core + custom) and routes to the alta/edición form —
 * specs/005-configurable-day-types/. Reached from the drawer's "Tipos de
 * día" row (see MainActivity). The list updates itself reactively via
 * DayTypeDao.observeAll(), so no manual refresh is needed after the form
 * saves or a delete happens.
 */
public class DayTypesActivity extends AppCompatActivity implements DayTypesAdapter.Listener {

    private DayTypeDao dayTypeDao;
    private DayTypesAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_day_types);

        Toolbar toolbar = findViewById(R.id.toolbar_day_types);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        dayTypeDao = CheckinDatabase.getInstance(this).dayTypeDao();

        RecyclerView recyclerView = findViewById(R.id.recycler_view_day_types);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DayTypesAdapter(this, this);
        recyclerView.setAdapter(adapter);

        dayTypeDao.observeAll().observe(this, adapter::submitList);
    }

    @Override
    public void onEditClicked(DayTypeEntity entity) {
        openForm(entity.stableId);
    }

    @Override
    public void onDeleteClicked(DayTypeEntity entity) {
        // FR-007/research.md #4: only ever offered for deletable (custom)
        // rows — DayTypesAdapter already hides the button for Office/Holiday,
        // this is a second guard against ever calling deleteById() on them.
        if (!entity.deletable) {
            return;
        }
        String name = DayTypeNames.resolve(this, entity);
        new AlertDialog.Builder(this)
                .setTitle(R.string.day_type_delete_confirm_title)
                .setMessage(getString(R.string.day_type_delete_confirm_message, name))
                .setPositiveButton(R.string.day_type_delete_confirm_action, (dialog, which) -> {
                    // specs/007-plugin-lifecycle-events/ US10/FR-015/FR-016:
                    // el trío se dispara una sola vez por el tipo eliminado —
                    // el borrado en cascada de los `dates` rows (FK ON DELETE
                    // CASCADE en DayEntity.type, ver T006 de spec 005) nunca
                    // pasa por DataManager.clear(), así que no genera ningún
                    // aviso adicional de DayChanged por cada día afectado.
                    PluginManager pluginManager = PluginManager.getInstance(this);
                    pluginManager.notifyBeforeDayTypeDeleted(entity.stableId);
                    RoomIo.runVoid(() -> dayTypeDao.deleteById(entity.stableId));
                    pluginManager.notifyDayTypeDeleted(entity.stableId);
                    pluginManager.notifyAfterDayTypeDeleted(entity.stableId);
                })
                .setNegativeButton(R.string.day_type_delete_cancel_action, null)
                .show();
    }

    @Override
    public void onAddClicked() {
        openForm(null);
    }

    private void openForm(String stableId) {
        Intent intent = new Intent(this, DayTypeFormActivity.class);
        if (stableId != null) {
            intent.putExtra(DayTypeFormActivity.EXTRA_STABLE_ID, stableId);
        }
        startActivity(intent);
    }
}
