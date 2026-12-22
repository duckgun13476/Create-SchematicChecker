package com.Pink_Cats.createschematicchecker.mixin;

import com.simibubi.create.content.schematics.packet.SchematicUploadPacket;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import com.simibubi.create.content.schematics.table.SchematicTableMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server-side authority for Create 6 schematic uploads.
 * Bound the packet byte-array allocation ceiling to Create's maxSchematicPacketSize limit (32767)
 * and require an active, still-valid SchematicTableMenu before accepting upload initiation.
 */
@Mixin(value = SchematicUploadPacket.class, remap = false)
public abstract class SchematicUploadPacketMixin {

    @Unique
    private static final int CSC_MAX_SCHEMATIC_PACKET_BYTES = 32767;

    @Shadow @Final private int code;
    @Shadow @Final private long size;
    @Shadow @Final private String schematic;
    @Shadow @Final private byte[] data;

    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = Integer.MAX_VALUE), require = 0)
    private static int csc$boundUploadPacketAllocation(int createLimit) {
        return Math.min(createLimit, CSC_MAX_SCHEMATIC_PACKET_BYTES);
    }

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void csc$validateSchematicUpload(ServerPlayer player, CallbackInfo ci) {
        if (player == null || player.isRemoved() || player.isSpectator()) {
            ci.cancel();
            return;
        }
        if (schematic == null || schematic.isBlank()) {
            ci.cancel();
            return;
        }

        if (code == SchematicUploadPacket.BEGIN) {
            if (size <= 0L) {
                ci.cancel();
                return;
            }
            if (!(player.containerMenu instanceof SchematicTableMenu menu) || !menu.stillValid(player)) {
                ci.cancel();
                return;
            }
            SchematicTableBlockEntity table = menu.contentHolder;
            if (table == null || table.isRemoved() || table.isUploading
                    || !player.level().isLoaded(table.getBlockPos())) {
                ci.cancel();
                return;
            }
            if (!menu.canWrite()) {
                ci.cancel();
                return;
            }
            Slot inputSlot = menu.getSlot(0);
            ItemStack inputStack = inputSlot.getItem();
            if (inputStack.isEmpty() || !inputSlot.mayPlace(inputStack)
                    || !table.inventory.getStackInSlot(1).isEmpty()) {
                ci.cancel();
            }
            return;
        }

        if (code == SchematicUploadPacket.WRITE) {
            if (data == null || data.length > CSC_MAX_SCHEMATIC_PACKET_BYTES) {
                ci.cancel();
            }
            return;
        }

        if (code != SchematicUploadPacket.FINISH) {
            ci.cancel();
        }
    }
}
