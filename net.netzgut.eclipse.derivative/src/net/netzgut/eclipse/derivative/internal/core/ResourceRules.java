package net.netzgut.eclipse.derivative.internal.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;

import net.netzgut.eclipse.derivative.internal.rules.BuiltInFolders;
import net.netzgut.eclipse.derivative.internal.rules.Decision;
import net.netzgut.eclipse.derivative.internal.rules.RelativePaths;
import net.netzgut.eclipse.derivative.internal.rules.RuleChain;
import net.netzgut.eclipse.derivative.internal.rules.RuleFile;

/// Turns a workspace resource into a [Decision].
///
/// The chain for a resource holds, from the weakest to the strongest layer: the built-in build
/// folders, the project's output folders, every `.derivative` from the outermost enclosing open
/// project's root down, and the project's nested module folders.
///
/// Chain paths are relative to the outermost enclosing project's root. A module file therefore
/// has the same path through the module and through the root project.
public final class ResourceRules {

    /// The name of a rule file.
    public static final String RULE_FILE = ".derivative";

    private static final IPath RULE_FILE_PATH = IPath.fromPortableString(RULE_FILE);

    private final RuleFileCache         ruleFiles;
    private final OutputFolders         outputFolders;
    private final Supplier<RuleSources> sources;

    /// `sources` says which rules the chain holds. It is read once per [#forProject] call.
    public ResourceRules(RuleFileCache ruleFiles,
                         OutputFolders outputFolders,
                         Supplier<RuleSources> sources) {
        this.ruleFiles = ruleFiles;
        this.outputFolders = outputFolders;
        this.sources = sources;
    }

    /// What the rules say about `resource` itself, ignoring its parent folders.
    ///
    /// Projects, linked resources, virtual folders and their content get [Decision#NO_MATCH].
    public Decision decide(IResource resource) {
        IProject project = resource.getProject();
        ProjectRules projectRules = forProject(project);
        return projectRules.decide(resource);
    }

    /// What the rules say about `resource`, given its parent folders. Everything below a derived
    /// folder is derived.
    ///
    /// Projects, linked resources, virtual folders and their content get [Decision#NO_MATCH].
    public Decision evaluate(IResource resource) {
        IProject project = resource.getProject();
        ProjectRules projectRules = forProject(project);
        return projectRules.evaluate(resource);
    }

    /// The rules for the resources of `project`, for one pass over them.
    ///
    /// It reads the output folders and the nested modules once, and builds one chain per folder.
    /// A change to the workspace afterwards is not seen.
    public ProjectRules forProject(IProject project) {
        IWorkspace workspace = project.getWorkspace();
        NestedProjects.Locations locations = NestedProjects.Locations.of(workspace);
        return forProject(project, locations);
    }

    /// Like [#forProject(IProject)], with the open projects already read, see
    /// [NestedProjects.Locations].
    public ProjectRules forProject(IProject project, NestedProjects.Locations locations) {
        return new ProjectRules(project, locations);
    }

    /// Like [#isEvaluated(IResource)], for a resource whose parent folder is known to be evaluated:
    /// it checks `resource` alone, not the folders above it.
    public static boolean isEvaluatedBelowEvaluated(IResource resource) {
        int type = resource.getType();
        if (type != IResource.FILE && type != IResource.FOLDER) {
            return false;
        }

        return !resource.isLinked() && !resource.isVirtual();
    }

    /// Whether `resource` is a file or folder that is neither linked nor virtual, nor below a linked
    /// or virtual folder.
    public static boolean isEvaluated(IResource resource) {
        int type = resource.getType();
        if (type != IResource.FILE && type != IResource.FOLDER) {
            return false;
        }

        if (resource.isLinked(IResource.CHECK_ANCESTORS)) {
            return false;
        }

        IResource current = resource;
        while (current.getType() != IResource.PROJECT) {
            if (current.isVirtual()) {
                return false;
            }

            current = current.getParent();
        }

        return true;
    }

    /// The rules for the resources of one project, built once per pass. See [#forProject].
    public final class ProjectRules {

