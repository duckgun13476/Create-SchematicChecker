package com.Pink_Cats.createschematicchecker.audit;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Hash input for live scalar and array config, excluding counters and credentials. */
public final class RuntimeConfigSnapshot {
    private static final Set<String> EXCLUDED = new HashSet<>(Arrays.asList(
            "GuardTime", "CheckCount", "ProblemCount", "CheatCount", "report_token", "user_uuid"));
    private RuntimeConfigSnapshot() { }

    public static byte[] capture(Class<?> configClass) throws IOException {
        Field[] fields = configClass.getFields();
        Arrays.sort(fields, Comparator.comparing(Field::getName));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            for (Field field : fields) {
                int flags = field.getModifiers();
                if (!Modifier.isStatic(flags) || Modifier.isFinal(flags) || EXCLUDED.contains(field.getName())
                        || !supported(field.getType())) continue;
                writeString(out, field.getName());
                try { writeValue(out, field.get(null)); }
                catch (IllegalAccessException e) { throw new IOException("Cannot capture config field " + field.getName(), e); }
            }
        }
        if (bytes.size() == 0) throw new IOException("No live configuration fields captured");
        return bytes.toByteArray();
    }

    private static boolean supported(Class<?> type) {
        if (type.isArray()) return supported(type.getComponentType());
        return type.isPrimitive() || type == String.class;
    }

    private static void writeValue(DataOutputStream out, Object value) throws IOException {
        if (value == null) { out.writeByte(0); return; }
        if (value.getClass().isArray()) {
            out.writeByte(1);
            int length = Array.getLength(value);
            out.writeInt(length);
            for (int i = 0; i < length; i++) writeValue(out, Array.get(value, i));
        } else {
            out.writeByte(2);
            writeString(out, value.toString());
        }
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
