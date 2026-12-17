package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** Run in an isolated working directory: ConfigRegister uses config/CSC. */
public final class RetiredConfigStartupTest {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("config", "CSC");
        Files.createDirectories(dir);
        Path config = dir.resolve("config.toml");
        String original = "ConfigVersion = \"old-test\"\n[core]\nEnable = false\nWhiteListModEnable = false\nDelayTime = 40\nRetiredExample = 40\n";
        Files.write(config, original.getBytes(StandardCharsets.UTF_8));
        Class.forName("com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister");
        if (ConfigRegister.white_list_mod_enable) throw new AssertionError("Whitelist mode was re-enabled on upgrade");
        String output = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        if (!output.contains("Enable = false") || !output.contains("WhiteListModEnable = false")
                || !output.contains("# DelayTime = 40")
                || !output.contains("# RetiredExample = 40"))
            throw new AssertionError(output);
        try {
            java.lang.reflect.Method reload = SimpleTomlEditor.class.getDeclaredMethod("reload");
            reload.setAccessible(true);
            reload.invoke(ConfigValue.tomlEditor);
        } catch (NoSuchMethodException legacyEditor) {
            java.lang.reflect.Method sync = ConfigRegister.class.getDeclaredMethod("syncConfigComments");
            sync.setAccessible(true);
            sync.invoke(null);
        }
        output = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        if (!output.contains("# RetiredExample = 40")) throw new AssertionError("Comment synchronization lost retired value");
        try (Stream<Path> files = Files.list(dir)) {
            boolean found = false;
            for (Path archive : (Iterable<Path>) files::iterator) {
                if (archive.getFileName().toString().startsWith("config_old_")
                        && original.equals(new String(Files.readAllBytes(archive), StandardCharsets.UTF_8))) {
                    found = true;
                    break;
                }
            }
            if (!found) throw new AssertionError("Original archive missing");
        }
        System.out.println("RETIRED_CONFIG_STARTUP_TEST_PASS");
    }
}
