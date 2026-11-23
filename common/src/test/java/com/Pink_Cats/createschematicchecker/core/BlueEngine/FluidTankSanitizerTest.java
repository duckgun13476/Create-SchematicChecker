package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;
import com.pinkcats.torque.layer.TorqueLayer;
import com.pinkcats.torque.layer.platform.Platform;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;

/** Harmless topology fixtures; no game state or exploit inputs. */
public final class FluidTankSanitizerTest {
    public static void main(String[] args) throws Exception {
        TorqueLayer.init((Platform) Proxy.newProxyInstance(Platform.class.getClassLoader(), new Class<?>[]{Platform.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "newCompoundTag": return compound(new HashMap<>());
                case "stringTag": case "intTag": case "byteTag": return scalar(String.valueOf(a[0]));
                default: throw new UnsupportedOperationException(m.getName());
            }
        }));
        ListTag palette = list(Collections.singletonList(compound(map("Name", scalar("create:fluid_tank")))));
        List<Tag> partial = new ArrayList<>();
        partial.add(tank(0, 0, 0, 2, 2));
        partial.add(tank(1, 0, 0, 0, 0));
        partial.add(tank(0, 0, 1, 0, 0));
        partial.add(tank(1, 0, 1, 0, 0));
        for (int x = 10; x < 14; x++) partial.add(tank(x, 0, 0, 1, 1));
        FluidTankSanitizer.Result result = FluidTankSanitizer.inspect(list(partial), palette);
        check(result.hasMismatch() && result.tankCount == 8, "clipped group is reported");
        check(positions(result, "isolatedPositions").size() == 4, "four clipped members are rebuilt");
        check(positions(result, "safePositions").size() == 8, "unrelated tanks retained");
        List<Tag> output = new ArrayList<>();
        output.add(tank(0, 0, 0, 2, 2));
        output.add(tank(1, 0, 0, 0, 0));
        output.add(tank(0, 0, 1, 0, 0));
        output.add(tank(1, 0, 1, 0, 0));
        for (int x = 10; x < 14; x++) output.add(tank(x, 0, 0, 1, 1));
        check(result.sanitize(list(output), palette) == 0 && output.size() == 8, "all uniquely claimed tanks retained");
        for (int i = 0; i < 4; i++) {
            CompoundTag data = ((CompoundTag) output.get(i)).getCompound("nbt");
            check(data.getInt("Size") == 1 && data.getInt("Height") == 1, "rebuilt tank is 1x1");
            check(!data.contains("Controller") && !data.contains("TankContent") && !data.contains("Boiler"), "rebuilt tank has no live data");
        }

        List<Tag> duplicate = new ArrayList<>(partial);
        duplicate.add(tank(1, 0, 0, 0, 0));
        result = FluidTankSanitizer.inspect(list(duplicate), palette);
        check(result.hasMismatch(), "duplicate reported");
        check(positions(result, "isolatedPositions").isEmpty(), "duplicate group not reconstructed");

        List<Tag> overlap = new ArrayList<>(partial);
        overlap.add(tank(1, 0, 1, 2, 2));
        result = FluidTankSanitizer.inspect(list(overlap), palette);
        check(result.hasMismatch(), "overlap reported");
        check(positions(result, "isolatedPositions").isEmpty(), "overlapping claims not reconstructed");
        check(result.sanitize(list(overlap), palette) == 5 && overlap.size() == 4,
                "ambiguous tanks removed and unrelated tanks preserved");

