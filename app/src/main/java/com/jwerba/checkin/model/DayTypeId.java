package com.jwerba.checkin.model;

/**
 * Stable, namespaced identifier for a day type. Always composed by this class
 * itself (never concatenated ad hoc elsewhere) so a plugin can never fabricate
 * an id in the "core." namespace — see spec 001-day-model-refactor FR-008.
 */
public final class DayTypeId {

    public enum Origin { CORE, PLUGIN }

    private final Origin origin;
    private final String pluginNamespace;
    private final String name;

    private DayTypeId(Origin origin, String pluginNamespace, String name) {
        if (name == null || name.isEmpty() || name.contains(".")) {
            throw new IllegalArgumentException("Invalid day type name: " + name);
        }
        this.origin = origin;
        this.pluginNamespace = pluginNamespace;
        this.name = name;
    }

    public static DayTypeId core(String name) {
        return new DayTypeId(Origin.CORE, null, name);
    }

    /**
     * Not exercised in this spec (no plugin loading exists yet) — kept so the
     * future Plugins spec can compose plugin-origin ids without reshaping this
     * class. See contracts/day-type-registration.md.
     */
    public static DayTypeId plugin(String pluginNamespace, String name) {
        if (pluginNamespace == null || pluginNamespace.isEmpty() || pluginNamespace.contains(".")) {
            throw new IllegalArgumentException("Invalid plugin namespace: " + pluginNamespace);
        }
        return new DayTypeId(Origin.PLUGIN, pluginNamespace, name);
    }

    public Origin getOrigin() {
        return origin;
    }

    public String getName() {
        return name;
    }

    public String toStableId() {
        if (origin == Origin.CORE) {
            return "core." + name;
        }
        return "plugins." + pluginNamespace + "." + name;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof DayTypeId)) {
            return false;
        }
        return toStableId().equals(((DayTypeId) obj).toStableId());
    }

    @Override
    public int hashCode() {
        return toStableId().hashCode();
    }

    @Override
    public String toString() {
        return toStableId();
    }
}
