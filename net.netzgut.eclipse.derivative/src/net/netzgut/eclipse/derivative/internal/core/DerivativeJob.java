package net.netzgut.eclipse.derivative.internal.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.IWorkspaceRunnable;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.ISchedulingRule;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.jobs.MultiRule;

/// The one job that writes derived flags. It scans the resources that were queued since its last
/// run.
///
/// Its own writes cause `DERIVED_CHANGED` deltas, and the listener queues the owned ones again. The
/// rescan writes nothing, so the job stops after one more run.
final class DerivativeJob extends Job {

    /// The family of this job, for [Job#belongsTo] and `IJobManager.join`.
    static final Object FAMILY = DerivativeJob.class;

    /// How long the job waits for more resources before it runs, in milliseconds.
    private static final long DELAY = 100;

    private final Scanner                         scanner;
    private final Set<IResource>                  pending       = new LinkedHashSet<>();
    private final List<Consumer<Set<IResource>>> flagListeners = new CopyOnWriteArrayList<>();

    DerivativeJob(Scanner scanner) {
        super("Marking derived resources");
        this.scanner = scanner;
    }

    /// Queues `roots` for a scan and schedules the job.
    void enqueue(Collection<? extends IResource> roots) {
        if (roots.isEmpty()) {
            return;
        }

        synchronized (this.pending) {
            this.pending.addAll(roots);
        }

        schedule(DELAY);
    }

    /// Calls `listener` after each run with the resources whose flag changed in it, outside the
    /// workspace operation.
    void addFlagListener(Consumer<Set<IResource>> listener) {
        this.flagListeners.add(listener);
    }

    void removeFlagListener(Consumer<Set<IResource>> listener) {
        this.flagListeners.remove(listener);
    }

    @Override
    public boolean belongsTo(Object family) {
        return family == FAMILY;
    }

    @Override
    protected IStatus run(IProgressMonitor monitor) {
        List<IResource> roots = takePending();
        if (roots.isEmpty()) {
            return Status.OK_STATUS;
        }

        ISchedulingRule rule = projectsOf(roots);
        Set<IResource> changed = new LinkedHashSet<>();
        IWorkspaceRunnable scan = scanMonitor -> scanAll(roots, changed, scanMonitor);
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        try {
            workspace.run(scan, rule, IWorkspace.AVOID_UPDATE, monitor);
        }
        catch (CoreException e) {
            ILog.of(DerivativeJob.class).error("Marking derived resources failed", e);
        }

        if (!changed.isEmpty()) {
            Set<IResource> changedFlags = Set.copyOf(changed);
            for (Consumer<Set<IResource>> listener : this.flagListeners) {
                listener.accept(changedFlags);
            }
        }

        if (monitor.isCanceled()) {
            return Status.CANCEL_STATUS;
        }

        return Status.OK_STATUS;
    }

    private void scanAll(List<IResource> roots, Set<IResource> changed, IProgressMonitor monitor) {
        monitor.beginTask(getName(), roots.size());
        Scanner.Pass pass = this.scanner.newPass();
        for (IResource root : roots) {
            if (monitor.isCanceled()) {
                return;
            }

            IPath shownPath = root.getFullPath();
            monitor.subTask(shownPath.toString());
            monitor.worked(1);

            IProject project = root.getProject();
            if (!project.isOpen()) {
                continue;
            }

            boolean enabled = Settings.isEnabled(project);
            try {
                Set<IResource> changedBelowRoot = pass.scan(root, enabled);
                changed.addAll(changedBelowRoot);
            }
            catch (CoreException e) {
                // One broken resource must not stop the rest of the scan
                IPath rootPath = root.getFullPath();
                ILog.of(DerivativeJob.class).error("Marking derived resources failed in " + rootPath, e);
            }
        }
    }

    /// The pending roots, without those that lie below another pending root.
    private List<IResource> takePending() {
        List<IResource> queued;
        synchronized (this.pending) {
            queued = new ArrayList<>(this.pending);
            this.pending.clear();
        }

        return outermost(queued);
    }

    /// `queued` in its order, without the resources that lie below another one of them.
    static List<IResource> outermost(List<IResource> queued) {
        Set<IPath> queuedPaths = new HashSet<>();
        for (IResource resource : queued) {
            IPath path = resource.getFullPath();
            queuedPaths.add(path);
        }

        List<IResource> roots = new ArrayList<>();
        for (IResource candidate : queued) {
            IPath candidatePath = candidate.getFullPath();
            if (!isBelowAny(candidatePath, queuedPaths)) {
                roots.add(candidate);
            }
        }

        return roots;
    }

    private static boolean isBelowAny(IPath path, Set<IPath> paths) {
        IPath ancestor = path.removeLastSegments(1);
        while (ancestor.segmentCount() > 0) {
            if (paths.contains(ancestor)) {
                return true;
            }

            ancestor = ancestor.removeLastSegments(1);
        }

        return false;
    }

    private static ISchedulingRule projectsOf(List<IResource> roots) {
        Set<ISchedulingRule> projects = new LinkedHashSet<>();
        for (IResource root : roots) {
            IProject project = root.getProject();
            projects.add(project);
        }

        ISchedulingRule[] rules = projects.toArray(new ISchedulingRule[0]);
        return MultiRule.combine(rules);
    }
}
