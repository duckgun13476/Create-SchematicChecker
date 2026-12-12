package com.Pink_Cats.createschematicchecker.Compat;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType.CONSUME;

public final class CopycatGearMaterials {
    private CopycatGearMaterials() {}

    public static ItemRequirement include(ItemRequirement original, CompoundTag data) {
        if (original.isInvalid() || original.isEmpty())
            return original;

        // Copycats shares a material between parts. Derive cost from the registry,
        // not from the saved inventory count. Create remains the sole consumer.
        CompoundTag parts = data.getCompound("material_data");
        Set<Item> missing = new LinkedHashSet<>();
        for (String part : List.of("cogwheel", "shaft")) {
            String name = parts.getCompound(part).getCompound("material").getString("Name");
            if ("create:copycat_base".equals(name))
                continue;
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id))
                return ItemRequirement.INVALID;
            Item item = BuiltInRegistries.BLOCK.get(id).asItem();
            if (item == Items.AIR)
                return ItemRequirement.INVALID;
            missing.add(item);
        }
        for (StackRequirement cost : original.getRequiredItems()) {
            if (cost.usage == CONSUME && !cost.stack.isEmpty())
                missing.remove(cost.stack.getItem());
        }
        if (missing.isEmpty())
            return original;

        List<StackRequirement> costs = new ArrayList<>(original.getRequiredItems());
        for (Item item : missing)
            costs.add(new StackRequirement(new ItemStack(item), CONSUME));
        return new ItemRequirement(costs);
    }
}
