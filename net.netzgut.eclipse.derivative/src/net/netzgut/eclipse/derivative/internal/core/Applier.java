package net.netzgut.eclipse.derivative.internal.core;

import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;

import net.netzgut.eclipse.derivative.internal.rules.Decision;

/// Turns a [Decision] into at most one change of a resource's derived flag and its ownership.
///
/// | Decision   | Resource                   | Write                                |
/// | ---------- | -------------------------- | ------------------------------------ |
/// | `DERIVED`  | not derived                | set derived, record ownership        |
/// | `DERIVED`  | derived                    | none                                 |
/// | `KEPT`     | derived or owned           | clear derived and ownership          |
/// | `NO_MATCH` | owned                      | clear derived and ownership          |
/// | `NO_MATCH` | not owned                  | none                                 |
final class Applier {

    private Applier() {
    }

    /// Applies `decision` to `resource`. Returns whether anything was written.
    static boolean apply(IResource resource, Decision decision) throws CoreException {
        boolean derived = resource.isDerived();
        switch (decision) {
            case DERIVED:
                if (derived) {
                    return false;
                }

                resource.setDerived(true, null);
                Ownership.own(resource);
                return true;
            case KEPT:
                if (!derived && !Ownership.isOwned(resource)) {
                    return false;
                }

                clear(resource);
                return true;
            case NO_MATCH:
                if (!Ownership.isOwned(resource)) {
                    return false;
                }

                clear(resource);
                return true;
            default:
                throw new IllegalArgumentException("Unknown decision " + decision);
        }
    }

    private static void clear(IResource resource) throws CoreException {
        resource.setDerived(false, null);
        Ownership.disown(resource);
    }
}
