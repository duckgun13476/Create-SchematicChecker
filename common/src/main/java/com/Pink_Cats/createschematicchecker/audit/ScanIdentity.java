package com.Pink_Cats.createschematicchecker.audit;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/** Canonical, length-delimited identity. Callers must provide every required real-environment component. */
public final class ScanIdentity {
    private static final String[] REQUIRED = {"code", "config", "mods", "platform", "registry"};
    private ScanIdentity() { }

    public static String digest(Map<String, byte[]> components) {
        if (components == null) throw new IllegalArgumentException("No identity components");
        for (String name : REQUIRED) {
            byte[] value = components.get(name);
            if (value == null || value.length == 0) throw new IllegalArgumentException("Missing identity component: " + name);
        }
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            hash.update("CSC-SCAN-ENV-1".getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> entry : new TreeMap<>(components).entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null)
                    throw new IllegalArgumentException("Invalid identity component");
                byte[] name = entry.getKey().getBytes(StandardCharsets.UTF_8);
                byte[] value = entry.getValue();
                hash.update(ByteBuffer.allocate(4).putInt(name.length).array());
                hash.update(name);
                hash.update(ByteBuffer.allocate(4).putInt(value.length).array());
                hash.update(value);
            }
            StringBuilder result = new StringBuilder(64);
            for (byte value : hash.digest()) result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
