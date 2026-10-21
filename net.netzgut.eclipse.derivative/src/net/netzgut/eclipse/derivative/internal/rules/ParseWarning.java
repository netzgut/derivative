package net.netzgut.eclipse.derivative.internal.rules;

/// A rule file line that can never match, with its 1-based line number.
public record ParseWarning(int line, //
                           String message) {
}
