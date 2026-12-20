package net.netzgut.eclipse.derivative.internal.rules;

import java.nio.charset.StandardCharsets;

/// Glob matching as git does it for `.gitignore` patterns: a port of git's `wildmatch.c` with
/// `WM_PATHNAME` set and without `WM_CASEFOLD`.
///
/// It works on UTF-8 bytes, like git, so `?` matches one byte and a non-ASCII character needs one
/// `?` per byte. `*`, `?` and bracket expressions never match `/`. `**` matches across folders when
/// it fills a whole path segment, otherwise it is a plain `*`.
final class Wildmatch {

    private static final int MATCH             = 0;
    private static final int NO_MATCH          = 1;
    private static final int ABORT_ALL         = -1;
    private static final int ABORT_TO_STARSTAR = -2;

    /// [#bracketEnd] result: the bracket expression has no closing `]`, or ends in a lone `\`.
    static final int UNCLOSED_BRACKET = -1;

    /// [#bracketEnd] result: a `[:name:]` names no known character class.
    static final int UNKNOWN_CLASS = -2;

    /// Whether `text` matches `pattern` as a whole.
    static boolean matches(byte[] pattern, byte[] text) {
        return matches(pattern, text, 0);
    }

    /// Whether `text` from `textStart` to its end matches `pattern` as a whole.
    static boolean matches(byte[] pattern, byte[] text, int textStart) {
        int result = match(pattern, 0, text, textStart);
        return result == MATCH;
    }

    /// Why `pattern` can never match anything, or `null` when it can.
    ///
    /// Git silently drops such a pattern while matching; this finds the same cases up front.
    static String problem(byte[] pattern) {
        int index = 0;
        while (index < pattern.length) {
            int character = at(pattern, index);
            if (character == '\\') {
                if (index + 1 >= pattern.length) {
                    return "Trailing backslash; the line is ignored.";
                }
                index += 2;
            }
            else if (character == '[') {
                int end = bracketEnd(pattern, index, 0, new boolean[1]);
                if (end == UNCLOSED_BRACKET) {
                    return "Unclosed bracket expression; the line is ignored.";
                }
                if (end == UNKNOWN_CLASS) {
                    return "Unknown character class in bracket expression; the line is ignored.";
                }
                index = end + 1;
            }
            else {
                index++;
            }
        }
        return null;
    }

    /// `dowild` from git's `wildmatch.c`.
    private static int match(byte[] pattern, int patternIndex, byte[] text, int textIndex) {
        int p = patternIndex;
        int t = textIndex;

        for (; at(pattern, p) != 0; p++, t++) {
            int patternChar = at(pattern, p);
            int textChar = at(text, t);
            if (textChar == 0 && patternChar != '*') {
                return ABORT_ALL;
            }

            if (patternChar == '\\') {
                p++;
                int escaped = at(pattern, p);
                if (escaped == 0 || textChar != escaped) {
                    return NO_MATCH;
                }
            }
            else if (patternChar == '?') {
                if (textChar == '/') {
                    return NO_MATCH;
                }
            }
            else if (patternChar == '[') {
                boolean[] matched = new boolean[1];
                int end = bracketEnd(pattern, p, textChar, matched);
                if (end < 0) {
                    return ABORT_ALL;
                }

                if (!matched[0] || textChar == '/') {
                    return NO_MATCH;
                }

                p = end;
            }
            else if (patternChar == '*') {
                boolean matchSlash = false;
                p++;
                if (at(pattern, p) == '*') {
                    int beforeStars = p - 2;
                    while (at(pattern, p) == '*') {
                        p++;
                    }

                    boolean startsSegment = beforeStars < 0 || at(pattern, beforeStars) == '/';
                    int afterStars = at(pattern, p);
                    boolean escapedSlash = afterStars == '\\' && at(pattern, p + 1) == '/';
                    boolean endsSegment = afterStars == 0 || afterStars == '/' || escapedSlash;
                    if (startsSegment && endsSegment) {
                        // "**/" may match no folder at all: try the rest of the pattern right here
                        if (afterStars == '/' && match(pattern, p + 1, text, t) == MATCH) {
                            return MATCH;
                        }

                        matchSlash = true;
                    }
                }

                int next = at(pattern, p);
                if (next == 0) {
                    // A trailing "**" matches everything, a trailing "*" only the rest of this segment
                    if (!matchSlash && indexOf(text, t, '/') >= 0) {
                        return NO_MATCH;
                    }

                    return MATCH;
                }

                if (!matchSlash && next == '/') {
                    // One "*" followed by a slash matches the rest of this segment
                    int slash = indexOf(text, t, '/');
                    if (slash < 0) {
                        return NO_MATCH;
                    }

                    t = slash;
                    continue;
                }

                while (textChar != 0) {
                    if (!isGlobSpecial(next)) {
                        // Skip ahead to the next occurrence of the literal that follows the star
                        textChar = at(text, t);
                        while (textChar != 0 && (matchSlash || textChar != '/') && textChar != next) {
                            t++;
                            textChar = at(text, t);
                        }

                        if (textChar != next) {
                            return NO_MATCH;
                        }
                    }

                    int rest = match(pattern, p, text, t);
                    if (rest != NO_MATCH) {
                        if (!matchSlash || rest != ABORT_TO_STARSTAR) {
                            return rest;
                        }
                    }
                    else if (!matchSlash && textChar == '/') {
                        return ABORT_TO_STARSTAR;
                    }

                    t++;
                    textChar = at(text, t);
                }

                return ABORT_ALL;
            }
            else if (textChar != patternChar) {
                return NO_MATCH;
            }
        }

        if (at(text, t) != 0) {
            return NO_MATCH;
        }

        return MATCH;
    }

