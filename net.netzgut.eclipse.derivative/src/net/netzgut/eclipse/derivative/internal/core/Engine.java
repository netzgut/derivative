package net.netzgut.eclipse.derivative.internal.core;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.IPreferenceChangeListener;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.PreferenceChangeEvent;

/// The running plugin: one [DerivativeJob], the [ChangeListener] that feeds it, and a listener on
/// the workspace switches.
public final class Engine {

    /// The job family, to wait for the job with `IJobManager.join`.
    public static final Object JOB_FAMILY = DerivativeJob.FAMILY;

    private static final Set<String> RESCANNING_SWITCHES = Set.of(Settings.MARK_BUILD_FOLDERS,
                                                                  Settings.APPLY_RULE_FILES,
                                                                  Settings.MARK_NESTED_MODULES);

    private final DerivativeJob             job;
    private final ChangeListener            changeListener;
    private final IPreferenceChangeListener switchListener;
    private boolean                         started;

    public Engine(OutputFolders outputFolders) {
        RuleFileCache ruleFiles = new RuleFileCache();
        ResourceRules rules = new ResourceRules(ruleFiles, outputFolders, Settings::ruleSources);
        Scanner scanner = new Scanner(rules, ruleFiles);
        this.job = new DerivativeJob(scanner);
        this.changeListener = new ChangeListener(this.job::enqueue);
        this.switchListener = this::switchChanged;
    }

    /// Registers the listeners and scans every open project. Does nothing when already started.
    public synchronized void start() {
        if (this.started) {
            return;
        }

        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        workspace.addResourceChangeListener(this.changeListener, IResourceChangeEvent.POST_CHANGE);
        IEclipsePreferences switches = Settings.workspace();
        switches.addPreferenceChangeListener(this.switchListener);
        this.started = true;
        scanOpenProjects();
    }

    /// Removes the listeners and cancels the job.
    public synchronized void stop() {
        if (!this.started) {
            return;
        }

        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        workspace.removeResourceChangeListener(this.changeListener);
        IEclipsePreferences switches = Settings.workspace();
        switches.removePreferenceChangeListener(this.switchListener);
        this.job.cancel();
        this.started = false;
    }

    /// Calls `listener` after each run of the job with the resources whose derived flag it changed.
    /// It is called on the job's thread.
    public void addFlagListener(Consumer<Set<IResource>> listener) {
        this.job.addFlagListener(listener);
    }

    public void removeFlagListener(Consumer<Set<IResource>> listener) {
        this.job.removeFlagListener(listener);
    }

    /// Queues every open project for a scan.
    public void scanOpenProjects() {
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        List<IProject> openProjects = NestedProjects.openProjects(workspace);
        this.job.enqueue(openProjects);
    }

    private void switchChanged(PreferenceChangeEvent event) {
        String key = event.getKey();
        if (RESCANNING_SWITCHES.contains(key)) {
            scanOpenProjects();
        }
    }
}
