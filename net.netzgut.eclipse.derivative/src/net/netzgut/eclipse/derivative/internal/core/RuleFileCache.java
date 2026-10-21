package net.netzgut.eclipse.derivative.internal.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.CoreException;

import net.netzgut.eclipse.derivative.internal.rules.RuleFile;
import net.netzgut.eclipse.derivative.internal.rules.RuleParser;

/// Parsed `.derivative` files by [IFile].
///
/// An entry is reread when the file's modification stamp changes, so the cache needs no listener.
public final class RuleFileCache {

    private record Entry(long modificationStamp, //
                         RuleFile file) {
    }

    private final Map<IFile, Entry> entries = new ConcurrentHashMap<>();

    /// The parsed content of `file`, or [RuleFile#EMPTY] if it does not exist or cannot be read.
    /// The content is read as UTF-8, as git reads it.
    public RuleFile get(IFile file) {
        if (!file.exists()) {
            this.entries.remove(file);
            return RuleFile.EMPTY;
        }

        long modificationStamp = file.getModificationStamp();
        Entry cached = this.entries.get(file);
        if (cached != null && cached.modificationStamp() == modificationStamp) {
            return cached.file();
        }

        RuleFile parsed = read(file);
        Entry entry = new Entry(modificationStamp, parsed);
        this.entries.put(file, entry);
        return parsed;
    }

    private static RuleFile read(IFile file) {
        try (InputStream contents = file.getContents(true)) {
            byte[] bytes = contents.readAllBytes();
            String content = new String(bytes, StandardCharsets.UTF_8);
            return RuleParser.parse(content);
        }
        catch (CoreException | IOException e) {
            // An unreadable rule file has no rules, until its next change
            return RuleFile.EMPTY;
        }
    }
}
