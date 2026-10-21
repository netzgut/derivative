package net.netzgut.eclipse.derivative.internal.rules;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/// Parses a rule file in `.gitignore` syntax, following git's `add_patterns_from_buffer`
/// and `parse_path_pattern`.
public final class RuleParser {

    private static final char BYTE_ORDER_MARK = '\uFEFF';

    /// Parses `content`. A line that can never match is dropped with a [ParseWarning]; the other
    /// lines still apply.
    public static RuleFile parse(String content) {
        String text = content;
        if (!text.isEmpty() && text.charAt(0) == BYTE_ORDER_MARK) {
            text = text.substring(1);
        }

        List<Rule> rules = new ArrayList<>();
        List<ParseWarning> warnings = new ArrayList<>();

        String[] lines = text.split("\n", -1);
        for (int index = 0; index < lines.length; index++) {
            int lineNumber = index + 1;
            String line = lines[index];
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }

            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }

            String trimmed = trimTrailingSpaces(line);
            parseLine(lineNumber, trimmed, rules, warnings);
        }

        return new RuleFile(rules, warnings);
    }

    private static void parseLine(int lineNumber, String line, List<Rule> rules, List<ParseWarning> warnings) {
        String pattern = line;
        boolean negated = pattern.startsWith("!");
        if (negated) {
            pattern = pattern.substring(1);
        }

        boolean folderOnly = pattern.endsWith("/");
        if (folderOnly) {
            pattern = pattern.substring(0, pattern.length() - 1);
        }

        boolean nameOnly = pattern.indexOf('/') < 0;
        if (!nameOnly && pattern.startsWith("/")) {
            pattern = pattern.substring(1);
        }

        if (pattern.isEmpty()) {
            // Git keeps such a line, but it matches nothing
            return;
        }

        byte[] patternBytes = pattern.getBytes(StandardCharsets.UTF_8);
        String problem = Wildmatch.problem(patternBytes);
        if (problem != null) {
            warnings.add(new ParseWarning(lineNumber, problem));
            return;
        }

        rules.add(new Rule(lineNumber, line, pattern, negated, folderOnly, nameOnly));
    }

    /// Drops trailing spaces unless they are escaped with a backslash, like git's
    /// `trim_trailing_spaces`. Tabs are kept.
    static String trimTrailingSpaces(String line) {
        int firstTrailingSpace = -1;
        int index = 0;
        while (index < line.length()) {
            char character = line.charAt(index);
            if (character == ' ') {
                if (firstTrailingSpace < 0) {
                    firstTrailingSpace = index;
                }
            }
            else if (character == '\\') {
                index++;
                if (index >= line.length()) {
                    return line;
                }
                firstTrailingSpace = -1;
            }
            else {
                firstTrailingSpace = -1;
            }

            index++;
        }

        if (firstTrailingSpace < 0) {
            return line;
        }

        return line.substring(0, firstTrailingSpace);
    }

    private RuleParser() {
    }
}
