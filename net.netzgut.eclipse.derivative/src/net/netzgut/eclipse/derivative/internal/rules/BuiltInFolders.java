package net.netzgut.eclipse.derivative.internal.rules;

import java.util.Set;

/// The build folders that Maven, Gradle, npm and IntelliJ create, recognised by a marker file
/// beside them. No rule file is needed for them.
public final class BuiltInFolders {

    /// The names of the files and of the folders in one folder.
    public record Listing(Set<String> files, //
                          Set<String> folders) {

        public Listing {
            files = Set.copyOf(files);
            folders = Set.copyOf(folders);
        }
    }

    private static final String MAVEN_OUTPUT    = "target";
    private static final String GRADLE_OUTPUT   = "build";
    private static final String GRADLE_CACHE    = ".gradle";
    private static final String NODE_MODULES    = "node_modules";
    private static final String INTELLIJ_OUTPUT = "out";

    private static final Set<String> CANDIDATES = Set.of(MAVEN_OUTPUT,
                                                         GRADLE_OUTPUT,
                                                         GRADLE_CACHE,
                                                         NODE_MODULES,
                                                         INTELLIJ_OUTPUT);

    private static final Set<String> MAVEN_FILES           = Set.of("pom.xml");
    private static final Set<String> GRADLE_SETTINGS_FILES = Set.of("settings.gradle", "settings.gradle.kts");
    private static final Set<String> GRADLE_FILES          = Set.of("build.gradle",
                                                                    "build.gradle.kts",
                                                                    "settings.gradle",
                                                                    "settings.gradle.kts");
    private static final Set<String> NODE_FILES            = Set.of("package.json");

    private static final String SOURCE_FOLDER   = "src";
    private static final String INTELLIJ_FOLDER = ".idea";
    private static final String INTELLIJ_MODULE = ".iml";

    private BuiltInFolders() {
    }

    /// Whether a folder called `name` can be a build folder at all. A caller can skip listing its
    /// parent when this is `false`.
    public static boolean isCandidate(String name) {
        return CANDIDATES.contains(name);
    }

    /// Whether a file or folder called `name` can change a built-in decision in the folder that
    /// holds it, or below it.
    public static boolean isMarker(String name, boolean folder) {
        if (folder) {
            return name.equals(SOURCE_FOLDER) || name.equals(INTELLIJ_FOLDER);
        }

        if (name.endsWith(INTELLIJ_MODULE)) {
            return true;
        }

        return MAVEN_FILES.contains(name) || GRADLE_FILES.contains(name) || NODE_FILES.contains(name);
    }

    /// Whether `folder` holds a Gradle settings file, which makes every folder below it part of a
    /// Gradle build.
    public static boolean holdsGradleSettings(Listing folder) {
        return holdsAny(folder.files(), GRADLE_SETTINGS_FILES);
    }

    /// Whether `folder` holds `.idea/` or a `*.iml` file.
    public static boolean isIntellijProject(Listing folder) {
        if (folder.folders().contains(INTELLIJ_FOLDER)) {
            return true;
        }

        for (String file : folder.files()) {
            if (file.endsWith(INTELLIJ_MODULE)) {
                return true;
            }
        }

        return false;
    }

    /// Whether the folder `name` in `parent` is a build folder.
    ///
    /// `insideGradleBuild` says whether a Gradle settings file lies in `parent` or a folder above
    /// it. `intellijProjectRoot` says whether the project root is an IntelliJ project, as
    /// [#isIntellijProject] decides.
    public static boolean isBuildFolder(String name,
                                        Listing parent,
                                        boolean insideGradleBuild,
                                        boolean intellijProjectRoot) {
        Set<String> files = parent.files();
        switch (name) {
            case MAVEN_OUTPUT:
                return holdsAny(files, MAVEN_FILES);
            case GRADLE_OUTPUT:
                if (holdsAny(files, GRADLE_FILES)) {
                    return true;
                }

                return insideGradleBuild && parent.folders().contains(SOURCE_FOLDER);
            case GRADLE_CACHE:
                return holdsAny(files, GRADLE_FILES);
            case NODE_MODULES:
                return holdsAny(files, NODE_FILES);
            case INTELLIJ_OUTPUT:
                if (intellijProjectRoot) {
                    return true;
                }

                return isIntellijProject(parent);
            default:
                return false;
        }
    }

    private static boolean holdsAny(Set<String> names, Set<String> wanted) {
        for (String name : wanted) {
            if (names.contains(name)) {
                return true;
            }
        }

        return false;
    }
}
