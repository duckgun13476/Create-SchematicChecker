package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;
import java.lang.reflect.Proxy;
import java.util.*;

/** Harmless structural fixtures; no game state or exploit inputs are involved. */
public final class TypewriterGhostDataTest {
    public static void main(String[] args) {
        Map<String, Tag> item = new LinkedHashMap<>();
        item.put("id", scalar("minecraft:stone"));
        item.put("count", scalar("1"));
        Map<String, Tag> entry = new LinkedHashMap<>();
        entry.put("GLFWKey", scalar("65"));
        entry.put("FirstItem", compound(item));
        entry.put("SecondItem", compound(new LinkedHashMap<>()));
        Map<String, Tag> nbt = new LinkedHashMap<>();
        nbt.put("id", scalar("simulated:linked_typewriter"));
        nbt.put("Keys", list(Collections.singletonList(compound(entry))));
        nbt.put("other", scalar("unrelated-marker"));
        Map<String, Tag> block = new LinkedHashMap<>();
        block.put("state", scalar("0"));
        block.put("nbt", compound(nbt));
        Map<String, Tag> state = new LinkedHashMap<>();
        state.put("Name", scalar("simulated:linked_typewriter"));
        ListTag palette = list(Collections.singletonList(compound(state)));
        String output = TypewriterGhostData.matchableText(compound(block), palette);
        check(!output.contains("minecraft:stone") && output.contains("unrelated-marker"));
        check(item.get("id").toString().equals("minecraft:stone"));
        item.put("extra", scalar("ordinary-extra-field"));
        check(TypewriterGhostData.matchableText(compound(block), palette).contains("minecraft:stone"));
        item.remove("extra");
        item.put("count", scalar("2"));
        check(TypewriterGhostData.matchableText(compound(block), palette).contains("minecraft:stone"));
        item.put("count", scalar("1"));
        state.put("Name", scalar("minecraft:stone"));
        check(TypewriterGhostData.matchableText(compound(block), palette).contains("minecraft:stone"));
        System.out.println("Typewriter ghost structure checks passed");
    }

    private static Tag scalar(String value) {
        return (Tag) Proxy.newProxyInstance(Tag.class.getClassLoader(), new Class<?>[]{Tag.class},
                (proxy, method, args) -> value);
    }
    private static CompoundTag compound(Map<String, Tag> values) {
        return (CompoundTag) Proxy.newProxyInstance(CompoundTag.class.getClassLoader(), new Class<?>[]{CompoundTag.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "toString": return values.toString();
                        case "get": return values.get(args[0]);
                        case "getCompound": return values.get(args[0]);
                        case "getInt": return Integer.parseInt(values.get(args[0]).toString());
                        case "getString": return values.containsKey(args[0]) ? values.get(args[0]).toString() : "";
                        case "getAllKeys": return values.keySet();
                        case "contains": return values.containsKey(args[0]);
                        case "isEmpty": return values.isEmpty();
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
    private static ListTag list(List<Tag> values) {
        return (ListTag) Proxy.newProxyInstance(ListTag.class.getClassLoader(), new Class<?>[]{ListTag.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "toString": return values.toString();
                        case "size": return values.size();
                        case "iterator": return values.iterator();
                        case "get": case "getCompound": return values.get((Integer) args[0]);
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Typewriter ghost structure regression failed");
    }
}
