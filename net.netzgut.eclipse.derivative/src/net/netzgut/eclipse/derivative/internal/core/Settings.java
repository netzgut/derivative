package net.netzgut.eclipse.derivative.internal.core;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.runtime.preferences.AbstractPreferenceInitializer;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;

import net.netzgut.eclipse.derivative.internal.Activator;

/// The plugin's switches. Each one is on unless it is set to `false`.
///
/// The workspace switches live in [InstanceScope]. The project switch lives in [ProjectScope],
/// which is the project's `.settings/net.netzgut.eclipse.derivative.prefs`.
public final class Settings {

    /// The project's Enabled switch.
    public static final String ENABLED = "enabled";

    /// The workspace's switch for the built-in build folders and the `.classpath` output folders.
    public static final String MARK_BUILD_FOLDERS = "markBuildFolders";

    /// The workspace's switch for `.derivative` rule files.
    public static final String APPLY_RULE_FILES = "applyRuleFiles";

    /// The workspace's switch for the folders of nested modules.
    public static final String MARK_NESTED_MODULES = "markNestedModules";

    /// The workspace's Redirect editors switch.
    public static final String REDIRECT_EDITORS = "redirectEditors";

    /// The name of the project's preference file in its `.settings` folder.
    public static final String PROJECT_PREFERENCES_FILE = Activator.PLUGIN_ID + ".prefs";

    private Settings() {
    }

    /// Puts the defaults into [DefaultScope], where the preference pages read them.
    public static final class Initializer extends AbstractPreferenceInitializer {

        @Override
        public void initializeDefaultPreferences() {
            IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(Activator.PLUGIN_ID);
            defaults.putBoolean(ENABLED, true);
            defaults.putBoolean(MARK_BUILD_FOLDERS, true);
            defaults.putBoolean(APPLY_RULE_FILES, true);
            defaults.putBoolean(MARK_NESTED_MODULES, true);
            defaults.putBoolean(REDIRECT_EDITORS, true);
        }
    }

    /// The node that holds the workspace switches.
    public static IEclipsePreferences workspace() {
        return InstanceScope.INSTANCE.getNode(Activator.PLUGIN_ID);
    }

    /// The node that holds `project`'s switch.
    public static IEclipsePreferences project(IProject project) {
        ProjectScope scope = new ProjectScope(project);
        return scope.getNode(Activator.PLUGIN_ID);
    }

    /// Whether the plugin sets flags on `project`'s resources at all: the project's Enabled switch.
    public static boolean isEnabled(IProject project) {
        return project(project).getBoolean(ENABLED, true);
    }

    /// The rules the workspace switches turn on.
    public static RuleSources ruleSources() {
        IEclipsePreferences switches = workspace();
        boolean buildFolders = switches.getBoolean(MARK_BUILD_FOLDERS, true);
        boolean ruleFiles = switches.getBoolean(APPLY_RULE_FILES, true);
        boolean nestedModules = switches.getBoolean(MARK_NESTED_MODULES, true);
        return new RuleSources(buildFolders, ruleFiles, nestedModules);
    }

    /// Whether a module file opened through an outer project is reopened in the module.
    public static boolean redirectsEditors() {
        return workspace().getBoolean(REDIRECT_EDITORS, true);
    }
}
