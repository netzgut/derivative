package net.netzgut.eclipse.derivative.internal.ui;

import java.io.IOException;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.ILog;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.ui.IWorkbenchPropertyPage;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.core.Settings;

/// Project > Properties > Derivative: the project switch.
///
/// It is stored in the project's `.settings` folder, so a team can share it in version control. The
/// engine sees the change to that file and rescans the project.
public class ProjectPropertyPage extends FieldEditorPreferencePage implements IWorkbenchPropertyPage {

    private IAdaptable            element;
    private ScopedPreferenceStore store;

    public ProjectPropertyPage() {
        super(GRID);
        setDescription("Stored in .settings/" + Settings.PROJECT_PREFERENCES_FILE
                       + ". The switches in Preferences > Derivative apply as well.");
    }

    @Override
    public IAdaptable getElement() {
        return this.element;
    }

    @Override
    public void setElement(IAdaptable element) {
        this.element = element;
        IProject project = Adapters.adapt(element, IProject.class);
        ProjectScope scope = new ProjectScope(project);
        this.store = new ScopedPreferenceStore(scope, Activator.PLUGIN_ID);
        setPreferenceStore(this.store);
    }

    @Override
    protected void createFieldEditors() {
        Composite parent = getFieldEditorParent();
        addField(new BooleanFieldEditor(Settings.ENABLED,
                                        "&Mark build folders, .derivative matches and nested modules as derived",
                                        parent));
    }

    @Override
    public boolean performOk() {
        boolean ok = super.performOk();
        if (!ok || !this.store.needsSaving()) {
            return ok;
        }

        try {
            // A property dialog does not save the stores of its pages
            this.store.save();
        }
        catch (IOException e) {
            ILog.of(ProjectPropertyPage.class).error("Saving the project settings failed", e);
        }

        return ok;
    }
}
