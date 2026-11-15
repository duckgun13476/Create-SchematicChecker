package com.Pink_Cats.createschematicchecker.FancyConfig;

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
        System.out.println("TOML_EDITOR_ARRAY_TEST_PASS");
    }
}
