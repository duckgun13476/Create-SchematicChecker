package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Capture IDs and versions reported by the active loader, not merely files in the mods directory. */
public final class RuntimeModSnapshot {
    private RuntimeModSnapshot() { }

    public static byte[] capture(String loader) throws IOException {
        if (loader == null) throw new IOException("Missing loader");
        String name = loader.toLowerCase(Locale.ROOT);
        Map<String, String> mods = new TreeMap<>();
        try {
            if (name.contains("fabric")) {
                Class<?> loaderType = Class.forName("net.fabricmc.loader.api.FabricLoader");
                Object instance = loaderType.getMethod("getInstance").invoke(null);
                Object all = loaderType.getMethod("getAllMods").invoke(instance);
                if (!(all instanceof Iterable)) throw new IOException("Missing Fabric mod list");
                Method metadata = Class.forName("net.fabricmc.loader.api.ModContainer").getMethod("getMetadata");
                Class<?> metaType = Class.forName("net.fabricmc.loader.api.metadata.ModMetadata");
                Method id = metaType.getMethod("getId");
                Method version = metaType.getMethod("getVersion");
                Method friendly = Class.forName("net.fabricmc.loader.api.Version").getMethod("getFriendlyString");
                for (Object container : (Iterable<?>) all) {
                    Object info = metadata.invoke(container);
                    add(mods, (String) id.invoke(info), (String) friendly.invoke(version.invoke(info)));
                }
            } else if (name.contains("forge")) {
                boolean neo = name.contains("neoforge");
                Class<?> listType = Class.forName(neo ? "net.neoforged.fml.ModList" : "net.minecraftforge.fml.ModList");
                Object instance = listType.getMethod("get").invoke(null);
                Object all = listType.getMethod("getMods").invoke(instance);
                if (!(all instanceof Iterable)) throw new IOException("Missing Forge mod list");
                Class<?> infoType = Class.forName(neo ? "net.neoforged.neoforgespi.language.IModInfo"
                        : "net.minecraftforge.forgespi.language.IModInfo");
                Method id = infoType.getMethod("getModId");
                Method version = infoType.getMethod("getVersion");
                for (Object info : (Iterable<?>) all) {
                    Object rawVersion = version.invoke(info);
                    add(mods, (String) id.invoke(info), rawVersion == null ? null : rawVersion.toString());
                }
            } else throw new IOException("Unsupported loader: " + loader);
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IOException("Cannot inspect active mod list", e);
        }
        return canonicalize(mods);
    }

    private static void add(Map<String, String> mods, String id, String version) throws IOException {
        if (id == null || !id.matches("[a-z0-9_.-]+") || version == null || version.isEmpty()
                || version.indexOf('\n') >= 0 || version.indexOf('\r') >= 0 || mods.put(id, version) != null)
            throw new IOException("Invalid active mod identity");
    }

    static byte[] canonicalize(Map<String, String> mods) throws IOException {
        if (!mods.containsKey("minecraft") || !mods.containsKey("createschematicchecker"))
            throw new IOException("Incomplete active mod list");
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> entry : new TreeMap<>(mods).entrySet())
            out.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
}
