package com.Pink_Cats.createschematicchecker.FancyConfig;

import com.Pink_Cats.createschematicchecker.lang.CSCLanguage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import com.Pink_Cats.createschematicchecker.core.BlueEngine.BanListMatcher;

public final class TomlEditorArrayTest {
    public static void main(String[] args) throws Exception {
        String[][] input = {
                {"[\"alpha\", \"with,comma\", \"a]b\"]", "alpha", "with,comma", "a]b"},
                {"[\n  \"alpha\", # ] is a comment\n  \"with,comma\",\n  \"a]b\"\n]", "alpha", "with,comma", "a]b"}
        };
        for (String[] test : input) {
            Path file = Files.createTempFile("csc-array-test-", ".toml");
            Files.write(file, ("[core]\n    BanBlock = " + test[0] + "\n    After = 7\n\n").getBytes(StandardCharsets.UTF_8));
            SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
            Object raw = editor.ConfigValue_IO("core.BanBlock", new String[]{"default"});
            if (!(raw instanceof String)) throw new AssertionError("array read type");
            String[] actual = TomlStringArray.parse((String) raw);
            if (!Arrays.equals(Arrays.copyOfRange(test, 1, test.length), actual)) throw new AssertionError(Arrays.toString(actual));
            if (!BanListMatcher.matchesId("alpha", actual)) throw new AssertionError("exact rule lost");
            if (BanListMatcher.countMatches("with,comma", actual) != 1) throw new AssertionError("complex rule lost");
            if (BanListMatcher.matchesId("unlisted", actual)) throw new AssertionError("unexpected rule match");
            String rewritten = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (!rewritten.contains("After = 7")) throw new AssertionError("following configuration lost");
        }
        migrateAndReload();
        sameVersionDoesNotRetire();
        for (String lang : Arrays.asList("en_us", "zh_cn", "zh_tw", "ja_jp")) {
            checkHelp(lang);
            checkEntityHelp(lang);
            checkShortHelp(lang);
        }
        System.out.println("TOML_EDITOR_ARRAY_TEST_PASS");
    }

    private static void checkShortHelp(String language) throws Exception {
        Path file = Files.createTempDirectory("csc-short-help-").resolve("config.toml");
        StringBuilder old = new StringBuilder();
        for (int i = 1; i <= 10; i++)
            old.append("# ").append(CSCLanguage.getTranslation(language, "legacy.config.explain" + i)).append('\n');
        String note = "# " + CSCLanguage.getTranslation(language, "legacy.config.explain4") + " (edited)\n";
        String lang = "Language = \"" + language + "\"\n[core]\n";
        String entity = "KillEntity = false\n";
        String list = "whitelistEntity = [\"minecraft:cow\"]\n[online]\n";
        String auto = "enableAutoUpdate = true\n";
        old.append(note).append("# ").append(CSCLanguage.getTranslation(language, "legacy.config.lang")).append('\n');
        old.append(lang).append("# ").append(CSCLanguage.getTranslation(language, "legacy.config.KillEntity2")).append('\n');
        old.append(entity).append("# ").append(CSCLanguage.getTranslation(language, "legacy.config.whitelistEntity3")).append('\n');
        old.append(list).append("# ").append(CSCLanguage.getTranslation(language, "previous.config.online.enableAutoUpdate1")).append('\n');
        old.append(auto);
        Files.write(file, old.toString().getBytes(StandardCharsets.UTF_8));
        SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
        editor.ConfigValue_IO("Language", "en_us");
        editor.ConfigValue_IO("core.KillEntity", true);
        editor.ConfigValue_IO("core.whitelistEntity", new String[0]);
        editor.ConfigValue_IO("online.enableAutoUpdate", false);
        editor.finishRegistration();
        String expected = "# " + CSCLanguage.getTranslation(language, "config.explain1") + "\n" + note
                + "# " + CSCLanguage.getTranslation(language, "config.lang") + "\n" + lang + entity + list
                + "# " + CSCLanguage.getTranslation(language, "config.online.enableAutoUpdate1") + "\n" + auto;
        for (int i = 0; i < 2; i++) {
            String actual = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (!expected.equals(actual)) throw new AssertionError(language + "\n" + actual);
            editor.reload();
        }
    }

