package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/// Compares [RuleChain] with `git check-ignore` on a real working tree.
///
/// Git is the reference: every path of the tree must get the same verdict from both. Skipped when
/// `git` is not on the `PATH`.
class GitCompatibilityTest {

    /// The working tree. A trailing `/` makes an empty folder; parent folders are created
    /// as needed.
    private static final List<String> TREE = List.of("a.txt",
                                                     "b.c",
                                                     "foo",
                                                     "Foo",
                                                     "foo.bak",
                                                     "abc",
                                                     "abd",
                                                     "aXc",
                                                     "x[1].txt",
                                                     "x?y",
                                                     "star*name",
                                                     "sp ace.txt",
                                                     "#hash",
                                                     "!bang",
                                                     ".hidden",
                                                     "build/x.class",
                                                     "build/sub/y.class",
                                                     "docs/build/readme.md",
                                                     "docs/readme.md",
                                                     "src/build.gradle",
                                                     "src/main/java/com/acme/build/X.java",
                                                     "src/main/java/com/acme/App.java",
                                                     "deep/a/b/c/d.txt",
                                                     "deep/a/x/b/c.txt",
                                                     "deep/c.txt",
                                                     "logs/app.log",
                                                     "logs/2024/app.log",
                                                     "logs/debug/app.log",
                                                     "target/classes/A.class",
                                                     "sub/target/B.class",
                                                     "sub/build/C.class",
                                                     "node_modules/pkg/index.js",
                                                     "foodir/inner.txt",
                                                     "emptydir/");

    static Stream<String> singleFiles() {
        return Stream.of("*.txt",
                         "*.c",
                         "foo",
                         "/foo",
                         "foo/",
                         "Foo",
                         "*.TXT",
                         "build/",
                         "/build/",
                         "build",
                         "build/*",
                         "build/**",
                         "**/build",
                         "**/build/",
                         "src/**/build",
                         "src/main/**/build/",
                         "deep/**/c.txt",
                         "deep/**/c",
                         "deep/*/b",
                         "**/b/c",
                         "a/**/b",
                         "deep/a/**",
                         "deep/a/**/",
                         "deep/**",
                         "deep/**/",
                         "**/deep",
                         "**/a/**",
                         "**/**/c.txt",
                         "**/",
                         "/**",
                         "?.c",
                         "??c",
                         "a?c",
                         "[ab]*",
                         "[!a]*",
                         "[^a]*",
                         "[a-c]*",
                         "[a-]*",
                         "[]]*",
                         "[[]*",
                         "x\\[1\\].txt",
                         "x[[]1].txt",
                         "\\#hash",
                         "#hash",
                         "\\!bang",
                         "!bang",
                         "sp\\ ace.txt",
                         "sp ace.txt",
                         "*.txt   ",
                         "*.txt\\ ",
                         "*",
                         "**",
                         "***",
                         "/*",
                         "*/",
                         "*/*",
                         "*/build/",
                         "**/*.class",
                         "*.class",
                         "target/",
                         "target",
                         "sub/target",
                         "*target*",
                         "logs/*.log",
                         "logs/**/*.log",
                         "logs/**",
                         "/logs/*/app.log",
                         "[[:alpha:]]*",
                         "[[:digit:]]*",
                         "[[:upper:]]*",
                         "[[:punct:]]*",
                         "[[:space:]]*",
                         "[[:alpha]*",
                         "[[:foo:]]*",
                         "a[",
                         "a\\",
                         ".hidden",
                         ".*",
                         "*.bak",
                         "foo*",
                         "foo.*",
                         "foo/**",
                         "foo/*",
                         "a*c",
                         "a**c",
                         "x?y",
                         "?hash",
                         "logs?app.log",
                         "deep?c.txt",
                         "deep/a?x/**",
                         "deep/*?c.txt",
                         "logs*app.log",
                         "deep/*c.txt",
                         "deep[/]c.txt",
                         "[/]*",
                         "deep/**c.txt",
                         "src/**/*.java",
                         "src/**/acme/*",
                         "star\\*name",
                         "star*name",
                         "\\*",
                         "docs/build/",
                         "doc*/build",
                         "emptydir/",
                         "emptydir",
                         "build/\n!build/",
                         "*.txt\n!a.txt",
                         "build/\n!build/x.class",
                         "*.class\n!build/x.class",
                         "deep/\n!deep/a/",
                         "deep/*\n!deep/a/\ndeep/a/*\n!deep/a/b/",
                         "*\n!*/\n!*.txt",
                         "/*\n!/src/",
                         "logs/\n!logs/app.log",
                         "!*.txt\n*.txt",
                         "*.txt\r\n!a.txt\r\n",
                         "\uFEFF*.txt",
                         "# comment\n\n*.c",
                         "*\n!.gitignore");
    }

