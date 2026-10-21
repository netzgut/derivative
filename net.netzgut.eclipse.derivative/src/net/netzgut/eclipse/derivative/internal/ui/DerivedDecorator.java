package net.netzgut.eclipse.derivative.internal.ui;

import java.util.Set;

import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.jface.preference.JFacePreferences;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.util.IPropertyChangeListener;
import org.eclipse.jface.util.PropertyChangeEvent;
import org.eclipse.jface.viewers.BaseLabelProvider;
import org.eclipse.jface.viewers.IBaseLabelProvider;
import org.eclipse.jface.viewers.IDecoration;
import org.eclipse.jface.viewers.ILightweightLabelDecorator;
import org.eclipse.jface.viewers.LabelProviderChangedEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IDecoratorManager;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;

import net.netzgut.eclipse.derivative.internal.Activator;

/// Shows derived resources in parentheses and in the theme's qualifier color. It only reads
/// `isDerived()`.
///
/// General > Appearance > Label Decorations switches it off.
public final class DerivedDecorator extends BaseLabelProvider implements ILightweightLabelDecorator {

    /// The decorator's id in `plugin.xml`.
    public static final String ID = Activator.PLUGIN_ID + ".decorator";

    private static final String OPENING = "(";
    private static final String CLOSING = ")";

    private final IPropertyChangeListener colorListener = this::colorChanged;

    /// The qualifier color, read on the UI thread, or `null` until the next label needs it.
    private volatile Color qualifierColor;

    public DerivedDecorator() {
        ColorRegistry colors = JFaceResources.getColorRegistry();
        colors.addListener(this.colorListener);
    }

    @Override
    public void decorate(Object element, IDecoration decoration) {
        IResource resource = Adapters.adapt(element, IResource.class);
        if (resource == null || !resource.isDerived()) {
            return;
        }

        decoration.addPrefix(OPENING);
        decoration.addSuffix(CLOSING);
        Color color = qualifierColor();
        decoration.setForegroundColor(color);
    }

    @Override
    public void dispose() {
        ColorRegistry colors = JFaceResources.getColorRegistry();
        colors.removeListener(this.colorListener);
        super.dispose();
    }

    /// Lightweight decorators run in a background thread, and the color registry belongs to the
    /// display.
    private Color qualifierColor() {
        Color color = this.qualifierColor;
        if (color != null) {
            return color;
        }

        Display display = Display.getDefault();
        display.syncExec(() -> {
            ColorRegistry colors = JFaceResources.getColorRegistry();
            this.qualifierColor = colors.get(JFacePreferences.QUALIFIER_COLOR);
        });
        return this.qualifierColor;
    }

    private void colorChanged(PropertyChangeEvent event) {
        String property = event.getProperty();
        if (JFacePreferences.QUALIFIER_COLOR.equals(property)) {
            this.qualifierColor = null;
        }
    }

    /// Redraws the labels of `changed`, if the decorator is enabled. Safe to call from any thread.
    public static void refresh(Set<IResource> changed) {
        if (changed.isEmpty() || !PlatformUI.isWorkbenchRunning()) {
            return;
        }

        IWorkbench workbench = PlatformUI.getWorkbench();
        Display display = workbench.getDisplay();
        Object[] elements = changed.toArray();
        display.asyncExec(() -> {
            IDecoratorManager decorators = workbench.getDecoratorManager();
            IBaseLabelProvider provider = decorators.getBaseLabelProvider(ID);
            if (provider instanceof DerivedDecorator decorator) {
                decorator.labelsChanged(elements);
            }
        });
    }

    private void labelsChanged(Object[] elements) {
        LabelProviderChangedEvent event = new LabelProviderChangedEvent(this, elements);
        fireLabelProviderChanged(event);
    }
}
