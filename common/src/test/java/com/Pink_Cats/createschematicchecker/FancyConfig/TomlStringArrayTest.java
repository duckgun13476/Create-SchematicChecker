package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.util.Arrays;

public final class TomlStringArrayTest {
    public static void main(String[] args) {
        check(new String[]{"one", "Item.of('mod:item', '{Creative:1b}')", "two"},
                "[\n \"one\",\n \"Item.of('mod:item', '{Creative:1b}')\",\n \"two\" ]");
        check(new String[]{"a]#b", "comma, brace {XYZ}", "quote\"slash\\", "literal,]#"},
                "[\"a]#b\", # comment ]\n\"comma, brace {XYZ}\", \"quote\\\"slash\\\\\", 'literal,]#',]");
        check(new String[0], "[ # empty\n ]");
        if (TomlStringArray.isComplete("[\"a]b\", # ]\n")) throw new AssertionError("early terminator");
        if (!TomlStringArray.isComplete("[\"a]b\"]")) throw new AssertionError("missing terminator");
        for (String invalid : new String[]{"[\"unclosed]", "[\"one\" \"two\"]", "[\"\\q\"]", "[bare]"}) {
            try { TomlStringArray.parse(invalid); throw new AssertionError("accepted: " + invalid); }
            catch (IllegalArgumentException expected) { }
        }
        System.out.println("TOML_STRING_ARRAY_TEST_PASS");
    }
    private static void check(String[] expected, String input) {
        if (!Arrays.equals(expected, TomlStringArray.parse(input))) throw new AssertionError(input);
    }
}
