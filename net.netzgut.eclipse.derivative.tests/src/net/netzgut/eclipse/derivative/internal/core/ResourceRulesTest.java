package net.netzgut.eclipse.derivative.internal.core;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.folder;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.nestedProject;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jdt.core.JavaCore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.netzgut.eclipse.derivative.internal.jdt.ClasspathOutputs;
import net.netzgut.eclipse.derivative.internal.rules.Decision;

class ResourceRulesTest {

    private final ResourceRules rules = new ResourceRules(new RuleFileCache(), OutputFolders.NONE, () -> RuleSources.ALL);

    @AfterEach
    void deleteProjects() throws CoreException {
        TestProjects.deleteAll();
    }

    @Test
    void mavenTargetIsDerived() throws CoreException {
        // ARRANGE
        IProject project = project("maven");
        file(project, "pom.xml", "<project/>");
        IFolder target = folder(project, "target");
        IFolder sub = folder(project, "sub/target");

        // ACT
        Decision besidePom = this.rules.decide(target);
        Decision withoutPom = this.rules.decide(sub);

        // ASSERT
        assertEquals(Decision.DERIVED, besidePom);
        assertEquals(Decision.NO_MATCH, withoutPom);
    }

    @Test
    void gradleBuildFolderCountsBelowTheSettingsFile() throws CoreException {
        // ARRANGE
        IProject project = project("gradle");
        file(project, "settings.gradle", "include 'app'");
        folder(project, "app/src/main/java");
        IFolder moduleBuild = folder(project, "app/build");
        IFolder javaPackage = folder(project, "app/src/main/java/com/acme/build");

        // ACT
        Decision module = this.rules.decide(moduleBuild);
        Decision packageFolder = this.rules.decide(javaPackage);

        // ASSERT
        assertEquals(Decision.DERIVED, module);
        assertEquals(Decision.NO_MATCH, packageFolder);
    }

    @Test
    void intellijOutputCountsBesideAnImlInTheProjectRoot() throws CoreException {
        // ARRANGE
        IProject project = project("intellij");
        file(project, "intellij.iml", "<module/>");
        IFolder out = folder(project, "sub/out");

        // ACT
        Decision decision = this.rules.decide(out);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void ruleFileKeepsABuiltInFolder() throws CoreException {
        // ARRANGE
        IProject project = project("kept");
        file(project, "pom.xml", "<project/>");
        file(project, ".derivative", "!target/");
        IFolder target = folder(project, "target");

        // ACT
        Decision decision = this.rules.decide(target);

        // ASSERT
        assertEquals(Decision.KEPT, decision);
    }

    @Test
    void ruleFileAppliesBelowItsFolderOnly() throws CoreException {
        // ARRANGE
        IProject project = project("rules");
        file(project, "sub/.derivative", "*.gen");
        IFile inside = file(project, "sub/deep/a.gen", "");
        IFile outside = file(project, "a.gen", "");

        // ACT
        Decision insideDecision = this.rules.evaluate(inside);
        Decision outsideDecision = this.rules.evaluate(outside);

        // ASSERT
        assertEquals(Decision.DERIVED, insideDecision);
        assertEquals(Decision.NO_MATCH, outsideDecision);
    }

    @Test
    void contentOfADerivedFolderIsDerived() throws CoreException {
        // ARRANGE
        IProject project = project("content");
        file(project, "pom.xml", "<project/>");
        file(project, ".derivative", "!*.class");
        IFile classFile = file(project, "target/classes/A.class", "");

        // ACT
        Decision decided = this.rules.decide(classFile);
        Decision evaluated = this.rules.evaluate(classFile);

        // ASSERT
        assertEquals(Decision.KEPT, decided);
        assertEquals(Decision.DERIVED, evaluated);
    }

    @Test
    void ruleFileAboveAModuleAppliesThroughTheModule() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        file(root, ".derivative", "*.gen");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        IFile generated = file(module, "src/a.gen", "");

        // ACT
        Decision decision = this.rules.evaluate(generated);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void anchoredRuleAboveAModuleMatchesTheSamePathThroughBothProjects() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        file(root, ".derivative", "/module/generated/");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        IFolder throughModule = folder(module, "generated");
        IPath generatedPath = IPath.fromPortableString("module/generated");
        IFolder throughRoot = root.getFolder(generatedPath);

        // ACT
        Decision moduleDecision = this.rules.decide(throughModule);
        Decision rootDecision = this.rules.decide(throughRoot);

        // ASSERT
        assertEquals(Decision.DERIVED, moduleDecision);
        assertEquals(Decision.DERIVED, rootDecision);
    }

    @Test
    void openModuleFolderIsDerivedAndCannotBeKept() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        file(root, ".derivative", "!module/");
        IFolder moduleFolder = folder(root, "module");
        nestedProject("module", moduleFolder);

