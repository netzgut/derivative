package net.netzgut.eclipse.derivative.internal.ui;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jface.text.ITextSelection;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.ISelectionProvider;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.IPartListener2;
import org.eclipse.ui.IWindowListener;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.texteditor.ITextEditor;

import net.netzgut.eclipse.derivative.internal.core.NestedProjects;
import net.netzgut.eclipse.derivative.internal.core.Settings;

/// Reopens a module file in its module when it opens through an outer project.
///
/// An editor that is dirty, or that existed when the redirect was installed, is never redirected.
/// Eclipse 4 reports a restored editor as opened only when its tab is first shown, so those are
/// recorded up front.
public final class EditorRedirect implements IWindowListener, IPartListener2 {

    private static EditorRedirect installed;

    /// The editors that existed when the redirect was installed, or when their window opened.
    private final Set<IWorkbenchPartReference> existing = Collections.newSetFromMap(new WeakHashMap<>());

    private EditorRedirect() {
    }

    /// Listens on every workbench window, including those opened later. Must run on the UI thread.
    /// Does nothing when already installed.
    public static void install() {
        if (installed != null) {
            return;
        }

        installed = new EditorRedirect();
        IWorkbench workbench = PlatformUI.getWorkbench();
        workbench.addWindowListener(installed);
        for (IWorkbenchWindow window : workbench.getWorkbenchWindows()) {
            installed.listenTo(window);
        }
    }

    @Override
    public void windowOpened(IWorkbenchWindow window) {
        listenTo(window);
    }

    @Override
    public void windowClosed(IWorkbenchWindow window) {
        window.getPartService().removePartListener(this);
    }

    @Override
    public void windowActivated(IWorkbenchWindow window) {
        // Only opened and closed windows matter
    }

    @Override
    public void windowDeactivated(IWorkbenchWindow window) {
        // Only opened and closed windows matter
    }

    @Override
    public void partOpened(IWorkbenchPartReference reference) {
        if (!(reference instanceof IEditorReference editorReference) || this.existing.contains(reference)) {
            return;
        }

        if (!Settings.redirectsEditors()) {
            return;
        }

        IEditorPart editor = editorReference.getEditor(false);
        if (editor == null || editor.isDirty()) {
            return;
        }

        IEditorInput input = editor.getEditorInput();
        if (!(input instanceof IFileEditorInput fileInput)) {
            return;
        }

        IFile file = fileInput.getFile();
        IFile innermost = NestedProjects.innermostFile(file);
        if (innermost.equals(file)) {
            return;
        }

        // Closing an editor while it is being opened is not safe
        Display display = Display.getCurrent();
        display.asyncExec(() -> redirect(editorReference, editor, innermost));
    }

    private void listenTo(IWorkbenchWindow window) {
        window.getPartService().addPartListener(this);
        for (IWorkbenchPage page : window.getPages()) {
            for (IEditorReference reference : page.getEditorReferences()) {
                this.existing.add(reference);
            }
        }
    }

    /// Closes `editor` and opens `target` with the same editor and the same text selection. The
    /// selection is read now, because whoever opened the editor may have set it after opening.
    private static void redirect(IEditorReference reference, IEditorPart editor, IFile target) {
        IWorkbenchPage page = editor.getSite().getPage();
        if (editor.isDirty() || !isOpen(page, editor)) {
            return;
        }

        ITextSelection selection = textSelection(editor);
        String editorId = reference.getId();
        page.closeEditor(editor, false);
        try {
            IEditorPart reopened = IDE.openEditor(page, target, editorId, true);
            ITextEditor textEditor = Adapters.adapt(reopened, ITextEditor.class);
            if (selection != null && textEditor != null) {
                textEditor.selectAndReveal(selection.getOffset(), selection.getLength());
            }
        }
        catch (PartInitException e) {
            IPath targetPath = target.getFullPath();
            ILog.of(EditorRedirect.class).error("Reopening " + targetPath + " in its module failed", e);
        }
    }

    private static boolean isOpen(IWorkbenchPage page, IEditorPart editor) {
        for (IEditorReference reference : page.getEditorReferences()) {
            if (reference.getEditor(false) == editor) {
                return true;
            }
        }

        return false;
    }

    /// The text selection of `editor`, or `null` if it is no text editor.
    private static ITextSelection textSelection(IEditorPart editor) {
        ITextEditor textEditor = Adapters.adapt(editor, ITextEditor.class);
        if (textEditor == null) {
            return null;
        }

        ISelectionProvider selectionProvider = textEditor.getSelectionProvider();
        ISelection selection = selectionProvider.getSelection();
        if (selection instanceof ITextSelection textSelection) {
            return textSelection;
        }

        return null;
    }
}
