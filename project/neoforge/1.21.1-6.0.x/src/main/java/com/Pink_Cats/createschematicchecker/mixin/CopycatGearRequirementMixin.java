package com.Pink_Cats.createschematicchecker.mixin;

import com.Pink_Cats.createschematicchecker.Compat.CopycatGearMaterials;
import com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SchematicPrinter.class, remap = false)
public abstract class CopycatGearRequirementMixin {
    @Shadow private SchematicLevel blockReader;
    @Shadow public abstract BlockPos getCurrentTarget();
    @Shadow public abstract SchematicPrinter.PrintStage getPrintStage();

    @Inject(method = "getCurrentRequirement", at = @At("RETURN"), cancellable = true, remap = false)
    private void csc$includeGearMaterials(CallbackInfoReturnable<ItemRequirement> result) {
        if (!ConfigRegister.enable_csc || getPrintStage() == SchematicPrinter.PrintStage.ENTITIES)
            return;

        // Read the same entity as handleCurrentTarget, not the fresh one used for the base cost.
        BlockPos target = getCurrentTarget();
        var id = BuiltInRegistries.BLOCK.getKey(blockReader.getBlockState(target).getBlock());
        if (!id.getNamespace().equals("copycats") || !id.getPath().equals("copycat_large_cogwheel"))
            return;

        BlockEntity entity = blockReader.getBlockEntity(target);
        result.setReturnValue(entity == null ? ItemRequirement.INVALID
                : CopycatGearMaterials.include(result.getReturnValue(), entity.saveWithoutMetadata(blockReader.registryAccess())));
    }
}
