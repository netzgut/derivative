package net.netzgut.eclipse.derivative.internal.core;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IPath;

import net.netzgut.eclipse.derivative.internal.rules.BuiltInFolders;

/// Queues the resources whose decision a change can affect. It never writes.
///
/// | Change                                                   | Queued                                          |
/// | -------------------------------------------------------- | ----------------------------------------------- |
/// | a resource added or moved here                           | the resource                                    |
/// | a marker file such as `pom.xml` added or removed         | the folder that holds it                        |
/// | a `.derivative` added, changed or removed                | its folder, and the projects at or around it    |
/// | `.classpath` or the project preferences changed          | the project                                     |
/// | the derived flag of an owned or derived resource changed | the resource, so the rules win                  |
/// | the derived flag of a folder changed                     | the folder, whose content may have been skipped |
/// | a project opened, closed, added, moved or removed        | the project, and the projects around and in it  |
///
/// It does not look below a derived folder, because the scan does not either. A module inside one
/// reports its changes through its own project.
final class ChangeListener implements IResourceChangeListener {

    private static final String CLASSPATH_FILE = ".classpath";
    private static final String SETTINGS_FOLDER = ".settings";

    private static final int CONTENT_CHANGES = IResourceDelta.CONTENT | IResourceDelta.REPLACED;
    private static final int PROJECT_CHANGES = IResourceDelta.OPEN
                                               | IResourceDelta.MOVED_FROM
                                               | IResourceDelta.MOVED_TO;

    private final Consumer<Set<IResource>> enqueue;

    /// `enqueue` receives the queued resources of each change, possibly none.
    ChangeListener(Consumer<Set<IResource>> enqueue) {
        this.enqueue = enqueue;
    }

    @Override
    public void resourceChanged(IResourceChangeEvent event) {
        IResourceDelta delta = event.getDelta();
        if (delta == null) {
            return;
        }

        Set<IResource> roots = new LinkedHashSet<>();
        try {
            delta.accept(child -> visit(child, roots));
        }
        catch (CoreException e) {
            ILog.of(ChangeListener.class).error("Reading a resource change failed", e);
        }

        this.enqueue.accept(roots);
    }

    private static boolean visit(IResourceDelta delta, Set<IResource> roots) {
        IResource resource = delta.getResource();
        int type = resource.getType();
        if (type == IResource.ROOT) {
            return true;
        }

        if (type == IResource.PROJECT) {
            return visitProject(delta, (IProject) resource, roots);
        }

        int kind = delta.getKind();
        int flags = delta.getFlags();
        boolean folder = type == IResource.FOLDER;
        String name = resource.getName();

        if (kind == IResourceDelta.ADDED || kind == IResourceDelta.REMOVED) {
            if (kind == IResourceDelta.ADDED) {
                roots.add(resource);
            }

            if (BuiltInFolders.isMarker(name, folder)) {
                IContainer parent = resource.getParent();
                roots.add(parent);
            }

            if (name.equals(ResourceRules.RULE_FILE)) {
                ruleFileChanged(resource, roots);
            }

            projectFileChanged(resource, roots);
            return false;
        }

        if ((flags & CONTENT_CHANGES) != 0) {
            if (name.equals(ResourceRules.RULE_FILE)) {
                ruleFileChanged(resource, roots);
            }

            projectFileChanged(resource, roots);
        }

        boolean derived = resource.isDerived();
        if ((flags & IResourceDelta.DERIVED_CHANGED) != 0) {
            boolean ruled = derived || Ownership.isOwned(resource);
            if (ruled || folder) {
                roots.add(resource);
            }
        }

        return !(folder && derived);
    }

    private static boolean visitProject(IResourceDelta delta, IProject project, Set<IResource> roots) {
        int kind = delta.getKind();
        int flags = delta.getFlags();
        boolean added = kind == IResourceDelta.ADDED;
        boolean removed = kind == IResourceDelta.REMOVED;
        if (removed) {
            // A removed project reports the default location, not the one it had
            projectChanged(project, null, roots);
            return false;
        }

        if (added || (flags & PROJECT_CHANGES) != 0) {
            IPath location = project.getLocation();
            projectChanged(project, location, roots);
            return false;
        }

        return project.isOpen();
    }

    /// Queues the project when `resource` is its `.classpath`, its `.settings` folder, or its
    /// preference file in there.
    private static void projectFileChanged(IResource resource, Set<IResource> roots) {
        String name = resource.getName();
        IContainer parent = resource.getParent();
        IProject project = resource.getProject();
        boolean inProjectRoot = parent.equals(project);
        if (inProjectRoot && (name.equals(CLASSPATH_FILE) || name.equals(SETTINGS_FOLDER))) {
            roots.add(project);
            return;
        }

        IContainer grandparent = parent.getParent();
        boolean inSettingsFolder = parent.getName().equals(SETTINGS_FOLDER) && project.equals(grandparent);
        if (inSettingsFolder && name.equals(Settings.PROJECT_PREFERENCES_FILE)) {
            roots.add(project);
        }
    }

    /// Queues the folder of `ruleFile`, every open project at or below that folder, and the matching
    /// folder of every open project that encloses it.
    private static void ruleFileChanged(IResource ruleFile, Set<IResource> roots) {
        IContainer folder = ruleFile.getParent();
        roots.add(folder);

        IPath folderLocation = folder.getLocation();
        if (folderLocation == null) {
            return;
        }

        IWorkspace workspace = ruleFile.getWorkspace();
        for (IProject project : NestedProjects.openProjects(workspace)) {
            IPath projectLocation = project.getLocation();
            if (projectLocation == null) {
                continue;
            }

            if (folderLocation.isPrefixOf(projectLocation)) {
                roots.add(project);
            }
            else if (projectLocation.isPrefixOf(folderLocation)) {
                IPath folderPath = NestedProjects.relativeTo(projectLocation, folderLocation);
                IContainer matchingFolder = project.getFolder(folderPath);
                roots.add(matchingFolder);
            }
        }
    }

    /// Queues `project` if it is open, and every open project whose location contains `location` or
    /// lies inside it. Without a `location`, every open project is queued.
    private static void projectChanged(IProject project, IPath location, Set<IResource> roots) {
        if (project.isOpen()) {
            roots.add(project);
        }

        IWorkspace workspace = project.getWorkspace();
        for (IProject candidate : NestedProjects.openProjects(workspace)) {
            IPath candidateLocation = candidate.getLocation();
            if (location == null || candidateLocation == null) {
                roots.add(candidate);
                continue;
            }

            if (candidateLocation.isPrefixOf(location) || location.isPrefixOf(candidateLocation)) {
                roots.add(candidate);
            }
        }
    }
}
