package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.nestedProject;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.waitForJob;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jdt.core.JavaCore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.Activator;

/// Drives the running [Engine] through workspace changes and waits for its job.
class EngineTest {

    private static final String POM = "<project/>";

    @BeforeEach
    void startEngine() {
        Activator.engine().start();
    }

    @AfterEach
    void resetWorkspace() throws Exception {
        IEclipsePreferences switches = Settings.workspace();
        switches.remove(Settings.MARK_BUILD_FOLDERS);
        switches.remove(Settings.APPLY_RULE_FILES);
        switches.remove(Settings.MARK_NESTED_MODULES);
        TestProjects.deleteAll();
        waitForJob();
    }

    @Test
    void derivesABuildFolderAndOwnsTheFlag() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        IFolder target = folder(project, "target");

        // ACT
        waitForJob();

        // ASSERT
        assertTrue(target.isDerived());
        assertTrue(Ownership.isOwned(target));
    }

    @Test
    void leavesAFlagSetByOthersUnowned() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        IFolder target = folder(project, "target");
        target.setDerived(true, null);
        waitForJob();

        // ACT
        file(project, "pom.xml", POM);
        waitForJob();

        // ASSERT
        assertTrue(target.isDerived());
        assertFalse(Ownership.isOwned(target));
    }

    @Test
    void keepRuleClearsAFlagSetByOthers() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        file(project, ".derivative", "!target/");
        IFolder target = folder(project, "target");
        waitForJob();

        // ACT
        target.setDerived(true, null);
        waitForJob();

        // ASSERT
        assertFalse(target.isDerived());
        assertFalse(Ownership.isOwned(target));
    }

    @Test
    void clearsItsFlagWhenTheMarkerFileIsRemoved() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        IFile pom = file(project, "pom.xml", POM);
        IFolder target = folder(project, "target");
        waitForJob();

        // ACT
        pom.delete(true, null);
        waitForJob();

        // ASSERT
        assertFalse(target.isDerived());
        assertFalse(Ownership.isOwned(target));
    }

    @Test
    void leavesAFlagSetByOthersWhenNothingMatches() throws Exception {
        // ARRANGE
        IProject project = project("plain");
        IFolder generated = folder(project, "generated");

        // ACT
        generated.setDerived(true, null);
        waitForJob();

        // ASSERT
        assertTrue(generated.isDerived());
    }

    @Test
    void scansTheContentOfAFolderWhenAForeignFlagIsCleared() throws Exception {
        // ARRANGE
        IProject project = project("rules");
        file(project, ".derivative", "*.gen");
        IFolder generated = folder(project, "generated");
        generated.setDerived(true, null);
        waitForJob();
        IFile source = file(project, "generated/a.gen", "");
        waitForJob();
        boolean derivedInsideTheDerivedFolder = source.isDerived();

        // ACT
        generated.setDerived(false, null);
        waitForJob();

        // ASSERT
        assertFalse(derivedInsideTheDerivedFolder);
        assertTrue(source.isDerived());
    }

    @Test
    void setsItsFlagAgainAfterAManualChange() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        IFolder target = folder(project, "target");
        waitForJob();

        // ACT
        target.setDerived(false, null);
        waitForJob();

        // ASSERT
        assertTrue(target.isDerived());
    }

    @Test
    void doesNotFlagAnythingBelowADerivedFolder() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        file(project, ".derivative", "*.class");
        IFile classFile = file(project, "target/classes/A.class", "");
        IFolder target = project.getFolder("target");

        // ACT
        waitForJob();

        // ASSERT
        assertTrue(target.isDerived());
        assertFalse(classFile.isDerived());
    }

    @Test
    void ruleFileChangeIsAppliedAndUndone() throws Exception {
        // ARRANGE
        IProject project = project("rules");
        file(project, ".derivative", "");
        IFile generated = file(project, "src/a.gen", "");
        waitForJob();

        // ACT
        file(project, ".derivative", "*.gen");
        waitForJob();
        boolean derivedByTheRule = generated.isDerived();
        file(project, ".derivative", "");
        waitForJob();
        boolean derivedWithoutTheRule = generated.isDerived();

        // ASSERT
        assertTrue(derivedByTheRule);
        assertFalse(derivedWithoutTheRule);
    }

    @Test
    void deletingTheRuleFileUndoesItsMatches() throws Exception {
        // ARRANGE
        IProject project = project("rules");
        IFile ruleFile = file(project, ".derivative", "*.gen");
        IFile generated = file(project, "src/a.gen", "");
        waitForJob();
        boolean derivedByTheRule = generated.isDerived();

        // ACT
        ruleFile.delete(true, null);
        waitForJob();

        // ASSERT
        assertTrue(derivedByTheRule);
        assertFalse(generated.isDerived());
        assertFalse(Ownership.isOwned(generated));
    }

    @Test
    void ruleFileChangeAboveAModuleRescansTheModule() throws Exception {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        IFile generated = file(module, "src/a.gen", "");
        waitForJob();

        // ACT
        file(root, ".derivative", "*.gen");
        waitForJob();

        // ASSERT
        assertTrue(generated.isDerived());
    }

    @Test
    void classpathChangeMovesTheOutputFolder() throws Exception {
        // ARRANGE
        IProject project = project("java");
        file(project, ".classpath", classpath("classes"));
        addJavaNature(project);
        IFolder classes = folder(project, "classes");
        IFolder output = folder(project, "output");
        waitForJob();

        // ACT
        file(project, ".classpath", classpath("output"));
        waitForJob();

        // ASSERT
        assertFalse(classes.isDerived());
        assertTrue(output.isDerived());
    }

    @Test
    void moduleFolderFollowsTheModuleProject() throws Exception {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        waitForJob();
        boolean derivedWhileOpen = moduleFolder.isDerived();

        // ACT
        module.close(null);
        waitForJob();
        boolean derivedWhileClosed = moduleFolder.isDerived();
        module.open(null);
        waitForJob();
        boolean derivedWhenReopened = moduleFolder.isDerived();
        module.delete(false, true, null);
        waitForJob();
        boolean derivedWhenRemoved = moduleFolder.isDerived();

        // ASSERT
        assertTrue(derivedWhileOpen);
        assertFalse(derivedWhileClosed);
        assertTrue(derivedWhenReopened);
        assertFalse(derivedWhenRemoved);
    }

    @Test
    void moduleFolderStaysDerivedWhenTheModuleIsRenamed() throws Exception {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        waitForJob();
        IProjectDescription description = module.getDescription();
        description.setName("renamed");

        // ACT
        module.move(description, false, null);
        waitForJob();

        // ASSERT
        assertTrue(moduleFolder.isDerived());
        assertTrue(Ownership.isOwned(moduleFolder));
    }

    @Test
    void buildFolderSwitchClearsAndRestoresTheFlags() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        IFolder target = folder(project, "target");
        waitForJob();
        IEclipsePreferences switches = Settings.workspace();

        // ACT
        switches.putBoolean(Settings.MARK_BUILD_FOLDERS, false);
        waitForJob();
        boolean derivedWhileOff = target.isDerived();
        switches.remove(Settings.MARK_BUILD_FOLDERS);
        waitForJob();
        boolean derivedWhenOn = target.isDerived();

        // ASSERT
        assertFalse(derivedWhileOff);
        assertTrue(derivedWhenOn);
    }

    @Test
    void ruleFileSwitchClearsRuleMatchesOnly() throws Exception {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        file(project, ".derivative", "*.gen");
        IFolder target = folder(project, "target");
        IFile generated = file(project, "src/a.gen", "");
        waitForJob();

        // ACT
        IEclipsePreferences switches = Settings.workspace();
        switches.putBoolean(Settings.APPLY_RULE_FILES, false);
        waitForJob();

        // ASSERT
        assertFalse(generated.isDerived());
        assertTrue(target.isDerived());
    }

    @Test
    void projectSwitchClearsTheFlagsOfThatProjectOnly() throws Exception {
        // ARRANGE
        IProject off = project("off");
        file(off, "pom.xml", POM);
        IFolder offTarget = folder(off, "target");
        IProject on = project("on");
        file(on, "pom.xml", POM);
        IFolder onTarget = folder(on, "target");
        waitForJob();

        // ACT
        IEclipsePreferences projectSwitch = Settings.project(off);
        projectSwitch.putBoolean(Settings.ENABLED, false);
        projectSwitch.flush();
        waitForJob();

        // ASSERT
        assertFalse(offTarget.isDerived());
        assertTrue(onTarget.isDerived());
    }

    @Test
    void nestedModulesSwitchClearsTheModuleFolder() throws Exception {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        nestedProject("module", moduleFolder);
        waitForJob();

        // ACT
        IEclipsePreferences switches = Settings.workspace();
        switches.putBoolean(Settings.MARK_NESTED_MODULES, false);
        waitForJob();

        // ASSERT
        assertFalse(moduleFolder.isDerived());
    }

    @Test
    void flagListenerHearsOfEveryWrite() throws Exception {
        // ARRANGE
        Set<IResource> heard = ConcurrentHashMap.newKeySet();
        Consumer<Set<IResource>> listener = heard::addAll;
        Engine engine = Activator.engine();
        engine.addFlagListener(listener);
        IProject project = project("maven");
        file(project, "pom.xml", POM);
        IFolder target = folder(project, "target");

        // ACT
        waitForJob();
        engine.removeFlagListener(listener);

        // ASSERT
        assertTrue(heard.contains(target));
    }

    @Test
    void ruleFileGetsAMarkerPerBrokenLine() throws Exception {
        // ARRANGE
        IProject project = project("rules");
        IFile ruleFile = file(project, ".derivative", "*.gen\n[abc\n");
        waitForJob();

        // ACT
        IMarker[] markers = ruleFile.findMarkers(ProblemMarkers.TYPE, false, IResource.DEPTH_ZERO);
        int line = markers[0].getAttribute(IMarker.LINE_NUMBER, -1);
        int severity = markers[0].getAttribute(IMarker.SEVERITY, -1);
        file(project, ".derivative", "*.gen\n");
        waitForJob();
        IMarker[] markersAfterTheFix = ruleFile.findMarkers(ProblemMarkers.TYPE, false, IResource.DEPTH_ZERO);

        // ASSERT
        assertEquals(1, markers.length);
        assertEquals(2, line);
        assertEquals(IMarker.SEVERITY_WARNING, severity);
        assertEquals(0, markersAfterTheFix.length);
    }

    @Test
    void rescanKeepsMarkersThatStillMatch() throws Exception {
        // ARRANGE
        IProject project = project("rules");
        IFile ruleFile = file(project, ".derivative", "*.gen\n[abc\n");
        waitForJob();
        IMarker[] markers = ruleFile.findMarkers(ProblemMarkers.TYPE, false, IResource.DEPTH_ZERO);

        // ACT
        file(project, ".derivative", "*.gen\n[abc\n");
        waitForJob();
        IMarker[] markersAfterTheRescan = ruleFile.findMarkers(ProblemMarkers.TYPE, false, IResource.DEPTH_ZERO);

        // ASSERT
        assertEquals(1, markersAfterTheRescan.length);
        assertEquals(markers[0].getId(), markersAfterTheRescan[0].getId());
    }

    private static String classpath(String output) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <classpath>
            	<classpathentry kind="src" path="src"/>
            	<classpathentry kind="output" path="%s"/>
            </classpath>
            """.formatted(output);
    }

    private static void addJavaNature(IProject project) throws CoreException {
        IProjectDescription description = project.getDescription();
        String[] natures = { JavaCore.NATURE_ID };
        description.setNatureIds(natures);
        project.setDescription(description, null);
    }
}
