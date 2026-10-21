package net.netzgut.eclipse.derivative.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.eclipse.core.runtime.Platform;
import org.junit.jupiter.api.Test;
import org.osgi.framework.Bundle;

import net.netzgut.eclipse.derivative.internal.core.OutputFolders;
import net.netzgut.eclipse.derivative.internal.jdt.ClasspathOutputs;

class ActivatorTest {

    @Test
    void bundleStartsInTheWorkbench() throws Exception {
        // ARRANGE
        Bundle bundle = Platform.getBundle(Activator.PLUGIN_ID);

        // ACT
        bundle.start(Bundle.START_TRANSIENT);
        int state = bundle.getState();

        // ASSERT
        assertEquals(Bundle.ACTIVE, state);
    }

    @Test
    void bindsClasspathOutputsWhenJdtResolves() throws Exception {
        // ARRANGE
        Bundle bundle = Platform.getBundle(Activator.PLUGIN_ID);
        bundle.start(Bundle.START_TRANSIENT);

        // ACT
        OutputFolders outputFolders = Activator.outputFolders();

        // ASSERT
        assertInstanceOf(ClasspathOutputs.class, outputFolders);
    }
}
