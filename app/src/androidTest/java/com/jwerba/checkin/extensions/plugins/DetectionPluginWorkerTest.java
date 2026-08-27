package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.TestWorkerBuilder;

import com.jwerba.checkin.extensions.plugins.detection.DetectionPluginWorker;
import com.jwerba.checkin.plugins.detectionfixture.DetectionFixturePlugin;
import com.jwerba.checkin.storage.CheckinDatabase;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * specs/009-detection-plugin-base/ US2/US3 — verifica el mecanismo común de
 * chequeo periódico ({@link DetectionPluginWorker}) contra
 * {@link DetectionFixturePlugin}, ya que ni el plugin de Wi-Fi ni el de Geo
 * evalúan nada real todavía (eso es 11c-ii/11b). Mismo precedente que
 * {@code PluginUiExtensionsTest}: singletons reales, sin mocks.
 */
@RunWith(AndroidJUnit4.class)
public class DetectionPluginWorkerTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);

    @After
    public void tearDown() {
        pluginManager.unregisterPlugin("fixture-1");
        pluginManager.unregisterPlugin("fixture-2");
    }

    /** US2, acceptance scenario 1: el chequeo periódico de un plugin corre y no afecta a otros. */
    @Test
    public void detectionPluginWorker_invokesCheckPresenceOfTargetPlugin() throws Exception {
        DetectionFixturePlugin fixture = new DetectionFixturePlugin("fixture-1");
        pluginManager.registerPlugin(fixture);

        DetectionPluginWorker worker = TestWorkerBuilder.from(
                        context, DetectionPluginWorker.class, Executors.newSingleThreadExecutor())
                .setInputData(DetectionPluginWorker.inputData("fixture-1"))
                .build();
        androidx.work.ListenableWorker.Result result = worker.doWork();

        assertThat(result).isEqualTo(androidx.work.ListenableWorker.Result.success());
        assertThat(fixture.getCheckPresenceCallCount()).isEqualTo(1);
    }

    /** US2, acceptance scenario 1: un pluginId sin plugin registrado (desinstalado) no hace nada, no falla. */
    @Test
    public void detectionPluginWorker_missingPlugin_stillSucceeds() {
        DetectionPluginWorker worker = TestWorkerBuilder.from(
                        context, DetectionPluginWorker.class, Executors.newSingleThreadExecutor())
                .setInputData(DetectionPluginWorker.inputData("never-registered"))
                .build();

        assertThat(worker.doWork()).isEqualTo(androidx.work.ListenableWorker.Result.success());
    }

    /** US2, acceptance scenario 2: deshabilitar/desinstalar un plugin de detección no afecta a otro. */
    @Test
    public void unregisteringOnePlugin_doesNotCancelAnothersPeriodicWork() {
        DetectionFixturePlugin fixtureOne = new DetectionFixturePlugin("fixture-1");
        DetectionFixturePlugin fixtureTwo = new DetectionFixturePlugin("fixture-2");
        pluginManager.registerPlugin(fixtureOne);
        pluginManager.registerPlugin(fixtureTwo);

        pluginManager.unregisterPlugin("fixture-1");

        List<WorkInfo> workInfos = getWorkInfos(DetectionPluginWorker.workName("fixture-2"));
        assertThat(workInfos).isNotEmpty();
        assertThat(workInfos.get(0).getState()).isNotEqualTo(WorkInfo.State.CANCELLED);
    }

    /** US3, acceptance scenario 1: una detección simulada elige un DayType y persiste su historial. */
    @Test
    public void simulatedDetection_choosesDayTypeAndPersistsHistory() throws Exception {
        DetectionFixturePlugin fixture = new DetectionFixturePlugin("fixture-1");
        pluginManager.registerPlugin(fixture);
        fixture.setSimulateDetection(true);

        DetectionPluginWorker worker = TestWorkerBuilder.from(
                        context, DetectionPluginWorker.class, Executors.newSingleThreadExecutor())
                .setInputData(DetectionPluginWorker.inputData("fixture-1"))
                .build();
        worker.doWork();

        List<PluginDataRecord> history = readHistory("fixture-1");
        assertThat(history).isNotEmpty();
        assertThat(history.get(0).recordType).isEqualTo(DetectionFixturePlugin.RECORD_TYPE_HISTORY);
        assertThat(history.get(0).date).isEqualTo(LocalDate.now());
    }

    /** US3, acceptance scenario 2: la entrada de historial sobrevive un "reinicio" (nueva instancia leyendo el mismo storage real). */
    @Test
    public void historyEntry_survivesSimulatedRestart() throws Exception {
        DetectionFixturePlugin fixture = new DetectionFixturePlugin("fixture-1");
        pluginManager.registerPlugin(fixture);
        fixture.setSimulateDetection(true);

        DetectionPluginWorker worker = TestWorkerBuilder.from(
                        context, DetectionPluginWorker.class, Executors.newSingleThreadExecutor())
                .setInputData(DetectionPluginWorker.inputData("fixture-1"))
                .build();
        worker.doWork();

        // Simula un reinicio: una PluginDataStore nueva, sin ningún estado en
        // memoria compartido con la anterior, leyendo la misma tabla Room real.
        PluginDataStore freshStore = new PluginDataStore(
                "fixture-1", CheckinDatabase.getInstance(context).pluginDataDao());
        assertThat(freshStore.getByType(DetectionFixturePlugin.RECORD_TYPE_HISTORY)).isNotEmpty();

        // limpieza manual — este registro no pasa por unregisterPlugin/tearDown
        for (PluginDataRecord record : freshStore.getByType(DetectionFixturePlugin.RECORD_TYPE_HISTORY)) {
            freshStore.remove(record.recordType, record.recordId);
        }
    }

    private List<WorkInfo> getWorkInfos(String workName) {
        try {
            return WorkManager.getInstance(context).getWorkInfosForUniqueWork(workName).get();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private List<PluginDataRecord> readHistory(String pluginId) {
        PluginDataStore store = new PluginDataStore(pluginId, CheckinDatabase.getInstance(context).pluginDataDao());
        List<PluginDataRecord> history = store.getByType(DetectionFixturePlugin.RECORD_TYPE_HISTORY);
        // limpieza manual — no pasa por unregisterPlugin/tearDown
        for (PluginDataRecord record : history) {
            store.remove(record.recordType, record.recordId);
        }
        return history;
    }
}
