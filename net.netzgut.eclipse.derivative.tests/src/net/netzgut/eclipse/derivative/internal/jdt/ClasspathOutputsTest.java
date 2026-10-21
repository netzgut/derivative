package net.netzgut.eclipse.derivative.internal.jdt;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jdt.core.JavaCore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.core.OutputFolders;
import net.netzgut.eclipse.derivative.internal.core.TestProjects;

class ClasspathOutputsTest {

    private final OutputFolders outputs = ClasspathOutputs.create();

    @AfterEach
    void deleteProjects() throws CoreException {
        TestProjects.deleteAll();
    }

    @Test
    void sharedOutputFolderIsListedOnce() throws CoreException {
        // ARRANGE
        IProject project = project("java");
        file(project, ".classpath", """
            <?xml version="1.0" encoding="UTF-8"?>
            <classpath>
            	<classpathentry kind="src" path="src" output="classes"/>
            	<classpathentry kind="output" path="classes"/>
            </classpath>
            """);
        addJavaNature(project);

        // ACT
        List<IPath> folders = this.outputs.of(project);

        // ASSERT
        IPath defaultOutput = IPath.fromPortableString("classes");
        assertEquals(List.of(defaultOutput), folders);
    }

    @Test
    void projectWithoutJavaNatureHasNoOutputFolders() throws CoreException {
        // ARRANGE
        IProject project = project("plain");
        file(project, ".classpath", """
            <?xml version="1.0" encoding="UTF-8"?>
            <classpath>
            	<classpathentry kind="output" path="classes"/>
            </classpath>
            """);

        // ACT
        List<IPath> folders = this.outputs.of(project);

        // ASSERT
        assertEquals(List.of(), folders);
    }

    private static void addJavaNature(IProject project) throws CoreException {
        IProjectDescription description = project.getDescription();
        String[] natures = { JavaCore.NATURE_ID };
        description.setNatureIds(natures);
        project.setDescription(description, null);
    }
}
