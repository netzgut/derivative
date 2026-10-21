package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/// One-line rule files, with the expected results recorded from `git check-ignore`.
class RuleMatchingTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # PATTERN     | PATH           | FOLDER | EXPECTED
        *.txt         | a.txt          | false  | DERIVED
        *.txt         | docs/a.txt     | false  | DERIVED
        *.txt         | a.txt          | true   | DERIVED
        /a.txt        | docs/a.txt     | false  | NO_MATCH
        build/        | build          | false  | NO_MATCH
        build/        | build          | true   | DERIVED
        build/        | sub/build      | true   | DERIVED
        /build/       | sub/build      | true   | NO_MATCH
        build/        | build/x.class  | false  | DERIVED
        src/build     | src/build      | true   | DERIVED
        src/build     | x/src/build    | true   | NO_MATCH
        **/build      | x/y/build      | true   | DERIVED
        build/**      | build          | true   | NO_MATCH
        build/**      | build/x.class  | false  | DERIVED
        deep/**/c.txt | deep/c.txt     | false  | DERIVED
        deep/**/c.txt | deep/a/b/c.txt | false  | DERIVED
        a/**/b        | a/b            | true   | DERIVED
        */build       | x/build        | true   | DERIVED
        */build       | x/y/build      | true   | NO_MATCH
        ?.c           | b.c            | false  | DERIVED
        ?.c           | bb.c           | false  | NO_MATCH
        ?.txt         | \u00e4.txt     | false  | NO_MATCH
        ??.txt        | \u00e4.txt     | false  | DERIVED
        [ab]*.c       | b.c            | false  | DERIVED
        [!a]*         | abc            | false  | NO_MATCH
        [^a]*         | bcd            | false  | DERIVED
        [a-c]x        | bx             | false  | DERIVED
        [[:upper:]]*  | Foo            | false  | DERIVED
        [[:digit:]]*  | 2024           | true   | DERIVED
        Foo           | foo            | false  | NO_MATCH
        *.TXT         | a.txt          | false  | NO_MATCH
        \\#hash       | '#hash'        | false  | DERIVED
        '#hash'       | '#hash'        | false  | NO_MATCH
        \\!bang       | !bang          | false  | DERIVED
        sp\\ ace      | sp ace         | false  | DERIVED
        'a.txt   '    | a.txt          | false  | DERIVED
        'a.txt\\ '    | 'a.txt '       | false  | DERIVED
        !a.txt        | a.txt          | false  | KEPT
        x\\[1\\].txt  | x[1].txt       | false  | DERIVED
        x[1].txt      | x[1].txt       | false  | NO_MATCH
        *             | a/b            | false  | DERIVED
        **            | a/b/c          | false  | DERIVED
        a?c           | a/c            | true   | NO_MATCH
        a*c           | a/c            | true   | NO_MATCH
        a[/]c         | a/c            | true   | NO_MATCH
        """)
    void matchesLikeGit(String pattern, String path, boolean folder, Decision expected) {
        // ARRANGE
        RuleFile file = RuleParser.parse(pattern);
        RuleChain chain = new RuleChain(List.of(new RuleChain.FileLayer("", file)));

        // ACT
        Decision decision = chain.evaluate(path, folder);

        // ASSERT
        assertEquals(expected, decision);
    }
}
