package net.netzgut.eclipse.derivative.internal.rules;

/// What the rules say about one resource.
public enum Decision {

    /// A rule marks the resource derived.
    DERIVED,

    /// A `!` rule matched last, so the resource stays visible, whoever set the flag.
    KEPT,

    /// No rule matches.
    NO_MATCH
}
