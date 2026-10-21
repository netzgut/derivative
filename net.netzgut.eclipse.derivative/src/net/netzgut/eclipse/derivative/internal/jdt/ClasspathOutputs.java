package net.netzgut.eclipse.derivative.internal.jdt;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jdt.core.IClasspathEntry;
import org.eclipse.jdt.core.IJavaProject;
import org.eclipse.jdt.core.JavaCore;

import net.netzgut.eclipse.derivative.internal.core.OutputFolders;

/// The default output folder and the per-source-folder output folders of a project's `.classpath`.
public final class ClasspathOutputs implements OutputFolders {

    private ClasspathOutputs() {
    }

    /// The JDT-backed [OutputFolders].
    ///
    /// The return type is the interface, so a caller's class does not need JDT to load.
    public static OutputFolders create() {
        return new ClasspathOutputs();
    }

    @Override
    public List<IPath> of(IProject project) {
        Set<IPath> outputs = new LinkedHashSet<>();
        try {
            if (!project.hasNature(JavaCore.NATURE_ID)) {
                return List.of();
            }

            IJavaProject javaProject = JavaCore.create(project);
            IPath defaultOutput = javaProject.getOutputLocation();
            addInside(project, defaultOutput, outputs);

            for (IClasspathEntry entry : javaProject.getRawClasspath()) {
                if (entry.getEntryKind() != IClasspathEntry.CPE_SOURCE) {
                    continue;
                }

                IPath sourceOutput = entry.getOutputLocation();
                addInside(project, sourceOutput, outputs);
            }
        }
        catch (CoreException e) {
            // A closed project or an unreadable .classpath declares no output folders
            return List.of();
        }

        return new ArrayList<>(outputs);
    }

    /// Adds `fullPath`, a workspace path, relative to `project`'s root, if it lies strictly
    /// inside `project`.
    private static void addInside(IProject project, IPath fullPath, Set<IPath> outputs) {
        if (fullPath == null) {
            return;
        }

        IPath projectPath = project.getFullPath();
        if (!projectPath.isPrefixOf(fullPath)) {
            return;
        }

        IPath relativePath = fullPath.removeFirstSegments(projectPath.segmentCount());
        if (relativePath.isEmpty()) {
            return;
        }

        outputs.add(relativePath);
    }
}
