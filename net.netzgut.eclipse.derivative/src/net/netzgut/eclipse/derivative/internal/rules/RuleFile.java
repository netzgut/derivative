package net.netzgut.eclipse.derivative.internal.rules;

import java.nio.charset.StandardCharsets;
import java.util.List;

/// The parsed content of one rule file: its rules in file order, and the lines that were dropped.
public record RuleFile(List<Rule> rules, //
                       List<ParseWarning> warnings) {

    /// A file without rules.
    public static final RuleFile EMPTY = new RuleFile(List.of(), List.of());

    public RuleFile {
        rules = List.copyOf(rules);
        warnings = List.copyOf(warnings);
    }

    /// The last rule that matches `path`, relative to this file's folder, or `null` if none does.
    /// The last match wins, as in git.
    public Rule lastMatch(String path, boolean folder) {
        if (this.rules.isEmpty()) {
            return null;
        }

        byte[] pathBytes = path.getBytes(StandardCharsets.UTF_8);
        int nameStart = Rule.nameStart(pathBytes);
        for (int index = this.rules.size() - 1; index >= 0; index--) {
            Rule rule = this.rules.get(index);
            if (rule.matches(pathBytes, nameStart, folder)) {
                return rule;
            }
        }

        return null;
    }
}