        private final Scope                                   scope;
        private final RuleSources                             sources;
        private final Set<String>                             outputPaths;
        private final Set<String>                             innerPaths;
        private final Map<String, RuleChain>                  chainsByParent = new HashMap<>();
        private final Map<IContainer, BuiltInFolders.Listing> listings       = new HashMap<>();
        /// The parent path of the last [#chain] call and its chain. A scan visits the files of a
        /// folder one after the other, so most calls find their chain here without a lookup.
        private String                                        lastParentPath;
        private RuleChain                                     lastChain;

        private ProjectRules(IProject project, NestedProjects.Locations locations) {
            this.scope = Scope.of(project, locations);
            this.sources = ResourceRules.this.sources.get();

            if (this.sources.buildFolders()) {
                List<IPath> outputs = ResourceRules.this.outputFolders.of(project);
                this.outputPaths = this.scope.chainPaths(outputs);
            }
            else {
                this.outputPaths = Set.of();
            }

            if (this.sources.nestedModules()) {
                List<IPath> innerFolders = locations.innerFolders(project);
                this.innerPaths = this.scope.chainPaths(innerFolders);
            }
            else {
                this.innerPaths = Set.of();
            }
        }

        /// See [ResourceRules#decide]. `resource` belongs to this project.
        public Decision decide(IResource resource) {
            if (!isEvaluated(resource)) {
                return Decision.NO_MATCH;
            }

            return decideEvaluated(resource);
        }

        /// Like [#decide], for a resource known to be evaluated, see [ResourceRules#isEvaluated].
        public Decision decideEvaluated(IResource resource) {
            String path = this.scope.chainPath(resource);
            RuleChain chain = chain(path);
            boolean folder = resource.getType() == IResource.FOLDER;
            return chain.decide(path, folder);
        }

        /// See [ResourceRules#evaluate]. `resource` belongs to this project.
        public Decision evaluate(IResource resource) {
            if (!isEvaluated(resource)) {
                return Decision.NO_MATCH;
            }

            String path = this.scope.chainPath(resource);
            RuleChain chain = chain(path);
            boolean folder = resource.getType() == IResource.FOLDER;
            return chain.evaluate(path, folder);
        }

        /// The chain for `path` and its parent folders. Every path in one folder shares it.
        private RuleChain chain(String path) {
            if (isDirectlyBelow(this.lastParentPath, path)) {
                return this.lastChain;
            }

            String parentPath = RelativePaths.parentOf(path);
            RuleChain chain = this.chainsByParent.computeIfAbsent(parentPath, this::buildChain);
            this.lastParentPath = parentPath;
            this.lastChain = chain;
            return chain;
        }

        /// Whether `path` is a direct child of `parentPath`, which is `null` before the first chain.
        private static boolean isDirectlyBelow(String parentPath, String path) {
            if (parentPath == null) {
                return false;
            }

            if (parentPath.isEmpty()) {
                return path.indexOf('/') < 0;
            }

            int length = parentPath.length();
            return path.length() > length + 1
                   && path.charAt(length) == '/'
                   && path.startsWith(parentPath)
                   && path.indexOf('/', length + 1) < 0;
        }

        private RuleChain buildChain(String parentPath) {
            List<RuleChain.Layer> layers = new ArrayList<>();

            if (this.sources.buildFolders()) {
                layers.add(new RuleChain.FolderLayer(this::isBuiltInFolder));
                layers.add(new RuleChain.FolderLayer(this.outputPaths::contains));
            }

            if (this.sources.ruleFiles()) {
                addRuleFileLayers(parentPath, layers);
            }

            layers.add(new RuleChain.FolderLayer(this.innerPaths::contains));

            return new RuleChain(layers);
        }

        private void addRuleFileLayers(String parentPath, List<RuleChain.Layer> layers) {
            for (String folderPath : RelativePaths.fromTheRootDown(parentPath)) {
                IContainer container = this.scope.containerAt(folderPath);
                IFile file = container.getFile(RULE_FILE_PATH);
                RuleFile ruleFile = ResourceRules.this.ruleFiles.get(file);
                if (!ruleFile.rules().isEmpty()) {
                    layers.add(new RuleChain.FileLayer(folderPath, ruleFile));
                }
            }
        }

