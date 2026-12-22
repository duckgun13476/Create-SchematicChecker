package com.Pink_Cats.createschematicchecker.mixin;

import com.simibubi.create.content.schematics.packet.SchematicUploadPacket;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import com.simibubi.create.content.schematics.table.SchematicTableMenu;
import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See the Forge 1.20.1 Create 6.0 counterpart for the security rationale. */
@Mixin(value = SchematicUploadPacket.class, remap = false)
public abstract class SchematicUploadPacketMixin {

    @Unique
    private static final int CSC_MAX_SCHEMATIC_PACKET_BYTES = 32767;

    @Shadow private int code;
    @Shadow private long size;
    @Shadow private String schematic;
    @Shadow private byte[] data;

    @Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true)
    private void csc$validateSchematicUpload(SimplePacketBase.Context context, CallbackInfo ci) {
        ServerPlayer player = context.getSender();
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