    private static void checkEntityHelp(String language) throws Exception {
        Path file = Files.createTempDirectory("csc-entity-help-").resolve("config.toml");
        String[] keys = {"config.BanEntity", "config.BanEntity2", "config.whitelistEntity"};
        String original = "ConfigVersion = \"same\"\n[core]\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy." + keys[0]) + "\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy." + keys[1]) + "\n"
                + "# personal note\nBanEntity = [\"minecraft:pig\"]\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy." + keys[2]) + "\n"
                + "whitelistEntity = [\"minecraft:cow\"]\n";
        Files.write(file, original.getBytes(StandardCharsets.UTF_8));
        SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
        editor.ConfigValue_IO("ConfigVersion", "same");
        editor.ConfigValue_IO("core.BanEntity", new String[0]);
        editor.ConfigValue_IO("core.whitelistEntity", new String[0]);
        editor.finishRegistration();
        String result = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        for (String key : keys) {
            if (!result.contains("# " + CSCLanguage.getTranslation(language, key)))
                throw new AssertionError("Help not updated: " + language + " " + key + "\n" + result);
        }
        if (!result.contains("# personal note\nBanEntity = [\"minecraft:pig\"]")
                || !result.contains("whitelistEntity = [\"minecraft:cow\"]"))
            throw new AssertionError("Values or personal note changed: " + result);
        editor.reload();
        if (!result.equals(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)))
            throw new AssertionError("Non-idempotent entity help: " + language);

        String custom = "# " + CSCLanguage.getTranslation(language, "legacy." + keys[2]) + " (edited)";
        String withCustom = result.replace("# " + CSCLanguage.getTranslation(language, keys[2]), custom);
        Files.write(file, withCustom.getBytes(StandardCharsets.UTF_8));
        editor.reload();
        if (!new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(custom))
            throw new AssertionError("Edited comment changed: " + language);
    }

    private static void sameVersionDoesNotRetire() throws Exception {
        Path file = Files.createTempDirectory("csc-same-version-").resolve("config.toml");
        String original = "ConfigVersion = \"new\"\n[core]\nEnable = true\nExtra = 7\n";
        Files.write(file, original.getBytes(StandardCharsets.UTF_8));
        SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
        editor.ConfigValue_IO("ConfigVersion", "new");
        editor.ConfigValue_IO("core.Enable", true);
        editor.finishRegistration();
        editor.reload();
        editor.setScalarValue("core.Enable", false);
        String result = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (!result.contains("Extra = 7") || result.contains("# --- CSC: inactive"))
            throw new AssertionError("Same-version reload retired a setting: " + result);
    }

    private static void checkHelp(String language) throws Exception {
        Path file = Files.createTempDirectory("csc-help-").resolve("config.toml");
        String version = CSCLanguage.getTranslation(language, "config.ConfigVersion");
        String distance = CSCLanguage.getTranslation(language, "config.maxConveyorCheatDistanceLimit");
        String timeout = CSCLanguage.getTranslation(language, "legacy.config.DelayTime");
        if (version == null || distance == null || timeout == null) throw new AssertionError(language);
        String original = "# " + CSCLanguage.getTranslation(language, "legacy.config.ConfigVersion")
                + "\n# custom version\nConfigVersion = \"old\"\n[core]\nEnable = true\n"
                + "# owner\n# " + timeout + "\n# custom timeout\n\t#\tDelayTime=25 # saved\n"
                + "#DelayTime=12\n# DelayTime = example\n[function]\n# DelayTime = 7\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy.config.maxConveyorCheatDistanceLimit")
                + "\n# limit note\nmaxConveyorCheatDistanceLimit = 10\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy.config.maxConveyorCheatLimit") + "\n"
                + "# " + CSCLanguage.getTranslation(language, "legacy.config.maxConveyorCheatLimit2") + "\n"
                + "maxConveyorCheatLimit = 3\n"
                + "# validateFilterScreenPacket = false\n  #blockRadialWrenchMenuPacket=true\n";
        Files.write(file, original.getBytes(StandardCharsets.UTF_8));
        SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
        editor.ConfigValue_IO("ConfigVersion", "new");
        editor.ConfigValue_IO("core.Enable", true);
        editor.ConfigValue_IO("function.maxConveyorCheatDistanceLimit", 50);
        editor.ConfigValue_IO("function.maxConveyorCheatLimit", 10);
        editor.ConfigValue_IO("function.validateFilterScreenPacket", true);
        editor.finishRegistration();
        String result = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (!result.startsWith("# " + version + "\n# custom version")
                || !result.contains("# " + distance + "\n# limit note")
                || !result.contains("# " + CSCLanguage.getTranslation(language, "config.maxConveyorCheatLimit")
                        + "\n# " + CSCLanguage.getTranslation(language, "config.maxConveyorCheatLimit2")
                        + "\nmaxConveyorCheatLimit = 3\n")
                || !result.contains("# owner\n# " + timeout + "\n# custom timeout\n\t#\tDelayTime=25 # saved\n#DelayTime=12")
                || !result.contains("# DelayTime = example")
                || !result.contains("# DelayTime = 7\n")
                || !result.contains("# validateFilterScreenPacket = false")
                || !result.contains("  #blockRadialWrenchMenuPacket=true")) throw new AssertionError(result);
        editor.reload();
        if (!result.equals(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)))
            throw new AssertionError("Non-idempotent migration: " + language);
    }

    private static void migrateAndReload() throws Exception {
        Path dir = Files.createTempDirectory("csc-config-test-");
        Path file = dir.resolve("config.toml");
        String original = "\uFEFF# owner\r\nConfigVersion = \"old\"\r\n[core]\r\nEnable = false # keep\r\n# old timeout\r\nDelayTime = 40\r\n"
                + "Old = [\r\n  \"x]#\", # old material\r\n]\r\n[retired]\r\nflag = true";
        Files.write(file, original.getBytes(StandardCharsets.UTF_8));
        SimpleTomlEditor editor = new SimpleTomlEditor(file.toString());
        editor.ConfigValue_IO("ConfigVersion", "new");
        editor.ConfigValue_IO("debug.problem", false);
        editor.ConfigValue_IO("core.Enable", true);
        editor.ConfigValue_IO("core.List", new String[]{"custom"});
        editor.insertCommentAboveKeyIfMissing("core.List", "list help");
        editor.finishRegistration();
        String migrated = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (!migrated.startsWith("\uFEFF# owner\r\nConfigVersion = \"new\"\r\n[core]\r\nEnable = false # keep\r\n# old timeout\r\n    # list help")
                || !migrated.contains("problem = false\r\n\r\n\r\n\r\n\r\n# --- CSC: inactive settings (not loaded) ---")
                || !migrated.contains("# [core]\r\n# DelayTime = 40")
                || !migrated.contains("# Old = [\r\n#   \"x]#\", # old material\r\n# ]")
                || !migrated.endsWith("# [retired]\r\n# flag = true")
                || !migrated.contains("# list help\r\n    List = [\"custom\"]"))
            throw new AssertionError(migrated);
        editor.reload();
        editor.reload();
        try (java.util.stream.Stream<Path> paths = Files.list(dir)) {
            if (paths.count() != 2 || !migrated.equals(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)))
                throw new AssertionError("Repeated migration");
        }
        try (java.util.stream.Stream<Path> paths = Files.list(dir)) {
            Path backup = paths.filter(path -> path.getFileName().toString().startsWith("config_old_"))
                    .findFirst().orElseThrow(() -> new AssertionError("Migration backup missing"));
            if (!original.equals(new String(Files.readAllBytes(backup), StandardCharsets.UTF_8)))
                throw new AssertionError("Migration backup differs from original");
        }
        editor.ConfigValue_IO("other.NewOption", false);
        editor.reload();
        String updated = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (!updated.contains("NewOption = false\r\n\r\n\r\n\r\n\r\n# --- CSC:")
                || updated.indexOf("DelayTime") != updated.lastIndexOf("DelayTime")) throw new AssertionError(updated);
        editor.setScalarValue("core.Enable", true);
        for (String broken : new String[]{"Enable = false\nEnable = true", "Enable = 1", "List = [\"a\""}) {
            byte[] bytes = ("[core]\n" + broken).getBytes(StandardCharsets.UTF_8);
            Files.write(file, bytes);
            try {
                editor.reload();
                throw new AssertionError("Bad reload accepted");
            } catch (IllegalArgumentException expected) {
                if (!Boolean.TRUE.equals(editor.ConfigValue_IO("core.Enable", false))
                        || !Arrays.equals(bytes, Files.readAllBytes(file))) throw new AssertionError("Bad reload mutated state");
            }
        }
    }
}
