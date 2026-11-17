package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;

/** Excludes only simple linked-typewriter frequency icons from textual ban matching. */
final class TypewriterGhostData {
    private TypewriterGhostData() {}

    static String matchableText(CompoundTag block, ListTag palette) {
        if (!hasSimpleFrequencies(block, palette)) {
            return LecternControllerGhostData.matchableText(block, palette);
        }
        StringBuilder text = new StringBuilder();
        for (String key : block.getAllKeys()) {
            if (!"nbt".equals(key)) {
                text.append(key).append('=').append(block.get(key)).append(';');
                continue;
            }
            CompoundTag nbt = block.getCompound("nbt");
            for (String nbtKey : nbt.getAllKeys()) {
                if (!"Keys".equals(nbtKey)) {
                    text.append(nbtKey).append('=').append(nbt.get(nbtKey)).append(';');
                }
            }
        }
        return text.toString();
    }

    private static boolean hasSimpleFrequencies(CompoundTag block, ListTag palette) {
        Tag stateTag = block.get("state");
        if (stateTag == null || !stateTag.toString().matches("[0-9]+")
                || !(block.get("nbt") instanceof CompoundTag)) return false;
        int state = block.getInt("state");
        if (state < 0 || state >= palette.size()
                || !"simulated:linked_typewriter".equals(palette.getCompound(state).getString("Name"))) return false;
        CompoundTag nbt = block.getCompound("nbt");
        if (!"simulated:linked_typewriter".equals(nbt.getString("id"))
                || !(nbt.get("Keys") instanceof ListTag)) return false;
        for (Tag value : (ListTag) nbt.get("Keys")) {
            if (!(value instanceof CompoundTag)) return false;
            CompoundTag entry = (CompoundTag) value;
            if (entry.getAllKeys().size() != 3 || !entry.contains("GLFWKey")
                    || !entry.contains("FirstItem") || !entry.contains("SecondItem")) return false;
            Tag key = entry.get("GLFWKey");
            if (key == null || !key.toString().matches("-?[0-9]+")
                    || !simpleItem(entry.get("FirstItem")) || !simpleItem(entry.get("SecondItem"))) return false;
        }
        return true;
    }

    private static boolean simpleItem(Tag value) {
        if (!(value instanceof CompoundTag)) return false;
        CompoundTag item = (CompoundTag) value;
        if (item.getAllKeys().isEmpty()) return true;
        if (item.getAllKeys().size() != 2 || !item.contains("id") || !item.contains("count")) return false;
        Tag count = item.get("count");
        return count != null && "1".equals(count.toString())
                && item.getString("id").matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }
}
