package com.Pink_Cats.createschematicchecker.bootstrap;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Benign fixtures for external mod identity, independent of file names. */
public final class EmbeddedTorqueLocatorTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("csc-torque-locator-test-");
        Path self = root.resolve("checker.jar");
        Path misleading = root.resolve("TorqueAPI-fake.jar");
        Path renamed = root.resolve("renamed.jar");
        try {
            Files.write(self, jar("[[mods]]\nmodId='createschematicchecker'\n"));
            Files.write(misleading, jar("# torqueapi\n[[mods]]\nmodId='other'\n"));
            require(!EmbeddedTorqueLocator.hasExternalTorque(root, self), "misleading name");
            Files.write(renamed, jar("[[mods]]\nmodId='other'\n[[mods]]\nmodId='torqueapi'\n"));
            require(EmbeddedTorqueLocator.hasExternalTorque(root, self), "renamed multi-mod jar");
            require(!EmbeddedTorqueLocator.declaresTorque(misleading), "unrelated mod identity");
            require(EmbeddedTorqueLocator.declaresTorque(renamed), "TorqueAPI mod identity");
            System.out.println("EmbeddedTorqueLocatorTest passed");
        } finally {
            Files.deleteIfExists(renamed);
            Files.deleteIfExists(misleading);
            Files.deleteIfExists(self);
            Files.deleteIfExists(root);
        }
    }

    private static byte[] jar(String toml) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("META-INF/mods.toml"));
            zip.write(toml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
