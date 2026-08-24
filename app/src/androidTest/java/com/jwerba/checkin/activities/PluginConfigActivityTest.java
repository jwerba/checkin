package com.jwerba.checkin.activities;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.jwerba.checkin.extensions.plugins.PluginSettingsStore;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * specs/008-plugin-ui-extensions/ User Story 4. `PluginConfigActivity` en
 * sí es UI dinámica (construye una fila por campo declarado) — sin
 * precedente de tests dirigidos por Espresso en este proyecto (mismo
 * criterio ya aplicado en spec 007), así que esto verifica el mecanismo
 * real que la Activity usa para persistir (`PluginSettingsStore`, con
 * `Context` real, no solo el namespacing puro ya cubierto por
 * `PluginSettingsStoreTest` JVM): un valor persiste entre "entradas" a la
 * pantalla, y dos plugins con un campo de la misma clave no se pisan
 * (FR-008). El renderizado real de los campos y la navegación se verifican
 * a mano en quickstart.md Escenario 5/6.
 */
@RunWith(AndroidJUnit4.class)
public class PluginConfigActivityTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginSettingsStore store = new PluginSettingsStore();

    @Test
    public void value_persistsAcrossReads_sameAsReopeningTheScreenWould() {
        store.setString(context, "fixture-plugin-id", "label", "Oficina Centro");

        String reread = store.getString(context, "fixture-plugin-id", "label", "");

        assertThat(reread).isEqualTo("Oficina Centro");
    }

    @Test
    public void twoPlugins_withAFieldOfTheSameKey_neverCollide() {
        store.setString(context, "plugin-a", "threshold", "10");
        store.setString(context, "plugin-b", "threshold", "99");

        assertThat(store.getString(context, "plugin-a", "threshold", "")).isEqualTo("10");
        assertThat(store.getString(context, "plugin-b", "threshold", "")).isEqualTo("99");
    }
}
