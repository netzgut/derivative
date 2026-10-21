package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.nestedProject;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.waitForJob;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.IPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.Activator;

/// Multi-module Maven and Gradle builds imported as a root project and two module projects, as
/// m2e and Buildship import them.
class NestedLayoutsTest {

    private static final String POM = "<project/>";

    @BeforeEach
    void startEngine() {
        Activator.engine().start();
    }

    @AfterEach
    void deleteProjects() throws Exception {
        TestProjects.deleteAll();
        waitForJob();
    }

    @Test
    void mavenModulesAreDerivedInTheRootAndKeepTheirOwnTarget() throws Exception {
        // ARRANGE
        IProject root = project("parent");
        file(root, "pom.xml", POM);
        file(root, "app/pom.xml", POM);
        file(root, "lib/pom.xml", POM);
        folder(root, "app/src/main/java");
        folder(root, "app/target");
        IFolder appFolder = root.getFolder("app");
        IFolder libFolder = root.getFolder("lib");
        IProject app = nestedProject("app", appFolder);
        nestedProject("lib", libFolder);
        IFolder appTarget = app.getFolder("target");
        IFolder appSources = app.getFolder("src");
        IFolder appTargetThroughRoot = folderIn(root, "app/target");

        // ACT
        waitForJob();

        // ASSERT
        assertTrue(appFolder.isDerived());
        assertTrue(libFolder.isDerived());
        assertTrue(appTarget.isDerived());
        assertFalse(appSources.isDerived());
        assertFalse(appTargetThroughRoot.isDerived());
    }

    @Test
    void closedMavenModuleIsVisibleInTheRootUntilItReopens() throws Exception {
        // ARRANGE
        IProject root = project("parent");
        file(root, "pom.xml", POM);
        file(root, "app/pom.xml", POM);
        file(root, "lib/pom.xml", POM);
        folder(root, "app/target");
        IFolder appFolder = root.getFolder("app");
        IFolder libFolder = root.getFolder("lib");
        IProject app = nestedProject("app", appFolder);
        nestedProject("lib", libFolder);
        IFolder appTargetThroughRoot = folderIn(root, "app/target");
        waitForJob();

        // ACT
        app.close(null);
        waitForJob();
        boolean appDerivedWhileClosed = appFolder.isDerived();
        boolean appTargetDerivedWhileClosed = appTargetThroughRoot.isDerived();
        boolean libDerivedWhileClosed = libFolder.isDerived();
        app.open(null);
        waitForJob();
        boolean appDerivedWhenReopened = appFolder.isDerived();

        // ASSERT
        assertFalse(appDerivedWhileClosed);
        assertTrue(appTargetDerivedWhileClosed);
        assertTrue(libDerivedWhileClosed);
        assertTrue(appDerivedWhenReopened);
    }

    @Test
    void gradleModulesWithoutBuildFilesStillHideTheirBuildFolder() throws Exception {
        // ARRANGE
        IProject root = project("gradle");
        file(root, "settings.gradle", "include 'app', 'lib'");
        file(root, "lib/build.gradle", "");
        folder(root, "app/src/main/java/com/acme/build");
        folder(root, "app/build");
        folder(root, "lib/build");
        IFolder appFolder = root.getFolder("app");
        IFolder libFolder = root.getFolder("lib");
        IProject app = nestedProject("app", appFolder);
        IProject lib = nestedProject("lib", libFolder);
        IFolder appBuild = app.getFolder("build");
        IFolder libBuild = lib.getFolder("build");
        IFolder javaPackage = folderIn(app, "src/main/java/com/acme/build");

        // ACT
        waitForJob();

        // ASSERT
        assertTrue(appFolder.isDerived());
        assertTrue(libFolder.isDerived());
        assertTrue(appBuild.isDerived());
        assertTrue(libBuild.isDerived());
        assertFalse(javaPackage.isDerived());
    }

    @Test
    void closedGradleModuleShowsItsBuildFolderDerivedInTheRoot() throws Exception {
        // ARRANGE
        IProject root = project("gradle");
        file(root, "settings.gradle", "include 'app', 'lib'");
        folder(root, "app/src/main/java");
        folder(root, "app/build");
        IFolder appFolder = root.getFolder("app");
        IProject app = nestedProject("app", appFolder);
        IFolder appBuildThroughRoot = folderIn(root, "app/build");
        waitForJob();

        // ACT
        app.close(null);
        waitForJob();

        // ASSERT
        assertFalse(appFolder.isDerived());
        assertTrue(appBuildThroughRoot.isDerived());
    }

    private static IFolder folderIn(IProject project, String path) {
        IPath folderPath = IPath.fromPortableString(path);
        return project.getFolder(folderPath);
    }
}
