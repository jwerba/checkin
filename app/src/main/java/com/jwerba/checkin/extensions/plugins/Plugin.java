package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.Nullable;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;

import java.time.LocalDate;
import java.util.List;

/**
 * Interfaz base para todos los plugins del sistema
 */
public interface Plugin {
    /**
     * @return ID único del plugin
     */
    String getId();
    
    /**
     * @return Nombre descriptivo del plugin
     */
    String getName();
    
    /**
     * @return Versión del plugin
     */
    String getVersion();
    
    /**
     * Inicializa el plugin con el contexto proporcionado
     * @param context Contexto del plugin con acceso a servicios de la app
     */
    void initialize(PluginContext context);
    
    /**
     * Se llama cuando el plugin se habilita
     */
    void onEnable();
    
    /**
     * Se llama cuando el plugin se deshabilita
     */
    void onDisable();
    
    /**
     * @return true si el plugin está habilitado
     */
    boolean isEnabled();
    
    /**
     * @return Manifiesto del plugin con metadatos
     */
    PluginManifest getManifest();

    // --- Eventos de ciclo de vida de la app (specs/007-plugin-lifecycle-events/) ---
    // Todos default/no-op: un plugin solo overridea los que le interesan, sin
    // romper ningún plugin existente de spec 006 (SC-004). Ninguno de los
    // avisos "Before" puede vetar la acción real (FR-017) — ver
    // contracts/plugin-lifecycle-contract.md.

    /** FR-001. Conjunto de días del mes actualmente visible en el calendario. */
    default void onDaysLoaded(CalendarMonth month, List<Day> days) {
    }

    /** FR-002. Antes de que cambie el mes visible en el calendario. */
    default void onBeforeCalendarChanged(CalendarMonth outgoing) {
    }

    /** FR-002. En el momento en que cambia el mes visible. */
    default void onCalendarChanged(CalendarMonth incoming) {
    }

    /** FR-002. Después de que el cambio de mes visible se completó. */
    default void onAfterCalendarChanged(CalendarMonth incoming) {
    }

    /** FR-003. Antes de que se marque, cambie o borre la marca de un día. */
    default void onBeforeDayChanged(LocalDate date) {
    }

    /** FR-003. En el momento del cambio; {@code newType == null} si se borró la marca. */
    default void onDayChanged(LocalDate date, @Nullable DayTypeId newType) {
    }

    /** FR-003. Después de que el cambio de día se completó. */
    default void onAfterDayChanged(LocalDate date, @Nullable DayTypeId newType) {
    }

    /** FR-004. La app completa pasó a primer plano. */
    default void onAppForegrounded() {
    }

    /** FR-004. La app completa pasó a segundo plano. */
    default void onAppBackgrounded() {
    }

    /** FR-013. Antes de que se cree un tipo de día nuevo. */
    default void onBeforeDayTypeCreated() {
    }

    /** FR-013. En el momento de la creación de un tipo de día nuevo. */
    default void onDayTypeCreated(DayTypeInfo type) {
    }

    /** FR-013. Después de que la creación se completó. */
    default void onAfterDayTypeCreated(DayTypeInfo type) {
    }

    /** FR-014. Aviso único (sin Before/After) al editar un tipo existente. */
    default void onDayTypeModified(DayTypeInfo type) {
    }

    /** FR-015. Antes de que se elimine un tipo de día custom. */
    default void onBeforeDayTypeDeleted(String stableId) {
    }

    /** FR-015. En el momento de la eliminación. */
    default void onDayTypeDeleted(String stableId) {
    }

    /**
     * FR-015. Después de que la eliminación —incluyendo el borrado en
     * cascada de los días marcados con ese tipo— se completó. Ese borrado en
     * cascada NO dispara {@link #onDayChanged} por cada día afectado
     * (FR-016).
     */
    default void onAfterDayTypeDeleted(String stableId) {
    }

    // --- Puntos de extensión de UI (specs/008-plugin-ui-extensions/) ---
    // Default/no-op — un plugin solo los overridea si tiene algo para
    // mostrar. Se llaman en un momento y desde un componente distintos de
    // los eventos de arriba — ver contracts/plugin-ui-contract.md.

    /**
     * Badge a superponer sobre el marcador de tipo de día de {@code date}
     * (no lo reemplaza), o {@code null} si no hay nada que mostrar ese día.
     * Se llama desde cero después de cada reinicio de la app — si tu
     * respuesta depende de algo que pasó en el pasado, sos vos quien tiene
     * que haberlo persistido (ver {@link PluginContext#getPluginData()}).
     */
    default Drawable getCalendarBadge(LocalDate date) {
        return null;
    }

    /**
     * Una tarjeta propia para la pantalla principal (se apila junto a las
     * demás, en orden de registro), o {@code null} si no querés agregar
     * ninguna.
     */
    default View getHomeCardView(Context context) {
        return null;
    }

    // NOTA: la detección de presencia (checkPresence()) deliberadamente NO es
    // un método de esta interfaz — ver
    // extensions/plugins/detection/DetectionCapable.java. Ponerlo acá como
    // default implicaría que cualquier plugin "checkea presencia", cuando es
    // una capacidad de un subconjunto de plugins (specs/010-geolocation-plugin/,
    // corrección post-implementación).
}