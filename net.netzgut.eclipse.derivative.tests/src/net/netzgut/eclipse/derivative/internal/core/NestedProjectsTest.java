package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.nestedProject;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class NestedProjectsTest {

    @AfterEach
    void deleteProjects() throws CoreException {
        TestProjects.deleteAll();
    }

    @Test
    void moduleFileThroughTheRootIsFoundInTheModule() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFile throughRoot = file(root, "module/src/A.txt", "a");
        IFolder moduleFolder = root.getFolder("module");
        IProject module = nestedProject("module", moduleFolder);
        IPath sourcePath = IPath.fromPortableString("src/A.txt");
        IFile throughModule = module.getFile(sourcePath);

        // ACT
        IFile innermost = NestedProjects.innermostFile(throughRoot);

        // ASSERT
        assertEquals(throughModule, innermost);
    }

    @Test
    void moduleFileIsItsOwnInnermostFile() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        IFile throughModule = file(module, "src/A.txt", "a");

        // ACT
        IFile innermost = NestedProjects.innermostFile(throughModule);

        // ASSERT
        assertEquals(throughModule, innermost);
    }

    @Test
    void closedModuleLeavesTheFileInTheRoot() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFile throughRoot = file(root, "module/src/A.txt", "a");
        IFolder moduleFolder = root.getFolder("module");
        IProject module = nestedProject("module", moduleFolder);
        module.close(null);

        // ACT
        IFile innermost = NestedProjects.innermostFile(throughRoot);

        // ASSERT
        assertEquals(throughRoot, innermost);
    }

    @Test
    void linkedFileIsNoCandidate() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFile original = file(root, "src/A.txt", "a");
        IProject other = project("other");
        IFolder deep = folder(other, "a/b/c/d");
        IFile linked = deep.getFile("A.txt");
        IPath originalLocation = original.getLocation();
        linked.createLink(originalLocation, IResource.NONE, null);

        // ACT
        IFile innermost = NestedProjects.innermostFile(original);

        // ASSERT
        assertEquals(original, innermost);
    }
}
