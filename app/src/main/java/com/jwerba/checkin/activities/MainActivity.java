package com.jwerba.checkin.activities;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
import com.jwerba.checkin.extensions.plugins.PluginManifest;
import com.jwerba.checkin.plugins.MyPlugin;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.R;
import com.jwerba.checkin.strategies.DetectionListener;
import com.jwerba.checkin.strategies.DetectionStrategy;

import java.time.LocalDate;
import java.util.ArrayList;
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
        renderPluginHomeCards();

        viewModel.getUiState().observe(this, this::renderUiState);

        // specs/008-plugin-ui-extensions/ research.md #11: observado
        // directo acá, NO a través de MainViewModel — un plugin puede
        // disparar esto sin que cambie ningún dato de Day/DayType, así que
        // no debe pasar por recompute()/cuota. Ignora el primer valor (o
        // cualquiera anterior a que haya un latestUiState real).
        pluginManager.getCalendarInvalidationSignal().observe(this, tick -> {
            if (latestUiState != null) {
                renderCalendarEvents(latestUiState);
            }
        });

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

        renderCalendarEvents(state);

        TextView textView = (TextView) findViewById(R.id.text_view_requiredDays);
        textView.setText(String.valueOf(state.requiredDays));

        textView = (TextView) findViewById(R.id.text_view_daysToComplete);
        textView.setText(String.valueOf(state.missingDays));
    }

    /**
     * specs/008-plugin-ui-extensions/ User Story 2/5 (research.md #5/#11):
     * superpone el badge de cada plugin (si tiene uno) sobre el marcador de
     * tipo de día ya calculado por {@code CalendarUiState.compute()} —
     * deliberadamente NO vive en MainViewModel/CalendarUiState, para que un
     * trigger de plugin (invalidateCalendarBadges()) pueda volver a llamar
     * esto sin recomputar cuota. Solo cubre días que YA tienen un marcador
     * de tipo (limitación conocida y documentada: un plugin no puede hoy
     * agregar un badge a un día completamente sin marcar, ver quickstart.md).
     */
    private void renderCalendarEvents(CalendarUiState state) {
        CalendarView calendarView = findViewById(R.id.calendar);
        List<EventDay> finalEvents = new ArrayList<>();

        for (EventDay eventDay : state.events) {
            Calendar cal = eventDay.getCalendar();
            String key = CalendarUiState.dateKey(cal);
            Drawable baseMarker = state.markersByDateKey.get(key);
            LocalDate date = LocalDate.of(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));

            List<Drawable> badges = pluginManager.collect(plugin -> plugin.getCalendarBadge(date));

            if (baseMarker != null && !badges.isEmpty()) {
                Drawable[] layers = new Drawable[1 + badges.size()];
                layers[0] = baseMarker;
                for (int i = 0; i < badges.size(); i++) {
                    layers[i + 1] = badges.get(i);
                }
                LayerDrawable composed = new LayerDrawable(layers);
                // Sin insets, LayerDrawable estira cada capa a ocupar todo
                // el área del marcador — un badge "chico" necesita quedar
                // relegado a una esquina (abajo a la derecha), no tapar el
                // marcador de tipo entero.
                int insetStart = dpToPx(18);
                for (int i = 1; i < layers.length; i++) {
                    composed.setLayerInset(i, insetStart, insetStart, 0, 0);
                }
                finalEvents.add(new EventDay(cal, composed));
            } else {
                finalEvents.add(eventDay);
            }
        }

        calendarView.setEvents(finalEvents);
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
        for (Plugin plugin : plugins) {
            listContainer.addView(buildPluginRow(plugin));
        }
    }

    /**
     * specs/008-plugin-ui-extensions/ User Story 1/4 (FR-001/FR-002/FR-006/
     * FR-007): si el plugin declaró una Activity de configuración propia
     * (solo posible para un plugin interno — ver contracts/plugin-ui-contract.md),
     * fila clickeable que la abre; si no, pero declaró un esquema de
     * configuración genérico, fila clickeable que abre
     * {@code PluginConfigActivity}; si no declaró ninguna de las dos, texto
     * plano sin acción — sin regresión respecto a spec 006 (FR-003). Mismo
     * patrón visual (icon-wrap + título + chevron) que "General"/"Tipos de
     * día" en los dos casos clickeables (research.md #1).
     */
    private View buildPluginRow(Plugin plugin) {
        List<PluginManifest.ActivityDeclaration> activities = plugin.getManifest().getActivities();
        if (activities != null && !activities.isEmpty()) {
            PluginManifest.ActivityDeclaration activityDeclaration = activities.get(0);
            return buildClickablePluginRow(activityDeclaration.getTitle(), activityDeclaration.getIconRes(), () -> {
                try {
                    Class<?> activityClass = Class.forName(activityDeclaration.getClassName());
                    startActivity(new Intent(this, activityClass));
                } catch (ClassNotFoundException e) {
                    Log.e(TAG, "Plugin config Activity not found: " + activityDeclaration.getClassName(), e);
                }
            });
        }
        if (plugin.getManifest().getConfigSchema() != null) {
            return buildClickablePluginRow(plugin.getName(), R.drawable.ic_tune, () -> {
                Intent intent = new Intent(this, PluginConfigActivity.class);
                intent.putExtra(PluginConfigActivity.EXTRA_PLUGIN_ID, plugin.getId());
                startActivity(intent);
            });
        }
        return buildPlainPluginRow(plugin);
    }

    private View buildPlainPluginRow(Plugin plugin) {
        int paddingHorizontal = getResources().getDimensionPixelSize(R.dimen.drawer_plugin_row_padding_horizontal);
        int paddingVertical = getResources().getDimensionPixelSize(R.dimen.drawer_plugin_row_padding_vertical);
        TextView row = new TextView(this);
        row.setText(plugin.getName());
        row.setTextColor(ContextCompat.getColor(this, R.color.on_surface));
        row.setTextSize(13);
        row.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);
        return row;
    }

    private View buildClickablePluginRow(String title, int iconRes, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int paddingH = dpToPx(20);
        int paddingV = dpToPx(14);
        row.setPadding(paddingH, paddingV, paddingH, paddingV);
        row.setClickable(true);
        row.setFocusable(true);
        TypedValue outValue = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        row.setBackgroundResource(outValue.resourceId);

        FrameLayout iconWrap = new FrameLayout(this);
        int iconWrapSize = dpToPx(36);
        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(iconWrapSize, iconWrapSize));
        iconWrap.setBackgroundResource(R.drawable.bg_icon_wrap);

        ImageView icon = new ImageView(this);
        int iconSize = dpToPx(20);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(iconSize, iconSize);
        iconParams.gravity = Gravity.CENTER;
        icon.setLayoutParams(iconParams);
        icon.setImageResource(iconRes);
        icon.setColorFilter(ContextCompat.getColor(this, R.color.on_surface_variant));
        iconWrap.addView(icon);
        row.addView(iconWrap);

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColumnParams =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleColumnParams.setMarginStart(dpToPx(14));
        titleColumn.setLayoutParams(titleColumnParams);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(14);
        titleView.setTypeface(titleView.getTypeface(), Typeface.BOLD);
        titleView.setTextColor(ContextCompat.getColor(this, R.color.on_surface));
        titleColumn.addView(titleView);
        row.addView(titleColumn);

        ImageView chevron = new ImageView(this);
        int chevronSize = dpToPx(16);
        chevron.setLayoutParams(new LinearLayout.LayoutParams(chevronSize, chevronSize));
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(ContextCompat.getColor(this, R.color.on_surface_variant));
        row.addView(chevron);

        row.setOnClickListener(v -> {
            onClick.run();
            ((DrawerLayout) findViewById(R.id.drawer_layout)).closeDrawer(GravityCompat.START);
        });

        return row;
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    /**
     * specs/008-plugin-ui-extensions/ User Story 3/5 (research.md #10): una
     * tarjeta por plugin que tenga una, apiladas en el orden de registro
     * (garantizado por el `LinkedHashMap` de `PluginManager`). Se renderiza
     * una sola vez al cargar los plugins — un plugin que necesite
     * refrescar el contenido de su propia tarjeta lo hace dentro de su
     * propio `View` (ya tiene los avisos de ciclo de vida de spec 007 para
     * saber cuándo).
     */
    private void renderPluginHomeCards() {
        LinearLayout container = findViewById(R.id.layout_plugin_home_cards);
        container.removeAllViews();
        List<View> cards = pluginManager.collect(plugin -> plugin.getHomeCardView(this));
        for (View card : cards) {
            container.addView(card);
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
