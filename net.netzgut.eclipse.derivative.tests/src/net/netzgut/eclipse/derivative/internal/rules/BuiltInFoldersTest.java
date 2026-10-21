package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BuiltInFoldersTest {

    /// `files` and `folders` are the parent's content, separated by spaces.
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # name       | files                    | folders   | insideGradle | intellijRoot | expected
        target       | pom.xml                  |           | false        | false        | true
        target       | build.gradle             |           | false        | false        | false
        target       |                          |           | true         | true         | false
        build        | build.gradle             |           | false        | false        | true
        build        | build.gradle.kts         |           | false        | false        | true
        build        | settings.gradle          |           | false        | false        | true
        build        | settings.gradle.kts      |           | false        | false        | true
        build        |                          | src       | true         | false        | true
        build        |                          | src       | false        | false        | false
        build        |                          |           | true         | false        | false
        build        | src                      |           | true         | false        | false
        build        | pom.xml                  | src       | false        | false        | false
        Build        | build.gradle             |           | false        | false        | false
        .gradle      | settings.gradle          |           | false        | false        | true
        .gradle      | build.gradle.kts         |           | false        | false        | true
        .gradle      |                          | src       | true         | false        | false
        node_modules | package.json             |           | false        | false        | true
        node_modules | package-lock.json        |           | false        | false        | false
        out          |                          | .idea     | false        | false        | true
        out          | app.iml                  |           | false        | false        | true
        out          |                          |           | false        | true         | true
        out          | pom.xml                  | src       | false        | false        | false
        bin          | pom.xml build.gradle     | .idea     | true         | true         | false
        """)
    void recognisesBuildFolders(String name,
                                String files,
                                String folders,
                                boolean insideGradle,
                                boolean intellijRoot,
                                boolean expected) {
        // ARRANGE
        BuiltInFolders.Listing parent = new BuiltInFolders.Listing(names(files), names(folders));

        // ACT
        boolean buildFolder = BuiltInFolders.isBuildFolder(name, parent, insideGradle, intellijRoot);

        // ASSERT
        assertEquals(expected, buildFolder);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # files           | folders | expected
        app.iml           |         | true
        .iml              |         | true
                          | .idea   | true
        .idea             |         | false
        app.iml.bak       |         | false
                          | app.iml | false
        """)
    void recognisesIntellijProjects(String files, String folders, boolean expected) {
        // ARRANGE
        BuiltInFolders.Listing folder = new BuiltInFolders.Listing(names(files), names(folders));

        // ACT
        boolean intellijProject = BuiltInFolders.isIntellijProject(folder);

        // ASSERT
        assertEquals(expected, intellijProject);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # files                          | expected
        settings.gradle                  | true
        settings.gradle.kts              | true
        build.gradle build.gradle.kts    | false
        settings.gradle.bak              | false
        """)
    void recognisesGradleSettings(String files, boolean expected) {
        // ARRANGE
        BuiltInFolders.Listing folder = new BuiltInFolders.Listing(names(files), Set.of());

        // ACT
        boolean gradleSettings = BuiltInFolders.holdsGradleSettings(folder);

        // ASSERT
        assertEquals(expected, gradleSettings);
    }

    private static Set<String> names(String spaceSeparated) {
        if (spaceSeparated == null) {
            return Set.of();
        }

        String[] names = spaceSeparated.split(" ");
        return Set.of(names);
    }
}
