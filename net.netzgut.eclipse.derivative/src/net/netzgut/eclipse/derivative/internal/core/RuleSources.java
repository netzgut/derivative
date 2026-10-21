package net.netzgut.eclipse.derivative.internal.core;

/// Which rules the chain holds, one switch each on the preference page.
///
/// `buildFolders` covers the built-in build folders and the `.classpath` output folders.
public record RuleSources(boolean buildFolders, //
                          boolean ruleFiles,
                          boolean nestedModules) {

    /// Every rule.
    public static final RuleSources ALL = new RuleSources(true, true, true);
}
