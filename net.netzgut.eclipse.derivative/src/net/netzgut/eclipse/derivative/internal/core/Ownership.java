package net.netzgut.eclipse.derivative.internal.core;

import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.QualifiedName;

import net.netzgut.eclipse.derivative.internal.Activator;

/// Which derived flags the plugin set, recorded in a persistent property on the resource.
///
/// A flag the plugin did not set is never cleared, unless a `!` rule matches.
public final class Ownership {

    /// The persistent property that marks a flag as the plugin's.
    public static final QualifiedName OWNED = new QualifiedName(Activator.PLUGIN_ID, "owned");

    private static final String OWNED_VALUE = "true";

    private Ownership() {
    }

    /// Whether the plugin set `resource`'s derived flag. A resource that does not exist is not owned.
    public static boolean isOwned(IResource resource) {
        if (!resource.exists()) {
            return false;
        }

        try {
            String value = resource.getPersistentProperty(OWNED);
            return value != null;
        }
        catch (CoreException e) {
            // A resource whose properties cannot be read counts as not owned, so nothing clears its flag
            return false;
        }
    }

    /// Records that the plugin set `resource`'s derived flag.
    public static void own(IResource resource) throws CoreException {
        resource.setPersistentProperty(OWNED, OWNED_VALUE);
    }

    /// Removes the record that the plugin set `resource`'s derived flag.
    public static void disown(IResource resource) throws CoreException {
        resource.setPersistentProperty(OWNED, null);
    }
}
