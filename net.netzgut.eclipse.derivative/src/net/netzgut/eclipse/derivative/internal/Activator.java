package net.netzgut.eclipse.derivative.internal;

import java.util.List;

import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import org.osgi.framework.namespace.BundleNamespace;
import org.osgi.framework.wiring.BundleWire;
import org.osgi.framework.wiring.BundleWiring;

import net.netzgut.eclipse.derivative.internal.core.Engine;
import net.netzgut.eclipse.derivative.internal.core.OutputFolders;
import net.netzgut.eclipse.derivative.internal.jdt.ClasspathOutputs;

/// Bundle lifecycle.
public class Activator implements BundleActivator {

    /// The bundle's symbolic name, also the namespace of its preferences and persistent properties.
    public static final String PLUGIN_ID = "net.netzgut.eclipse.derivative";

    private static final String JDT_CORE = "org.eclipse.jdt.core";

    private static volatile OutputFolders outputFolders = OutputFolders.NONE;
    private static volatile Engine        engine;

    @Override
    public void start(BundleContext context) {
        if (isWiredToJdt(context)) {
            outputFolders = ClasspathOutputs.create();
        }

        engine = new Engine(outputFolders);
    }

    @Override
    public void stop(BundleContext context) {
        engine.stop();
        engine = null;
        outputFolders = OutputFolders.NONE;
    }

    /// The plugin's engine. [net.netzgut.eclipse.derivative.internal.ui.Startup] starts it.
    public static Engine engine() {
        return engine;
    }

    /// The `.classpath` output folders when JDT resolves, and [OutputFolders#NONE] otherwise.
    public static OutputFolders outputFolders() {
        return outputFolders;
    }

    /// Whether the optional `Require-Bundle` on JDT resolved for this bundle.
    private static boolean isWiredToJdt(BundleContext context) {
        BundleWiring wiring = context.getBundle().adapt(BundleWiring.class);
        List<BundleWire> wires = wiring.getRequiredWires(BundleNamespace.BUNDLE_NAMESPACE);
        for (BundleWire wire : wires) {
            String symbolicName = wire.getProvider().getSymbolicName();
            if (JDT_CORE.equals(symbolicName)) {
                return true;
            }
        }

        return false;
    }
}
