package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class RuntimeRegistrySnapshotTest {
    public static void main(String[] args) throws Exception {
        byte[] snapshot = RuntimeRegistrySnapshot.canonicalize(Arrays.asList("test:item", "minecraft:air"));
        if (!"minecraft:air\ntest:item\n".equals(new String(snapshot, StandardCharsets.UTF_8)))
            throw new AssertionError("registry ordering");
        try { RuntimeRegistrySnapshot.canonicalize(Arrays.asList("test:item")); throw new AssertionError("missing air"); }
        catch (IOException expected) { }
        try { RuntimeRegistrySnapshot.canonicalize(Arrays.asList("minecraft:air", "minecraft:air")); throw new AssertionError("duplicate"); }
        catch (IOException expected) { }
        try { RuntimeRegistrySnapshot.capture("unknown", "1.20.1"); throw new AssertionError("unknown loader"); }
        catch (IOException expected) { }
        System.out.println("REGISTRY_SNAPSHOT_TEST_PASS");
    }
}
