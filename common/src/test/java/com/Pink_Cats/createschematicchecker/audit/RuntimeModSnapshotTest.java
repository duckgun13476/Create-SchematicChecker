package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class RuntimeModSnapshotTest {
    public static void main(String[] args) throws Exception {
        Map<String, String> mods = new HashMap<>();
        mods.put("minecraft", "1.20.1");
        try { RuntimeModSnapshot.canonicalize(mods); throw new AssertionError("incomplete mod list accepted"); }
        catch (IOException expected) { }
        mods.put("createschematicchecker", "test");
        String result = new String(RuntimeModSnapshot.canonicalize(mods), StandardCharsets.UTF_8);
        if (!result.equals("createschematicchecker=test\nminecraft=1.20.1\n")) throw new AssertionError("mod identity order");
        try { RuntimeModSnapshot.capture("unknown"); throw new AssertionError("unknown loader accepted"); }
        catch (IOException expected) { }
        System.out.println("MOD_SNAPSHOT_TEST_PASS");
    }
}
