package net.netzgut.eclipse.derivative.internal.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.content.IContentType;
import org.eclipse.core.runtime.content.IContentTypeManager;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jface.viewers.IBaseLabelProvider;
import org.eclipse.ui.IDecoratorManager;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.core.Settings;

/// The extensions in `plugin.xml` are found and wired to the right classes.
class ExtensionsTest {

    @Test
    void ruleFileHasItsOwnTextContentType() {
        // ARRANGE
        IContentTypeManager contentTypes = Platform.getContentTypeManager();
        IContentType text = contentTypes.getContentType(IContentTypeManager.CT_TEXT);

        // ACT
        IContentType contentType = contentTypes.findContentTypeFor(".derivative");

        // ASSERT
        assertNotNull(contentType);
        assertEquals(Activator.PLUGIN_ID + ".rules", contentType.getId());
        assertTrue(contentType.isKindOf(text));
    }

    @ParameterizedTest
    @ValueSource(strings = { Settings.ENABLED,
                             Settings.MARK_BUILD_FOLDERS,
                             Settings.APPLY_RULE_FILES,
                             Settings.MARK_NESTED_MODULES,
                             Settings.REDIRECT_EDITORS })
    void switchesDefaultToOn(String key) {
        // ARRANGE
        IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(Activator.PLUGIN_ID);

        // ACT
        boolean value = defaults.getBoolean(key, false);

        // ASSERT
        assertTrue(value);
    }

    @Test
    void decoratorIsEnabledByDefault() {
        // ARRANGE
        IWorkbench workbench = PlatformUI.getWorkbench();
        IDecoratorManager decorators = workbench.getDecoratorManager();

        // ACT
        IBaseLabelProvider provider = decorators.getBaseLabelProvider(DerivedDecorator.ID);

        // ASSERT
        assertInstanceOf(DerivedDecorator.class, provider);
    }
}
