package net.netzgut.eclipse.derivative.internal.rules;

import java.util.ArrayList;
import java.util.List;

/// Relative paths as the rules see them: `/` between segments, no leading or trailing slash, and
/// the empty string for the folder they are relative to.
public final class RelativePaths {

    private RelativePaths() {
    }

    /// The folder that holds `path`, the empty string for a path with one segment.
    public static String parentOf(String path) {
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0) {
            return "";
        }

        return path.substring(0, lastSlash);
    }

    /// The last segment of `path`, the whole path if it has one segment.
    public static String lastSegment(String path) {
        int lastSlash = path.lastIndexOf('/');
        return path.substring(lastSlash + 1);
    }

    /// `child` below `parent`. Either may be empty.
    public static String join(String parent, String child) {
        if (parent.isEmpty()) {
            return child;
        }

        if (child.isEmpty()) {
            return parent;
        }

        return parent + "/" + child;
    }

    /// `path` relative to `base`, or `null` when `path` is not strictly below `base`. An empty
    /// `base` returns `path` itself.
    public static String relativeTo(String base, String path) {
        if (base.isEmpty()) {
            return path;
        }

        boolean below = path.length() > base.length() + 1 && path.startsWith(base) && path.charAt(base.length()) == '/';
        if (!below) {
            return null;
        }

        return path.substring(base.length() + 1);
    }

    /// The empty string, the folders above `folderPath`, and `folderPath` itself, from the outside in.
    public static List<String> fromTheRootDown(String folderPath) {
        List<String> folders = new ArrayList<>();
        folders.add("");
        if (folderPath.isEmpty()) {
            return folders;
        }

        int slash = folderPath.indexOf('/');
        while (slash >= 0) {
            String ancestor = folderPath.substring(0, slash);
            folders.add(ancestor);
            slash = folderPath.indexOf('/', slash + 1);
        }

        folders.add(folderPath);
        return folders;
    }
}
