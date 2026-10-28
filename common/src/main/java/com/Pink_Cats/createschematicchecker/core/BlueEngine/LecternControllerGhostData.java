package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;

import java.util.HashSet;
import java.util.Set;

/** The 1.21.1 ControllerData list contains ghost frequency icons, not printable inventory. */
final class LecternControllerGhostData {
    private LecternControllerGhostData() {
    }

    static String matchableText(CompoundTag block, ListTag palette) {
        if (!hasSimpleGhostFrequencies(block, palette)) {
            return block.toString();
        }
        StringBuilder text = new StringBuilder();
        for (String key : block.getAllKeys()) {
            if (!"nbt".equals(key)) {
                text.append(key).append('=').append(block.get(key)).append(';');
                continue;
            }
            CompoundTag nbt = block.getCompound("nbt");
            for (String nbtKey : nbt.getAllKeys()) {
                if (!"ControllerData".equals(nbtKey)) {
                    text.append(nbtKey).append('=').append(nbt.get(nbtKey)).append(';');
                }
            }
        }
        return text.toString();
    }

    private static boolean hasSimpleGhostFrequencies(CompoundTag block, ListTag palette) {
        if (block.get("state") == null) {
            return false;
        }
        int state = block.getInt("state");
        if (state < 0 || state >= palette.size()
                || !"create:lectern_controller".equals(palette.getCompound(state).getString("Name"))) {
            return false;
        }
        CompoundTag nbt = block.getCompound("nbt");
        if (!"create:lectern_controller".equals(nbt.getString("id"))) {
            return false;
        }
        Tag raw = nbt.get("ControllerData");
        if (!(raw instanceof ListTag)) {
            return false;
        }
        ListTag entries = (ListTag) raw;
        if (entries.size() > 12) {
            return false;
        }
        Set<Integer> slots = new HashSet<>();
        for (Tag tag : entries) {
            if (!(tag instanceof CompoundTag)) {
                return false;
            }
            CompoundTag entry = (CompoundTag) tag;
            if (entry.getAllKeys().size() != 2 || !entry.contains("slot") || !entry.contains("item")) {
                return false;
            }
            Tag slotTag = entry.get("slot");
            if (slotTag == null || !slotTag.toString().matches("[0-9]{1,2}")) {
                return false;
            }
            int slot = entry.getInt("slot");
            if (slot < 0 || slot >= 12 || !slots.add(slot)) {
                return false;
            }
            Tag itemTag = entry.get("item");
            if (!(itemTag instanceof CompoundTag)) {
                return false;
            }
            CompoundTag item = (CompoundTag) itemTag;
            if (item.getAllKeys().size() != 2 || !item.contains("id") || !item.contains("count")) {
                return false;
            }
            Tag countTag = item.get("count");
            String id = item.getString("id");
            if (countTag == null || !"1".equals(countTag.toString())
                    || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                return false;
            }
        }
        return true;
    }
}
