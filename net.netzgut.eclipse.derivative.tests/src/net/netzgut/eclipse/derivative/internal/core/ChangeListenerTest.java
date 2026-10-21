package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.waitForJob;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/// Records what a second [ChangeListener] queues, beside the running engine.
class ChangeListenerTest {

    private final Set<IResource> queued    = ConcurrentHashMap.newKeySet();
    private final ChangeListener listener  = new ChangeListener(this.queued::addAll);
    private final IWorkspace     workspace = ResourcesPlugin.getWorkspace();

    @BeforeEach
    void addListener() {
        this.workspace.addResourceChangeListener(this.listener, IResourceChangeEvent.POST_CHANGE);
    }

    @AfterEach
    void removeListenerAndDeleteProjects() throws Exception {
        this.workspace.removeResourceChangeListener(this.listener);
        TestProjects.deleteAll();
        waitForJob();
    }

    @Test
    void fileAddedOutsideADerivedFolderIsQueued() throws Exception {
        // ARRANGE
        IProject project = project("plain");
        waitForJob();
        this.queued.clear();

        // ACT
        file(project, "src/A.java", "");

        // ASSERT
        IFolder source = project.getFolder("src");
        assertTrue(this.queued.contains(source));
    }

    @Test
    void nothingAddedInsideADerivedFolderIsQueued() throws Exception {
        // ARRANGE
        IProject project = project("plain");
        IFolder output = folder(project, "output");
        output.setDerived(true, null);
        waitForJob();
        this.queued.clear();

        // ACT
        file(project, "output/classes/A.class", "");

        // ASSERT
        assertEquals(Set.of(), this.queued);
    }
}
