package net.netzgut.eclipse.derivative.internal.core;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceProxy;
import org.eclipse.core.resources.IResourceProxyVisitor;
import org.eclipse.core.runtime.CoreException;

import net.netzgut.eclipse.derivative.internal.rules.Decision;
import net.netzgut.eclipse.derivative.internal.rules.ParseWarning;
import net.netzgut.eclipse.derivative.internal.rules.RuleFile;

/// Applies the rules to a resource and everything below it, top-down.
///
/// It does not descend into a folder that is derived after its write, whoever set the flag. Open
/// Resource and File Search skip everything below it anyway. An owned flag below such a folder stays
/// until the folder is no longer derived.
final class Scanner {

    private final ResourceRules rules;
    private final RuleFileCache ruleFiles;

    Scanner(ResourceRules rules, RuleFileCache ruleFiles) {
        this.rules = rules;
        this.ruleFiles = ruleFiles;
    }

    /// A pass over some roots, which shares the rules of a project between them. A change to the
    /// workspace's projects or `.classpath` files during the pass is not seen.
    Pass newPass() {
        return new Pass();
    }

    /// See [Scanner#newPass].
    final class Pass {

        private final Map<IProject, ResourceRules.ProjectRules> rulesByProject = new HashMap<>();
        /// Read on the first scan, then shared by all projects of the pass.
        private NestedProjects.Locations                         locations;

        private Pass() {
        }

        /// Applies the rules to `root` and everything below it, and returns the resources whose flag
        /// changed. Nothing happens when `root` is inaccessible or lies below a derived folder.
        ///
        /// With `enabled` off, every decision is [Decision#NO_MATCH], so the owned flags are cleared,
        /// and the rule files lose their markers.
        Set<IResource> scan(IResource root, boolean enabled) throws CoreException {
            Set<IResource> changed = new LinkedHashSet<>();
            if (!root.isAccessible()) {
                return changed;
            }

            IContainer parent = root.getParent();
            boolean belowFolder = parent.getType() == IResource.FOLDER;
            if (belowFolder && parent.isDerived(IResource.CHECK_ANCESTORS)) {
                return changed;
            }

            IProject project = root.getProject();
            ResourceRules rules = Scanner.this.rules;
            if (this.locations == null) {
                this.locations = NestedProjects.Locations.of(project.getWorkspace());
            }

            NestedProjects.Locations openProjects = this.locations;
            ResourceRules.ProjectRules projectRules =
                this.rulesByProject.computeIfAbsent(project, key -> rules.forProject(key, openProjects));
            if (belowFolder && enabled && projectRules.evaluate(parent) == Decision.DERIVED) {
                return changed;
            }

            // Only the root needs the folders above it checked: the scan descends into evaluated
            // folders only. The visitor sees the root first.
            boolean[] atRoot = { true };
            IResourceProxyVisitor visitor = proxy -> {
                boolean isRoot = atRoot[0];
                atRoot[0] = false;
                return visit(proxy, projectRules, enabled, isRoot, changed);
            };
            root.accept(visitor, IResource.NONE);
            return changed;
        }
    }

    private boolean visit(IResourceProxy proxy,
                          ResourceRules.ProjectRules projectRules,
                          boolean enabled,
                          boolean isRoot,
                          Set<IResource> changed) throws CoreException {
        IResource resource = proxy.requestResource();
        if (resource.getType() == IResource.PROJECT) {
            return true;
        }

        boolean evaluated;
        if (isRoot) {
            evaluated = ResourceRules.isEvaluated(resource);
        }
        else {
            evaluated = ResourceRules.isEvaluatedBelowEvaluated(resource);
        }

        Decision decision = Decision.NO_MATCH;
        if (enabled && evaluated) {
            decision = projectRules.decideEvaluated(resource);
        }

        boolean written = Applier.apply(resource, decision);
        if (written) {
            changed.add(resource);
        }

        if (resource instanceof IFile file) {
            updateMarkers(file, enabled);
            return false;
        }

        if (!evaluated) {
            return false;
        }

        return !resource.isDerived();
    }

    private void updateMarkers(IFile file, boolean enabled) throws CoreException {
        String name = file.getName();
        if (!name.equals(ResourceRules.RULE_FILE)) {
            return;
        }

        if (!enabled) {
            ProblemMarkers.clear(file);
            return;
        }

        RuleFile ruleFile = this.ruleFiles.get(file);
        List<ParseWarning> warnings = ruleFile.warnings();
        ProblemMarkers.update(file, warnings);
    }
}
