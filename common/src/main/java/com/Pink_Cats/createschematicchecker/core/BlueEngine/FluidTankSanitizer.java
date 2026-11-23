package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Nbt;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Keeps complete tank groups and safely rebuilds uniquely isolated clipped members. */
final class FluidTankSanitizer {
    // Create 6 uses a fixed width of three and defaults to 32 blocks of height.
    // A server may raise its height config; until that value is authoritative to
    // this scanner, larger groups are removed rather than trusted.
    private static final int MAX_SAFE_WIDTH = 3;
    private static final int MAX_SAFE_HEIGHT = 32;

    private FluidTankSanitizer() {}

    static Result inspect(ListTag blocks, ListTag palette) {
        List<Tank> tanks = new ArrayList<Tank>();
        Map<String, Integer> occupied = new HashMap<String, Integer>();
        boolean malformedPosition = false;
        for (int index = 0; index < blocks.size(); index++) {
            CompoundTag block = blocks.getCompound(index);
            if (!isTank(block, palette)) {
                continue;
            }
            if (!isPaletteTank(block, palette)) {
                malformedPosition = true;
            }
            int[] pos = position(block);
            if (pos == null) {
                malformedPosition = true;
            } else {
                String key = key(pos[0], pos[1], pos[2]);
                occupied.put(key, occupied.containsKey(key) ? occupied.get(key) + 1 : 1);
            }
            CompoundTag data = block.getCompound("nbt");
            tanks.add(new Tank(pos, data.getInt("Size"), data.getInt("Height"),
                    data.contains("Controller") && !data.contains("Size") && !data.contains("Height")
                            && "create:fluid_tank".equals(data.getString("id"))));
        }

        Map<String, Integer> claims = new HashMap<String, Integer>();
        List<List<String>> groups = new ArrayList<List<String>>();
        long declared = 0;
        boolean unboundedShape = malformedPosition;
        for (Tank tank : tanks) {
            if (tank.size <= 0 || tank.height <= 0) {
                continue;
            }
            if (tank.size > MAX_SAFE_WIDTH || tank.height > MAX_SAFE_HEIGHT) {
                unboundedShape = true;
                break;
            }
            long footprint = (long) tank.size * tank.size;
            if (tank.pos == null || footprint > tanks.size()
                    || tank.height > tanks.size() / footprint) {
                // A malformed or unbounded controller cannot justify retaining any tank.
                unboundedShape = true;
                break;
            }
            long volume = footprint * tank.height;
            if (declared + volume > (long) tanks.size() * 4L) {
                // Bound work even when many controllers claim the same tanks.
                unboundedShape = true;
                break;
            }
            declared += volume;
            List<String> group = new ArrayList<String>();
            for (int x = 0; x < tank.size; x++) {
                for (int y = 0; y < tank.height; y++) {
                    for (int z = 0; z < tank.size; z++) {
                        long px = (long) tank.pos[0] + x;
                        long py = (long) tank.pos[1] + y;
                        long pz = (long) tank.pos[2] + z;
                        if (px > Integer.MAX_VALUE || py > Integer.MAX_VALUE || pz > Integer.MAX_VALUE) {
                            unboundedShape = true;
                            break;
                        }
                        String key = key((int) px, (int) py, (int) pz);
                        group.add(key);
                        claims.put(key, claims.containsKey(key) ? claims.get(key) + 1 : 1);
                    }
                    if (unboundedShape) break;
                }
                if (unboundedShape) break;
            }
            if (unboundedShape) break;
            groups.add(group);
        }

        Set<String> safe = new HashSet<String>();
        Set<String> isolated = new HashSet<String>();
        boolean incompleteGroup = false;
        if (!unboundedShape) {
            for (List<String> group : groups) {
                boolean valid = true;
                boolean uniquelyClaimed = true;
                for (String key : group) {
                    if (!Integer.valueOf(1).equals(claims.get(key))
                            || occupied.getOrDefault(key, 0) > 1) {
                        uniquelyClaimed = false;
                    }
                    if (!Integer.valueOf(1).equals(occupied.get(key))
                            || !Integer.valueOf(1).equals(claims.get(key))) {
                        valid = false;
                    }
                }
                if (valid) {
                    safe.addAll(group);
                } else {
                    incompleteGroup = true;
                    // A clipped group with unique claims can only retain its
                    // present members as independent tanks with fresh NBT.
                    // Ambiguous claims or duplicate positions stay rejected.
                    if (uniquelyClaimed) {
                        for (String key : group) {
                            if (Integer.valueOf(1).equals(occupied.get(key))) {
                                safe.add(key);
                                isolated.add(key);
                            }
                        }
                    }
                }
            }
            // A clipped member with no controller claim can be rebuilt as an
            // empty standalone tank. Never preserve its uploaded live NBT.
            for (Tank tank : tanks) {
                if (!tank.isClippedMember || tank.pos == null) continue;
                String position = key(tank.pos[0], tank.pos[1], tank.pos[2]);
                if (Integer.valueOf(1).equals(occupied.get(position)) && !claims.containsKey(position)) {
                    safe.add(position);
                    isolated.add(position);
                }
            }
        }
        return new Result(tanks.size(), declared, safe, isolated, unboundedShape, incompleteGroup);
    }

