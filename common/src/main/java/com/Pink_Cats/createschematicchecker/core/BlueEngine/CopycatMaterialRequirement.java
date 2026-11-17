package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import java.util.Set;

final class CopycatMaterialRequirement {
    private CopycatMaterialRequirement() {
    }

    static boolean matches(String materialId, String consumedItemId, int count) {
        if ("minecraft:air".equals(consumedItemId)) {
            return "create:copycat_base".equals(materialId) && count == 0;
        }
        return materialId.equals(consumedItemId) && count == 1;
    }

    static boolean isCovered(String materialId, Set<String> paidMaterials) {
        return "create:copycat_base".equals(materialId) || paidMaterials.contains(materialId);
    }

    static boolean shouldFilterUnknown(String materialId, String itemId, boolean materialKnown, boolean itemKnown) {
        return (!"create:copycat_base".equals(materialId) && !materialKnown)
                || (!"minecraft:air".equals(itemId) && !itemId.isEmpty() && !itemKnown);
    }
}
