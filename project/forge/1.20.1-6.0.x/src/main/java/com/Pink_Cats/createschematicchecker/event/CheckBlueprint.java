package com.Pink_Cats.createschematicchecker.event;

import com.Pink_Cats.createschematicchecker.Compat.PendingSchematicStore;
import com.Pink_Cats.createschematicchecker.Compat.pattern_schematics.PatternSchematicsCompat;
import com.Pink_Cats.createschematicchecker.core.BlueCore;
import com.Pink_Cats.createschematicchecker.lang.Message;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;

import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.translateDirect;

public class CheckBlueprint {
    private final BlueCore checker;

    public CheckBlueprint(BlueCore checker) {
        this.checker = checker;
    }

    @SubscribeEvent
    public void OnSchematicUpload(SchematicUploadEvent event) {
        ServerPlayer player = event.Player;
        if (player == null || player.getServer() == null) return;

        String playerName = player.getGameProfile().getName();
        BlueprintUploadProcessor processor = new BlueprintUploadProcessor(
                checker,
                (id, pass, removedMalformedBeltCount) ->
                        applyResult(player, id, pass, removedMalformedBeltCount),
                CheckBlueprint::broadcast,
                CheckBlueprint::ExecuteSomeCmd,
                message -> runOnServerMainThread(player, () -> notifyCorrupt(player, message))
        );
        SchematicScanTasks.submit(
                () -> processor.handle(event.SchematicPath, event.SchematicId, playerName),
                () -> applyResult(player, event.SchematicPath, false)
        );
    }

    @SubscribeEvent
    public void serverTickEvent(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) return;
        ServerTickTasks.tick();
    }

    private void runOnServerMainThread(ServerPlayer player, Runnable task) {
        if (player == null || player.getServer() == null) return;

        if (player.getServer().isSameThread()) {
            task.run();
        } else {
            player.getServer().execute(task);
        }
    }

    private void applyResult(ServerPlayer player, String id, boolean pass) {
        applyResult(player, id, pass, 0);
    }

    private void applyResult(ServerPlayer player, String id, boolean pass, int removedMalformedBeltCount) {
        runOnServerMainThread(player,
                () -> applyResultOnServerThread(player, id, pass, removedMalformedBeltCount));
    }

    private void applyResultOnServerThread(ServerPlayer player, String id, boolean pass,
                                           int removedMalformedBeltCount) {
        var list = ModList.get();
        boolean hasPattern = list != null && list.isLoaded("create_pattern_schematics");
        PendingSchematicStore.PendingMeta meta = PendingSchematicStore.takeMeta(id);
        ItemStack pending = PendingSchematicStore.takeStack(id);
        Message.diag("[Diag][CheckBlueprint][APPLY] id=" + id
                + ", pass=" + pass
                + ", hasMeta=" + (meta != null)
                + ", hasPending=" + (pending != null && !pending.isEmpty())
                + ", hasPattern=" + hasPattern);

        if (meta == null || pending == null || pending.isEmpty()) {
            Message.diag("[Diag][CheckBlueprint][APPLY] meta/pending missing for id=" + id);
            PendingSchematicStore.drop(id);
            return;
        }

        Level world = player.getServer().getLevel(meta.dim);
        if (world == null) {
            Message.diag("[Diag][CheckBlueprint][APPLY] world missing for id=" + id + ", dim=" + meta.dim.location());
            return;
        }

        BlockEntity blockEntity = world.getBlockEntity(meta.pos);
        SchematicTableBlockEntity table = blockEntity instanceof SchematicTableBlockEntity found ? found : null;
        if (table == null) {
            Message.diag("[Diag][CheckBlueprint][APPLY] table missing for id=" + id + ", pos=" + meta.pos);
        } else if (table.isRemoved()) {
            Message.diag("[Diag][CheckBlueprint][APPLY] table removed for id=" + id + ", pos=" + meta.pos);
            table = null;
        }
        if (pass) {
            Message.diag("[Diag][CheckBlueprint][APPLY] restoring slot1 for id=" + id + ", stack=" + pending);
            if (table != null && table.inventory.getStackInSlot(1).isEmpty()) {
                table.inventory.setStackInSlot(1, pending);
            } else {
                deliverFallback(player, world, meta.pos, pending);
            }
            if (removedMalformedBeltCount > 0) {
                notifyRemovedBelts(player, removedMalformedBeltCount);
            }
            return;
        }

        Message.diag("[Diag][CheckBlueprint][APPLY] rejecting upload for id=" + id + ", hasPattern=" + hasPattern);
        ItemStack refund;
        if (hasPattern && PatternSchematicsCompat.isPatternSchematicItem(pending.getItem())) {
            ItemStack empty = PatternSchematicsCompat.getEmptyPatternSchematicStack();
            refund = empty.isEmpty() ? AllItems.EMPTY_SCHEMATIC.asStack() : empty;
        } else {
            refund = AllItems.EMPTY_SCHEMATIC.asStack();
        }
        if (table != null && table.inventory.getStackInSlot(0).isEmpty()) {
            table.inventory.setStackInSlot(0, refund);
        } else {
            deliverFallback(player, world, meta.pos, refund);
        }
    }

    private static void deliverFallback(ServerPlayer player, Level world, BlockPos pos, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (player != null && !player.isRemoved() && !player.hasDisconnected()) {
            player.getInventory().placeItemBackInInventory(stack);
        } else {
            Containers.dropItemStack(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        }
    }

    public static List<ServerPlayer> getAllOnlinePlayers() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return new ArrayList<>();
        return new ArrayList<>(server.getPlayerList().getPlayers());
    }

    private static void notifyCorrupt(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
    }

    private static void notifyRemovedBelts(ServerPlayer player, int count) {
        String message = String.format(translateDirect("csc.belt.idOnlyPlayer"), count);
        player.sendSystemMessage(Component.literal(message));
    }

    public static void broadcast(String playerBlueprintId, String playerName) {
        for (final Player player : getAllOnlinePlayers()) {
            player.sendSystemMessage(
                    Component.literal(
                                    translateDirect("console.CheatOutput") + playerName +
                                            translateDirect("console.CheatOutput2") + playerBlueprintId
                            )
                            .setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD)));
        }
    }

    public static void ExecuteSomeCmd(String playerBlueprintId, String playerName) {
        String command = "";
    }
}