    private static int[] position(CompoundTag block) {
        Tag raw = block.get("pos");
        if (raw instanceof ListTag) {
            ListTag list = (ListTag) raw;
            if (list.size() != 3) return null;
            try {
                return new int[] {
                        Integer.parseInt(list.get(0).toString()),
                        Integer.parseInt(list.get(1).toString()),
                        Integer.parseInt(list.get(2).toString())
                };
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        if (raw != null && raw.toString().startsWith("[I;")) {
            int[] values = block.getIntArray("pos");
            return values.length == 3 ? values : null;
        }
        return null;
    }

    private static boolean isTank(CompoundTag block, ListTag palette) {
        // The palette is the block that will be placed. The block-entity id is
        // untrusted and may disagree with it, so never use that id alone to
        // decide whether tank safety checks apply.
        return isPaletteTank(block, palette)
                || "create:fluid_tank".equals(block.getCompound("nbt").getString("id"));
    }

    private static boolean isPaletteTank(CompoundTag block, ListTag palette) {
        Tag stateTag = block.get("state");
        if (stateTag != null) {
            try {
                int state = Integer.parseInt(stateTag.toString());
                if (state >= 0 && state < palette.size()
                        && "create:fluid_tank".equals(palette.getCompound(state).getString("Name"))) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
                // The ordinary block parser will reject malformed state data.
            }
        }
        return false;
    }

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    private static final class Tank {
        final int[] pos;
        final int size;
        final int height;
        final boolean isClippedMember;

        Tank(int[] pos, int size, int height, boolean isClippedMember) {
            this.pos = pos;
            this.size = size;
            this.height = height;
            this.isClippedMember = isClippedMember;
        }
    }

    static final class Result {
        final int tankCount;
        final long declaredCount;
        final boolean unboundedShape;
        final boolean incompleteGroup;
        private final Set<String> safePositions;
        private final Set<String> isolatedPositions;

        Result(int tankCount, long declaredCount, Set<String> safePositions, Set<String> isolatedPositions, boolean unboundedShape, boolean incompleteGroup) {
            this.tankCount = tankCount;
            this.declaredCount = declaredCount;
            this.safePositions = safePositions;
            this.isolatedPositions = isolatedPositions;
            this.unboundedShape = unboundedShape;
            this.incompleteGroup = incompleteGroup;
        }

        boolean hasMismatch() {
            return unboundedShape || incompleteGroup || safePositions.size() != tankCount;
        }

        int sanitize(ListTag blocks, ListTag palette) {
            int removed = 0;
            for (int index = blocks.size() - 1; index >= 0; index--) {
                CompoundTag block = blocks.getCompound(index);
                if (!isTank(block, palette)) continue;
                int[] pos = position(block);
                if (pos == null || !safePositions.contains(key(pos[0], pos[1], pos[2]))) {
                    blocks.remove(index);
                    removed++;
                } else {
                    // Rebuild from Create's safe-writer fields, not a deny-list.
                    // In particular Controller, Boiler and TankContent are never
                    // inherited from an uploaded schematic.
                    CompoundTag original = block.getCompound("nbt");
                    CompoundTag safe = Nbt.newCompoundTag();
                    safe.put("id", Nbt.stringTag("create:fluid_tank"));
                    if (isolatedPositions.contains(key(pos[0], pos[1], pos[2]))) {
                        safe.put("Window", Nbt.byteTag((byte) 1));
                        safe.put("Size", Nbt.intTag(1));
                        safe.put("Height", Nbt.intTag(1));
                        block.put("nbt", safe);
                        continue;
                    }
                    int width = original.getInt("Size");
                    int height = original.getInt("Height");
                    if (width > 0 && height > 0) {
                        safe.put("Window", Nbt.byteTag((byte) (original.getInt("Window") != 0 ? 1 : 0)));
                        safe.put("Size", Nbt.intTag(width));
                        safe.put("Height", Nbt.intTag(height));
                    }
                    block.put("nbt", safe);
                }
            }
            return removed;
        }
    }
}
