package net.netzgut.eclipse.derivative.internal.rules;

import java.util.List;
import java.util.function.Predicate;

/// Layers of rules stacked from the weakest to the strongest, evaluated the way git evaluates the
/// `.gitignore` files of a working tree.
///
/// Paths are relative to the chain's root, with `/` between segments and no leading or trailing
/// slash. A file layer's base is the folder that holds its rule file, in the same form, and the
/// empty string for the root.
public final class RuleChain {

    /// One source of decisions in the chain.
    public sealed interface Layer permits FileLayer, FolderLayer {

        /// What this layer says about `path` itself, or [Decision#NO_MATCH] if it says nothing.
        Decision decide(String path, boolean folder);
    }

    /// One rule file and the folder it applies to. Its rules only apply below its base.
    public record FileLayer(String base, //
                            RuleFile file) implements Layer {

        @Override
        public Decision decide(String path, boolean folder) {
            String relativePath = RelativePaths.relativeTo(this.base, path);
            if (relativePath == null) {
                return Decision.NO_MATCH;
            }

            Rule rule = this.file.lastMatch(relativePath, folder);
            if (rule == null) {
                return Decision.NO_MATCH;
            }

            if (rule.negated()) {
                return Decision.KEPT;
            }

            return Decision.DERIVED;
        }
    }

    /// Folders that code marks derived rather than a rule file: the built-in build folders, the
    /// output folders and the nested modules. It never keeps a folder.
    public record FolderLayer(Predicate<String> derived) implements Layer {

        @Override
        public Decision decide(String path, boolean folder) {
            if (folder && this.derived.test(path)) {
                return Decision.DERIVED;
            }

            return Decision.NO_MATCH;
        }
    }

    private final List<Layer> layers;

    /// `layers` are ordered from the weakest to the strongest. File layers are ordered from the
    /// outermost folder down.
    public RuleChain(List<Layer> layers) {
        this.layers = List.copyOf(layers);
    }

    /// What the rules say about `path` itself, ignoring its parent folders.
    ///
    /// The strongest layer with a match decides. For file layers, that is the innermost matching
    /// file, and in it the last matching rule.
    public Decision decide(String path, boolean folder) {
        for (int index = this.layers.size() - 1; index >= 0; index--) {
            Layer layer = this.layers.get(index);
            Decision decision = layer.decide(path, folder);
            if (decision != Decision.NO_MATCH) {
                return decision;
            }
        }

        return Decision.NO_MATCH;
    }

    /// What the rules say about `path`, given its parent folders.
    ///
    /// A path below a derived folder is derived, and no rule can keep it, as in git.
    public Decision evaluate(String path, boolean folder) {
        int slash = path.indexOf('/');
        while (slash >= 0) {
            String parent = path.substring(0, slash);
            Decision parentDecision = decide(parent, true);
            if (parentDecision == Decision.DERIVED) {
                return Decision.DERIVED;
            }

            slash = path.indexOf('/', slash + 1);
        }

        return decide(path, folder);
    }
}
