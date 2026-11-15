package com.Pink_Cats.createschematicchecker.audit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class RuntimeCodeSnapshotTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("csc-code-snapshot-");
        Path file = root.resolve("test.class");
        Files.write(file, "first".getBytes(StandardCharsets.UTF_8));
        byte[] first = RuntimeCodeSnapshot.capturePaths(Arrays.asList(root));
        if (!Arrays.equals(first, RuntimeCodeSnapshot.capturePaths(Arrays.asList(root))))
            throw new AssertionError("unstable snapshot");
        Files.write(file, "second".getBytes(StandardCharsets.UTF_8));
        if (Arrays.equals(first, RuntimeCodeSnapshot.capturePaths(Arrays.asList(root))))
            throw new AssertionError("code change ignored");
        try { RuntimeCodeSnapshot.capturePaths(java.util.Collections.emptyList()); throw new AssertionError("no source accepted"); }
        catch (java.io.IOException expected) { }
        System.out.println("CODE_SNAPSHOT_TEST_PASS");
    }
}