    static Stream<Map<String, String>> nestedFiles() {

        return Stream.of(Map.of(".gitignore", "*.txt", "deep/.gitignore", "!*.txt"),
                         Map.of(".gitignore", "!deep/a/b/", "deep/a/.gitignore", "b/"),
                         Map.of(".gitignore", "deep/a/", "deep/a/.gitignore", "!b/"),
                         Map.of(".gitignore", "!src/main/", "src/.gitignore", "/main"),
                         Map.of(".gitignore", "logs/2024/", "logs/.gitignore", "*.log\n!/app.log"),
                         Map.of("deep/.gitignore", "c.txt", "deep/a/x/.gitignore", "!c.txt"),
                         Map.of(".gitignore", "*", "src/.gitignore", "!*"),
                         Map.of(".gitignore", "!deep/c.txt", "deep/.gitignore", "/a/**/c.txt\n/c.txt"),
                         Map.of(".gitignore", "build/", "sub/.gitignore", "!build/"));
    }

    private static boolean gitAvailable;

    @TempDir
    Path root;

    @BeforeAll
    static void findGit() {
        try {
            Process process = new ProcessBuilder("git", "--version").redirectErrorStream(true).start();
            process.getInputStream().readAllBytes();
            gitAvailable = process.waitFor() == 0;
        }
        catch (IOException | InterruptedException _) {
            gitAvailable = false;
        }
    }

    @ParameterizedTest
    @MethodSource("singleFiles")
    void oneRuleFileMatchesLikeGit(String content) throws Exception {
        // ARRANGE
        Map<String, String> ruleFiles = Map.of(".gitignore", content);

        // ACT & ASSERT
        assertSameAsGit(ruleFiles);
    }

    @ParameterizedTest
    @MethodSource("nestedFiles")
    void nestedRuleFilesMatchLikeGit(Map<String, String> ruleFiles) throws Exception {
        // ACT & ASSERT
        assertSameAsGit(ruleFiles);
    }

    private void assertSameAsGit(Map<String, String> ruleFiles) throws Exception {
        assumeTrue(gitAvailable, "git is not on the PATH");

        // ARRANGE
        List<String> init = List.of("git", "init", "-q");
        run(init, null);
        createTree();
        for (Map.Entry<String, String> ruleFile : ruleFiles.entrySet()) {
            Path file = this.root.resolve(ruleFile.getKey());
            Files.writeString(file, ruleFile.getValue());
        }
        List<String> paths = listTree();
        RuleChain chain = chainOf(ruleFiles);

        // ACT
        SortedMap<String, Decision> git = askGit(paths);
        SortedMap<String, Decision> ours = new TreeMap<>();
        for (String path : paths) {
            Path file = this.root.resolve(path);
            boolean folder = Files.isDirectory(file);
            Decision decision = chain.evaluate(path, folder);
            ours.put(path, decision);
        }

        // ASSERT
        List<String> differences = new ArrayList<>();
        for (String path : paths) {
            Decision gitDecision = git.get(path);
            Decision ourDecision = ours.get(path);
            if (gitDecision != ourDecision) {
                differences.add(path + ": git " + gitDecision + ", ours " + ourDecision);
            }
        }

        assertEquals(List.of(), differences, "Rule files: " + ruleFiles);
    }

