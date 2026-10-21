package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/// The cases [GitCompatibilityTest] checks against git, for machines without git.
class RuleChainTest {

    @Test
    void keepsNothingBelowADerivedFolder() {
        // ARRANGE
        RuleChain chain = chain("", "build/\n!build/x.class");

        // ACT
        Decision decision = chain.evaluate("build/x.class", false);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void decideLooksAtThePathAlone() {
        // ARRANGE
        RuleChain chain = chain("", "build/");

        // ACT
        Decision decision = chain.decide("build/x.class", false);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void innerFileWinsOverOuterFile() {
        // ARRANGE
        RuleFile outer = RuleParser.parse("*.txt");
        RuleFile inner = RuleParser.parse("!*.txt");
        RuleChain chain = new RuleChain(List.of(new RuleChain.FileLayer("", outer), //
                                                    new RuleChain.FileLayer("deep", inner)));

        // ACT
        Decision insideDeep = chain.evaluate("deep/c.txt", false);
        Decision outsideDeep = chain.evaluate("a.txt", false);

        // ASSERT
        assertEquals(Decision.KEPT, insideDeep);
        assertEquals(Decision.DERIVED, outsideDeep);
    }

    @Test
    void innerFileIsAnchoredAtItsFolder() {
        // ARRANGE
        RuleChain chain = chain("src", "/main");

        // ACT
        Decision anchored = chain.evaluate("src/main", true);
        Decision deeper = chain.evaluate("src/x/main", true);

        // ASSERT
        assertEquals(Decision.DERIVED, anchored);
        assertEquals(Decision.NO_MATCH, deeper);
    }

    @Test
    void ruleFileDoesNotApplyToItsOwnFolder() {
        // ARRANGE
        RuleChain chain = chain("src", "*");

        // ACT
        Decision folder = chain.evaluate("src", true);
        Decision content = chain.evaluate("src/Main.java", false);

        // ASSERT
        assertEquals(Decision.NO_MATCH, folder);
        assertEquals(Decision.DERIVED, content);
    }

    @Test
    void ruleFileInsideADerivedFolderHasNoEffect() {
        // ARRANGE
        RuleFile outer = RuleParser.parse("deep/a/");
        RuleFile inner = RuleParser.parse("!b/");
        RuleChain chain = new RuleChain(List.of(new RuleChain.FileLayer("", outer), //
                                                    new RuleChain.FileLayer("deep/a", inner)));

        // ACT
        Decision decision = chain.evaluate("deep/a/b", true);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void folderLayerMarksFoldersOnly() {
        // ARRANGE
        RuleChain chain = new RuleChain(List.of(folders("build")));

        // ACT
        Decision folder = chain.decide("build", true);
        Decision file = chain.decide("build", false);

        // ASSERT
        assertEquals(Decision.DERIVED, folder);
        assertEquals(Decision.NO_MATCH, file);
    }

    @Test
    void laterFileLayerKeepsAFolderOfAnEarlierFolderLayer() {
        // ARRANGE
        RuleFile file = RuleParser.parse("!build/");
        RuleChain chain = new RuleChain(List.of(folders("build"), //
                                                new RuleChain.FileLayer("", file)));

        // ACT
        Decision decision = chain.evaluate("build", true);

        // ASSERT
        assertEquals(Decision.KEPT, decision);
    }

    @Test
    void laterFolderLayerOverridesAKeepingFileLayer() {
        // ARRANGE
        RuleFile file = RuleParser.parse("!module/");
        RuleChain chain = new RuleChain(List.of(new RuleChain.FileLayer("", file), //
                                                folders("module")));

        // ACT
        Decision decision = chain.evaluate("module", true);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void folderLayerDerivesEverythingBelow() {
        // ARRANGE
        RuleFile file = RuleParser.parse("!*.class");
        RuleChain chain = new RuleChain(List.of(folders("sub/build"), //
                                                new RuleChain.FileLayer("", file)));

        // ACT
        Decision decision = chain.evaluate("sub/build/x.class", false);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    private static RuleChain.FolderLayer folders(String... paths) {
        Set<String> derived = Set.of(paths);
        return new RuleChain.FolderLayer(derived::contains);
    }

    private static RuleChain chain(String base, String content) {
        RuleFile file = RuleParser.parse(content);
        return new RuleChain(List.of(new RuleChain.FileLayer(base, file)));
    }
}
