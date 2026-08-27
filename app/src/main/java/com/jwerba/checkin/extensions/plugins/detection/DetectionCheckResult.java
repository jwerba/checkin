package com.jwerba.checkin.extensions.plugins.detection;

/**
 * Resultado de un chequeo de {@link DetectionCapable#checkPresence()} — contrato
 * compartido por cualquier plugin de detección (Wi-Fi, Geo, o cualquier otro
 * futuro), no específico de uno solo. Vive en este sub-paquete, no en
 * {@code extensions.plugins} — solo le importa a un plugin que efectivamente
 * hace detección, no a cualquier plugin (specs/010-geolocation-plugin/,
 * corrección post-implementación: ver research.md). Deliberadamente no lleva
 * qué {@code DayType} elegir ni nada de historial — eso es responsabilidad
 * del propio plugin, dentro de su implementación de {@code checkPresence()}.
 */
public class DetectionCheckResult {

    public final boolean detected;

    private DetectionCheckResult(boolean detected) {
        this.detected = detected;
    }

    public static DetectionCheckResult notDetected() {
        return new DetectionCheckResult(false);
    }

    public static DetectionCheckResult detected() {
        return new DetectionCheckResult(true);
    }
}
