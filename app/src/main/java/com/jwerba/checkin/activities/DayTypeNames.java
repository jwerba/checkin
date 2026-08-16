package com.jwerba.checkin.activities;

import android.content.Context;

import com.jwerba.checkin.R;
import com.jwerba.checkin.model.CoreDayTypes;
import com.jwerba.checkin.storage.DayTypeEntity;

/**
 * Resolves a {@link DayTypeEntity}'s display name. {@code null} for the two
 * protected core rows means "use the localized string resource", not "no
 * name" — see specs/005-configurable-day-types/research.md #3.
 */
public final class DayTypeNames {

    private DayTypeNames() {
    }

    public static String resolve(Context context, DayTypeEntity entity) {
        if (entity.name != null) {
            return entity.name;
        }
        if (CoreDayTypes.OFFICE.toStableId().equals(entity.stableId)) {
            return context.getString(R.string.day_type_name_office);
        }
        if (CoreDayTypes.HOLIDAY.toStableId().equals(entity.stableId)) {
            return context.getString(R.string.day_type_name_holiday);
        }
        return entity.stableId;
    }
}
