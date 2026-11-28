package local.bbsgeoimporter;

import com.google.gson.JsonObject;
import java.net.URI;
import java.nio.file.*;
import java.nio.file.WatchEvent;
import java.util.*;

/** Regression coverage for loader paths whose toUri() cannot construct a legal URI. */
public final class PathIdentityAcceptance {
    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory(Path.of("build").toAbsolutePath(), "path-identity-");
        Path root = base.resolve("source");
        ImporterAcceptance.put(root.resolve("assets/example/geo/one.geo.json"), ImporterAcceptance.GEO);

        Path virtualRoot = new UriFailingPath(root);
        var source = new GeoImporter.ModSource("example", "Example", "1", List.of(virtualRoot));
        check(source.containerPath().startsWith("path:file:"), "ModSource retains a root when toUri fails");
        check(SourceFingerprint.archive(virtualRoot) == null, "archive probing tolerates an invalid virtual URI");

        var duplicate = new GeoImporter.ModSource("example", "Example", "1", List.of(new UriFailingPath(root), new UriFailingPath(root)));
        check(LoaderSources.merge(List.of(source, duplicate)).get(0).roots().size() == 1,
                "source merge deduplicates virtual roots without URI conversion");
        var alias = new GeoImporter.ModSource("example_alias", "Alias", "1", List.of(new UriFailingPath(root)));
        check(LoaderSources.physicalViews(List.of(source, alias)).size() == 1,
                "physical view grouping accepts URI-less virtual roots");

        ResourceCatalog catalog = new ResourceCatalog(List.of(new GeoImporter.ModSource("example", "Example", "1", List.of(root))));
        String relative = "assets/example/geo/one.geo.json";
        catalog.entries.get("example").put(relative,
                new ResourceCatalog.Entry("example", relative, new UriFailingPath(root.resolve(relative)), "geo"));
        JsonObject frozen = catalog.freeze();
        JsonObject row = frozen.getAsJsonArray("entries").get(0).getAsJsonObject();
        check(!row.has("file"), "virtual paths are cached by root-relative path, not a nonportable URI");
        var restored = ResourceCatalog.thaw(frozen, List.of(new GeoImporter.ModSource("example", "Example", "1", List.of(root))));
        check(Files.isRegularFile(restored.entries.get("example").get(relative).file()),
                "URI-less catalog entries restore through the freshly mounted source root");

        System.out.println("PATH IDENTITY ACCEPTANCE PASSED: 6 assertions; fixture=" + base);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Path unwrap(Path path) { return path instanceof UriFailingPath p ? p.delegate : path; }

    private static final class UriFailingPath implements Path {
        private final Path delegate;
        private UriFailingPath(Path delegate) { this.delegate = delegate; }
        private static Path wrap(Path path) { return path == null ? null : new UriFailingPath(path); }
        @Override public FileSystem getFileSystem() { return delegate.getFileSystem(); }
        @Override public boolean isAbsolute() { return delegate.isAbsolute(); }
        @Override public Path getRoot() { return wrap(delegate.getRoot()); }
        @Override public Path getFileName() { return wrap(delegate.getFileName()); }
        @Override public Path getParent() { return wrap(delegate.getParent()); }
        @Override public int getNameCount() { return delegate.getNameCount(); }
        @Override public Path getName(int index) { return wrap(delegate.getName(index)); }
        @Override public Path subpath(int beginIndex, int endIndex) { return wrap(delegate.subpath(beginIndex, endIndex)); }
        @Override public boolean startsWith(Path other) { return delegate.startsWith(unwrap(other)); }
        @Override public boolean startsWith(String other) { return delegate.startsWith(other); }
        @Override public boolean endsWith(Path other) { return delegate.endsWith(unwrap(other)); }
        @Override public boolean endsWith(String other) { return delegate.endsWith(other); }
        @Override public Path normalize() { return wrap(delegate.normalize()); }
        @Override public Path resolve(Path other) { return wrap(delegate.resolve(unwrap(other))); }
        @Override public Path resolve(String other) { return wrap(delegate.resolve(other)); }
        @Override public Path resolveSibling(Path other) { return wrap(delegate.resolveSibling(unwrap(other))); }
        @Override public Path resolveSibling(String other) { return wrap(delegate.resolveSibling(other)); }
        @Override public Path relativize(Path other) { return wrap(delegate.relativize(unwrap(other))); }
        @Override public URI toUri() { throw new IllegalArgumentException("Invalid host in x-mc-link URI"); }
        @Override public Path toAbsolutePath() { return wrap(delegate.toAbsolutePath()); }
        @Override public Path toRealPath(LinkOption... options) throws java.io.IOException { return wrap(delegate.toRealPath(options)); }
        @Override public java.io.File toFile() { return delegate.toFile(); }
        @Override public WatchKey register(WatchService watcher, WatchEvent.Kind<?>[] events, WatchEvent.Modifier... modifiers) throws java.io.IOException {
            return delegate.register(watcher, events, modifiers);
        }
        @Override public WatchKey register(WatchService watcher, WatchEvent.Kind<?>... events) throws java.io.IOException {
            return delegate.register(watcher, events);
        }
        @Override public Iterator<Path> iterator() {
            Iterator<Path> paths = delegate.iterator();
            return new Iterator<>() {
                @Override public boolean hasNext() { return paths.hasNext(); }
                @Override public Path next() { return wrap(paths.next()); }
            };
        }
        @Override public int compareTo(Path other) { return delegate.compareTo(unwrap(other)); }
        @Override public boolean equals(Object other) { return other instanceof UriFailingPath p && delegate.equals(p.delegate); }
        @Override public int hashCode() { return delegate.hashCode(); }
        @Override public String toString() { return delegate.toString(); }
    }
}