        List<Tag> complete = new ArrayList<>();
        complete.add(tank(0, 0, 0, 2, 1));
        complete.add(tank(1, 0, 0, 0, 0));
        complete.add(tank(0, 0, 1, 0, 0));
        complete.add(tank(1, 0, 1, 0, 0));
        result = FluidTankSanitizer.inspect(list(complete), palette);
        check(!result.hasMismatch(), "complete group accepted");
        check(result.sanitize(list(complete), palette) == 0, "complete group retained");
        CompoundTag controller = ((CompoundTag) complete.get(0)).getCompound("nbt");
        check(controller.getInt("Size") == 2 && controller.getInt("Height") == 1, "complete dimensions preserved");
        check(!controller.contains("TankContent") && !controller.contains("Boiler"), "complete group drops live state");
        if (args.length > 0) {
            List<Tag> sample = new ArrayList<>();
            for (String row : args[0].split(";")) {
                String[] v = row.split(",");
                sample.add(tank(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]),
                        Integer.parseInt(v[3]), Integer.parseInt(v[4])));
            }
            result = FluidTankSanitizer.inspect(list(sample), palette);
            check(result.hasMismatch() && result.tankCount == 53, "sample mismatch remains visible");
            check(positions(result, "safePositions").size() == 53, "all sample tanks retained");
            check(positions(result, "isolatedPositions").size() == 16, "sample clipped members rebuilt");
            check(result.sanitize(list(sample), palette) == 0 && sample.size() == 53, "sample tank positions retained");
            long standalone = sample.stream().map(tag -> ((CompoundTag) tag).getCompound("nbt"))
                    .filter(data -> data.getInt("Size") == 1 && data.getInt("Height") == 1).count();
            check(standalone == 17, "sample has 16 rebuilt plus one original standalone tank");
            System.out.println("Historical sample topology checks passed");
        }
        System.out.println("Fluid tank topology checks passed");
    }

    @SuppressWarnings("unchecked")
    private static Set<String> positions(FluidTankSanitizer.Result result, String name) throws Exception {
        Field field = result.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (Set<String>) field.get(result);
    }

    private static CompoundTag tank(int x, int y, int z, int size, int height) {
        Map<String, Tag> data = map("id", scalar("create:fluid_tank"));
        data.put("TankContent", scalar("untrusted-fluid"));
        data.put("Boiler", scalar("untrusted-state"));
        if (size > 0) { data.put("Size", scalar(Integer.toString(size))); data.put("Height", scalar(Integer.toString(height))); }
        else data.put("Controller", scalar("present"));
        Map<String, Tag> block = map("state", scalar("0"));
        block.put("pos", list(Arrays.asList(scalar(Integer.toString(x)), scalar(Integer.toString(y)), scalar(Integer.toString(z)))));
        block.put("nbt", compound(data));
        return compound(block);
    }

    private static Map<String, Tag> map(String key, Tag value) {
        Map<String, Tag> map = new HashMap<>(); map.put(key, value); return map;
    }
    private static Tag scalar(String value) {
        return (Tag) Proxy.newProxyInstance(Tag.class.getClassLoader(), new Class<?>[]{Tag.class}, (p, m, a) -> value);
    }
    private static CompoundTag compound(Map<String, Tag> values) {
        return (CompoundTag) Proxy.newProxyInstance(CompoundTag.class.getClassLoader(), new Class<?>[]{CompoundTag.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "get": return values.get(a[0]);
                case "getCompound": return values.get(a[0]);
                case "getInt": return values.containsKey(a[0]) ? Integer.parseInt(values.get(a[0]).toString()) : 0;
                case "getString": return values.containsKey(a[0]) ? values.get(a[0]).toString() : "";
                case "contains": return values.containsKey(a[0]);
                case "put": return values.put((String) a[0], (Tag) a[1]);
                default: throw new UnsupportedOperationException(m.getName());
            }
        });
    }
    private static ListTag list(List<Tag> values) {
        return (ListTag) Proxy.newProxyInstance(ListTag.class.getClassLoader(), new Class<?>[]{ListTag.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "size": return values.size();
                case "get": case "getCompound": return values.get((Integer) a[0]);
                case "remove": return values.remove((int) a[0]);
                default: throw new UnsupportedOperationException(m.getName());
            }
        });
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