    private void createTree() throws IOException {
        for (String entry : TREE) {
            if (entry.endsWith("/")) {
                Files.createDirectories(this.root.resolve(entry));
                continue;
            }

            Path file = this.root.resolve(entry);
            Path folder = file.getParent();

            Files.createDirectories(folder);
            Files.writeString(file, "");
        }
    }

    /// Every file and folder below the root except `.git`, as paths relative to the root.
    private List<String> listTree() throws IOException {
        List<String> paths = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(this.root)) {
            List<Path> all = walk.sorted(Comparator.naturalOrder()).toList();
            for (Path path : all) {
                String relative = this.root.relativize(path).toString().replace('\\', '/');
                boolean inGit = relative.equals(".git") || relative.startsWith(".git/");
                if (relative.isEmpty() || inGit) {
                    continue;
                }

                paths.add(relative);
            }
        }

        return paths;
    }

    private static RuleChain chainOf(Map<String, String> ruleFiles) {
        List<String> names = new ArrayList<>(ruleFiles.keySet());
        Comparator<String> outermostFirst = Comparator.comparingLong(GitCompatibilityTest::depth);
        names.sort(outermostFirst);

        List<RuleChain.Layer> layers = new ArrayList<>();
        for (String name : names) {
            String base = "";
            int slash = name.lastIndexOf('/');
            if (slash >= 0) {
                base = name.substring(0, slash);
            }

            RuleFile file = RuleParser.parse(ruleFiles.get(name));
            layers.add(new RuleChain.FileLayer(base, file));
        }

        return new RuleChain(layers);
    }

    private static long depth(String path) {
        return path.chars().filter(character -> character == '/').count();
    }

    /// Runs `git check-ignore -v --non-matching` on `paths` and turns each answer into
    /// a [Decision].
    private SortedMap<String, Decision> askGit(List<String> paths) throws Exception {
        StringBuilder input = new StringBuilder();
        for (String path : paths) {
            input.append(path).append('\0');
        }

        String noExcludesFile = this.root.resolve(".git/no-excludes").toString();
        List<String> command = List.of("git",
                                       "-c",
                                       "core.excludesFile=" + noExcludesFile,
                                       "-c",
                                       "core.ignoreCase=false",
                                       "check-ignore",
                                       "--no-index",
                                       "--stdin",
                                       "-z",
                                       "-v",
                                       "--non-matching");
        String output = run(command, input.toString());

        // Records of four NUL-terminated fields: source, line number, pattern, path
        String[] fields = output.split("\0", -1);
        SortedMap<String, Decision> decisions = new TreeMap<>();
        for (int index = 0; index + 3 < fields.length; index += 4) {
            String pattern = fields[index + 2];
            String path = fields[index + 3];

            Decision decision = Decision.DERIVED;
            if (pattern.isEmpty()) {
                decision = Decision.NO_MATCH;
            }
            else if (pattern.startsWith("!")) {
                decision = Decision.KEPT;
            }

            decisions.put(path, decision);
        }
        return decisions;
    }

    private String run(List<String> command, String input) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).directory(this.root.toFile());
        Path noConfig = this.root.resolve("no-config");
        builder.environment().put("GIT_CONFIG_GLOBAL", noConfig.toString());
        builder.environment().put("GIT_CONFIG_NOSYSTEM", "1");
        builder.redirectError(ProcessBuilder.Redirect.INHERIT);

        Process process = builder.start();

        try (OutputStream stdin = process.getOutputStream()) {
            if (input != null) {
                byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
                stdin.write(bytes);
            }
        }

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        try (InputStream stream = process.getInputStream()) {
            stream.transferTo(stdout);
        }

        int exitCode = process.waitFor();

        // check-ignore exits with 1 when no path is ignored
        boolean failed = exitCode != 0 && exitCode != 1;
        if (failed) {
            throw new IllegalStateException(command + " exited with " + exitCode);
        }

        return stdout.toString(StandardCharsets.UTF_8);
    }
}
