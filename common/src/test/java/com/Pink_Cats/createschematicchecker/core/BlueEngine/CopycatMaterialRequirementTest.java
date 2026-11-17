package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import java.util.Collections;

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
        check(CopycatMaterialRequirement.isCovered("create:copycat_base", Collections.<String>emptySet()));
        check(CopycatMaterialRequirement.isCovered("minecraft:stone", Collections.singleton("minecraft:stone")));
        check(!CopycatMaterialRequirement.isCovered("minecraft:oak_planks", Collections.singleton("minecraft:stone")));
        check(!CopycatMaterialRequirement.isCovered("minecraft:stone", Collections.<String>emptySet()));
        check(CopycatMaterialRequirement.shouldFilterUnknown("missing:block", "missing:block", false, false));
        check(CopycatMaterialRequirement.shouldFilterUnknown("minecraft:stone", "missing:item", true, false));
        check(CopycatMaterialRequirement.shouldFilterUnknown("missing:block", "minecraft:air", false, true));
        check(!CopycatMaterialRequirement.shouldFilterUnknown("create:copycat_base", "minecraft:air", false, true));
        check(!CopycatMaterialRequirement.shouldFilterUnknown("minecraft:stone", "minecraft:stone", true, true));
        check(!CopycatMaterialRequirement.shouldFilterUnknown("aeronautics:pearlescent_levitite", "aeronautics:pearlescent_levitite", true, true));
        check(CopycatMaterialRequirement.matches("aeronautics:pearlescent_levitite", "aeronautics:pearlescent_levitite", 1));
        check(CopycatMaterialRequirement.shouldFilterUnknown("aeronautics:pearlescent_levitite", "aeronautics:pearlescent_levitite", false, false));
        check(!CopycatMaterialRequirement.shouldFilterUnknown("minecraft:stone", "minecraft:air", true, true));
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Copycats material requirement regression failed");
        }
    }
}
