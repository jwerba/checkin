package com.jwerba.checkin.activities;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;

import com.applandeo.materialcalendarview.CalendarDay;
import com.applandeo.materialcalendarview.CalendarView;
import com.applandeo.materialcalendarview.EventDay;
import com.applandeo.materialcalendarview.listeners.OnCalendarDayClickListener;
import com.jwerba.checkin.CalendarUiState;
import com.jwerba.checkin.DetectionRunner;
import com.jwerba.checkin.MainViewModel;
import com.jwerba.checkin.helpers.CustomNotificationBuilder;
import com.jwerba.checkin.extensions.plugins.ExternalPluginLoader;
import com.jwerba.checkin.extensions.plugins.Plugin;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.plugins.MyPlugin;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.R;
import com.jwerba.checkin.strategies.DetectionListener;
import com.jwerba.checkin.strategies.DetectionStrategy;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public class MainActivity extends AppCompatActivity {


    private PluginManager pluginManager;
    private MainViewModel viewModel;
    private CalendarUiState latestUiState;
    public static final int REQUEST_CODE_DAY_TYPE_ACTIVITY = 1;
    private final String TAG = getClass().getTypeName();
    private CalendarView calendarView;
    private boolean initialized = false;
    private BroadcastReceiver broadcastReceiver;
    private boolean isReceiverRegistered = false;

    private final DetectionRunner runner = new DetectionRunner(this);

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_DAY_TYPE_ACTIVITY) {
            if (resultCode == Activity.RESULT_OK) {
                String selection = data.getStringExtra("dayType");
                long dateInMillis = data.getLongExtra("date", 0);
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(dateInMillis);
                LocalDate d = LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
                viewModel.onDateDetailsChanged(d, selection);
            }
            if (resultCode == Activity.RESULT_CANCELED) {
                // Write your code if there's no result
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

    }

    /**
     * Configura los items de menú de los plugins
     */

    private void loadPlugins() {
        // Plugins internos: registro explícito en código — sin escaneo de
        // classpath (specs/006-plugin-loading/research.md #5).
        pluginManager.registerPlugin(new MyPlugin());

        // Plugins externos: instala cualquier .apk nuevo en getFilesDir()/plugins/
        // y carga todos los ya instalados (specs/006-plugin-loading/).
        new ExternalPluginLoader(this, pluginManager).loadAll();

        Log.i(TAG, "Plugins loaded: " + pluginManager.getAllPlugins().size());
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Log.i(TAG, "MainActivity.onCreate.start");
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(this).get(MainViewModel.class);
        pluginManager = PluginManager.getInstance(this);
        loadPlugins();


        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 0);


        final Context ctx = this;
        runner.addListener(new DetectionListener() {
            @Override
            public void onDetected(Class<? extends DetectionStrategy> detectionStrategy, Map<String, String> context) {
                CustomNotificationBuilder notificationBuilder = new CustomNotificationBuilder(ctx);
                notificationBuilder.notify(this.getClass(),
                        getString(R.string.checkin_notification_big_text),
                        getString(R.string.checkin_notification_big_content_title),
                        getString(R.string.checkin_notification_summary_text),
                        getString(R.string.checkin_notification_content_title),
                        getString(R.string.checkin_notification_content_text));
                notificationBuilder.noty();
            }
        });
        runner.start();

        setContentView(R.layout.activity_main);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // specs/004-visual-identity/: brand mark next to the title, matching
        // the approved mockup's ".app-bar .brand-mark" (the pin, tinted
        // primary, between the hamburger and the title).
        Drawable brandMark = ContextCompat.getDrawable(this, R.drawable.ic_presence_pin);
        if (brandMark != null) {
            brandMark = brandMark.mutate();
            DrawableCompat.setTint(brandMark, ContextCompat.getColor(this, R.color.primary));
            toolbar.setLogo(brandMark);
        }

        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        findViewById(R.id.drawer_row_general).setOnClickListener(v -> {
            startActivity(new Intent(this, GeneralActivity.class));
            ((DrawerLayout) findViewById(R.id.drawer_layout)).closeDrawer(GravityCompat.START);
        });

        findViewById(R.id.drawer_row_day_types).setOnClickListener(v -> {
            startActivity(new Intent(this, DayTypesActivity.class));
            ((DrawerLayout) findViewById(R.id.drawer_layout)).closeDrawer(GravityCompat.START);
        });

        renderPluginsSection();

        viewModel.getUiState().observe(this, this::renderUiState);

        if (!this.initialized) {
            this.calendarView = (CalendarView) findViewById(R.id.calendar);
            markToday(this.calendarView);
            this.calendarView.setOnPreviousPageChangeListener(() -> {
                this.viewModel.onCalendarPageChanged(calendarView.getCurrentPageDate().get(Calendar.YEAR), calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1);
            });
            this.calendarView.setOnForwardPageChangeListener(() -> {
                this.viewModel.onCalendarPageChanged(calendarView.getCurrentPageDate().get(Calendar.YEAR), calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1);
            });
            this.calendarView.setOnCalendarDayClickListener(new OnCalendarDayClickListener() {
                @Override
                public void onClick(@NonNull CalendarDay calendarDay) {
                }
            });
            this.calendarView.setOnDayClickListener((EventDay eventDay) -> {
                DayTypeId type = null;
                if (eventDay != null && latestUiState != null) {
                    String dateKey = CalendarUiState.dateKey(eventDay.getCalendar());
                    type = latestUiState.dayTypeMap.get(dateKey);
                }
                showDayDetails(eventDay, type);
            });
        }
        int year = calendarView.getCurrentPageDate().get(Calendar.YEAR);
        int month = calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1;
        this.viewModel.onCalendarPageChanged(year, month);
        Log.i(TAG, "MainActivity.onCreate.end");
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-trigger a recompute so a quota change made in GeneralActivity
        // (specs/003-configurable-quota/ FR-006) is reflected without
        // restarting the app.
        if (calendarView != null) {
            int year = calendarView.getCurrentPageDate().get(Calendar.YEAR);
            int month = calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1;
            viewModel.onCalendarPageChanged(year, month);
        }
    }

    @Override
    public void onBackPressed() {
        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        if (drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        if (isReceiverRegistered && this.broadcastReceiver != null) {
            this.unregisterReceiver(this.broadcastReceiver);
            isReceiverRegistered = false;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (isReceiverRegistered && this.broadcastReceiver != null) {
            this.unregisterReceiver(this.broadcastReceiver);
            isReceiverRegistered = false;
        }
        super.onDestroy();
    }

    private void renderUiState(CalendarUiState state) {
        this.latestUiState = state;

        CalendarView calendarView = findViewById(R.id.calendar);
        calendarView.setEvents(state.events);

        TextView textView = (TextView) findViewById(R.id.text_view_requiredDays);
        textView.setText(String.valueOf(state.requiredDays));

        textView = (TextView) findViewById(R.id.text_view_daysToComplete);
        textView.setText(String.valueOf(state.missingDays));
    }

    /**
     * specs/005-configurable-day-types/: rings today's date so it's easy to
     * spot at a glance, independent of whether it's also marked with a day
     * type. Uses CalendarDay.backgroundDrawable via the (non-deprecated)
     * setCalendarDays API — a separate codepath from the day-type markers,
     * which keep using the deprecated EventDay/setEvents API untouched (see
     * renderUiState). Set once (today doesn't change during a session, same
     * pragmatic tradeoff already made elsewhere in this codebase for
     * LocalDate.now()), not recomputed on every CalendarUiState update.
     */
    private void markToday(CalendarView calendarView) {
        Calendar today = Calendar.getInstance();
        CalendarDay todayCalendarDay = new CalendarDay(today);
        todayCalendarDay.setBackgroundDrawable(ContextCompat.getDrawable(this, R.drawable.bg_calendar_today_ring));
        calendarView.setCalendarDays(Collections.singletonList(todayCalendarDay));
    }

    /**
     * specs/006-plugin-loading/ FR-012: la sección "Plugins" del drawer pasa
     * de mostrar siempre el texto fijo "No plugins installed" a listar los
     * nombres de los plugins realmente cargados (internos + externos) cuando
     * hay al menos uno, volviendo al texto vacío cuando no hay ninguno.
     */
    private void renderPluginsSection() {
        View emptyView = findViewById(R.id.text_view_plugins_empty);
        LinearLayout listContainer = findViewById(R.id.layout_plugins_list);

        List<Plugin> plugins = pluginManager.getAllPlugins();
        listContainer.removeAllViews();

        if (plugins.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            listContainer.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        listContainer.setVisibility(View.VISIBLE);
        int paddingHorizontal = getResources().getDimensionPixelSize(R.dimen.drawer_plugin_row_padding_horizontal);
        int paddingVertical = getResources().getDimensionPixelSize(R.dimen.drawer_plugin_row_padding_vertical);
        for (Plugin plugin : plugins) {
            TextView row = new TextView(this);
            row.setText(plugin.getName());
            row.setTextColor(ContextCompat.getColor(this, R.color.on_surface));
            row.setTextSize(13);
            row.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);
            listContainer.addView(row);
        }
    }

    private void showDayDetails(EventDay eventDay, @Nullable DayTypeId type) {
        Log.i(TAG, String.valueOf(eventDay.getCalendar().get(Calendar.DAY_OF_MONTH)));
        Intent intent = new Intent(getApplicationContext(), DayTypeActivity.class);
        Bundle options = new Bundle();
        if (type != null) {
            intent.putExtra("dayType", type.toStableId());
        }
        intent.putExtra("date", eventDay.getCalendar().getTimeInMillis());
        startActivityForResult(intent, REQUEST_CODE_DAY_TYPE_ACTIVITY, options);
    }

}
