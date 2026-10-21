package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.rules.RuleFile;

class RuleFileCacheTest {

    private final RuleFileCache cache = new RuleFileCache();

    @AfterEach
    void deleteProjects() throws CoreException {
        TestProjects.deleteAll();
    }

    @Test
    void returnsTheSameParseWhileTheFileIsUnchanged() throws CoreException {
        // ARRANGE
        IProject project = project("cache");
        IFile ruleFile = file(project, ".derivative", "*.gen");
        RuleFile first = this.cache.get(ruleFile);

        // ACT
        RuleFile second = this.cache.get(ruleFile);

        // ASSERT
        assertSame(first, second);
    }

    @Test
    void rereadsAChangedFile() throws CoreException {
        // ARRANGE
        IProject project = project("cache");
        IFile ruleFile = file(project, ".derivative", "*.gen");
        this.cache.get(ruleFile);
        file(project, ".derivative", "*.gen\n*.tmp");

        // ACT
        RuleFile changed = this.cache.get(ruleFile);

        // ASSERT
        assertEquals(2, changed.rules().size());
    }

    @Test
    void missingFileHasNoRules() throws CoreException {
        // ARRANGE
        IProject project = project("cache");
        IFile ruleFile = file(project, ".derivative", "*.gen");
        this.cache.get(ruleFile);
        ruleFile.delete(true, null);

        // ACT
        RuleFile missing = this.cache.get(ruleFile);

        // ASSERT
        assertSame(RuleFile.EMPTY, missing);
    }
}
