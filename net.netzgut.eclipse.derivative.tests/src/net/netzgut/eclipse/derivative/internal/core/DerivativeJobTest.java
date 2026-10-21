package net.netzgut.eclipse.derivative.internal.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;
import org.junit.jupiter.api.Test;

/// Works on resource handles, so nothing has to exist.
class DerivativeJobTest {

    private final IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();

    @Test
    void outermostDropsTheRootsBelowAnotherRoot() {
        // ARRANGE
        IProject project = this.root.getProject("p");
        IFolder folder = project.getFolder("a");
        IPath nestedPath = IPath.fromPortableString("a/b/c.txt");
        IFile nested = project.getFile(nestedPath);
        IFolder sibling = project.getFolder("ab");
        IProject otherProject = this.root.getProject("q");
        IFile otherFile = otherProject.getFile("a");
        List<IResource> queued = List.of(nested, folder, sibling, otherFile);

        // ACT
        List<IResource> outermost = DerivativeJob.outermost(queued);

        // ASSERT
        assertEquals(List.of(folder, sibling, otherFile), outermost);
    }

    @Test
    void outermostKeepsAProjectAndDropsItsContent() {
        // ARRANGE
        IProject project = this.root.getProject("p");
        IFolder folder = project.getFolder("a");
        List<IResource> queued = List.of(folder, project);

        // ACT
        List<IResource> outermost = DerivativeJob.outermost(queued);

        // ASSERT
        assertEquals(List.of(project), outermost);
    }
}
