package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

public class BasePluginTest {

    private static class FakePlugin extends BasePlugin {
        @Override
        protected PluginManifest createManifest() {
            return new PluginManifest("fake-id", "Fake Plugin", "1.2.3");
        }
    }

    @Test
    public void getters_returnEmptyBeforeInitialize() {
        FakePlugin plugin = new FakePlugin();

        assertThat(plugin.getId()).isEmpty();
        assertThat(plugin.getName()).isEmpty();
        assertThat(plugin.getVersion()).isEmpty();
    }

    @Test
    public void getters_delegateToManifestAfterInitialize() {
        FakePlugin plugin = new FakePlugin();

        plugin.initialize(new PluginContext(null, null));

        assertThat(plugin.getId()).isEqualTo("fake-id");
        assertThat(plugin.getName()).isEqualTo("Fake Plugin");
        assertThat(plugin.getVersion()).isEqualTo("1.2.3");
    }

    @Test
    public void isEnabled_isFalseUntilOnEnableIsCalled() {
        FakePlugin plugin = new FakePlugin();

        assertThat(plugin.isEnabled()).isFalse();

        plugin.onEnable();
        assertThat(plugin.isEnabled()).isTrue();

        plugin.onDisable();
        assertThat(plugin.isEnabled()).isFalse();
    }
}
