package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Counts how often a scan reads the output folders, which it does once per set of project rules.
class ScannerTest {

    private final AtomicInteger outputFolderReads = new AtomicInteger();
    private final Scanner       scanner           = scanner(this.outputFolderReads);

    @AfterEach
    void deleteProjects() throws CoreException {
        TestProjects.deleteAll();
    }

    @Test
    void rootBelowADerivedFolderReadsNoRules() throws CoreException {
        // ARRANGE
        IProject project = project("plain");
        IFolder output = folder(project, "output");
        output.setDerived(true, null);
        IFile classFile = file(project, "output/classes/A.class", "");

        // ACT
        Set<IResource> changed = this.scanner.newPass().scan(classFile, true);

        // ASSERT
        assertEquals(Set.of(), changed);
        assertEquals(0, this.outputFolderReads.get());
    }

    @Test
    void onePassReadsTheRulesOfAProjectOnce() throws CoreException {
        // ARRANGE
        IProject project = project("plain");
        IFile first = file(project, "src/A.java", "");
        IFile second = file(project, "src/B.java", "");
        Scanner.Pass pass = this.scanner.newPass();

        // ACT
        pass.scan(first, true);
        pass.scan(second, true);

        // ASSERT
        assertEquals(1, this.outputFolderReads.get());
    }

    @Test
    void derivesByTheRulesOfEachFolderWhileScanningSiblings() throws CoreException {
        // ARRANGE
        IProject project = project("siblings");
        file(project, "a/.derivative", "*.txt");
        IFile inA = file(project, "a/x.txt", "");
        IFile belowA = file(project, "a/b/ü.txt", "");
        IFile afterBelowA = file(project, "a/y.txt", "");
        IFile inPrefixSibling = file(project, "ab/x.txt", "");
        IFile atRoot = file(project, "x.txt", "");

        // ACT
        this.scanner.newPass().scan(project, true);

        // ASSERT
        assertEquals(List.of(true, true, true, false, false),
                     List.of(inA.isDerived(),
                             belowA.isDerived(),
                             afterBelowA.isDerived(),
                             inPrefixSibling.isDerived(),
                             atRoot.isDerived()));
    }

    @Test
    void leavesTheContentOfALinkedFolderAlone(@TempDir Path linkTarget) throws CoreException {
        // ARRANGE
        IProject project = project("linked");
        file(project, ".derivative", "*.txt");
        IFolder linked = project.getFolder("linked");
        IPath linkLocation = IPath.fromPath(linkTarget);
        linked.createLink(linkLocation, IResource.NONE, null);
        IFile inside = file(linked, "deep/a.txt", "");

        // ACT
        Set<IResource> fromTheProject = this.scanner.newPass().scan(project, true);
        Set<IResource> fromInside = this.scanner.newPass().scan(inside.getParent(), true);

        // ASSERT
        assertEquals(List.of(false, false, false),
                     List.of(fromTheProject.contains(inside), fromInside.contains(inside), inside.isDerived()));
    }

    private static Scanner scanner(AtomicInteger outputFolderReads) {
        OutputFolders countingOutputFolders = project -> {
            outputFolderReads.incrementAndGet();
            return List.of();
        };
        RuleFileCache ruleFiles = new RuleFileCache();
        ResourceRules rules = new ResourceRules(ruleFiles, countingOutputFolders, () -> RuleSources.ALL);
        return new Scanner(rules, ruleFiles);
    }
}
