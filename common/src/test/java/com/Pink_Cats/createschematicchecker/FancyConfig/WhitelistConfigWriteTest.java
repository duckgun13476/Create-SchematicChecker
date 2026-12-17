package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Run in an isolated working directory. */
public final class WhitelistConfigWriteTest {
    public static void main(String[] args) throws Exception {
        Class.forName("com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister");
        Path file = Paths.get("config", "CSC", "config.toml");
        byte[] valid = Files.readAllBytes(file);
        if (!ConfigRegister.white_list_mod_enable || !ConfigRegister.white_list_mod_notice)
            throw new AssertionError("Expected default whitelist settings");
        byte[] invalid = "[core]\nWhiteListModEnable = 3\n".getBytes(StandardCharsets.UTF_8);
        Files.write(file, invalid);
        for (boolean notice : new boolean[]{false, true}) {
            try {
                if (notice) ConfigRegister.setWhiteListModeNotice(false);
                else ConfigRegister.setWhiteListModEnable(false);
                throw new AssertionError("Invalid config was accepted");
            } catch (IllegalArgumentException expected) {
                if (!ConfigRegister.white_list_mod_enable || !ConfigRegister.white_list_mod_notice
                        || !ConfigRegister.WHITE_LIST_MOD_ENABLE.getDefaultValue()
                        || !ConfigRegister.WHITE_LIST_MOD_NOTICE.getDefaultValue()
                        || !java.util.Arrays.equals(invalid, Files.readAllBytes(file)))
                    throw new AssertionError("Failed write changed settings");
            }
        }
        Files.write(file, valid);
        ConfigRegister.setWhiteListModEnable(false);
        ConfigRegister.setWhiteListModeNotice(false);
        String saved = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (ConfigRegister.white_list_mod_enable || ConfigRegister.white_list_mod_notice
                || !saved.contains("WhiteListModEnable = false") || !saved.contains("ShowWhitelistModeNotice = false"))
            throw new AssertionError("Successful write was not applied");
        System.out.println("WHITELIST_CONFIG_WRITE_PASS");
    }
}
