package com.jwerba.checkin.extensions.plugins;

/**
 * Read-only, plugin-facing view of a day type — specs/007-plugin-lifecycle-events/
 * data-model.md #9. Deliberately not {@code storage.DayTypeEntity} itself:
 * keeps the plugin contract decoupled from a Room {@code @Entity}, which is
 * a persistence detail that already changed once (specs/005-configurable-day-types/
 * replaced the fixed Day hierarchy) and could change again independently of
 * this contract.
 */
public class DayTypeInfo {

    public final String stableId;
    public final String name;
    public final String iconRef;
    public final boolean deletable;

    public DayTypeInfo(String stableId, String name, String iconRef, boolean deletable) {
        this.stableId = stableId;
        this.name = name;
        this.iconRef = iconRef;
        this.deletable = deletable;
    }
}