    /// Parses the bracket expression that opens at `start` and checks `textChar` against it.
    ///
    /// Returns the index of the closing `]`, or [#UNCLOSED_BRACKET] or [#UNKNOWN_CLASS]. Sets
    /// `matched[0]` to whether `textChar` is in the set, taking `!` and `^` into account.
    static int bracketEnd(byte[] pattern, int start, int textChar, boolean[] matched) {
        int p = start + 1;
        int patternChar = at(pattern, p);
        boolean negated = patternChar == '!' || patternChar == '^';
        if (negated) {
            p++;
            patternChar = at(pattern, p);
        }

        boolean inSet = false;
        int previousChar = 0;
        while (true) {
            if (patternChar == 0) {
                return UNCLOSED_BRACKET;
            }

            if (patternChar == '\\') {
                p++;
                patternChar = at(pattern, p);
                if (patternChar == 0) {
                    return UNCLOSED_BRACKET;
                }

                if (textChar == patternChar) {
                    inSet = true;
                }
            }
            else if (patternChar == '-' && previousChar != 0 && at(pattern, p + 1) != 0 && at(pattern, p + 1) != ']') {
                p++;
                patternChar = at(pattern, p);
                if (patternChar == '\\') {
                    p++;
                    patternChar = at(pattern, p);
                    if (patternChar == 0) {
                        return UNCLOSED_BRACKET;
                    }
                }

                if (textChar <= patternChar && textChar >= previousChar) {
                    inSet = true;
                }

                // A range cannot be the start of another range
                patternChar = 0;
            }
            else if (patternChar == '[' && at(pattern, p + 1) == ':') {
                p += 2;
                int nameStart = p;
                while (at(pattern, p) != 0 && at(pattern, p) != ']') {
                    p++;
                }

                if (at(pattern, p) == 0) {
                    return UNCLOSED_BRACKET;
                }

                int nameLength = p - nameStart - 1;
                if (nameLength < 0 || at(pattern, p - 1) != ':') {
                    // No ":]", so the "[" is an ordinary member of the set
                    p = nameStart - 2;
                    patternChar = '[';
                    if (textChar == patternChar) {
                        inSet = true;
                    }
                }
                else {
                    String name = new String(pattern, nameStart, nameLength, StandardCharsets.US_ASCII);
                    int classMatch = inClass(name, textChar);
                    if (classMatch == UNKNOWN_CLASS) {
                        return UNKNOWN_CLASS;
                    }

                    if (classMatch == 1) {
                        inSet = true;
                    }

                    patternChar = 0;
                }
            }
            else if (textChar == patternChar) {
                inSet = true;
            }

            previousChar = patternChar;
            p++;

            patternChar = at(pattern, p);
            if (patternChar == ']') {
                matched[0] = inSet != negated;
                return p;
            }
        }
    }

    /// 1 when `c` is in the POSIX class `name`, 0 when not, [#UNKNOWN_CLASS] for an unknown name.
    /// ASCII only, like git.
    private static int inClass(String name, int c) {
        boolean result;
        switch (name) {
            case "alnum" -> result = isAlpha(c) || isDigit(c);
            case "alpha" -> result = isAlpha(c);
            case "blank" -> result = c == ' ' || c == '\t';
            case "cntrl" -> result = c < 0x20 || c == 0x7f;
            case "digit" -> result = isDigit(c);
            case "graph" -> result = c > 0x20 && c < 0x7f;
            case "lower" -> result = c >= 'a' && c <= 'z';
            case "print" -> result = c >= 0x20 && c < 0x7f;
            case "punct" -> result = c > 0x20 && c < 0x7f && !isAlpha(c) && !isDigit(c);
            case "space" -> result = c == ' ' || c == '\t' || c == '\n' || c == '\r';
            case "upper" -> result = c >= 'A' && c <= 'Z';
            case "xdigit" -> result = isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            default -> {
                return UNKNOWN_CLASS;
            }
        }

        if (result) {
            return 1;
        }

        return 0;
    }

    private static boolean isAlpha(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private static boolean isDigit(int c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isGlobSpecial(int c) {
        return c == '*' || c == '?' || c == '[' || c == '\\';
    }

    /// The unsigned byte at `index`, or 0 past the end, like the terminating NUL of a C string.
    private static int at(byte[] bytes, int index) {
        if (index >= bytes.length) {
            return 0;
        }
        return bytes[index] & 0xff;
    }

    private static int indexOf(byte[] bytes, int from, int character) {
        for (int index = from; index < bytes.length; index++) {
            if ((bytes[index] & 0xff) == character) {
                return index;
            }
        }
        return -1;
    }

    private Wildmatch() {
    }
}
