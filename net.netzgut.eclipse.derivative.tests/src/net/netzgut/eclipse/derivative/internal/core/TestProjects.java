package net.netzgut.eclipse.derivative.internal.core;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.jobs.IJobManager;
import org.eclipse.core.runtime.jobs.Job;

/// Builds project layouts in the test workspace and removes them again.
public final class TestProjects {

    private TestProjects() {
    }

    /// An open project at the default location.
    public static IProject project(String name) throws CoreException {
        IProject project = workspace().getRoot().getProject(name);
        project.create(null);
        project.open(null);
        return project;
    }

    /// An open project whose location is `folder`, which lies inside another project.
    public static IProject nestedProject(String name, IFolder folder) throws CoreException {
        IWorkspace workspace = workspace();
        IProjectDescription description = workspace.newProjectDescription(name);
        IPath location = folder.getLocation();
        description.setLocation(location);
        IProject project = workspace.getRoot().getProject(name);
        project.create(description, null);
        project.open(null);
        return project;
    }

    /// A file with `content` at `path` below `container`, creating the folders on the way.
    public static IFile file(IContainer container, String path, String content) throws CoreException {
        IPath filePath = IPath.fromPortableString(path);
        IFile file = container.getFile(filePath);
        IContainer parent = file.getParent();
        createFolders(parent);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        InputStream source = new ByteArrayInputStream(bytes);
        if (file.exists()) {
            file.setContents(source, IResource.FORCE, null);
        }
        else {
            file.create(source, IResource.FORCE, null);
        }

        return file;
    }

    /// A folder at `path` below `container`, creating the folders on the way.
    public static IFolder folder(IContainer container, String path) throws CoreException {
        IPath folderPath = IPath.fromPortableString(path);
        IFolder folder = container.getFolder(folderPath);
        createFolders(folder);
        return folder;
    }

    /// Deletes every project with its content, innermost first.
    public static void deleteAll() throws CoreException {
        IProject[] projects = workspace().getRoot().getProjects();
        List<IProject> innermostFirst = new ArrayList<>(List.of(projects));
        Comparator<IProject> byDepth = Comparator.comparingInt(TestProjects::locationDepth);
        innermostFirst.sort(byDepth.reversed());
        for (IProject project : innermostFirst) {
            project.delete(true, true, null);
        }
    }

    /// Waits until the engine's job has run and has not been scheduled again.
    public static void waitForJob() throws InterruptedException {
        IJobManager jobManager = Job.getJobManager();
        do {
            jobManager.join(Engine.JOB_FAMILY, null);
        }
        while (jobManager.find(Engine.JOB_FAMILY).length > 0);
    }

    private static void createFolders(IContainer container) throws CoreException {
        if (container.exists() || !(container instanceof IFolder folder)) {
            return;
        }

        IContainer parent = folder.getParent();
        createFolders(parent);
        folder.create(true, true, null);
    }

    private static int locationDepth(IProject project) {
        IPath location = project.getLocation();
        if (location == null) {
            return 0;
        }

        return location.segmentCount();
    }

    private static IWorkspace workspace() {
        return ResourcesPlugin.getWorkspace();
    }
}
