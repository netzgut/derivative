package net.netzgut.eclipse.derivative.internal.rules;

import java.nio.charset.StandardCharsets;

/// One pattern line of a rule file, parsed the way git parses a `.gitignore` line.
///
/// A pattern without a slash matches the last segment of a path at any depth. A pattern with a
/// slash, other than a trailing one, matches the whole path relative to the rule file's folder.
///
/// Not a record to not expose patternBytes
public final class Rule {

    private final int     line;
    private final String  source;
    private final String  pattern;
    private final byte[]  patternBytes;
    private final boolean negated;
    private final boolean folderOnly;
    private final boolean nameOnly;

    Rule(int line, String source, String pattern, boolean negated, boolean folderOnly, boolean nameOnly) {
        this.line = line;
        this.source = source;
        this.pattern = pattern;
        this.patternBytes = pattern.getBytes(StandardCharsets.UTF_8);
        this.negated = negated;
        this.folderOnly = folderOnly;
        this.nameOnly = nameOnly;
    }

    /// The 1-based line in the rule file.
    public int line() {
        return this.line;
    }

    /// The glob, without `!`, a leading `/` and a trailing `/`.
    public String pattern() {
        return this.pattern;
    }

    /// Whether the line starts with `!`, so a match keeps the resource visible.
    public boolean negated() {
        return this.negated;
    }

    /// Whether the line ends with `/`, so it matches folders only.
    public boolean folderOnly() {
        return this.folderOnly;
    }

    /// Whether the pattern has no slash, so it matches a path's last segment at any depth.
    public boolean nameOnly() {
        return this.nameOnly;
    }

    /// Whether this rule matches `path`, given relative to the rule file's folder with `/` between
    /// segments and no leading or trailing slash.
    public boolean matches(String path, boolean folder) {
        if (this.folderOnly && !folder) {
            return false;
        }

        String subject = path;
        if (this.nameOnly) {
            subject = RelativePaths.lastSegment(path);
        }

        byte[] subjectBytes = subject.getBytes(StandardCharsets.UTF_8);
        return Wildmatch.matches(this.patternBytes, subjectBytes);
    }

    /// The line as written, without trailing spaces.
    @Override
    public String toString() {
        return this.source;
    }
}
