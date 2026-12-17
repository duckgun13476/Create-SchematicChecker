package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Run in an isolated working directory with or without the Create 6 mixin resource. */
public final class Create6ConfigScopeTest {
    public static void main(String[] args) throws Exception {
        boolean create6 = Boolean.parseBoolean(args[0]);
        Path directory = Paths.get("config", "CSC");
        Files.createDirectories(directory);
        Path file = directory.resolve("config.toml");
        String old = "ConfigVersion = \"old-test\"\n[function]\n"
                + "validateChainConveyorRidingPacket = false\n"
                + "validateFilterScreenPacket = false\n"
                + "blockRadialWrenchMenuPacket = true\n";
        Files.write(file, old.getBytes(StandardCharsets.UTF_8));
        if ((ConfigRegister.VALIDATE_FILTER_SCREEN_PACKET != null) != create6)
            throw new AssertionError("Unexpected Create 6 configuration registration");
        String output = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (create6) {
            if (!output.contains("validateFilterScreenPacket = false")
                    || !ConfigRegister.block_radial_wrench_menu_packet)
                throw new AssertionError("Create 6 values were not preserved");
        } else {
            if (!output.contains("# validateFilterScreenPacket = false")
                    || ConfigRegister.block_radial_wrench_menu_packet)
                throw new AssertionError("Unsupported values remained active");
        }
        ConfigRegister.CSC_RELOAD();
        System.out.println("CREATE6_CONFIG_SCOPE_PASS " + create6);
    }
}
