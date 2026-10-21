package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RuleParserTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # LINE          | PATTERN     | NEGATED | FOLDER ONLY | NAME ONLY
        *.txt           | *.txt       | false   | false       | true
        !*.txt          | *.txt       | true    | false       | true
        build/          | build       | false   | true        | true
        /build/         | build       | false   | true        | false
        src/build       | src/build   | false   | false       | false
        /src/build      | src/build   | false   | false       | false
        !/out/          | out         | true    | true        | false
        \\!bang         | \\!bang     | false   | false       | true
        \\#hash         | \\#hash     | false   | false       | true
        'a.txt   '      | a.txt       | false   | false       | true
        'a.txt\\ '      | 'a.txt\\ '  | false   | false       | true
        '\ta.txt\t'     | '\ta.txt\t' | false   | false       | true
        **/build/       | **/build    | false   | true        | false
        """)
    void parsesLikeGit(String line, String pattern, boolean negated, boolean folderOnly, boolean nameOnly) {
        // ACT
        RuleFile file = RuleParser.parse(line);

        // ASSERT
        Rule rule = file.rules().getFirst();
        assertEquals(pattern, rule.pattern());
        assertEquals(negated, rule.negated());
        assertEquals(folderOnly, rule.folderOnly());
        assertEquals(nameOnly, rule.nameOnly());
    }

    @Test
    void skipsCommentsAndBlankLines() {
        // ARRANGE
        String content = """
            # generated sources
            \s\s
            *.gen
            !keep.gen
            """;

        // ACT
        RuleFile file = RuleParser.parse(content);

        // ASSERT
        List<Integer> lines = file.rules().stream().map(Rule::line).toList();
        assertEquals(List.of(3, 4), lines);
    }

    @Test
    void readsWindowsLineEndingsAndByteOrderMark() {
        // ARRANGE
        String content = "\uFEFF*.gen\r\n!keep.gen\r\n";

        // ACT
        RuleFile file = RuleParser.parse(content);

        // ASSERT
        List<String> patterns = file.rules().stream().map(Rule::pattern).toList();
        assertEquals(List.of("*.gen", "keep.gen"), patterns);
    }

    @Test
    void dropsLinesThatMatchNothingWithoutWarning() {
        // ARRANGE
        String content = """
            /
            !
            !/
            """;

        // ACT
        RuleFile file = RuleParser.parse(content);

        // ASSERT
        assertEquals(List.of(), file.rules());
        assertEquals(List.of(), file.warnings());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # LINE       | MESSAGE
        a[bc         | Unclosed bracket expression; the line is ignored.
        '[\\'        | Unclosed bracket expression; the line is ignored.
        [[:word:]]*  | Unknown character class in bracket expression; the line is ignored.
        foo\\        | Trailing backslash; the line is ignored.
        """)
    void warnsAboutLinesThatCanNeverMatch(String line, String message) {
        // ARRANGE
        String content = "*.gen\n" + line + "\n!keep.gen\n";

        // ACT
        RuleFile file = RuleParser.parse(content);

        // ASSERT
        assertEquals(List.of(new ParseWarning(2, message)), file.warnings());
        List<Integer> lines = file.rules().stream().map(Rule::line).toList();
        assertEquals(List.of(1, 3), lines);
    }

    @Test
    void keepsTheLineAsWrittenForMessages() {
        // ACT
        RuleFile file = RuleParser.parse("!/out/   ");

        // ASSERT
        assertEquals("!/out/", file.rules().getFirst().toString());
    }
}
