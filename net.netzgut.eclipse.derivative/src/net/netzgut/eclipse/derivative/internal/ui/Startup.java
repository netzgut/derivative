package net.netzgut.eclipse.derivative.internal.ui;

import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IStartup;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.core.Engine;

/// Starts the [Engine] once the workbench is up, so the initial scan does not delay the startup.
/// The decorator redraws what the engine changes. The [EditorRedirect] is installed after the
/// restored editors, so it never redirects them.
public final class Startup implements IStartup {

    @Override
    public void earlyStartup() {
        Engine engine = Activator.engine();
        engine.addFlagListener(DerivedDecorator::refresh);
        engine.start();

        IWorkbench workbench = PlatformUI.getWorkbench();
        Display display = workbench.getDisplay();
        display.asyncExec(EditorRedirect::install);
    }
}
