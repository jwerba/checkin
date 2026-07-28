package com.jwerba.checkin.model.registry;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.model.HolidayDay;
import com.jwerba.checkin.model.OfficeDay;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Fixed lookup of the two core day types. Deliberately has no public
 * registration method in this spec — there is no real caller for one yet (no
 * plugin loading exists). See
 * specs/001-day-model-refactor/contracts/day-type-registration.md for the
 * registration contract this is expected to grow into.
 */
@Singleton
public class DayTypeRegistry {

    private interface DayFactory {
        Day create(LocalDate date, String description);
    }

    private final Map<String, DayFactory> entries = new HashMap<>();

    @Inject
    public DayTypeRegistry() {
        entries.put(OfficeDay.TYPE_ID.toStableId(), OfficeDay::new);
        entries.put(HolidayDay.TYPE_ID.toStableId(), HolidayDay::new);
    }

    /**
     * Resolves a persisted stableId back to a {@link Day} instance. Returns
     * empty (never throws, never deletes anything) if the id isn't one of the
     * two known core types — see spec.md FR-007.
     */
    public Optional<Day> resolve(String stableId, LocalDate date, String description) {
        DayFactory factory = entries.get(stableId);
        if (factory == null) {
            return Optional.empty();
        }
        return Optional.of(factory.create(date, description));
    }
}
