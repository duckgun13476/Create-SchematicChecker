package com.Pink_Cats.createschematicchecker.audit;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Hash loaded scanner and bridge code containers, including all files in exploded class directories. */
public final class RuntimeCodeSnapshot {
    private RuntimeCodeSnapshot() { }

    public static byte[] capture(Class<?>... classes) throws IOException {
        List<Path> sources = new ArrayList<>();
        for (Class<?> type : classes) {
            java.security.ProtectionDomain domain = type.getProtectionDomain();
            CodeSource source = domain == null ? null : domain.getCodeSource();
            if (source == null || source.getLocation() == null) throw new IOException("Missing code source: " + type.getName());
            try {
                URI uri = source.getLocation().toURI();
                // ModLauncher can expose an actual loaded module through its union filesystem.
                // Let the installed provider resolve it; never reinterpret the URL as a local path.
                if (!("file".equalsIgnoreCase(uri.getScheme()) || "union".equalsIgnoreCase(uri.getScheme())))
                    throw new IOException("Unsupported code source: " + uri.getScheme());
                Path path = Paths.get(uri).toRealPath(LinkOption.NOFOLLOW_LINKS);
                if (!sources.contains(path)) sources.add(path);
            } catch (java.net.URISyntaxException | IllegalArgumentException | java.nio.file.FileSystemNotFoundException e) {
                throw new IOException("Invalid code source: " + type.getName(), e);
            }
        }
        return capturePaths(sources);
    }

    static byte[] capturePaths(List<Path> sources) throws IOException {
        if (sources.isEmpty()) throw new IOException("No code sources");
        List<String> sourceDigests = new ArrayList<>();
        for (Path source : sources) {
            if (Files.isSymbolicLink(source)) throw new IOException("Symbolic code source");
            if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                sourceDigests.add("file:" + hex(hashFile(source)));
            } else if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
                List<Path> files = new ArrayList<>();
                try (java.util.stream.Stream<Path> walk = Files.walk(source)) {
                    java.util.Iterator<Path> entries = walk.iterator();
                    while (entries.hasNext()) {
                        Path entry = entries.next();
                        if (Files.isSymbolicLink(entry)) throw new IOException("Symbolic entry in code source");
                        if (Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) files.add(entry);
                    }
                }
                Collections.sort(files);
                if (files.isEmpty()) throw new IOException("Empty code source");
                MessageDigest digest = digest();
                for (Path entry : files) {
                    byte[] name = source.relativize(entry).toString().replace('\\', '/').getBytes(StandardCharsets.UTF_8);
                    digest.update(java.nio.ByteBuffer.allocate(4).putInt(name.length).array());
                    digest.update(name);
                    digest.update(hashFile(entry));
                }
                sourceDigests.add("dir:" + hex(digest.digest()));
            } else throw new IOException("Unavailable code source: " + source);
        }
        Collections.sort(sourceDigests);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            for (String source : sourceDigests) out.writeUTF(source);
        }
        return bytes.toByteArray();
    }

    private static byte[] hashFile(Path path) throws IOException {
        java.nio.file.attribute.BasicFileAttributes before = Files.readAttributes(path,
                java.nio.file.attribute.BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile()) throw new IOException("Invalid code file");
        MessageDigest digest = digest();
        // ModLauncher's union provider is read-only and only accepts READ (or
        // no options); it rejects NOFOLLOW_LINKS as an open option. Keep the
        // no-follow open for ordinary filesystem paths.
        boolean union = "union".equalsIgnoreCase(path.getFileSystem().provider().getScheme());
        try (InputStream input = union ? Files.newInputStream(path)
                : Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[16384];
            int n;
            while ((n = input.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        java.nio.file.attribute.BasicFileAttributes after = Files.readAttributes(path,
                java.nio.file.attribute.BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!after.isRegularFile() || before.size() != after.size()
                || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || (before.fileKey() != null && !before.fileKey().equals(after.fileKey())))
            throw new IOException("Code file changed while hashing");
        return digest.digest();
    }

    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 unavailable", e); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(64);
        for (byte b : bytes) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }
}
