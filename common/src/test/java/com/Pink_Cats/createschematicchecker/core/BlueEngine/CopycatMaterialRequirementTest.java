package com.Pink_Cats.createschematicchecker.core.BlueEngine;

public final class CopycatMaterialRequirementTest {
    private CopycatMaterialRequirementTest() {
    }

    public static void main(String[] args) {
        check(CopycatMaterialRequirement.matches("minecraft:stone", "minecraft:stone", 1));
        check(!CopycatMaterialRequirement.matches("minecraft:stone", "minecraft:oak_planks", 1));
        check(!CopycatMaterialRequirement.matches("minecraft:stone", "minecraft:stone", 0));
        check(!CopycatMaterialRequirement.matches("minecraft:stone", "minecraft:air", 0));
        check(CopycatMaterialRequirement.matches("create:copycat_base", "minecraft:air", 0));
        check(!CopycatMaterialRequirement.matches("create:copycat_base", "minecraft:air", 1));
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Copycats material requirement regression failed");
        }
    }
}
