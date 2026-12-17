package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class RetiredConfigEntriesTest {
    public static void main(String[] args) throws Exception {
        Set<String> supported = new HashSet<>(Arrays.asList("ConfigVersion", "core.Enable", "core.List"));
        String old = "ConfigVersion = \"old\"\n[core]\nEnable = false\nList = [\"keep\"]\n"
                + "DelayTime = 40\nOld = [\n  \"a]#b\", # comment\n  \"c\"\n]\n"
                + "[obsolete]\nflag = true\n# --- CSC: inactive settings (not loaded) ---\n# [prior]\n# x = 1\n";
        List<String> retired = RetiredConfigEntries.collect(old, supported);
        String result = String.join("\n", retired);
        if (result.contains("Enable") || result.contains("List =") || !result.contains("# DelayTime = 40")
                || !result.contains("# Old = [\n#   \"a]#b\", # comment\n#   \"c\"\n# ]")
                || !result.contains("# [obsolete]\n# flag = true") || !result.contains("# [prior]\n# x = 1"))
            throw new AssertionError(result);
        Path dir = Files.createTempDirectory("csc-retired-");
        Path archive = dir.resolve("config_old.toml");
        Path config = dir.resolve("config.toml");
        Files.write(archive, old.getBytes(StandardCharsets.UTF_8));
        String current = "ConfigVersion = \"new\"\n[core]\nEnable = false\n";
        Files.write(config, current.getBytes(StandardCharsets.UTF_8));
        RetiredConfigEntries.appendFromArchive(archive, config, supported);
        String output = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        if (!output.startsWith(current) || !output.contains("# DelayTime = 40")
                || !old.equals(new String(Files.readAllBytes(archive), StandardCharsets.UTF_8)))
            throw new AssertionError(output);
        System.out.println("RETIRED_CONFIG_ENTRIES_TEST_PASS");
    }
}