        private boolean isBuiltInFolder(String folderPath) {
            String name = RelativePaths.lastSegment(folderPath);
            if (!BuiltInFolders.isCandidate(name)) {
                return false;
            }

            String parentPath = RelativePaths.parentOf(folderPath);
            IContainer parent = this.scope.containerAt(parentPath);
            BuiltInFolders.Listing parentListing = listing(parent);
            boolean insideGradleBuild = isInsideGradleBuild(parentPath);
            IProject project = this.scope.project();
            BuiltInFolders.Listing projectRootListing = listing(project);
            boolean intellijProjectRoot = BuiltInFolders.isIntellijProject(projectRootListing);
            return BuiltInFolders.isBuildFolder(name, parentListing, insideGradleBuild, intellijProjectRoot);
        }

        /// Whether `folderPath` or a folder above it, up to the chain's root, holds a Gradle settings
        /// file.
        private boolean isInsideGradleBuild(String folderPath) {
            String current = folderPath;
            while (true) {
                IContainer container = this.scope.containerAt(current);
                BuiltInFolders.Listing listing = listing(container);
                if (BuiltInFolders.holdsGradleSettings(listing)) {
                    return true;
                }

                if (current.isEmpty()) {
                    return false;
                }

                current = RelativePaths.parentOf(current);
            }
        }

        private BuiltInFolders.Listing listing(IContainer container) {
            return this.listings.computeIfAbsent(container, ResourceRules::readListing);
        }
    }

    private static BuiltInFolders.Listing readListing(IContainer container) {
        Set<String> files = new HashSet<>();
        Set<String> folders = new HashSet<>();
        if (!container.exists()) {
            return new BuiltInFolders.Listing(files, folders);
        }

        try {
            for (IResource member : container.members()) {
                String name = member.getName();
                if (member.getType() == IResource.FILE) {
                    files.add(name);
                }
                else {
                    folders.add(name);
                }
            }
        }
        catch (CoreException e) {
            // A container that cannot be listed holds no markers
            files.clear();
            folders.clear();
        }

        return new BuiltInFolders.Listing(files, folders);
    }

    /// One project, seen from the outermost open project that encloses it.
    ///
    /// `offset` is the project's root as a chain path, the empty string if `project` is the chain's
    /// root.
    private record Scope(IProject project, //
                         IProject chainRoot,
                         String offset) {

        static Scope of(IProject project, NestedProjects.Locations locations) {
            IProject chainRoot = locations.outermostEnclosing(project);
            if (chainRoot.equals(project)) {
                return new Scope(project, project, "");
            }

            IPath rootLocation = chainRoot.getLocation();
            IPath projectLocation = project.getLocation();
            IPath offsetPath = NestedProjects.relativeTo(rootLocation, projectLocation);
            return new Scope(project, chainRoot, offsetPath.toString());
        }

        String chainPath(IResource resource) {
            IPath projectRelativePath = resource.getProjectRelativePath();
            String portablePath = projectRelativePath.toString();
            return RelativePaths.join(this.offset, portablePath);
        }

        Set<String> chainPaths(List<IPath> projectRelativePaths) {
            Set<String> chainPaths = new HashSet<>();
            for (IPath projectRelativePath : projectRelativePaths) {
                String portablePath = projectRelativePath.toString();
                String chainPath = RelativePaths.join(this.offset, portablePath);
                chainPaths.add(chainPath);
            }

            return chainPaths;
        }

        /// The container on `chainPath`, read through `project` when it lies inside it, and
        /// through the chain's root otherwise.
        IContainer containerAt(String chainPath) {
            if (chainPath.equals(this.offset)) {
                return this.project;
            }

            if (this.offset.isEmpty()) {
                return folder(this.project, chainPath);
            }

            String projectPrefix = this.offset + "/";
            if (chainPath.startsWith(projectPrefix)) {
                String projectRelativePath = chainPath.substring(projectPrefix.length());
                return folder(this.project, projectRelativePath);
            }

            if (chainPath.isEmpty()) {
                return this.chainRoot;
            }

            return folder(this.chainRoot, chainPath);
        }

        private static IContainer folder(IProject project, String projectRelativePath) {
            IPath path = IPath.fromPortableString(projectRelativePath);
            return project.getFolder(path);
        }
    }
}
