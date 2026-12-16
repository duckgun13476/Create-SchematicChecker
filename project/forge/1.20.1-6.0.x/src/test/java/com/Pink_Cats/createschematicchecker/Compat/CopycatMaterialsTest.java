package com.Pink_Cats.createschematicchecker.Compat;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType.CONSUME;

public final class CopycatMaterialsTest {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ItemRequirement base = new ItemRequirement(CONSUME, new ItemStack(Items.STICK));
        CompoundTag single = new CompoundTag();
        single.put("Material", material("create:copycat_base"));
        check(CopycatMaterials.include(base, single), Items.STICK);
        single.put("Material", material("minecraft:stone"));
        check(CopycatMaterials.include(base, single), Items.STICK, Items.STONE);

        CompoundTag parts = new CompoundTag();
        CompoundTag multi = new CompoundTag();
        multi.put("material_data", parts);
        parts.put("top", part("minecraft:stone"));
        parts.put("bottom", part("create:copycat_base"));
        check(CopycatMaterials.include(base, multi), Items.STICK, Items.STONE);
        parts.put("bottom", part("minecraft:stone"));
        check(CopycatMaterials.include(base, multi), Items.STICK, Items.STONE);
        parts.put("bottom", part("minecraft:grass_block"));
        ItemRequirement partial = new ItemRequirement(CONSUME,
                List.of(new ItemStack(Items.STICK), new ItemStack(Items.STONE)));
        check(CopycatMaterials.include(partial, multi), Items.STICK, Items.STONE, Items.GRASS_BLOCK);
        check(partial, Items.STICK, Items.STONE);
        ItemRequirement both = CopycatMaterials.include(base, multi);
        check(both, Items.STICK, Items.STONE, Items.GRASS_BLOCK);
        check(CopycatMaterials.include(both, multi), Items.STICK, Items.STONE, Items.GRASS_BLOCK);
        check(base, Items.STICK);
        // A board can require several pieces of its base item, independently of its finishes.
        ItemRequirement board = new ItemRequirement(CONSUME, new ItemStack(Items.STICK, 4));
        ItemRequirement decorated = CopycatMaterials.include(board, multi);
        checkBoard(decorated);
        checkBoard(CopycatMaterials.include(decorated, multi));
        if (board.getRequiredItems().size() != 1 || board.getRequiredItems().get(0).stack.getCount() != 4)
            throw new AssertionError("Original board cost changed");
        parts.put("bottom", part("missing:material"));
        if (!CopycatMaterials.include(base, multi).isInvalid())
            throw new AssertionError("Unknown material accepted");
    }

    private static void checkBoard(ItemRequirement cost) {
        var totals = new java.util.HashMap<Item, Integer>();
        for (var entry : cost.getRequiredItems()) {
            if (entry.usage != CONSUME)
                throw new AssertionError("Expected consumable cost");
            totals.merge(entry.stack.getItem(), entry.stack.getCount(), Integer::sum);
        }
        if (!totals.equals(java.util.Map.of(Items.STICK, 4, Items.STONE, 1, Items.GRASS_BLOCK, 1)))
            throw new AssertionError("Unexpected board cost: " + totals);
    }

    private static CompoundTag material(String name) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        return tag;
    }

    private static CompoundTag part(String name) {
        CompoundTag tag = new CompoundTag();
        tag.put("material", material(name));
        return tag;
    }

    private static void check(ItemRequirement cost, Item... expected) {
        List<Item> actual = cost.getRequiredItems().stream()
                .filter(entry -> entry.usage == CONSUME && entry.stack.getCount() == 1)
                .map(entry -> entry.stack.getItem()).toList();
        if (cost.getRequiredItems().size() != expected.length || !actual.containsAll(List.of(expected)))
            throw new AssertionError("Unexpected material cost: " + actual);
    }
}
