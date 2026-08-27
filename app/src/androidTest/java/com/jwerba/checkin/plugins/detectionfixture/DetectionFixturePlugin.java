package com.jwerba.checkin.plugins.detectionfixture;

import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.PluginManifest;
import com.jwerba.checkin.extensions.plugins.detection.DetectionCapable;
import com.jwerba.checkin.extensions.plugins.detection.DetectionCheckResult;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Plugin de detección de prueba — specs/009-detection-plugin-base/ US2/US3.
 * Vive en {@code androidTest}, nunca en {@code main}: no es parte del
 * producto entregado, solo prueba que el contrato
 * (contracts/detection-plugin-contract.md) es implementable end-to-end antes
 * de que 11c-ii/11b lo hagan de verdad (plan.md, research.md #7). Implementa
 * {@link DetectionCapable} explícitamente (specs/010-geolocation-plugin/,
 * corrección post-implementación — ver Plugin.java).
 */
public class DetectionFixturePlugin extends BasePlugin implements DetectionCapable {

    public static final String RECORD_TYPE_HISTORY = "detection-history";

    private final String id;
    private volatile boolean simulateDetection;
    private final AtomicInteger checkPresenceCallCount = new AtomicInteger(0);

    public DetectionFixturePlugin(String id) {
        this.id = id;
    }

    @Override
    protected PluginManifest createManifest() {
        return new PluginManifest(id, "Detection Fixture " + id, "1.0.0");
    }

    @Override
    public void onEnable() {
        super.onEnable();
        getPluginContext().schedulePeriodicDetectionCheck();
    }

    public void setSimulateDetection(boolean simulateDetection) {
        this.simulateDetection = simulateDetection;
    }

    public int getCheckPresenceCallCount() {
        return checkPresenceCallCount.get();
    }

    /**
     * US3: si {@link #simulateDetection}, elige el primer {@code DayType}
     * disponible (vía {@code PluginContext#getDayTypes()}, spec 007) y
     * persiste una entrada de historial (vía {@code getPluginData()}, spec
     * 008) — demuestra que el patrón común (research.md #4) alcanza sin
     * necesitar ningún mecanismo nuevo.
     */
    @Override
    public DetectionCheckResult checkPresence() {
        checkPresenceCallCount.incrementAndGet();
        if (!simulateDetection) {
            return DetectionCheckResult.notDetected();
        }
        List<DayTypeInfo> dayTypes = getPluginContext().getDayTypes();
        if (!dayTypes.isEmpty()) {
            String chosenDayTypeId = dayTypes.get(0).stableId;
            getPluginContext().getPluginData().put(
                    RECORD_TYPE_HISTORY, UUID.randomUUID().toString(), LocalDate.now(), chosenDayTypeId);
        }
        return DetectionCheckResult.detected();
    }
}
