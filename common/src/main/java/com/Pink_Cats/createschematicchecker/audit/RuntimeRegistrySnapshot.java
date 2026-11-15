package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Capture actual registered item IDs; unavailable or ambiguous registries fail closed. */
public final class RuntimeRegistrySnapshot {
    private RuntimeRegistrySnapshot() { }

    public static byte[] capture(String loader, String minecraftVersion) throws IOException {
        if (loader == null || minecraftVersion == null) throw new IOException("Missing platform identity");
        String name = loader.toLowerCase(Locale.ROOT);
        try {
            Iterable<?> ids;
            if (name.contains("neoforge")) {
                Class<?> builtins = Class.forName("net.minecraft.core.registries.BuiltInRegistries");
                Object registry = builtins.getField("ITEM").get(null);
                Method getKey = Class.forName("net.minecraft.core.Registry").getMethod("getKey", Object.class);
                return fromRegistry(registry, getKey);
            } else if (name.contains("forge")) {
                Class<?> registries = Class.forName("net.minecraftforge.registries.ForgeRegistries");
                Object registry = registries.getField("ITEMS").get(null);
                Class<?> registryType = Class.forName("net.minecraftforge.registries.IForgeRegistry");
                Object keys = registryType.getMethod("getKeys").invoke(registry);
                if (!(keys instanceof Iterable)) throw new IOException("Forge registry keys are unavailable");
                ids = (Iterable<?>) keys;
            } else if (name.contains("fabric")) {
                return fabric(minecraftVersion);
            } else {
                throw new IOException("Unsupported loader: " + loader);
            }
            return canonicalize(ids);
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IOException("Cannot inspect the runtime item registry", e);
        }
    }

    private static byte[] fabric(String version) throws ReflectiveOperationException, IOException {
        Class<?> loaderType = Class.forName("net.fabricmc.loader.api.FabricLoader");
        Object loader = loaderType.getMethod("getInstance").invoke(null);
        Object resolver = loaderType.getMethod("getMappingResolver").invoke(loader);
        Class<?> resolverType = Class.forName("net.fabricmc.loader.api.MappingResolver");
        Method mapClass = resolverType.getMethod("mapClassName", String.class, String.class);
        Method mapField = resolverType.getMethod("mapFieldName", String.class, String.class, String.class, String.class);
        Method mapMethod = resolverType.getMethod("mapMethodName", String.class, String.class, String.class, String.class);
        boolean modern = !(version.startsWith("1.18.") || version.startsWith("1.19."));
        String owner = modern ? "net.minecraft.class_7923" : "net.minecraft.class_2378";
        String field = modern ? "field_41178" : "field_11142";
        String descriptor = modern ? "Lnet/minecraft/class_7922;" : "Lnet/minecraft/class_2348;";
        String runtimeOwner = (String) mapClass.invoke(resolver, "intermediary", owner);
        String runtimeField = (String) mapField.invoke(resolver, "intermediary", owner, field, descriptor);
        Object registry = Class.forName(runtimeOwner).getField(runtimeField).get(null);
        String registryClass = (String) mapClass.invoke(resolver, "intermediary", "net.minecraft.class_2378");
        String method = (String) mapMethod.invoke(resolver, "intermediary", "net.minecraft.class_2378", "method_10221",
                "(Ljava/lang/Object;)Lnet/minecraft/class_2960;");
        return fromRegistry(registry, Class.forName(registryClass).getMethod(method, Object.class));
    }

    private static byte[] fromRegistry(Object registry, Method getKey) throws ReflectiveOperationException, IOException {
        if (!(registry instanceof Iterable)) throw new IOException("Item registry is not iterable");
        Set<String> ids = new TreeSet<>();
        for (Object item : (Iterable<?>) registry) {
            Object id = getKey.invoke(registry, item);
            if (id == null || !ids.add(id.toString())) throw new IOException("Invalid or duplicate item registry key");
        }
        return canonicalize(ids);
    }

    static byte[] canonicalize(Iterable<?> keys) throws IOException {
        Set<String> sorted = new TreeSet<>();
        for (Object key : keys) {
            if (key == null || !key.toString().matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || !sorted.add(key.toString()))
                throw new IOException("Invalid or duplicate item registry key");
        }
        if (!sorted.contains("minecraft:air")) throw new IOException("Incomplete item registry");
        StringBuilder text = new StringBuilder();
        for (String id : sorted) text.append(id).append('\n');
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }
}
