package com.jwerba.checkin.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.View;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;

import com.applandeo.materialcalendarview.CalendarDay;
import com.applandeo.materialcalendarview.CalendarView;
import com.applandeo.materialcalendarview.EventDay;
import com.applandeo.materialcalendarview.listeners.OnCalendarDayClickListener;
import com.google.android.material.navigation.NavigationView;
import com.jwerba.checkin.CalendarUiState;
import com.jwerba.checkin.DetectionRunner;
import com.jwerba.checkin.MainViewModel;
import com.jwerba.checkin.helpers.CustomNotificationBuilder;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.plugins.MyPlugin;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;
import com.jwerba.checkin.R;
import com.jwerba.checkin.strategies.DetectionListener;
import com.jwerba.checkin.strategies.DetectionStrategy;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Map;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public class MainActivity extends AppCompatActivity
        implements NavigationView.OnNavigationItemSelectedListener {


    private PluginManager pluginManager;
    private MainViewModel viewModel;
    private CalendarUiState latestUiState;
    public static final int REQUEST_CODE_DAY_TYPE_ACTIVITY = 1;
    private final String TAG = getClass().getTypeName();
    private CalendarView calendarView;
    private boolean initialized = false;
    private BroadcastReceiver broadcastReceiver;
    private boolean isReceiverRegistered = false;
    private String lastDetectedSSID = null;

    private final DetectionRunner runner = new DetectionRunner(this);

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_DAY_TYPE_ACTIVITY) {
            if (resultCode == Activity.RESULT_OK) {
                String result = data.getStringExtra("dayType");
                long dateInMillis = data.getLongExtra("date", 0);
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(dateInMillis);
                DayType r = Enum.valueOf(DayType.class, result);
                LocalDate d = LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
                Day day = new Day(d, r);
                viewModel.onDateDetailsChanged(day);
                //displayContent();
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
        // Aquí puedes registrar plugins programáticamente
        // Ejemplo:
        pluginManager.registerPlugin(new MyPlugin());

        // O cargar plugins desde un directorio
        // loadPluginsFromDirectory();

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

        /*
        FloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(MainActivity.this, NoteActivity.class));
            }
        });
        */
        PreferenceManager.setDefaultValues(this, R.xml.pref_general, false);
        PreferenceManager.setDefaultValues(this, R.xml.pref_notification, false);
        PreferenceManager.setDefaultValues(this, R.xml.pref_data_sync, false);

        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        NavigationView navigationView = (NavigationView) findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(this);

        viewModel.getUiState().observe(this, this::renderUiState);

        if (!this.initialized) {
            this.calendarView = (CalendarView) findViewById(R.id.calendar);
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
                DayType type = DayType.REGULAR_DAY;
                if (eventDay != null && latestUiState != null) {
                    String dateKey = CalendarUiState.dateKey(eventDay.getCalendar());
                    type = latestUiState.dayTypeMap.getOrDefault(dateKey, DayType.REGULAR_DAY);
                }
                showDayDetails(eventDay, type);
            });
        }
        int year = calendarView.getCurrentPageDate().get(Calendar.YEAR);
        int month = calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1;
        this.viewModel.onCalendarPageChanged(year, month);
        //displayContent();
        Log.i(TAG, "MainActivity.onCreate.end");
    }

    @SuppressLint("ResourceType")
    private void displayContent() {
        TextView textView = (TextView) findViewById(R.id.text_view_requiredDays);
        textView.setText("Required days: Loading...");
        textView = (TextView) findViewById(R.id.text_view_holidays);
        textView.setText("Holidays: Loading...");
        textView = (TextView) findViewById(R.id.text_view_attendedDays);
        textView.setText("Office: Loading...");
        textView = (TextView) findViewById(R.id.text_view_daysToComplete);
        textView.setText("Remaining: Loading...");
        textView = (TextView) findViewById(R.id.text_view_today);
        textView.setText("Today: Loading...");
        try {
            int year = calendarView.getCurrentPageDate().get(Calendar.YEAR);
            int month = calendarView.getCurrentPageDate().get(Calendar.MONTH) + 1;
            this.viewModel.onCalendarPageChanged(year, month);
            showWifiName(lastDetectedSSID == null ? getString(R.string.wifi_name_unknown) : lastDetectedSSID);
        } catch (Exception ex) {
            Log.e(TAG, "error on initializeDisplayContent", ex);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

    private void updateSettingsValuesOnSideNav() {
        //mNoteRecyclerAdapter.notifyDataSetChanged();
        //mCourseRecyclerAdapter.notifyDataSetChanged();

        NavigationView navigationView = findViewById(R.id.nav_view);
        View headerView = navigationView.getHeaderView(0);
        TextView userDisplayNameTextView = headerView.findViewById(R.id.user_display_name);
        TextView userEmailTextView = headerView.findViewById(R.id.user_email);
        SharedPreferences pref = android.preference.PreferenceManager.getDefaultSharedPreferences(this);
        String userDisplayName = pref.getString("pref_user_display", null);
        String userEmail = pref.getString("pref_user_ssid", null);

        userDisplayNameTextView.setText(userDisplayName);
        userEmailTextView.setText(userEmail);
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
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        //noinspection SimplifiableIfStatement
        if (id == R.id.action_settings) {
            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @SuppressWarnings("StatementWithEmptyBody")
    @Override
    public boolean onNavigationItemSelected(MenuItem item) {
        // Handle navigation view item clicks here.
        int id = item.getItemId();

        if (id == R.id.nav_notes) {
            //displayNotes();
        } else if (id == R.id.nav_courses) {
            displayCourses();
        } else if (id == R.id.nav_share) {
            handleEvent("Share");
        } else if (id == R.id.nav_send) {
            handleEvent("Send");
        }

        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        drawer.closeDrawer(GravityCompat.START);
        return true;
    }

    private void handleEvent(String msg) {
        //View view = findViewById(R.id.recyclerView);
        //Snackbar.make(view, msg, Snackbar.LENGTH_LONG).show();
    }

    private void displayCourses() {
        /*
        final GridLayoutManager layoutManager = new GridLayoutManager(this, 2);
        recycler.setLayoutManager(layoutManager );

        recycler.setAdapter(mCourseRecyclerAdapter);
        */
        NavigationView navigationView = findViewById(R.id.nav_view);
        navigationView.getMenu().findItem(R.id.nav_courses).setChecked(true);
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

    private void showWifiName(String name) {
        TextView textView = (TextView) findViewById(R.id.text_view_currentWifi);
        textView.setText(getString(R.string.wifi_name_format, name));
    }

    private void renderUiState(CalendarUiState state) {
        this.latestUiState = state;

        CalendarView calendarView = findViewById(R.id.calendar);
        calendarView.setEvents(state.events);

        TextView textView = (TextView) findViewById(R.id.text_view_requiredDays);
        textView.setText(getString(R.string.stats_required_days_format, state.requiredDays));

        textView = (TextView) findViewById(R.id.text_view_holidays);
        textView.setText(getString(R.string.stats_holidays_format, state.nonWeekendHolidays));

        textView = (TextView) findViewById(R.id.text_view_attendedDays);
        textView.setText(getString(R.string.stats_office_format, state.officeDays + state.wfaDays + state.verifiedOfficeDays));

        textView = (TextView) findViewById(R.id.text_view_daysToComplete);
        int remaining = state.requiredDays - (state.officeDays + state.verifiedOfficeDays + state.nonWeekendHolidays);
        textView.setText(getString(R.string.stats_remaining_format, remaining));
    }

    private void showDayDetails(EventDay eventDay, DayType type) {
        Log.i(TAG, String.valueOf(eventDay.getCalendar().get(Calendar.DAY_OF_MONTH)));
        Intent intent = new Intent(getApplicationContext(), DayTypeActivity.class);
        Bundle options = new Bundle();
        intent.putExtra("dayType", type.getCode());
        intent.putExtra("date", eventDay.getCalendar().getTimeInMillis());
        startActivityForResult(intent, REQUEST_CODE_DAY_TYPE_ACTIVITY, options);
    }

}



