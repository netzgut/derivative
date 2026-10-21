package net.netzgut.eclipse.derivative.internal.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.jface.preference.JFacePreferences;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.viewers.IDecoration;
import org.eclipse.jface.viewers.IDecorationContext;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.widgets.Display;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DerivedDecoratorTest {

    private final DerivedDecorator decorator = new DerivedDecorator();

    private IProject project;

    @BeforeEach
    void createProject() throws CoreException {
        IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();
        this.project = root.getProject("decorated");
        this.project.create(null);
        this.project.open(null);
    }

    @AfterEach
    void deleteProject() throws CoreException {
        this.decorator.dispose();
        this.project.delete(true, true, null);
    }

    @Test
    void derivedResourceGetsParenthesesAndTheQualifierColor() throws CoreException {
        // ARRANGE
        IFolder folder = this.project.getFolder("generated");
        folder.create(true, true, null);
        folder.setDerived(true, null);
        RecordingDecoration decoration = new RecordingDecoration();

        // ACT
        this.decorator.decorate(folder, decoration);

        // ASSERT
        Color expected = qualifierColor();
        assertEquals("(", decoration.prefix);
        assertEquals(")", decoration.suffix);
        assertNotNull(decoration.foreground);
        assertEquals(expected, decoration.foreground);
    }

    @Test
    void otherResourceKeepsItsColor() throws CoreException {
        // ARRANGE
        IFolder folder = this.project.getFolder("src");
        folder.create(true, true, null);
        RecordingDecoration decoration = new RecordingDecoration();

        // ACT
        this.decorator.decorate(folder, decoration);

        // ASSERT
        assertNull(decoration.prefix);
        assertNull(decoration.suffix);
        assertNull(decoration.foreground);
    }

    private static Color qualifierColor() {
        Color[] color = new Color[1];
        Display display = Display.getDefault();
        display.syncExec(() -> {
            ColorRegistry colors = JFaceResources.getColorRegistry();
            color[0] = colors.get(JFacePreferences.QUALIFIER_COLOR);
        });
        return color[0];
    }

    /// Records the prefix, the suffix and the foreground color, and ignores everything else.
    private static final class RecordingDecoration implements IDecoration {

        private String prefix;
        private String suffix;
        private Color  foreground;

        @Override
        public void setForegroundColor(Color color) {
            this.foreground = color;
        }

        @Override
        public void addPrefix(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public void addSuffix(String suffix) {
            this.suffix = suffix;
        }

        @Override
        public void addOverlay(ImageDescriptor overlay) {
            // Not used by the decorator
        }

        @Override
        public void addOverlay(ImageDescriptor overlay, int quadrant) {
            // Not used by the decorator
        }

        @Override
        public void setBackgroundColor(Color color) {
            // Not used by the decorator
        }

        @Override
        public void setFont(Font font) {
            // Not used by the decorator
        }

        @Override
        public IDecorationContext getDecorationContext() {
            return null;
        }
    }
}
