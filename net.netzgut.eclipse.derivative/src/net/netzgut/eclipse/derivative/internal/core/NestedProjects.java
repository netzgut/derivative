package net.netzgut.eclipse.derivative.internal.core;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.runtime.IPath;

/// Open projects whose locations lie inside one another.
public final class NestedProjects {

    private NestedProjects() {
    }

    /// The open projects of `workspace`.
    public static List<IProject> openProjects(IWorkspace workspace) {
        IProject[] projects = workspace.getRoot().getProjects();
        List<IProject> openProjects = new ArrayList<>();
        for (IProject project : projects) {
            if (project.isOpen()) {
                openProjects.add(project);
            }
        }

        return openProjects;
    }

    /// The open project with the shortest location that contains `project`'s location, or
    /// `project` itself if no other open project does.
    public static IProject outermostEnclosing(IProject project) {
        Locations locations = Locations.of(project.getWorkspace());
        return locations.outermostEnclosing(project);
    }

    /// The folders of `project`, relative to its root, that are the locations of other open
    /// projects.
    public static List<IPath> innerFolders(IProject project) {
        Locations locations = Locations.of(project.getWorkspace());
        return locations.innerFolders(project);
    }

    /// An open project and its location.
    private record Located(IProject project, IPath location) {
    }

    /// The open projects of a workspace and their locations, read once. A scan asks for every
    /// project it visits, and reading them each time made it quadratic in the number of projects.
    /// A project opened, closed or moved afterwards is not seen.
    public static final class Locations {

        private final List<Located> projects;

        private Locations(List<Located> projects) {
            this.projects = projects;
        }

        /// The open projects of `workspace` that have a location.
        public static Locations of(IWorkspace workspace) {
            List<Located> projects = new ArrayList<>();
            for (IProject project : openProjects(workspace)) {
                IPath location = project.getLocation();
                if (location != null) {
                    projects.add(new Located(project, location));
                }
            }

            return new Locations(List.copyOf(projects));
        }

        /// See [NestedProjects#outermostEnclosing(IProject)].
        public IProject outermostEnclosing(IProject project) {
            IPath location = project.getLocation();
            if (location == null) {
                return project;
            }

            IProject outermost = project;
            IPath outermostLocation = location;
            for (Located candidate : this.projects) {
                IPath candidateLocation = candidate.location();
                boolean encloses = candidateLocation.isPrefixOf(outermostLocation);
                boolean shorter = candidateLocation.segmentCount() < outermostLocation.segmentCount();
                if (encloses && shorter) {
                    outermost = candidate.project();
                    outermostLocation = candidateLocation;
                }
            }

            return outermost;
        }

        /// See [NestedProjects#innerFolders(IProject)].
        public List<IPath> innerFolders(IProject project) {
            IPath location = project.getLocation();
            if (location == null) {
                return List.of();
            }

            List<IPath> folders = new ArrayList<>();
            for (Located candidate : this.projects) {
                IPath candidateLocation = candidate.location();
                boolean inside = location.isPrefixOf(candidateLocation);
                boolean deeper = candidateLocation.segmentCount() > location.segmentCount();
                if (inside && deeper) {
                    IPath folder = relativeTo(location, candidateLocation);
                    folders.add(folder);
                }
            }

            return folders;
        }
    }

    /// The file at `file`'s location in the open project with the deepest location that contains
    /// it. That is `file` itself when no deeper project holds it, or when it has no location.
    ///
    /// Linked files are not candidates, because their project does not contain their location.
    public static IFile innermostFile(IFile file) {
        URI locationUri = file.getLocationURI();
        IPath location = file.getLocation();
        if (locationUri == null || location == null) {
            return file;
        }

        IFile innermost = file;
        int innermostDepth = containingDepth(file, location);
        IFile[] candidates = file.getWorkspace().getRoot().findFilesForLocationURI(locationUri);
        for (IFile candidate : candidates) {
            if (!candidate.isAccessible()) {
                continue;
            }

            int depth = containingDepth(candidate, location);
            if (depth > innermostDepth) {
                innermost = candidate;
                innermostDepth = depth;
            }
        }

        return innermost;
    }

    /// The segment count of `file`'s project location if that contains `location`, and -1 otherwise.
    private static int containingDepth(IFile file, IPath location) {
        IProject project = file.getProject();
        IPath projectLocation = project.getLocation();
        if (!project.isOpen() || projectLocation == null || !projectLocation.isPrefixOf(location)) {
            return -1;
        }

        return projectLocation.segmentCount();
    }

    /// `location` relative to `base`, which must be a prefix of it, without a device.
    static IPath relativeTo(IPath base, IPath location) {
        IPath relative = location.removeFirstSegments(base.segmentCount());
        return relative.setDevice(null).makeRelative();
    }
}
