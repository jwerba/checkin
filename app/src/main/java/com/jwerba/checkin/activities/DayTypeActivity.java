package com.jwerba.checkin.activities;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SnapHelper;

import com.jwerba.checkin.R;
import com.jwerba.checkin.model.CoreDayTypes;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.RoomIo;

/**
 * Day-marking picker — infinite-scroll wheel (mockup variant 5b), per
 * explicit product decision, replacing the earlier flat tap-to-select list.
 * The Intent contract with MainActivity is unchanged: extras "dayType" (a
 * stable id string or {@link #ACTION_CLEAR}) and "date".
 */
public class DayTypeActivity extends Activity implements DayTypePickerAdapter.Listener {

    public static final String ACTION_CLEAR = "clear";

    private static final int ITEM_HEIGHT_DP = 46;
    private static final int VIEWPORT_HEIGHT_DP = 230;

    private DayTypeDao dayTypeDao;
    private Intent returnIntent;
    private RecyclerView recyclerView;
    private DayTypePickerAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_day_type);

        dayTypeDao = CheckinDatabase.getInstance(this).dayTypeDao();

        returnIntent = new Intent();
        returnIntent.putExtra("date", getIntent().getLongExtra("date", 0));
        setResult(Activity.RESULT_CANCELED, returnIntent);

        String currentTypeId = getIntent().getStringExtra("dayType");

        recyclerView = findViewById(R.id.recycler_view_day_type_picker);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setClipToPadding(false);
        int verticalPadding = dp((VIEWPORT_HEIGHT_DP - ITEM_HEIGHT_DP) / 2f);
        recyclerView.setPadding(0, verticalPadding, 0, verticalPadding);

        adapter = new DayTypePickerAdapter(this, this);
        recyclerView.setAdapter(adapter);
        adapter.submitList(RoomIo.run(dayTypeDao::getAll));

        SnapHelper snapHelper = new LinearSnapHelper();
        snapHelper.attachToRecyclerView(recyclerView);

        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                updateWheelStyles();
            }
        });

        recyclerView.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                recyclerView.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                centerOnInitialSelection(layoutManager, currentTypeId);
            }
        });
    }

    /**
     * Scrolls straight to a middle loop so the wheel can still spin freely
     * in either direction from here. An unmarked day (no {@code
     * currentTypeId}) suggests Office rather than centering on "Clear" —
     * there's nothing to clear yet, and Office is the common case.
     */
    private void centerOnInitialSelection(LinearLayoutManager layoutManager, @Nullable String currentTypeId) {
        int realCount = adapter.realItemCount();
        if (realCount == 0) {
            return;
        }
        String targetTypeId = currentTypeId != null ? currentTypeId : CoreDayTypes.OFFICE.toStableId();
        int realIndex = adapter.realIndexOf(targetTypeId);
        int targetPosition = (DayTypePickerAdapter.LOOPS / 2) * realCount + realIndex;
        layoutManager.scrollToPositionWithOffset(targetPosition, 0);
        recyclerView.post(this::updateWheelStyles);
    }

    /**
     * Runs on every scroll tick: applies a continuous scale/alpha falloff to
     * every visible row based on distance from the viewport's vertical
     * center (mockup .wheel-item/.near — cheap, no allocation), and swaps
     * the discrete "selected" marker style (which does allocate a composed
     * Drawable) only onto whichever single row is actually centered.
     */
    private void updateWheelStyles() {
        if (recyclerView.getChildCount() == 0) {
            return;
        }
        float itemHeightPx = ITEM_HEIGHT_DP * getResources().getDisplayMetrics().density;
        int rvCenterY = recyclerView.getHeight() / 2;

        int closestChildIndex = -1;
        int closestDistance = Integer.MAX_VALUE;

        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            int childCenterY = (child.getTop() + child.getBottom()) / 2;
            int distance = Math.abs(childCenterY - rvCenterY);

            float steps = distance / itemHeightPx;
            float scale = steps <= 0.5f ? 1f : steps <= 1.5f ? 0.88f : 0.78f;
            float alpha = steps <= 0.5f ? 1f : steps <= 1.5f ? 0.55f : 0.3f;
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setAlpha(alpha);

            if (distance < closestDistance) {
                closestDistance = distance;
                closestChildIndex = i;
            }
        }

        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            RecyclerView.ViewHolder holder = recyclerView.getChildViewHolder(recyclerView.getChildAt(i));
            if (!(holder instanceof DayTypePickerAdapter.ViewHolder)) {
                continue;
            }
            DayTypePickerAdapter.ViewHolder wheelHolder = (DayTypePickerAdapter.ViewHolder) holder;
            if (i == closestChildIndex) {
                adapter.applySelectedStyle(wheelHolder);
            } else {
                adapter.applyNeutralStyle(wheelHolder);
            }
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDayTypeSelected(String stableId) {
        returnIntent.putExtra("dayType", stableId);
        setResult(Activity.RESULT_OK, returnIntent);
        finish();
    }

    @Override
    public void onClearSelected() {
        returnIntent.putExtra("dayType", ACTION_CLEAR);
        setResult(Activity.RESULT_OK, returnIntent);
        finish();
    }
}
