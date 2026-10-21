package net.netzgut.eclipse.derivative.internal.ui;

import static net.netzgut.eclipse.derivative.internal.core.TestProjects.file;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.nestedProject;
import static net.netzgut.eclipse.derivative.internal.core.TestProjects.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITextSelection;
import org.eclipse.jface.viewers.ISelectionProvider;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorSite;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.texteditor.IDocumentProvider;
import org.eclipse.ui.texteditor.ITextEditor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.core.Settings;
import net.netzgut.eclipse.derivative.internal.core.TestProjects;

/// Opens real text editors on the UI thread, then lets the redirect's deferred step run.
class EditorRedirectTest {

    private static final String CONTENT        = "class A {}\n";
    private static final String GENERIC_EDITOR = "org.eclipse.ui.genericeditor.GenericEditor";

    private IFile throughRoot;
    private IFile throughModule;

    @BeforeEach
    void createModule() throws Exception {
        IProject root = project("root");
        this.throughRoot = file(root, "module/src/A.txt", CONTENT);
        IFolder moduleFolder = root.getFolder("module");
        IProject module = nestedProject("module", moduleFolder);
        IPath sourcePath = IPath.fromPortableString("src/A.txt");
        this.throughModule = module.getFile(sourcePath);
        onUiThread(EditorRedirect::install);
    }

    @AfterEach
    void closeEditorsAndDeleteProjects() throws Exception {
        onUiThread(() -> page().closeAllEditors(false));
        IEclipsePreferences switches = Settings.workspace();
        switches.remove(Settings.REDIRECT_EDITORS);
        TestProjects.deleteAll();
    }

    @Test
    void moduleFileOpenedThroughTheRootIsReopenedInTheModule() throws Exception {
        // ARRANGE
        AtomicReference<IFile> openedFile = new AtomicReference<>();
        AtomicReference<ITextSelection> selection = new AtomicReference<>();

        // ACT
        onUiThread(() -> {
            ITextEditor editor = openTextEditor(this.throughRoot);
            editor.selectAndReveal(6, 1);
        });
        onUiThread(() -> {
            IEditorPart active = page().getActiveEditor();
            openedFile.set(fileOf(active));
            ITextEditor textEditor = Adapters.adapt(active, ITextEditor.class);
            ISelectionProvider selectionProvider = textEditor.getSelectionProvider();
            selection.set((ITextSelection) selectionProvider.getSelection());
        });

        // ASSERT
        ITextSelection reopenedSelection = selection.get();
        assertEquals(this.throughModule, openedFile.get());
        assertEquals(6, reopenedSelection.getOffset());
        assertEquals(1, reopenedSelection.getLength());
    }

    @Test
    void reopenedEditorIsTheEditorThatWasOpened() throws Exception {
        // ARRANGE
        AtomicReference<IFile> openedFile = new AtomicReference<>();
        AtomicReference<String> editorId = new AtomicReference<>();

        // ACT
        onUiThread(() -> openEditor(this.throughRoot, GENERIC_EDITOR));
        onUiThread(() -> {
            IEditorPart active = page().getActiveEditor();
            openedFile.set(fileOf(active));
            IEditorSite site = active.getEditorSite();
            editorId.set(site.getId());
        });

        // ASSERT
        assertEquals(this.throughModule, openedFile.get());
        assertEquals(GENERIC_EDITOR, editorId.get());
    }

    @Test
    void moduleFileOpenedThroughTheModuleStays() throws Exception {
        // ACT
        onUiThread(() -> openTextEditor(this.throughModule));
        IFile openedFile = activeFile();

        // ASSERT
        assertEquals(this.throughModule, openedFile);
    }

    @Test
    void nothingIsRedirectedWhileTheSwitchIsOff() throws Exception {
        // ARRANGE
        IEclipsePreferences switches = Settings.workspace();
        switches.putBoolean(Settings.REDIRECT_EDITORS, false);

        // ACT
        onUiThread(() -> openTextEditor(this.throughRoot));
        IFile openedFile = activeFile();

        // ASSERT
        assertEquals(this.throughRoot, openedFile);
    }

    @Test
    void editorWithUnsavedChangesIsNotRedirected() throws Exception {
        // ACT
        onUiThread(() -> {
            ITextEditor editor = openTextEditor(this.throughRoot);
            IEditorInput input = editor.getEditorInput();
            IDocumentProvider documentProvider = editor.getDocumentProvider();
            IDocument document = documentProvider.getDocument(input);
            document.set("changed");
        });
        IFile openedFile = activeFile();

        // ASSERT
        assertEquals(this.throughRoot, openedFile);
    }

    private static ITextEditor openTextEditor(IFile file) {
        try {
            IEditorPart editor = IDE.openEditor(page(), file, true);
            return Adapters.adapt(editor, ITextEditor.class);
        }
        catch (PartInitException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void openEditor(IFile file, String editorId) {
        try {
            IDE.openEditor(page(), file, editorId, true);
        }
        catch (PartInitException e) {
            throw new IllegalStateException(e);
        }
    }

    /// The file of the active editor, read after the runnables that were queued before.
    private static IFile activeFile() {
        AtomicReference<IFile> file = new AtomicReference<>();
        onUiThread(() -> {
            IEditorPart active = page().getActiveEditor();
            IFile activeFile = fileOf(active);
            file.set(activeFile);
        });
        return file.get();
    }

    private static IFile fileOf(IEditorPart editor) {
        IEditorInput input = editor.getEditorInput();
        return ((IFileEditorInput) input).getFile();
    }

    private static IWorkbenchPage page() {
        return PlatformUI.getWorkbench().getWorkbenchWindows()[0].getActivePage();
    }

    /// Runs `runnable` on the UI thread. Every runnable that was queued before runs first, so a second
    /// call sees what the redirect deferred in the first.
    private static void onUiThread(Runnable runnable) {
        Display display = Display.getDefault();
        display.syncExec(runnable);
    }
}
