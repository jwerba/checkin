package com.jwerba.checkin.extensions.plugins;

/**
 * Required/missing office days for a month, exposed to plugins on demand —
 * specs/007-plugin-lifecycle-events/data-model.md. Always computed by
 * reusing {@code CalendarUiState.getExpectedPresenceDays} (research.md #8),
 * never reimplemented here — see SC-006.
 */
public class MonthStats {

    public final int requiredDays;
    public final int missingDays;

    public MonthStats(int requiredDays, int missingDays) {
        this.requiredDays = requiredDays;
        this.missingDays = missingDays;
    }
}
