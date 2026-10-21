package net.netzgut.eclipse.derivative.internal.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferenceDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.eclipse.ui.preferences.ScopedPreferenceStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.core.Settings;

/// Opens the preference page and the property page in their dialogs, as the user does.
class PagesTest {

    private static final String PREFERENCE_PAGE = Activator.PLUGIN_ID + ".preferences";
    private static final String PROPERTY_PAGE   = Activator.PLUGIN_ID + ".properties";

    private IProject project;

    @BeforeEach
    void createProject() throws CoreException {
        IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();
        this.project = root.getProject("paged");
        this.project.create(null);
        this.project.open(null);
    }

    @AfterEach
    void deleteProject() throws CoreException {
        this.project.delete(true, true, null);
    }

    @Test
    void preferencePageOpens() {
        // ARRANGE
        String[] shownPages = { PREFERENCE_PAGE };

        // ACT
        Object page = inDialog(() -> PreferencesUtil.createPreferenceDialogOn(null, PREFERENCE_PAGE, shownPages, null));

        // ASSERT
        assertInstanceOf(WorkspacePreferencePage.class, page);
    }

    @Test
    void propertyPageOpensOnAProjectAndWritesItsSettings() throws Exception {
        // ARRANGE
        String[] shownPages = { PROPERTY_PAGE };

        // ACT
        Object page = inDialog(() -> PreferencesUtil.createPropertyDialogOn(null, this.project, PROPERTY_PAGE, shownPages, null));
        ProjectPropertyPage propertyPage = assertInstanceOf(ProjectPropertyPage.class, page);
        IPreferenceStore pageStore = propertyPage.getPreferenceStore();
        ScopedPreferenceStore store = assertInstanceOf(ScopedPreferenceStore.class, pageStore);
        store.setValue(Settings.ENABLED, false);
        store.save();

        // ASSERT
        boolean enabled = Settings.isEnabled(this.project);
        assertFalse(enabled);
    }

    /// Opens the dialog on the UI thread, and returns its selected page after closing it again.
    private static Object inDialog(Supplier<PreferenceDialog> factory) {
        AtomicReference<Object> page = new AtomicReference<>();
        Display display = Display.getDefault();
        display.syncExec(() -> {
            PreferenceDialog dialog = factory.get();
            dialog.setBlockOnOpen(false);
            dialog.open();
            Object selectedPage = dialog.getSelectedPage();
            page.set(selectedPage);
            dialog.close();
        });
        return page.get();
    }
}
