package net.netzgut.eclipse.derivative.internal.ui;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.core.Settings;

/// Preferences > Derivative: the workspace switches.
///
/// The engine listens to the preference node, so a change rescans every open project.
public class WorkspacePreferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

    public WorkspacePreferencePage() {
        super(GRID);
        setDescription("Derived resources drop out of Open Resource and File Search. "
                       + "A project can switch all of this off in its properties.");
    }

    @Override
    public void init(IWorkbench workbench) {
        // Writes go to the instance scope, defaults come from Settings.Initializer
        setPreferenceStore(new ScopedPreferenceStore(InstanceScope.INSTANCE, Activator.PLUGIN_ID));
    }

    @Override
    protected void createFieldEditors() {
        Composite parent = getFieldEditorParent();
        addField(new BooleanFieldEditor(Settings.MARK_BUILD_FOLDERS,
                                        "Mark &build folders as derived",
                                        parent));
        hint(parent, "target/, build/, .gradle/, node_modules/ and out/ beside their build file, "
                     + "and the .classpath output folders.");
        addField(new BooleanFieldEditor(Settings.APPLY_RULE_FILES,
                                        "Apply .&derivative rule files",
                                        parent));
        addField(new BooleanFieldEditor(Settings.MARK_NESTED_MODULES,
                                        "Mark &nested module folders as derived in their outer project",
                                        parent));
        addField(new BooleanFieldEditor(Settings.REDIRECT_EDITORS,
                                        "&Reopen a module file in its module when it opens through an outer project",
                                        parent));
    }

    private void hint(Composite parent, String text) {
        Label label = new Label(parent, SWT.WRAP);
        label.setText(text);
        GridDataFactory.fillDefaults().span(2, 1).grab(true, false).hint(convertWidthInCharsToPixels(60), SWT.DEFAULT)
                       .indent(convertWidthInCharsToPixels(3), 0).applyTo(label);
    }
}
