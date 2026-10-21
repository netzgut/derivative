package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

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
