package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Run in an isolated working directory. */
public final class ConfigThresholdBoundaryTest {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("config", "CSC");
        Files.createDirectories(dir);
        Path file = dir.resolve("config.toml");
        Files.write(file, ("ConfigVersion = \"old-test\"\n[function]\n"
                + "maxBeltCheatLimit = -1\nmaxConveyorAllowDegree = -1\n")
                .getBytes(StandardCharsets.UTF_8));

        check(0, 0);
        checkRaw(file, "-1", "-1");
        replace(file, "-1", "-1", "0", "0");
        ConfigRegister.CSC_RELOAD();
        check(0, 0);
        replace(file, "0", "0", "10", "45");
        ConfigRegister.CSC_RELOAD();
        check(10, 45);
        replace(file, "10", "45", "2147483647", "2147483647");
        ConfigRegister.CSC_RELOAD();
        check(Integer.MAX_VALUE, Integer.MAX_VALUE);
        checkRaw(file, "2147483647", "2147483647");
        replace(file, "2147483647", "2147483647", "-1", "-1");
        ConfigRegister.CSC_RELOAD();
        check(0, 0);
        checkRaw(file, "-1", "-1");
        System.out.println("CONFIG_THRESHOLD_BOUNDARY_PASS");
    }

    private static void replace(Path file, String oldBelt, String oldAngle,
                                String newBelt, String newAngle) throws Exception {
        String original = Files.readString(file);
        String belt = "maxBeltCheatLimit = " + oldBelt;
        String angle = "maxConveyorAllowDegree = " + oldAngle;
        if (!original.contains(belt) || !original.contains(angle)) throw new AssertionError("Missing input");
        Files.writeString(file, original.replace(belt, "maxBeltCheatLimit = " + newBelt)
                .replace(angle, "maxConveyorAllowDegree = " + newAngle));
    }

    private static void check(int belt, int angle) {
        if (ConfigRegister.maxBeltCheatLimit != belt || ConfigRegister.max_conveyor_degree != angle)
            throw new AssertionError("Unexpected effective thresholds");
    }

    private static void checkRaw(Path file, String belt, String angle) throws Exception {
        String text = Files.readString(file);
        if (!text.contains("maxBeltCheatLimit = " + belt)
                || !text.contains("maxConveyorAllowDegree = " + angle))
            throw new AssertionError("Configured values changed");
    }
}
