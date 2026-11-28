package local.bbsgeoimporter;

import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Path;

/** Stable-enough identity and diagnostics for paths from loader-owned virtual file systems. */
final class PathIdentity {
    private PathIdentity() {}

    static URI uri(Path path) {
        try { return path.toUri(); }
        catch (RuntimeException ignored) { return null; }
    }

    static String key(Path path) {
        Path normalized;
        try { normalized = path.toAbsolutePath().normalize(); }
        catch (RuntimeException ignored) { normalized = path.normalize(); }
        URI uri = uri(normalized);
        if (uri != null) return uri.toString();

        FileSystem fs = normalized.getFileSystem();
        String scheme;
        try { scheme = fs.provider().getScheme(); }
        catch (RuntimeException ignored) { scheme = "unknown"; }
        return "path:" + scheme + ":" + fs.getClass().getName() + ":" + fs + ":" + normalized;
    }

    /** Only default-filesystem paths can be reopened portably from a persisted file URI. */
    static String portableFileUri(Path path) {
        if (path.getFileSystem() != FileSystems.getDefault()) return null;
        URI uri = uri(path);
        return uri != null && "file".equalsIgnoreCase(uri.getScheme()) ? uri.toString() : null;
    }
}
