package net.netzgut.eclipse.derivative.internal.core;

import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.IPath;

/// The output folders that a project's build path declares.
///
/// `core` refers to JDT through this interface only, so the plugin runs without JDT.
public interface OutputFolders {

    /// No output folders, for a workbench without JDT.
    OutputFolders NONE = project -> List.of();

    /// The output folders of `project`, relative to its root. An output folder outside the project,
    /// or equal to its root, is not included.
    List<IPath> of(IProject project);
}
