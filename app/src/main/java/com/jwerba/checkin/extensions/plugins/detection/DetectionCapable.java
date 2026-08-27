package com.jwerba.checkin.extensions.plugins.detection;

import com.jwerba.checkin.extensions.plugins.Plugin;

/**
 * Un plugin que además hace detección de presencia — separado de {@link Plugin}
 * a propósito (specs/010-geolocation-plugin/, corrección post-implementación):
 * {@code checkPresence()} NO es un método default en {@code Plugin} porque eso
 * implicaría que cualquier plugin "checkea presencia", cuando en realidad es
 * una capacidad opcional de un subconjunto de plugins (hoy Geo, mañana Wi-Fi,
 * paso 11b). {@link DetectionPluginWorker} distingue vía {@code instanceof
 * DetectionCapable} en vez de llamar un método default de {@code Plugin}.
 *
 * <p>Cómo detectar presencia es enteramente responsabilidad de cada
 * implementación — este contrato solo exige el resultado (elegir
 * {@code DayType}, notificar o marcar directo, persistir historial, todo
 * queda a criterio del plugin, ver {@code GeoDetectionPlugin}).
 */
public interface DetectionCapable extends Plugin {

    DetectionCheckResult checkPresence();
}
