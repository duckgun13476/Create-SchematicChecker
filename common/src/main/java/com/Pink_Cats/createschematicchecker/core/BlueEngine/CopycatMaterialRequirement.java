package com.Pink_Cats.createschematicchecker.core.BlueEngine;

final class CopycatMaterialRequirement {
    private CopycatMaterialRequirement() {
    }

    static boolean matches(String materialId, String consumedItemId, int count) {
        if ("minecraft:air".equals(consumedItemId)) {
            return "create:copycat_base".equals(materialId) && count == 0;
        }
        return materialId.equals(consumedItemId) && count == 1;
    }
}
