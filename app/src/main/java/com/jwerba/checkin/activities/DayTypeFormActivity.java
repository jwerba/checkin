package com.jwerba.checkin.activities;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;
import com.jwerba.checkin.storage.RoomIo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Alta/edición de un tipo de día — specs/005-configurable-day-types/. Modo
 * alta cuando no llega {@link #EXTRA_STABLE_ID}; modo edición cuando sí (el
 * nombre queda deshabilitado si el tipo no es {@code deletable}, es decir
 * Office/Holiday — FR-006).
 */
public class DayTypeFormActivity extends AppCompatActivity implements IconPickerAdapter.Listener {

    public static final String EXTRA_STABLE_ID = "stableId";

    private static final int MIN_UPLOAD_DIMENSION_PX = 96;
    private static final int MAX_UPLOAD_DIMENSION_PX = 4096;
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    private static final float MAX_ASPECT_RATIO_TOLERANCE = 1.15f;

    private DayTypeDao dayTypeDao;
    private String editingStableId;
    @Nullable
    private DayTypeEntity editingEntity;

    private EditText nameEditText;
    private TextView nameErrorText;
    private TextView uploadErrorText;
    private IconPickerAdapter iconPickerAdapter;

    private String selectedPresetId = "office";
    private boolean uploadSelected;
    @Nullable
    private Bitmap pendingUploadPreview;

    private final ActivityResultLauncher<String> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onImagePicked);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_day_type_form);

        dayTypeDao = CheckinDatabase.getInstance(this).dayTypeDao();
        editingStableId = getIntent().getStringExtra(EXTRA_STABLE_ID);

        Toolbar toolbar = findViewById(R.id.toolbar_day_type_form);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            // Setting the title via getSupportActionBar() rather than
            // toolbar.setTitle() directly — a known AppCompat quirk: once
            // setSupportActionBar() installs its ToolbarActionBar wrapper,
            // a title set directly on the Toolbar reference gets silently
            // overwritten back to the Activity's manifest label (this
            // screen has none, so it fell back to the app's global name).
            // This is the only screen with a runtime-dynamic title (add vs.
            // edit), which is why no other Activity in this app hit this.
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(editingStableId == null
                    ? R.string.title_activity_day_type_form_add
                    : R.string.title_activity_day_type_form_edit);
        }

        nameEditText = findViewById(R.id.edit_text_name);
        nameErrorText = findViewById(R.id.text_view_name_error);
        uploadErrorText = findViewById(R.id.text_view_upload_error);

        RecyclerView iconGrid = findViewById(R.id.recycler_view_icon_grid);
        iconGrid.setLayoutManager(new GridLayoutManager(this, 4));
        iconPickerAdapter = new IconPickerAdapter(this, this);
        iconGrid.setAdapter(iconPickerAdapter);
        iconPickerAdapter.setSelection(selectedPresetId, false);

        findViewById(R.id.button_save).setOnClickListener(v -> onSaveClicked());

        if (editingStableId != null) {
            loadForEditing(editingStableId);
        }
    }

    private void loadForEditing(String stableId) {
        List<DayTypeEntity> all = RoomIo.run(dayTypeDao::getAll);
        for (DayTypeEntity entity : all) {
            if (entity.stableId.equals(stableId)) {
                editingEntity = entity;
                break;
            }
        }
        if (editingEntity == null) {
            finish();
            return;
        }

        nameEditText.setText(DayTypeNames.resolve(this, editingEntity));
        nameEditText.setEnabled(editingEntity.deletable);

        if (editingEntity.iconRef.startsWith("preset:")) {
            selectedPresetId = editingEntity.iconRef.substring("preset:".length());
            uploadSelected = false;
        } else if (editingEntity.iconRef.startsWith("upload:")) {
            uploadSelected = true;
            String filename = editingEntity.iconRef.substring("upload:".length());
            File file = new File(DayTypeMarkerFactory.uploadDir(this), filename);
            pendingUploadPreview = BitmapFactory.decodeFile(file.getAbsolutePath());
            iconPickerAdapter.setUploadPreview(pendingUploadPreview);
        }
        iconPickerAdapter.setSelection(uploadSelected ? null : selectedPresetId, uploadSelected);
    }

    @Override
    public void onPresetSelected(String presetId) {
        selectedPresetId = presetId;
        uploadSelected = false;
        iconPickerAdapter.setSelection(selectedPresetId, false);
    }

    @Override
    public void onUploadCellClicked() {
        imagePickerLauncher.launch("image/*");
    }

    private void onImagePicked(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        uploadErrorText.setVisibility(View.GONE);
        IconUploadValidator.Result result = IconUploadValidator.validate(this, uri,
                MIN_UPLOAD_DIMENSION_PX, MAX_UPLOAD_DIMENSION_PX, MAX_UPLOAD_BYTES, MAX_ASPECT_RATIO_TOLERANCE);
        if (result.errorMessageRes != 0) {
            uploadErrorText.setText(result.errorMessageRes);
            uploadErrorText.setVisibility(View.VISIBLE);
            return;
        }
        pendingUploadPreview = result.bitmap;
        uploadSelected = true;
        iconPickerAdapter.setUploadPreview(pendingUploadPreview);
        iconPickerAdapter.setSelection(null, true);
    }

    private void onSaveClicked() {
        boolean isNewType = editingEntity == null;
        boolean nameEditable = isNewType || editingEntity.deletable;
        String name = nameEditText.getText().toString().trim();
        if (nameEditable && name.isEmpty()) {
            nameErrorText.setVisibility(View.VISIBLE);
            return;
        }
        nameErrorText.setVisibility(View.GONE);

        String stableId = isNewType
                ? DayTypeId.custom(UUID.randomUUID().toString()).toStableId()
                : editingEntity.stableId;

        String iconRef;
        if (uploadSelected && pendingUploadPreview != null) {
            String filename = stableId.replace('.', '_') + ".png";
            if (!saveUploadToFilesDir(pendingUploadPreview, filename)) {
                Toast.makeText(this, R.string.day_type_form_upload_invalid_error, Toast.LENGTH_SHORT).show();
                return;
            }
            iconRef = "upload:" + filename;
        } else {
            iconRef = "preset:" + selectedPresetId;
        }

        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = stableId;
        entity.deletable = isNewType || editingEntity.deletable;
        entity.name = nameEditable ? name : editingEntity.name;
        entity.iconRef = iconRef;

        // specs/007-plugin-lifecycle-events/ US8/US9: alta con trío
        // Before/During/After, edición con un único aviso (FR-013/FR-014).
        PluginManager pluginManager = PluginManager.getInstance(this);
        if (isNewType) {
            pluginManager.notifyBeforeDayTypeCreated();
        }
        RoomIo.runVoid(() -> dayTypeDao.upsert(entity));
        DayTypeInfo info = new DayTypeInfo(
                entity.stableId, DayTypeNames.resolve(this, entity), entity.iconRef, entity.deletable);
        if (isNewType) {
            pluginManager.notifyDayTypeCreated(info);
            pluginManager.notifyAfterDayTypeCreated(info);
        } else {
            pluginManager.notifyDayTypeModified(info);
        }
        finish();
    }

    private boolean saveUploadToFilesDir(Bitmap bitmap, String filename) {
        File dir = DayTypeMarkerFactory.uploadDir(this);
        if (!dir.exists() && !dir.mkdirs()) {
            return false;
        }
        File target = new File(dir, filename);
        try (FileOutputStream out = new FileOutputStream(target)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
