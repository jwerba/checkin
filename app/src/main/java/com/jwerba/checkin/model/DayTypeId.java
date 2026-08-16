package com.jwerba.checkin.model;

/**
 * Stable, namespaced identifier for a day type. Always composed by this class
 * itself (never concatenated ad hoc elsewhere) so a plugin can never fabricate
 * an id in the "core." namespace — see spec 001-day-model-refactor FR-008.
 */
public final class DayTypeId {

    public enum Origin { CORE, PLUGIN, CUSTOM }

    private static final String CORE_PREFIX = "core.";
    private static final String CUSTOM_PREFIX = "custom.";
    private static final String PLUGIN_PREFIX = "plugins.";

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
     * A user-created day type — specs/005-configurable-day-types/. {@code
     * uuid} is the type's own generated identity (e.g. from
     * {@code UUID.randomUUID()}), not a user-facing name — the display name
     * is separate, editable data stored in {@code DayTypeEntity.name}.
     */
    public static DayTypeId custom(String uuid) {
        return new DayTypeId(Origin.CUSTOM, null, uuid);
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

    /**
     * Reconstructs a {@link DayTypeId} from a persisted stableId string (e.g.
     * a {@code DayEntity.type} or {@code DayTypeEntity.stableId} value read
     * from Room) by inspecting its namespace prefix — needed because
     * specs/005-configurable-day-types/ replaces the fixed 2-entry type
     * registry with an arbitrary set of rows, so there is no longer a closed
     * switch of known types to resolve against.
     */
    public static DayTypeId fromStableId(String stableId) {
        if (stableId == null) {
            throw new IllegalArgumentException("stableId is null");
        }
        if (stableId.startsWith(CORE_PREFIX)) {
            return core(stableId.substring(CORE_PREFIX.length()));
        }
        if (stableId.startsWith(CUSTOM_PREFIX)) {
            return custom(stableId.substring(CUSTOM_PREFIX.length()));
        }
        if (stableId.startsWith(PLUGIN_PREFIX)) {
            String rest = stableId.substring(PLUGIN_PREFIX.length());
            int separator = rest.indexOf('.');
            if (separator < 0) {
                throw new IllegalArgumentException("Malformed plugin stableId: " + stableId);
            }
            return plugin(rest.substring(0, separator), rest.substring(separator + 1));
        }
        throw new IllegalArgumentException("Unrecognized stableId namespace: " + stableId);
    }

    public Origin getOrigin() {
        return origin;
    }

    public String getName() {
        return name;
    }

    public String toStableId() {
        switch (origin) {
            case CORE:
                return CORE_PREFIX + name;
            case CUSTOM:
                return CUSTOM_PREFIX + name;
            default:
                return PLUGIN_PREFIX + pluginNamespace + "." + name;
        }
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