        // ACT
        Decision decision = this.rules.decide(moduleFolder);

        // ASSERT
        assertEquals(Decision.DERIVED, decision);
    }

    @Test
    void moduleFolderIsNotDerivedWhenNestedModulesAreOff() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        nestedProject("module", moduleFolder);
        RuleSources withoutNestedModules = new RuleSources(true, true, false);
        ResourceRules withoutNested = new ResourceRules(new RuleFileCache(), OutputFolders.NONE, () -> withoutNestedModules);

        // ACT
        Decision decision = withoutNested.decide(moduleFolder);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void closedModuleFolderIsNotDerived() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        module.close(null);

        // ACT
        Decision decision = this.rules.decide(moduleFolder);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void moduleIsNotDerivedThroughItself() throws CoreException {
        // ARRANGE
        IProject root = project("root");
        IFolder moduleFolder = folder(root, "module");
        IProject module = nestedProject("module", moduleFolder);
        IFile source = file(module, "src/A.java", "class A {}");

        // ACT
        Decision decision = this.rules.evaluate(source);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void linkedFolderIsNotEvaluated(@TempDir Path linkTarget) throws CoreException {
        // ARRANGE
        IProject project = project("linked");
        file(project, "pom.xml", "<project/>");
        file(project, ".derivative", "*.txt");
        IFolder target = project.getFolder("target");
        IPath linkLocation = IPath.fromPath(linkTarget);
        target.createLink(linkLocation, IResource.NONE, null);
        IFile inside = file(target, "a.txt", "");

        // ACT
        Decision folderDecision = this.rules.decide(target);
        Decision fileDecision = this.rules.evaluate(inside);

        // ASSERT
        assertEquals(Decision.NO_MATCH, folderDecision);
        assertEquals(Decision.NO_MATCH, fileDecision);
    }

    @Test
    void virtualFolderIsNotEvaluated() throws CoreException {
        // ARRANGE
        IProject project = project("virtual");
        file(project, "pom.xml", "<project/>");
        IFolder target = project.getFolder("target");
        target.create(IResource.VIRTUAL, true, null);

        // ACT
        Decision decision = this.rules.decide(target);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void projectIsNotEvaluated() throws CoreException {
        // ARRANGE
        IProject project = project("target");
        file(project, "pom.xml", "<project/>");

        // ACT
        Decision decision = this.rules.decide(project);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    @Test
    void classpathOutputFoldersAreDerived() throws CoreException {
        // ARRANGE
        IProject project = project("java");
        file(project, ".classpath", """
            <?xml version="1.0" encoding="UTF-8"?>
            <classpath>
            	<classpathentry kind="src" path="src" output="generated-classes"/>
            	<classpathentry kind="output" path="classes"/>
            </classpath>
            """);
        addJavaNature(project);
        IFolder defaultOutput = folder(project, "classes");
        IFolder sourceOutput = folder(project, "generated-classes");
        IFolder source = folder(project, "src");
        ResourceRules withJdt = new ResourceRules(new RuleFileCache(), ClasspathOutputs.create(), () -> RuleSources.ALL);

        // ACT
        Decision defaultDecision = withJdt.decide(defaultOutput);
        Decision sourceOutputDecision = withJdt.decide(sourceOutput);
        Decision sourceDecision = withJdt.decide(source);
        Decision withoutJdt = this.rules.decide(defaultOutput);

        // ASSERT
        assertEquals(Decision.DERIVED, defaultDecision);
        assertEquals(Decision.DERIVED, sourceOutputDecision);
        assertEquals(Decision.NO_MATCH, sourceDecision);
        assertEquals(Decision.NO_MATCH, withoutJdt);
    }

    @Test
    void outputFolderEqualToTheProjectRootIsIgnored() throws CoreException {
        // ARRANGE
        IProject project = project("flat");
        file(project, ".classpath", """
            <?xml version="1.0" encoding="UTF-8"?>
            <classpath>
            	<classpathentry kind="src" path=""/>
            	<classpathentry kind="output" path=""/>
            </classpath>
            """);
        addJavaNature(project);
        IFile source = file(project, "A.java", "class A {}");
        ResourceRules withJdt = new ResourceRules(new RuleFileCache(), ClasspathOutputs.create(), () -> RuleSources.ALL);

        // ACT
        Decision decision = withJdt.evaluate(source);

        // ASSERT
        assertEquals(Decision.NO_MATCH, decision);
    }

    private static void addJavaNature(IProject project) throws CoreException {
        IProjectDescription description = project.getDescription();
        String[] natures = { JavaCore.NATURE_ID };
        description.setNatureIds(natures);
        project.setDescription(description, null);
    }
}
