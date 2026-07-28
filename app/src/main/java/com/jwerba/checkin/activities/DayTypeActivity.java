package com.jwerba.checkin.activities;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Window;
import android.widget.ImageButton;

import com.jwerba.checkin.model.HolidayDay;
import com.jwerba.checkin.model.OfficeDay;
import com.jwerba.checkin.R;

public class DayTypeActivity extends Activity {

    /**
     * Sentinel value for the "dayType" result extra meaning "remove this
     * day's marking" — see MainActivity.onActivityResult / DataManager
     * .CLEAR_SELECTION, which must keep matching this literal.
     */
    public static final String ACTION_CLEAR = "clear";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_day_type);

        String currentTypeId = this.getIntent().getStringExtra("dayType");
        setupEvents(currentTypeId);
    }

    private void setupEvents(String currentTypeId) {
        Intent returnIntent = new Intent();
        returnIntent.putExtra("date", this.getIntent().getLongExtra("date", 0));
        setResult(Activity.RESULT_CANCELED, returnIntent);

        ImageButton imageButtonOffice = (ImageButton) findViewById(R.id.imageButtonOffice);
        imageButtonOffice.setOnClickListener(v -> {
            returnIntent.putExtra("dayType", OfficeDay.TYPE_ID.toStableId());
            setResult(Activity.RESULT_OK, returnIntent);
            finish();
        });

        ImageButton imageButtonHoliday = (ImageButton) findViewById(R.id.imageButtonHoliday);
        imageButtonHoliday.setOnClickListener(v -> {
            returnIntent.putExtra("dayType", HolidayDay.TYPE_ID.toStableId());
            setResult(Activity.RESULT_OK, returnIntent);
            finish();
        });

        ImageButton imageButtonClear = (ImageButton) findViewById(R.id.imageButtonClear);
        imageButtonClear.setOnClickListener(v -> {
            returnIntent.putExtra("dayType", ACTION_CLEAR);
            setResult(Activity.RESULT_OK, returnIntent);
            finish();
        });

        if (OfficeDay.TYPE_ID.toStableId().equals(currentTypeId)) {
            imageButtonOffice.setPressed(true);
        } else if (HolidayDay.TYPE_ID.toStableId().equals(currentTypeId)) {
            imageButtonHoliday.setPressed(true);
        }
    }
}
