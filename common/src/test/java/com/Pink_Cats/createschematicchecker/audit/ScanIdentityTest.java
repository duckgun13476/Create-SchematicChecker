package com.Pink_Cats.createschematicchecker.audit;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ScanIdentityTest {
    public static void main(String[] args) {
        Map<String, byte[]> components = new LinkedHashMap<>();
        for (String key : new String[]{"registry", "mods", "config", "code", "platform"})
            components.put(key, key.getBytes(StandardCharsets.UTF_8));
        String first = ScanIdentity.digest(components);
        Map<String, byte[]> reversed = new java.util.TreeMap<>(components);
        if (!first.equals(ScanIdentity.digest(reversed))) throw new AssertionError("order changed identity");
        for (String key : components.keySet()) {
            Map<String, byte[]> changed = new java.util.HashMap<>(components);
            changed.put(key, new byte[]{42});
            if (first.equals(ScanIdentity.digest(changed))) throw new AssertionError("ignored " + key);
        }
        components.remove("registry");
        try { ScanIdentity.digest(components); throw new AssertionError("missing registry accepted"); }
        catch (IllegalArgumentException expected) { }
        System.out.println("SCAN_IDENTITY_TEST_PASS");
    }
}
