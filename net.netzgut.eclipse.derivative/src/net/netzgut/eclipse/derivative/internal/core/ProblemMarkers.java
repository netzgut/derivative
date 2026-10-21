package net.netzgut.eclipse.derivative.internal.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;

import net.netzgut.eclipse.derivative.internal.Activator;
import net.netzgut.eclipse.derivative.internal.rules.ParseWarning;

/// Warning markers on the lines of a `.derivative` that can never match.
final class ProblemMarkers {

    /// The marker type, declared in `plugin.xml` as a subtype of `problemmarker` and `textmarker`.
    static final String TYPE = Activator.PLUGIN_ID + ".problem";

    private ProblemMarkers() {
    }

    /// Makes `file`'s markers match `warnings`. Writes nothing when they already match, so a rescan
    /// causes no marker delta.
    static void update(IFile file, List<ParseWarning> warnings) throws CoreException {
        IMarker[] markers = file.findMarkers(TYPE, false, IResource.DEPTH_ZERO);
        Set<ParseWarning> marked = new HashSet<>();
        for (IMarker marker : markers) {
            int line = marker.getAttribute(IMarker.LINE_NUMBER, -1);
            String message = marker.getAttribute(IMarker.MESSAGE, "");
            ParseWarning warning = new ParseWarning(line, message);
            marked.add(warning);
        }

        Set<ParseWarning> wanted = new HashSet<>(warnings);
        if (markers.length == warnings.size() && marked.equals(wanted)) {
            return;
        }

        clear(file);
        for (ParseWarning warning : warnings) {
            IMarker marker = file.createMarker(TYPE);
            marker.setAttribute(IMarker.LINE_NUMBER, warning.line());
            marker.setAttribute(IMarker.MESSAGE, warning.message());
            marker.setAttribute(IMarker.SEVERITY, IMarker.SEVERITY_WARNING);
        }
    }

    /// Removes `file`'s markers.
    static void clear(IFile file) throws CoreException {
        file.deleteMarkers(TYPE, false, IResource.DEPTH_ZERO);
    }
}
