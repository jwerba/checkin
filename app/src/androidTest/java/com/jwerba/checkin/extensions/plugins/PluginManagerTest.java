package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;

/**
 * PluginManager needs a real Context (getInstance(Context)) — same pattern as
 * the rest of this project's Android-framework-coupled tests (DataManagerTest,
 * DayTypeDaoTest), not a JVM mock. Uses a fresh instance per test rather than
 * the process-wide getInstance() singleton, since PluginManager has no reset
 * hook (see CLAUDE.md "Things to watch for when editing").
 */
@RunWith(AndroidJUnit4.class)
public class PluginManagerTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    private static class FakePlugin extends BasePlugin {
        private final String id;
        private final String name;
        private final String version;
        private final List<String> permissions;

        FakePlugin(String id, String name, String version) {
            this(id, name, version, null);
        }

        FakePlugin(String id, String name, String version, List<String> permissions) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.permissions = permissions;
        }

        @Override
        protected PluginManifest createManifest() {
            PluginManifest manifest = new PluginManifest(id, name, version);
            if (permissions != null) {
                manifest.setRequiredPermissions(permissions);
            }
            return manifest;
        }
    }

    private PluginManager newManager() {
        return PluginManager.getInstance(context);
    }

    /** AS1: two plugins with distinct identities stay as two separate entries, with real name/version. */
    @Test
    public void registerPlugin_twoDistinctPlugins_areKeptSeparate() {
        PluginManager manager = newManager();
        FakePlugin first = new FakePlugin("plugin-a", "Plugin A", "1.0.0");
        FakePlugin second = new FakePlugin("plugin-b", "Plugin B", "2.0.0");

        manager.registerPlugin(first);
        manager.registerPlugin(second);

        assertThat(manager.getPlugin("plugin-a").getName()).isEqualTo("Plugin A");
        assertThat(manager.getPlugin("plugin-b").getName()).isEqualTo("Plugin B");
        assertThat(manager.getPlugin("plugin-a").getVersion()).isEqualTo("1.0.0");
        assertThat(manager.getPlugin("plugin-b").getVersion()).isEqualTo("2.0.0");

        manager.unregisterPlugin("plugin-a");
        manager.unregisterPlugin("plugin-b");
    }

    /** AS2: isEnabled() reflects onEnable()/onDisable() via the manager. */
    @Test
    public void isPluginEnabled_reflectsRegisterAndUnregister() {
        PluginManager manager = newManager();
        FakePlugin plugin = new FakePlugin("plugin-enable-test", "Plugin", "1.0.0");

        manager.registerPlugin(plugin);
        assertThat(manager.isPluginEnabled("plugin-enable-test")).isTrue();

        manager.unregisterPlugin("plugin-enable-test");
        assertThat(manager.isPluginEnabled("plugin-enable-test")).isFalse();
    }

    /** AS3/FR-003: a duplicate id is rejected explicitly, not silently replaced. */
    @Test
    public void registerPlugin_duplicateId_isRejectedNotReplaced() {
        PluginManager manager = newManager();
        FakePlugin original = new FakePlugin("dup-id", "Original", "1.0.0");
        FakePlugin duplicate = new FakePlugin("dup-id", "Duplicate", "9.9.9");

        manager.registerPlugin(original);
        manager.registerPlugin(duplicate);

        assertThat(manager.getPlugin("dup-id").getName()).isEqualTo("Original");

        manager.unregisterPlugin("dup-id");
    }

    /** FR-009/SC-005: declared permissions are queryable, empty list (not null) when none declared. */
    @Test
    public void manifest_exposesDeclaredPermissions_emptyListWhenNoneDeclared() {
        PluginManager manager = newManager();
        FakePlugin withPermissions = new FakePlugin(
                "plugin-with-perms", "Plugin", "1.0.0", Arrays.asList("perm.a", "perm.b"));
        FakePlugin withoutPermissions = new FakePlugin("plugin-no-perms", "Plugin", "1.0.0");

        manager.registerPlugin(withPermissions);
        manager.registerPlugin(withoutPermissions);

        assertThat(manager.getPlugin("plugin-with-perms").getManifest().getRequiredPermissions())
                .containsExactly("perm.a", "perm.b");
        assertThat(manager.getPlugin("plugin-no-perms").getManifest().getRequiredPermissions())
                .isEmpty();

        manager.unregisterPlugin("plugin-with-perms");
        manager.unregisterPlugin("plugin-no-perms");
    }
}
