package com.Pink_Cats.createschematicchecker.core.BlueEngine;

import com.Pink_Cats.createschematicchecker.core.BlueEngine.checks.ClipboardSanitizer;
import com.Pink_Cats.createschematicchecker.core.BlueEngine.checks.IllegalEnchantmentScanner;
import com.Pink_Cats.createschematicchecker.core.BlueEngine.checks.TripwireDuperScanner;
import com.Pink_Cats.createschematicchecker.lang.Message;
import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.ListTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Nbt;
import com.pinkcats.torque.layer.net.minecraft.nbt.Tag;
import com.pinkcats.torque.layer.net.minecraft.core.registries.BuiltInRegistries;
import com.pinkcats.torque.layer.net.minecraft.resources.ResourceLocation;
import com.pinkcats.torque.layer.net.minecraft.world.item.Item;
import com.pinkcats.torque.layer.TorqueLayer;

import java.util.*;

import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.*;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.BlockSweeper.ClearBanBlock;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.BlockSweeper.TagSweepHelper;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.TagFunc.PaletteGetId;
import static com.Pink_Cats.createschematicchecker.core.ChainEngine.ConveyorInterface.StringPickHalfPos;
import static com.Pink_Cats.createschematicchecker.core.ChainEngine.ConveyorInterface.StringPickPos;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.NbtInterFace.*;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.StrFunc.*;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.TagFunc.BlockGetId;
import static com.Pink_Cats.createschematicchecker.core.attach.Math.StringToInt;
import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.translateDirect;

public class NbtFunc {
    //test para
    boolean TEST_DEBUG_ID = false;



    public Map<String, Object> NBTCheck(CompoundTag nbt_data,List<String> CheatLog)//鏍￠獙 NBT
    {
        Map<String, Object> result = new HashMap<>();
        Map<String, Object> paletteItemResult;
        Map<String, Object> blockResult;
        Map<String, Object> entityResult;

        boolean Cheat = false;
        boolean Problem = false;
        boolean IsNotMatch = false;
        boolean CannotCheck = false;
        boolean WhiteListModFiltered = false;
        int RemovedMalformedBeltCount = 0;
        //PinkCats Inject
        try {
            int illegalEnchantmentCount = IllegalEnchantmentScanner.collect(nbt_data, CheatLog);
            if (illegalEnchantmentCount > 0) {
                Cheat = true;
            }

            // 鎻愬彇 palette 淇℃伅

            ListTag palette = nbt_data.getList("palette", 10); // 10 琛ㄧず CompoundTag 绫诲瀷
            ListTag paletteBlocks = nbt_data.getList("blocks", 10);
            Set<Integer> referencedPaletteStates = new HashSet<>();
            boolean paletteReferencesKnown = true;
            for (Tag rawBlock : paletteBlocks) {
                if (!(rawBlock instanceof CompoundTag)) {
                    paletteReferencesKnown = false;
                    break;
                }
                CompoundTag block = (CompoundTag) rawBlock;
                if (block.isEmpty()) {
                    continue; // Orphan entries are removed before block validation.
                }
                Tag state = block.get("state");
                if (state == null) {
                    paletteReferencesKnown = false;
                    break;
                }
                try {
                    referencedPaletteStates.add(Integer.parseInt(state.toString()));
                } catch (NumberFormatException ex) {
                    paletteReferencesKnown = false;
                    break;
                }
            }
            for (int i = 0; i < palette.size(); i++) {
                CompoundTag paletteItem = palette.getCompound(i);
                if (paletteItem.get("Name") == null) {
                    // Vanilla StructureTemplate reads a palette entry without Name as air.
                    // Canonicalize it so the scanner observes the same state as Create.
                    paletteItem.putString("Name", "minecraft:air");
                    palette.set(i, paletteItem);
                    Message.diag("[Diag][NbtFunc][PALETTE] normalized unnamed entry to minecraft:air at index=" + i);
                } else if (paletteItem.getString("Name").isEmpty()) {
                    if (paletteReferencesKnown && !referencedPaletteStates.contains(i)) {
                        // This malformed entry cannot affect any printed block.
                        paletteItem.putString("Name", "minecraft:air");
                        palette.set(i, paletteItem);
                    } else {
                        CannotCheck = true;
                        CheatLog.add("Malformed palette entry at index " + i + ": empty Name");
                        Message.FW("Malformed schematic palette entry at index " + i + ": empty Name");
                        break;
                    }
                }
                paletteItemResult = BaseBlockHandle(paletteItem, "palette", palette, i,CheatLog);
                paletteItem = S_tag(paletteItemResult.get("Data"));
                Cheat = S_bool(paletteItemResult.get("Cheat")) || Cheat;
                WhiteListModFiltered = S_bool(paletteItemResult.get("WhiteListModFiltered")) || WhiteListModFiltered;

                IsNotMatch = S_bool(paletteItemResult.get("IsNotMatch")) || IsNotMatch;
                if (paletteItem != null) {
                    palette.set(i, paletteItem);
                }
            }

            if (CannotCheck) {
                result.put("CannotCheck", true);
                result.put("Problem", false);
                result.put("nbt_data", nbt_data);
                result.put("Cheat", false);
                result.put("WhiteListModFiltered", WhiteListModFiltered);
                return result;
            }

            // 鎻愬彇 blocks 淇℃伅
            ListTag blocks = nbt_data.getList("blocks", 10); // 10 琛ㄧず CompoundTag 绫诲瀷

            List<Object[]> beltList = new ArrayList<>();
            int idOnlyBeltCount = 0;

            List<int[]> Location = new ArrayList<>();
            List<List<int[]>> Destination = new ArrayList<>();

            List<int[]> CrafterPos = new ArrayList<>();
            List<int[]> CrafterPosFlow = new ArrayList<>();
            List<ListTag> CrafterBlocks = new ArrayList<>();
            List<Integer> IsCraftController = new ArrayList<>();
            List<CompoundTag> CrafterInputs = new ArrayList<>();
            List<CompoundTag> CrafterEntityData = new ArrayList<>();


            // An empty compound has no position or palette state and cannot
            // represent a Minecraft block (including air). It is an orphaned
            // schematic list entry, so discard it before normal validation.
            for (int i = blocks.size() - 1; i >= 0; i--) {
                if (blocks.getCompound(i).isEmpty()) {
                    blocks.remove(i);
                }
            }

            for (int i = 0; i < blocks.size(); i++) {
                try {
                    CompoundTag block = blocks.getCompound(i);
                    String id = BlockGetId(block, palette);
                    String placedId = placedBlockId(block, palette);
                    // A chest with no block-entity id cannot be trusted. Keep the
                    // placed chest, but discard all of its unverified payload.
                    if ("minecraft:chest".equals(placedId)
                            && block.get("nbt") instanceof CompoundTag
                            && !block.getCompound("nbt").contains("id")) {
                        block.remove("nbt");
                    }
                    int crafterIndex = -1;
                    boolean idOnlyBelt = false;
                    blockCounts.put(id, blockCounts.getOrDefault(id, 0) + 1);
                    Message.diag("[Diag][NbtFunc][BLOCK] index=" + i
                            + ", id=" + id
                            + ", size=" + block.size()
                            + ", pos=" + block.get("pos"));

                    //sign
                    if (id.equals("minecraft:sign")) {
                        String nbt = Objects.requireNonNull(block.toString());
                        if (nbt.contains("run_command")) {
                            Cheat = true;
                            CheatLog.add(translateDirect("console.cheat.sign") + "[" + nbt + "]");

                        }

                    }


                    //clipboard
                    if (id.equals("createbigcannons:fuzed_block")) {
                        CompoundTag fuzedBlockNbt = block.getCompound("nbt");
                        Tag legacyFuzeId = fuzedBlockNbt.getCompound("Fuze").get("id");
                        if (legacyFuzeId != null) {
                            String insideId = legacyFuzeId.toString();
                            if (!insideId.contains("createbigcannons:")) {
                                Cheat = true;
                                CheatLog.add(translateDirect("console.cheat.createbigcannons") + "[" + insideId + "]");
                            }
                        } else {
                            ListTag fuzes = fuzedBlockNbt.getCompound("components")
                                    .getList("createbigcannons:fuze", 10);
                            if (fuzes.size() == 0) {
                                // CBB permits an un-fuzed shell and serializes it as an empty components tag.
                                if (!fuzedBlockNbt.getCompound("components").isEmpty()) {
                                    throw new IllegalArgumentException("Fuzed block has components but no createbigcannons:fuze entry");
                                }
                            } else {
                                for (Tag fuzeEntry : fuzes) {
                                    Tag fuzeId = ((CompoundTag) fuzeEntry).getCompound("item").get("id");
                                    if (fuzeId == null) {
                                        throw new IllegalArgumentException("Fuzed block component has no item id");
                                    }
                                    String insideId = fuzeId.toString();
                                    if (!insideId.contains("createbigcannons:")) {
                                        Cheat = true;
                                        CheatLog.add(translateDirect("console.cheat.createbigcannons") + "[" + insideId + "]");
                                    }
                                }
                            }
                        }
                    }


                    //createbigcannons:fuzed_block
                    if (id.equals("create:clipboard")) {
                        String nbt = Objects.requireNonNull(block.toString());
                        boolean hasAttributeModifiers = nbt.contains("AttributeModifiers:");
                        boolean hasAttributeName = nbt.contains("AttributeName:");
                        boolean hasUsingConvertsTo = nbt.contains("using_converts_to");
                        boolean hasBundleContents = nbt.contains("bundle_contents");
                        boolean hasModifiers = nbt.contains("modifiers:");
                        boolean hasInfinityAmount = nbt.contains("amount:infinityd");
                        boolean hasContainer = nbt.contains("minecraft:container");
                        Message.diag("[Diag][NbtFunc][CLIPBOARD] index=" + i + ", nbt=" + nbt);
                        Message.diag("[Diag][NbtFunc][CLIPBOARD_FLAGS] index=" + i
                                + ", AttributeModifiers=" + hasAttributeModifiers
                                + ", AttributeName=" + hasAttributeName
                                + ", using_converts_to=" + hasUsingConvertsTo
                                + ", bundle_contents=" + hasBundleContents
                                + ", modifiers=" + hasModifiers
                                + ", amount:infinityd=" + hasInfinityAmount
                                + ", minecraft:container=" + hasContainer);

                        boolean clipboardSanitized = ClipboardSanitizer.sanitize(block);
                        boolean hasDangerousClipboardTag = hasAttributeModifiers || hasAttributeName ||
                                hasUsingConvertsTo ||
                                hasBundleContents ||
                                hasModifiers ||
                                hasInfinityAmount ||
                                hasContainer;
                        if (hasDangerousClipboardTag) {
                            Cheat = true;
                            CheatLog.add(translateDirect("console.cheat.clipboard"));
                            CheatLog.add("- before: " + nbt);
                            if (clipboardSanitized) {
                                CheatLog.add("- after: " + block);
                            }

                        } else if (clipboardSanitized) {
                            Message.diag("[Diag][NbtFunc][CLIPBOARD_SANITIZED] index=" + i
                                    + ", before=" + nbt
                                    + ", after=" + block);
                        }
                    }


                    //belt matcher
                    // A valid schematic export may omit every belt block-entity tag.
                    // Only belts with serialized data can participate in the
                    // controller/length consistency check; missing length or index
                    // follows the existing malformed-belt removal/rejection policy.
                    if (id.equals("create:belt") && !block.getCompound("nbt").isEmpty()) {
                        CompoundTag beltNbt = block.getCompound("nbt");
                        if ("create:belt".equals(beltNbt.getString("id"))
                                && (!beltNbt.contains("Length") || !beltNbt.contains("Index"))) {
                            idOnlyBeltCount++;
                            idOnlyBelt = true;
                        } else {
                            String Controller = BeltControllerKey(block);
                            int Length = StringToInt(String.valueOf(beltNbt.get("Length")));
                            int Index = StringToInt(String.valueOf(beltNbt.get("Index")));
                            boolean isSame = false;
                            for (Object[] item : beltList) {
                                if (Controller.equals(item[0])) {
                                    isSame = true;
                                    item[3] = (int) item[3] + 1;
                                }
                            }
                            if (!isSame) {
                                Object[] newItem = {Controller, Length, Index, 1};
                                beltList.add(newItem);
                            }
                        }
                    }

                    //create:chain_conveyor
                    if (id.equals("create:chain_conveyor")
                            || placedBlockId(block, palette).equals("create:chain_conveyor")) {

                        int[] SelfPos = StringPickPos(String.valueOf(block.get("pos")));
                        List<int[]> connectionList = new ArrayList<>();
                        ListTag Connections = (ListTag) block.getCompound("nbt").get("Connections");

                        if (Connections != null) {
                            for (Tag connection : Connections) {
                                String pick_pos = connection.toString();
                                pick_pos = pick_pos.replaceAll("[I;]", "");
                                int[] Connection = StringPickPos(pick_pos);
                                connectionList.add(Connection);

                            }

                        }


                        if (Connections != null) {
                            Destination.add(connectionList);
                            Location.add(SelfPos);

                        }

                    }

                    //create:crafter
                    if (id.equals("create:mechanical_crafter") || placedId.equals("create:mechanical_crafter")) {
                        if (placedId.equals("create:mechanical_crafter")
                                && !"create:mechanical_crafter".equals(block.getCompound("nbt").getString("id"))) {
                            Cheat = true;
                            CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                        }
                        int[] SelfPos = StringPickPos(String.valueOf(block.get("pos")));
                        String Input = String.valueOf(block.getCompound("nbt").getCompound("ConnectedInput").get("Controller")).replaceAll("[b]", "");
                        int IsController = StringToInt(Input);
                        CompoundTag connection = block.getCompound("nbt").getCompound("ConnectedInput");
                        Tag rawConnections = connection.get("Data");
                        ListTag Connections = rawConnections instanceof ListTag ? (ListTag) rawConnections : null;
                        // Create reads only compound entries from Data. A list of another tag type
                        // is treated as empty, then Create defaults this crafter to its own input.
                        if (Connections == null || Connections.size() == 0
                                || !(Connections.get(0) instanceof CompoundTag)) {
                            connection.remove("Data");
                            connection.put("Controller", TagByte((byte) 1));
                            Connections = null;
                            IsController = 1;
                        }


                        CrafterPos.add(SelfPos);
                        CrafterBlocks.add(Connections);
                        IsCraftController.add(IsController);
                        CrafterInputs.add(connection);
                        CrafterEntityData.add(block.getCompound("nbt"));
                        crafterIndex = CrafterPos.size() - 1;
                    }

                    //CopyCats Check
                    if (id.startsWith("copycats:") || placedId.startsWith("copycats:")) {
                        if (placedId.startsWith("copycats:")
                                && block.getCompound("nbt").contains("id")
                                && !id.startsWith("copycats:")) {
                            Cheat = true;
                            CheatLog.add(translateDirect("console.cheat.copycats") + "[block entity id mismatch]");
                        }

                        if (!block.getCompound("nbt").toString().equals("{}")) {

                            CompoundTag material = block.getCompound("nbt").getCompound("material_data");
                            if (material.isEmpty()) {
                                material = block.getCompound("nbt").getCompound("Material");

                                String inside_material = NoQuotes(Objects.requireNonNull(material.get("Name")).toString());

                                CompoundTag Item = block.getCompound("nbt")
                                        .getCompound("Item");

                                if ("create:copycat_base".equals(inside_material)
                                        && !Item.isEmpty() && Item.get("id") == null) {
                                    normalizeEmptyCopycatItem(Item, copycatCountKey());
                                }
                                String itemId = Item.getString("id");
                                if (CopycatMaterialRequirement.shouldFilterUnknown(inside_material, itemId,
                                        isKnownCopycatItem(inside_material), isKnownCopycatItem(itemId))) {
                                    clearUnknownCopycatMaterial(material, Item);
                                    block.getCompound("nbt").put("Item", Item);
                                    WhiteListModFiltered = true;
                                } else if (!Item.toString().equals("{}")) {
                                    Tag count = Item.get("Count");
                                    String countKey = "Count";
                                    if (count == null) {
                                        count = Item.get("count");
                                        countKey = "count";
                                    }
                                    if (count == null) {
                                        countKey = "Count";
                                    }

                                    int consumedItem_count = count == null ? 0 : StringToInt(
                                            count.toString().replaceAll("[b;]", ""));


                                    String consumedItem_id = NoQuotes(block.getCompound("nbt")
                                            .getCompound("Item").get("id").toString());


                                    boolean consumedItemIsAir = consumedItem_id.equals("minecraft:air");
                                    // Copycats uses copycat_base plus an empty stack as its unfilled-material sentinel.
                                    // An unfilled base has no material requirement regardless of the serialized
                                    // air count. Remove any attached item NBT as well as the invalid count.
                                    if (consumedItemIsAir && inside_material.equals("create:copycat_base")) {
                                        normalizeEmptyCopycatItem(Item, countKey);
                                        consumedItem_count = 0;
                                    }
                                    // A non-base layer with an air consumed item would otherwise be printed without
                                    // a material requirement. Repair the serialized stack to the layer material so
                                    // Copycats charges the same item that it displays.
                                    if (consumedItemIsAir && !inside_material.equals("create:copycat_base")
                                            && count != null && isKnownCopycatItem(inside_material)) {
                                        normalizeCopycatConsumedItem(Item, inside_material, copycatCountKey());
                                        consumedItem_id = inside_material;
                                        consumedItem_count = 1;
                                        consumedItemIsAir = false;
                                    }
                                    int expectedCount = consumedItemIsAir ? 0 : 1;
                                    if (!CopycatMaterialRequirement.matches(inside_material, consumedItem_id, consumedItem_count)
                                            || (!consumedItemIsAir && !isKnownCopycatItem(consumedItem_id))) {
                                        CompoundTag replace = block.getCompound("nbt")
                                                .getCompound("Item");
                                        replace.put("id", TagString("minecraft:air"));
                                        replace.put(countKey, TagByte((byte) 0));

                                        CompoundTag replace2 = block.getCompound("nbt").getCompound("Material");
                                        replace2.put("Name", TagString("minecraft:air"));

                                        CheatLog.add(translateDirect("console.cheat.copycats") + "[" + consumedItem_count + "|" + expectedCount + "][" + consumedItem_id + "|" + inside_material + "]");
                                        Cheat = true;
                                    } else if (!consumedItemIsAir) {
                                        normalizeCopycatConsumedItem(Item, consumedItem_id, copycatCountKey());
                                    }


                                } else if (!inside_material.equals("create:copycat_base")) {
                                    if (isKnownCopycatItem(inside_material)) {
                                        normalizeCopycatConsumedItem(Item, inside_material, copycatCountKey());
                                        block.getCompound("nbt").put("Item", Item);
                                    } else {
                                        CheatLog.add(translateDirect("console.cheat.copycats") + "[missing consumedItem][" + inside_material + "]");
                                        Cheat = true;
                                    }
                                }

                            } else {

                                // Copycats stores one consumed item for each distinct material item,
                                // not one for every face. Collect already-paid materials before
                                // interpreting empty stacks; compound key order is not authoritative.
                                Set<String> paidMaterials = new HashSet<>();
                                for (String key : material.getAllKeys()) {
                                    CompoundTag layer = material.getCompound(key);
                                    String layerMaterial = layer.getCompound("material").getString("Name");
                                    CompoundTag layerItem = layer.getCompound("consumedItem");
                                    String layerItemId = layerItem.getString("id");
                                    Tag layerCount = layerItem.get("Count");
                                    if (layerCount == null) layerCount = layerItem.get("count");
                                    if (layerCount != null && layerMaterial.equals(layerItemId)
                                            && StringToInt(layerCount.toString().replaceAll("[b;]", "")) == 1
                                            && isKnownCopycatItem(layerItemId)) {
                                        paidMaterials.add(layerMaterial);
                                    }
                                }

                                for (String key : material.getAllKeys()) {
                                    CompoundTag plastic = material.getCompound(key);
                                    String inside_material = NoQuotes(Objects.requireNonNull(plastic.getCompound("material").get("Name")).toString());


                                    CompoundTag consumedItem_inside = plastic.getCompound("consumedItem");
                                    if ("create:copycat_base".equals(inside_material)
                                            && !consumedItem_inside.isEmpty() && consumedItem_inside.get("id") == null) {
                                        normalizeEmptyCopycatItem(consumedItem_inside, copycatCountKey());
                                    }
                                    String layerItemId = consumedItem_inside.getString("id");
                                    if (CopycatMaterialRequirement.shouldFilterUnknown(inside_material, layerItemId,
                                            isKnownCopycatItem(inside_material), isKnownCopycatItem(layerItemId))) {
                                        clearUnknownCopycatMaterial(plastic.getCompound("material"), consumedItem_inside);
                                        plastic.put("consumedItem", consumedItem_inside);
                                        WhiteListModFiltered = true;
                                        continue;
                                    }
                                    if (!consumedItem_inside.isEmpty()) {
                                        String consumedItem_id = NoQuotes(consumedItem_inside.get("id").toString());
                                        Tag inside_count = consumedItem_inside.get("Count");
                                        String countKey = "Count";
                                        if (inside_count == null) {
                                            inside_count = consumedItem_inside.get("count");
                                            countKey = "count";
                                        }
                                        if (inside_count == null) {
                                            countKey = "Count";
                                        }


                                        int consumedItem_count = inside_count == null ? 0 : StringToInt(
                                                inside_count
                                                        .toString()
                                                        .replaceAll("[b;]", ""));

                                        boolean consumedItemIsAir = consumedItem_id.equals("minecraft:air");
                                        // See the single-material branch above. This is deliberately restricted to
                                        // Copycats' default copycat_base placeholder, not arbitrary air materials.
                                        if (consumedItemIsAir && inside_material.equals("create:copycat_base")) {
                                            normalizeEmptyCopycatItem(consumedItem_inside, countKey);
                                            consumedItem_count = 0;
                                        }
                                        // An existing paid layer covers another face with the same material.
                                        // Otherwise repair only to a registered, non-air item; unknown IDs
                                        // must not turn into a missing schematicannon requirement.
                                        if (consumedItemIsAir && !inside_material.equals("create:copycat_base")) {
                                            if (paidMaterials.contains(inside_material)) {
                                                normalizeEmptyCopycatItem(consumedItem_inside, countKey);
                                                consumedItem_count = 0;
                                            } else if (inside_count != null && isKnownCopycatItem(inside_material)) {
                                                normalizeCopycatConsumedItem(consumedItem_inside, inside_material, copycatCountKey());
                                                consumedItem_id = inside_material;
                                                consumedItem_count = 1;
                                                consumedItemIsAir = false;
                                                paidMaterials.add(inside_material);
                                            }
                                        }
                                        int expectedCount = consumedItemIsAir ? 0 : 1;
                                        if (!(consumedItemIsAir && paidMaterials.contains(inside_material))
                                                && (!CopycatMaterialRequirement.matches(inside_material, consumedItem_id, consumedItem_count)
                                                || (!consumedItemIsAir && !isKnownCopycatItem(consumedItem_id)))) {

                                            CompoundTag replace = plastic.getCompound("consumedItem");
                                            replace.put("id", TagString("minecraft:air"));
                                            replace.put(countKey, TagByte((byte) 0));
                                            CompoundTag replace2 = plastic.getCompound("material");
                                            replace2.put("Name", TagString("minecraft:air"));

                                            CheatLog.add(translateDirect("console.cheat.copycats") + "[" + consumedItem_count + "|" + expectedCount + "][" + consumedItem_id + "|" + inside_material + "]");
                                            Cheat = true;
                                        } else if (!consumedItemIsAir) {
                                            normalizeCopycatConsumedItem(consumedItem_inside, consumedItem_id, copycatCountKey());
                                        }
                                    } else if (!CopycatMaterialRequirement.isCovered(inside_material, paidMaterials)) {
                                        if (isKnownCopycatItem(inside_material)) {
                                            normalizeCopycatConsumedItem(consumedItem_inside, inside_material, copycatCountKey());
                                            plastic.put("consumedItem", consumedItem_inside);
                                            paidMaterials.add(inside_material);
                                        } else {
                                            CheatLog.add(translateDirect("console.cheat.copycats") + "[missing consumedItem][" + inside_material + "]");
                                            Cheat = true;
                                        }
                                    }
                                }
                            }
                        }



                    }


                    if (block.size() > 2 && !idOnlyBelt) {
                        String beforeBlock = block.toString();

                        blockResult = BaseBlockHandle(block, "block", palette, i, CheatLog);

                        block = S_tag(blockResult.get("Data"));
                        Cheat = S_bool(blockResult.get("Cheat")) || Cheat;
                        WhiteListModFiltered = S_bool(blockResult.get("WhiteListModFiltered")) || WhiteListModFiltered;
                        IsNotMatch = S_bool(blockResult.get("IsNotMatch")) || IsNotMatch;
                        Message.diag("[Diag][NbtFunc][BASE_BLOCK_RESULT] index=" + i
                                + ", id=" + id
                                + ", resultCheat=" + S_bool(blockResult.get("Cheat"))
                                + ", resultIsNotMatch=" + S_bool(blockResult.get("IsNotMatch"))
                                + ", changed=" + (block != null && !beforeBlock.equals(block.toString())));

                    }

                    // The earlier crafter collection is only provisional. A ban rule
                    // or whitelist may remove this block before group validation.
                    if (crafterIndex >= 0 && (block == null || block.isEmpty()
                            || !"create:mechanical_crafter".equals(placedBlockId(block, palette))
                            || !"create:mechanical_crafter".equals(BlockGetId(block, palette)))) {
                        CrafterPos.remove(crafterIndex);
                        CrafterBlocks.remove(crafterIndex);
                        IsCraftController.remove(crafterIndex);
                        CrafterInputs.remove(crafterIndex);
                        CrafterEntityData.remove(crafterIndex);
                    }
                    if (block != null) {
                        // A ban rule or mod whitelist may replace a block with an
                        // empty compound. Such an entry has neither position nor
                        // palette state, so it cannot be read as a schematic block.
                        if (block.isEmpty()) {
                            blocks.remove(i);
                            i--;
                        } else {
                            blocks.set(i, block);
                        }
                    }
                } catch (Exception e) {
                    if (enable_debug)
                        e.printStackTrace();

                    Message.FE("ErrorBlock: ["+i+"] Reason: "+e.getMessage());
                    CannotCheck = true;
                    break;
                }

            }

            TripwireDuperScanner.Result tripwireScanResult = TripwireDuperScanner.scanAndSanitize(palette, blocks);
            if (tripwireScanResult.cheat) {
                Cheat = true;
                CheatLog.add("Tripwire string duper structure detected"
                        + "[hooks=" + tripwireScanResult.hookCount
                        + ", tripwire=" + tripwireScanResult.tripwireCount
                        + ", waterUpdate=" + tripwireScanResult.hasWaterUpdateSource
                        + ", redstoneUpdate=" + tripwireScanResult.hasRedstoneUpdateSource
                        + "]");
            }
            if (tripwireScanResult.sanitizedPaletteCount > 0) {
                Message.diag("[Diag][NbtFunc][TRIPWIRE_SANITIZE] cleanedPalette="
                        + tripwireScanResult.sanitizedPaletteCount);
            }

            if (idOnlyBeltCount > 0) {
                if (remove_belt_instead_kill) {
                    // Without Controller/Length/Index, an affected chain cannot be
                    // identified reliably. Remove every belt, not just the id-only
                    // segments, so no broken remainder reaches the schematicannon.
                    for (int i = blocks.size() - 1; i >= 0; i--) {
                        if ("create:belt".equals(BlockGetId(blocks.getCompound(i), palette))) {
                            blocks.remove(i);
                            RemovedMalformedBeltCount++;
                        }
                    }
                    beltList.clear();
                    Problem = true;
                    Message.FW(String.format(translateDirect("console.csc.belt.idOnlyRemoved"), RemovedMalformedBeltCount));
                } else {
                    Cheat = true;
                    CheatLog.add(translateDirect("console.csc.belt.idOnlyRejected"));
                }
            }


            //belt mismatch check
            boolean BeltMismatch = false;
            int BeltCountMismatch = 0;
            List<String> MismatchController = new ArrayList<>(List.of());
            if (check_belt) {
                for (Object[] item : beltList) {
                    int expectedLength = (int) item[1];
                    int actualCount = (int) item[3];
                    if (expectedLength != actualCount) {
                        BeltMismatch = true;
                        BeltCountMismatch++;
                        MismatchController.add(item[0].toString());
                    }
                }
            }
            if (BeltCountMismatch>maxBeltCheatLimit){

                CheatLog.add(translateDirect("console.cheat.belt.count") +"["+maxBeltCheatLimit+"|"+BeltCountMismatch+"]");
                Cheat = true;
            }

            //belt mismatch fix
            if (remove_belt_instead_kill) {
                if (BeltMismatch) {
                    for (int i = 0; i < blocks.size(); i++) {
                        CompoundTag block = blocks.getCompound(i);
                        String id = BlockGetId(block, palette);
                        //belt matcher
                        if (id.equals("create:belt")) {
                            String Controller = BeltControllerKey(block);
                            if (MismatchController.contains(Controller)) {
                                blocks.remove(i);
                                i -= 1;
                            }
                        }
                    }
                }
            } else {
                if (BeltMismatch) {

                    CheatLog.add(translateDirect("console.cheat.belt.mismatch"));
                    Cheat = true;
                }

            }




            //conveyor mismatch  -5  6  -3
            List<String> mismatch_conveyor_controller = new ArrayList<>(List.of());
            Map<String, Set<String>> mismatch_conveyor_connections = new HashMap<>();
            Set<String> reportedConveyorAngles = new HashSet<>();
            for (int i = 0; i < Location.size(); i++) {
                for (int[] item : Destination.get(i)) {
                    // Match Create 6: horizontal run minus 1.5, with absolute vertical rise.
                    double horizontalRun = Math.hypot(item[0], item[2]) - 1.5;
                    double verticalRise = Math.abs((double) item[1]);
                    double angleA = Math.toDegrees(Math.atan2(verticalRise, Math.max(0, horizontalRun)));


                    boolean invalidGeometry = horizontalRun <= 0 || verticalRise > horizontalRun;
                    boolean exceedsConfiguredAngle = angleA > (long) max_conveyor_degree + 1L;
                    if (invalidGeometry || exceedsConfiguredAngle) {
                        Cheat = true;
                        String actualAngle = String.format(java.util.Locale.ROOT, "%.2f", angleA) + "°";
                        int[] origin = Location.get(i);
                        String start = Arrays.toString(origin);
                        String end = Arrays.toString(new int[] {origin[0] + item[0], origin[1] + item[1], origin[2] + item[2]});
                        String connection = start.compareTo(end) <= 0 ? start + "|" + end : end + "|" + start;
                        if (invalidGeometry && reportedConveyorAngles.add("geometry|" + connection)) {
                            CheatLog.add(translateDirect("console.cheat.conveyor.geometry") + " " + actualAngle);
                        }
                        if (exceedsConfiguredAngle && reportedConveyorAngles.add("angle|" + connection)) {
                            CheatLog.add(translateDirect("console.cheat.conveyor.angle") + " " + actualAngle
                                    + " [" + max_conveyor_degree + "° + 1°]");
                        }
                    }
                    double distance = Math.hypot(Math.hypot(item[0], item[2]), item[1]);
                    int chainConveyorLimit = effectiveChainConveyorDistanceLimit();

                    if (distance < 2.5) {
                        Cheat = true;
                        CheatLog.add(translateDirect("console.cheat.conveyor.tooClose") + " "
                                + String.format(java.util.Locale.ROOT, "%.2f", distance));
                    }
                    // Create's closerThan(maxChainConveyorLength) is a strict 3D bound.
                    if (distance >= chainConveyorLimit) {

                        Cheat = true;
                        CheatLog.add(translateDirect("console.cheat.conveyor.distance") + "["
                                + String.format(java.util.Locale.ROOT, "%.2f", distance)
                                + "|" + chainConveyorLimit + "]");
                    }


                    int[] absoluteDestination = Arrays.copyOf(item, item.length);
                    absoluteDestination[0] = absoluteDestination[0] + Location.get(i)[0];
                    absoluteDestination[1] = absoluteDestination[1] + Location.get(i)[1];
                    absoluteDestination[2] = absoluteDestination[2] + Location.get(i)[2];

                    boolean pos_match = false;
                    for (int[]Pos : Location){
                        if ((Arrays.equals(absoluteDestination, Pos))) {
                            pos_match = true;
                            break;
                        }
                    }
                    if (!pos_match) {
                        String controllerPos = Arrays.toString(Location.get(i));
                        String destinationPos = Arrays.toString(absoluteDestination);
                        mismatch_conveyor_controller.add(controllerPos);
                        mismatch_conveyor_connections
                                .computeIfAbsent(controllerPos, key -> new HashSet<>())
                                .add(destinationPos);
                        Message.FW(translateDirect("console.warn.conveyor.mismatch")
                                + " controller=" + controllerPos
                                + ", destination=" + destinationPos);
                    }

                }

            }

            if (mismatch_conveyor_controller.size()>  maxConveyorCheatLimit){

                CheatLog.add(translateDirect("console.cheat.conveyor.limit")+"["+mismatch_conveyor_controller.size()+"|"+maxConveyorCheatLimit+"]");
                Cheat  = true;
            }
            //conveyor fix
            if (!mismatch_conveyor_controller.isEmpty()){
                for (int i = 0; i < blocks.size(); i++) {
                    CompoundTag block = blocks.getCompound(i);
                    String id = BlockGetId(block, palette);
                    //belt matcher
                    if (id.equals("create:chain_conveyor")
                            || placedBlockId(block, palette).equals("create:chain_conveyor")) {
                        int[] selfPos = StringPickPos(String.valueOf(block.get("pos")));
                        String Pos = Arrays.toString(selfPos);
                        Set<String> invalidDestinations = mismatch_conveyor_connections.get(Pos);
                        if (invalidDestinations != null && !invalidDestinations.isEmpty()) {
                            ListTag Connections = (ListTag) block.getCompound("nbt").get("Connections");
                            if (Connections != null) {
                                List<Integer> indexesToRemove = new ArrayList<>();
                                int connectionIndex = 0;
                                for (Tag connection : Connections) {
                                    String pick_pos = connection.toString();
                                    pick_pos = pick_pos.replaceAll("[I;]", "");
                                    int[] destinationPos = StringPickPos(pick_pos);
                                    destinationPos[0] = destinationPos[0] + selfPos[0];
                                    destinationPos[1] = destinationPos[1] + selfPos[1];
                                    destinationPos[2] = destinationPos[2] + selfPos[2];
                                    if (invalidDestinations.contains(Arrays.toString(destinationPos))) {
                                        indexesToRemove.add(connectionIndex);
                                        Message.FW(translateDirect("console.warn.conveyor.fix.match")
                                                + " controller=" + Pos
                                                + ", connectionIndex=" + connectionIndex
                                                + ", destination=" + Arrays.toString(destinationPos));
                                    }
                                    connectionIndex++;
                                }
                                for (int index2 = indexesToRemove.size() - 1; index2 >= 0; index2--) {
                                    Message.FW(translateDirect("console.warn.conveyor.fix.remove")
                                            + " controller=" + Pos
                                            + ", connectionIndex=" + indexesToRemove.get(index2));
                                    Connections.remove(indexesToRemove.get(index2));
                                }
                            }
                        }
                    }
                }
            }


            //Crafter Mismatch Check
            // A schematic can be cut through a connected crafter group. Create
            // ignores group members that are absent in the world; remove those
            // out-of-schematic references before validating the retained group.
            Set<String> presentCrafters = new HashSet<>();
            for (int[] pos : CrafterPos) {
                presentCrafters.add(Arrays.toString(pos));
            }
            for (int index = 0; index < CrafterBlocks.size(); index++) {
                ListTag connections = CrafterBlocks.get(index);
                if (connections == null) {
                    // Canonical empty input; Create reconstructs the self position on read.
                    continue;
                }
                if (IsCraftController.get(index) != 1) {
                    continue;
                }
                int[] origin = CrafterPos.get(index);
                for (int connectionIndex = connections.size() - 1; connectionIndex >= 1; connectionIndex--) {
                    CompoundTag destination = connections.getCompound(connectionIndex);
                    Tag xTag = destination.get("X");
                    Tag yTag = destination.get("Y");
                    Tag zTag = destination.get("Z");
                    if (xTag == null || yTag == null || zTag == null) {
                        Cheat = true;
                        CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                        continue;
                    }
                    try {
                        int x = Integer.parseInt(xTag.asString());
                        int y = Integer.parseInt(yTag.asString());
                        int z = Integer.parseInt(zTag.asString());
                        long targetX = (long) origin[0] + x;
                        long targetY = (long) origin[1] + y;
                        long targetZ = (long) origin[2] + z;
                        if (targetX < Integer.MIN_VALUE || targetX > Integer.MAX_VALUE
                                || targetY < Integer.MIN_VALUE || targetY > Integer.MAX_VALUE
                                || targetZ < Integer.MIN_VALUE || targetZ > Integer.MAX_VALUE) {
                            Cheat = true;
                            CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                        } else if (!presentCrafters.contains(Arrays.toString(new int[]{
                                (int) targetX, (int) targetY, (int) targetZ}))) {
                            connections.remove(connectionIndex);
                        }
                    } catch (NumberFormatException ex) {
                        Cheat = true;
                        CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                    }
                }
                for (int connectionIndex = 1; connectionIndex < connections.size(); connectionIndex++) {
                    CrafterPosFlow.add(origin);
                }
            }
            // A member may retain its old owner pointer after that owner has
            // become a singleton. Create then ignores the member inventory. Only
            // detach an unclaimed, empty member from a self-only owner; overlapping
            // groups and nonempty inventories still reach the strict check below.
            Map<String, Integer> crafterByPosition = new HashMap<>();
            boolean duplicateCrafterPosition = false;
            for (int index = 0; index < CrafterPos.size(); index++) {
                if (crafterByPosition.putIfAbsent(Arrays.toString(CrafterPos.get(index)), index) != null) {
                    duplicateCrafterPosition = true;
                }
            }
            if (duplicateCrafterPosition) {
                Cheat = true;
                CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
            }
            if (!duplicateCrafterPosition) {
                Set<String> controllerReferences = new HashSet<>();
                for (int index = 0; index < CrafterPos.size(); index++) {
                    if (IsCraftController.get(index) != 1 || CrafterBlocks.get(index) == null) {
                        continue;
                    }
                    ListTag connections = CrafterBlocks.get(index);
                    for (int connectionIndex = 1; connectionIndex < connections.size(); connectionIndex++) {
                        String target = crafterTargetKey(CrafterPos.get(index), connections.getCompound(connectionIndex));
                        if (target != null) {
                            controllerReferences.add(target);
                        }
                    }
                }
                for (int index = 0; index < CrafterPos.size(); index++) {
                    if (IsCraftController.get(index) != 0 || controllerReferences.contains(Arrays.toString(CrafterPos.get(index)))) {
                        continue;
                    }
                    ListTag connections = CrafterBlocks.get(index);
                    if (connections == null || connections.size() != 1) {
                        continue;
                    }
                    String ownerKey = crafterTargetKey(CrafterPos.get(index), connections.getCompound(0));
                    Integer ownerIndex = ownerKey == null ? null : crafterByPosition.get(ownerKey);
                    if (ownerIndex == null || ownerIndex == index || IsCraftController.get(ownerIndex) != 1) {
                        continue;
                    }
                    ListTag ownerConnections = CrafterBlocks.get(ownerIndex);
                    if (ownerConnections == null || ownerConnections.size() != 1
                            || !ownerKey.equals(crafterTargetKey(CrafterPos.get(ownerIndex), ownerConnections.getCompound(0)))) {
                        continue;
                    }
                    CompoundTag crafterNbt = CrafterEntityData.get(index);
                    Tag items = crafterNbt.getCompound("Inventory").get("Items");
                    Tag grid = crafterNbt.getCompound("GroupedItems").get("Grid");
                    if (!(items instanceof ListTag) || ((ListTag) items).size() != 0
                            || !(grid instanceof ListTag) || ((ListTag) grid).size() != 0) {
                        continue;
                    }
                    CrafterInputs.get(index).remove("Data");
                    CrafterInputs.get(index).put("Controller", TagByte((byte) 1));
                    CrafterBlocks.set(index, null);
                    IsCraftController.set(index, 1);
                }
            }
            CrafterPos.addAll(CrafterPosFlow); //add these to end

            List<int[]> CrafterPosBack = new ArrayList<>();
            for (int[] arr : CrafterPos) {
                int[] newArr = Arrays.copyOf(arr, arr.length);
                CrafterPosBack.add(newArr);
            }

            try {
                boolean CraftMisMatch = false;
                if (!CrafterPos.isEmpty()) {
                    for (int index = 0; index < IsCraftController.size(); index++) {

                        int[] CorePos = CrafterPos.get(index);
                        List<int[]> bird_finder = new ArrayList<>();
                        ListTag connections = CrafterBlocks.get(index);
                        if (connections == null) {
                            for (int remaining = 0; remaining < CrafterPosBack.size(); remaining++) {
                                if (Arrays.equals(CrafterPosBack.get(remaining), CorePos)) {
                                    CrafterPosBack.remove(remaining);
                                    break;
                                }
                            }
                            continue;
                        }


                        for (int index2 = 0; index2 < connections.size(); index2++) {
                            CompoundTag DesBlock = connections.getCompound(index2);
                            if (!DesBlock.isEmpty()) {

                                int[] DesBlockPos = new int[3];
                                DesBlockPos[0] = StringToInt(Objects.requireNonNull(DesBlock.get("X")).toString());
                                DesBlockPos[1] = StringToInt(Objects.requireNonNull(DesBlock.get("Y")).toString());
                                DesBlockPos[2] = StringToInt(Objects.requireNonNull(DesBlock.get("Z")).toString());

                                if (IsCraftController.get(index) == 1) {
                                    bird_finder.add(DesBlockPos);
                                }
                                int[] MatchBlockPos = new int[3];
                                MatchBlockPos[0] = CorePos[0] + DesBlockPos[0];
                                MatchBlockPos[1] = CorePos[1] + DesBlockPos[1];
                                MatchBlockPos[2] = CorePos[2] + DesBlockPos[2];

                                boolean PosMisMatch = false;
                                for (int index5 = 0; index5 < CrafterPosBack.size(); index5++) {
                                    if (Arrays.equals(CrafterPosBack.get(index5), MatchBlockPos)) {
                                        PosMisMatch = false;
                                        CrafterPosBack.remove(index5);
                                        break;
                                    }
                                    PosMisMatch = true;
                                }
                                if (PosMisMatch) {
                                    CraftMisMatch = true;
                                }
                            }
                        }


                        if (IsCraftController.get(index) == 1) {
                            boolean Attach;
                            for (int[] birdPos : bird_finder) {
                                Attach = false;
                                for (int[] birdIndex : bird_finder) {
                                    int X = Math.abs(birdPos[0] - birdIndex[0]);
                                    int Y = Math.abs(birdPos[1] - birdIndex[1]);
                                    int Z = Math.abs(birdPos[2] - birdIndex[2]);
                                    if (X + Y + Z <= 1) {
                                        Attach = true;
                                        break;
                                    }
                                }
                                if (!Attach) {
                                    CraftMisMatch = true;
                                    CheatLog.add(translateDirect("console.cheat.crafter.attach"));

                                }
                            }
                        }
                    }
                    if (!CrafterPosBack.isEmpty()){
                        CraftMisMatch = true;
                        CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                    }


                    if (CraftMisMatch) {
                        Cheat = true;
                    }


                }
            } catch (Exception ex) {
                if (enable_debug)
                    ex.printStackTrace();
                Cheat = true;
                CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
            }

            // Create's safe schematic writer keeps the connectivity description,
            // not a crafter's live inventory, grouped result, phase or countdown.
            // Rebuild each retained crafter before the upload can be printed.
            for (int index = 0; index < blocks.size(); index++) {
                CompoundTag block = blocks.getCompound(index);
                if (!"create:mechanical_crafter".equals(placedBlockId(block, palette))) continue;
                if (!sanitizeCrafterNbt(block)) {
                    Cheat = true;
                    CheatLog.add(translateDirect("console.cheat.crafter.mismatch"));
                }
            }

            // Validate each tank group, not just the global sum: missing tanks can
            // cancel out overlapping or orphaned tanks in the old count check.
            FluidTankSanitizer.Result tanks = FluidTankSanitizer.inspect(blocks, palette);
            if (tanks.hasMismatch()) {
                if (remove_fluid_tank_instead_kill) {
                    int removedTankCount = tanks.sanitize(blocks, palette);
                    CheatLog.add(translateDirect("console.cheat.FluidTank.mismatch")+"["+tanks.declaredCount + "|" + tanks.tankCount + "]");
                    CheatLog.add("[FluidTank] cleared mismatched tanks: " + removedTankCount);
                    Problem = true;
                } else {
                    CheatLog.add(translateDirect("console.cheat.FluidTank.mismatch")+"["+tanks.declaredCount + "|" + tanks.tankCount+"]");
                    Cheat = true;
                }
            } else {
                // Create's safe writer omits fluid contents; enforce the same
                // invariant on the uploaded copy even if a modpack changes tags.
                tanks.sanitize(blocks, palette);
            }


            //CopyCats

            ListTag entities = nbt_data.getList("entities", 10); // 10 琛ㄧず CompoundTag 绫诲瀷
            for (int i = 0; i < entities.size(); i++) {
                boolean IsEntityKilled = false;
                CompoundTag entity = entities.getCompound(i);
                SuperGlueEndpointState superGlueEndpoints = inspectSuperGlueEndpoints(entity);
                if (superGlueEndpoints == SuperGlueEndpointState.BOTH_MISSING) {
                    // A glue entity with no bounding-box data cannot glue anything once printed.
                    // Remove only this unambiguous orphan form; partial or malformed data remains
                    // unverifiable below.
                    entities.remove(i);
                    i -= 1;
                    continue;
                }
                if (superGlueEndpoints == SuperGlueEndpointState.INVALID) {
                    String reason = "Malformed Create super glue entity at index " + i
                            + ": missing or invalid From/To endpoint";
                    CheatLog.add(reason);
                    Message.FW(reason);
                    CannotCheck = true;
                    break;
                }
                entityResult = BaseBlockHandle(entity, "entity", palette, i,CheatLog);
                Object entityRes = entityResult.get("Data");
                if (entityRes.toString().equals("{}")) {
                    entity = Nbt.newCompoundTag();
                    IsEntityKilled = true;
                    entities.remove(i);
                    i -= 1;

                }else {
                    entity = S_tag(entityRes);
                }
                Cheat = S_bool(entityResult.get("Cheat")) || Cheat;
                if (!IsEntityKilled) {
                    if (kill_entity){

                        CompoundTag entityNbt = entity.getCompound("nbt");
                        Tag entityIdTag = entityNbt.get("id");
                        if (entityIdTag == null) {
                            Message.FW(translateDirect("console.warn.entity.missing_id")
                                    + " index=" + i
                                    + ", blockPos=" + entity.get("blockPos")
                                    + ", pos=" + entity.get("pos"));
                            entities.remove(i);
                            i -= 1;
                            continue;
                        }

                        String entityId = NoQuotes(entityIdTag.toString());
                        if (IsWhitelistEntity(entityId)){
                            if (!entityId.equals("create:super_glue")){
                                Message.FE(translateDirect("csc.kill.whitelist.ignore") + entityId);
                            }
                        }else {
                            entities.remove(i);
                            i -= 1;
                        }


                    }

                }

            }

            nbt_data.put("blocks", blocks);
            nbt_data.put("palette", palette);
            nbt_data.put("entities", entities);
            // Output Result
            if (debug_total_block) {
                Message.FP(translateDirect("console.debug.itemDetail"));
                for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
                    Message.FP("ID: " + entry.getKey() + ", Count: " + entry.getValue());
                }
                blockCounts.clear();
            }

        }
        catch (Exception e) {
            if (enable_debug)
                e.printStackTrace();
            Message.FE(e.getMessage());
            CannotCheck = true;

        }
        //Inject limit.
        //Add special matcher here.
        if  (Cheat) {
            Problem = true;
        }

        if (IsNotMatch){
            Problem = true;
        }

        result.put("CannotCheck",CannotCheck);
        result.put("Problem",Problem);
        result.put("nbt_data", nbt_data);
        result.put("Cheat",Cheat);
        result.put("WhiteListModFiltered", WhiteListModFiltered);
        result.put("RemovedMalformedBeltCount", RemovedMalformedBeltCount);
        Message.diag("[Diag][NbtFunc][FINAL] cheat=" + Cheat
                + ", problem=" + Problem
                + ", cannotCheck=" + CannotCheck
                + ", whiteListModFiltered=" + WhiteListModFiltered
                + ", isNotMatch=" + IsNotMatch);
        return result;
    }

    /**
     * Create persists every real super-glue entity as a bounding box with both endpoints.
     * A completely endpoint-free glue entity is an inert orphan and can be removed; partial
     * or unparsable endpoint data remains unverifiable instead of reaching a null dereference.
     */
    private enum SuperGlueEndpointState {
        VALID,
        BOTH_MISSING,
        INVALID
    }

    private static SuperGlueEndpointState inspectSuperGlueEndpoints(CompoundTag entity) {
        CompoundTag entityNbt = entity.getCompound("nbt");
        Tag idTag = entityNbt.get("id");
        if (idTag == null || !"create:super_glue".equals(NoQuotes(idTag.toString()))) {
            return SuperGlueEndpointState.VALID;
        }

        Tag from = entityNbt.get("From");
        Tag to = entityNbt.get("To");
        if (from == null && to == null) {
            return SuperGlueEndpointState.BOTH_MISSING;
        }
        if (from == null || to == null) {
            return SuperGlueEndpointState.INVALID;
        }

        try {
            StringPickHalfPos(from.toString().replaceAll("d", ""));
            StringPickHalfPos(to.toString().replaceAll("d", ""));
            return SuperGlueEndpointState.VALID;
        } catch (RuntimeException ignored) {
            return SuperGlueEndpointState.INVALID;
        }
    }

    Map<String, Integer> blockCounts = new HashMap<>();

    public Map<String,Object> BaseBlockHandle(CompoundTag data,String type,ListTag PaletteBlockData,int sequence,List<String> CheatLog) {
        boolean Cheat = false;
        boolean HasBanBlock = false;
        boolean IsNotMatch  = false;
        boolean WhiteListModFiltered = false;
        Map<String, Object> result = new HashMap<>();
        String beforeData = data == null ? "null" : data.toString();
        Set<String> originalPalettePropertyKeys = type.equals("palette") && data != null
                ? new HashSet<>(data.getCompound("Properties").getAllKeys())
                : Collections.emptySet();
        String blockHandleLogPrefix = "[BaseBlockHandle][SEQ=" + (sequence + 1) + "] ";

        if (type.equals("entity")) {

                if (!data.isEmpty()){
                    String EntityId = BlockGetId(data,PaletteBlockData);
                    if (IsBanEntity(EntityId)) {
                        data = Nbt.newCompoundTag();
                    }

                    if (EntityId.equals("create:super_glue")){

                        float[] From = StringPickHalfPos(data
                                .getCompound("nbt")
                                .get("From")
                                .toString()
                                .replaceAll("d", "")
                        );

                        float[] To = StringPickHalfPos(data
                                .getCompound("nbt")
                                .get("To")
                                .toString()
                                .replaceAll("d", "")
                        );
                        float X = Math.abs(From[0] - To[0]);
                        float Y = Math.abs(From[1] - To[1]);
                        float Z = Math.abs(From[2] - To[2]);
                        if (X >24 || Y >24 || Z >24) {
                            data = Nbt.newCompoundTag();
                            Message.FE("Super Glue To big!");
                            Message.FE(data);
                        }

                    }


                }


        }

        String matchableText = type.equals("block")
                ? TypewriterGhostData.matchableText(data, PaletteBlockData)
                : data.toString();
        String HasTag = HasBanTag(matchableText);
        if (!HasTag.isEmpty()) {
            IsNotMatch = TagSweepHelper(data,HasTag);
        }




        if (HasBanBlock(matchableText)) {
            HasBanBlock = true;
        }



        Map<String,Object> MapData;


        //clear with rule
        if (!type.equals("entity")) {
            MapData = ClearBanBlock(data, "rule." + type, sequence,PaletteBlockData);
            data = S_tag(MapData.get("Data"));
            IsNotMatch = S_bool(MapData.get("IsNotMatch")) || IsNotMatch;
        }


        if (type.equals("block")) {
            String id = BlockGetId(data,PaletteBlockData);
            if (white_list_mod_enable){
                if (!isIsWhiteListMod(id)) {
                    //Clear because not need!
                    Message.debug(blockHandleLogPrefix + "Blocked by whitelist mod filter: id=" + id);
                    data = Nbt.newCompoundTag();
                    WhiteListModFiltered = true;
                }
            }

            if (TEST_DEBUG_ID) {Message.FE("ID: " + id);}


            if (HasBanBlock && !data.isEmpty()) {
                if (isInBanBlock(id)) {
                    Message.debug(blockHandleLogPrefix + "Blocked by ban list: id=" + id);
                }
                MapData = ClearBanBlock(data,"block",sequence,PaletteBlockData);
                data = S_tag(MapData.get("Data"));
                IsNotMatch = S_bool(MapData.get("IsNotMatch")) || IsNotMatch;
            }
        }
        if (type.equals("palette")) {
            String id = PaletteGetId(data);
            if (white_list_mod_enable){
                if (!isIsWhiteListMod(id)) {
                    //Clear because not need!
                    Message.debug(blockHandleLogPrefix + "Blocked by whitelist mod filter: palette id=" + id);
                    CompoundTag Properties = null;
                    if (data != null) {
                        Properties = data.getCompound("Properties");
                        for (int para=0; para<50 ; para++) {
                            boolean next = false;
                            for (String key : Properties.getAllKeys()) {
                                String TagValue = Properties.get(key).toString();
                                if (TagValue.contains("true") || TagValue.contains("false")) {
                                    WhiteListModFiltered |= originalPalettePropertyKeys.contains(key);
                                    Properties.remove(key);
                                    next = true;
                                    break;
                                }
                                if (isValidTagValue(TagValue)) {
                                    WhiteListModFiltered |= originalPalettePropertyKeys.contains(key);
                                    Properties.remove(key);
                                    next = true;
                                    break;
                                }
                            }
                            if (!next) {
                                break;
                            }

                        }



                    }
                }
            }

            if (id.equals("create:track")){
                CompoundTag Properties = data.getCompound("Properties");
                if (!Properties.contains("shape")) {
                    Properties.put("shape", TagString("zo"));
                } else {
                    String track_shape = NoQuotes(Properties.get("shape").toString());
                    if (track_shape.equals("none") || track_shape.equals("NONE")) {
                        Properties.put("shape", TagString("xo"));
                        Message.FE(translateDirect("csc.trams.track_problem"));
                    }
                }
            }




            if (HasBanBlock) {
                if (id != null && isInBanBlock(id)) {
                    Message.debug(blockHandleLogPrefix + "Blocked by ban list: palette id=" + id);
                }
                MapData = ClearBanBlock(data,"palette",sequence,PaletteBlockData);
                data = S_tag(MapData.get("Data"));
                IsNotMatch = S_bool(MapData.get("IsNotMatch")) || IsNotMatch;
            }
        }



        if (IsNotMatch) {
            data = Nbt.newCompoundTag();
        }


        result.put("Cheat", Cheat);
        result.put("Data", data);
        result.put("IsNotMatch", IsNotMatch);
        result.put("WhiteListModFiltered", WhiteListModFiltered);
        Message.diag("[Diag][NbtFunc][BASE_HANDLE] type=" + type
                + ", sequence=" + sequence
                + ", cheat=" + Cheat
                + ", isNotMatch=" + IsNotMatch
                + ", whiteListModFiltered=" + WhiteListModFiltered
                + ", changed=" + !Objects.equals(beforeData, data == null ? "null" : data.toString()));
        return result;

    }


    private static boolean isKnownCopycatItem(String itemId) {
        try {
            ResourceLocation requested = ResourceLocation.parse(itemId);
            Item registered = BuiltInRegistries.ITEM.get(requested);
            return registered != null && !registered.isAir() && requested.equals(registered.id());
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static String placedBlockId(CompoundTag block, ListTag palette) {
        Tag stateTag = block.get("state");
        if (stateTag == null) return "";
        try {
            int state = Integer.parseInt(stateTag.toString());
            return state >= 0 && state < palette.size()
                    ? palette.getCompound(state).getString("Name") : "";
        } catch (NumberFormatException ex) {
            return "";
        }
    }

    private static boolean sanitizeCrafterNbt(CompoundTag block) {
        CompoundTag original = block.getCompound("nbt");
        if (!"create:mechanical_crafter".equals(original.getString("id"))) return false;
        CompoundTag input = original.getCompound("ConnectedInput");
        Tag controller = input.get("Controller");
        if (controller == null || !("0b".equals(controller.toString())
                || "1b".equals(controller.toString()))) return false;
        Tag data = input.get("Data");
        if (data != null) {
            if (!(data instanceof ListTag)) return false;
            for (Tag raw : (ListTag) data) {
                if (!(raw instanceof CompoundTag)) return false;
                CompoundTag entry = (CompoundTag) raw;
                int[] coordinates = new int[3];
                String[] axes = {"X", "Y", "Z"};
                for (int axis = 0; axis < axes.length; axis++) {
                    Tag value = entry.get(axes[axis]);
                    if (value == null) return false;
                    try {
                        coordinates[axis] = Integer.parseInt(value.toString());
                    } catch (NumberFormatException ex) {
                        return false;
                    }
                }
                for (String key : new ArrayList<>(entry.getAllKeys())) entry.remove(key);
                for (int axis = 0; axis < axes.length; axis++) {
                    entry.put(axes[axis], TagInt(coordinates[axis]));
                }
            }
        }
        CompoundTag safeInput = Nbt.newCompoundTag();
        safeInput.put("Controller", TagByte((byte) ("1b".equals(controller.toString()) ? 1 : 0)));
        if (data != null) safeInput.put("Data", data);
        CompoundTag safe = Nbt.newCompoundTag();
        safe.put("id", TagString("create:mechanical_crafter"));
        safe.put("ConnectedInput", safeInput);
        block.put("nbt", safe);
        return true;
    }
    private static String copycatCountKey() {
        return TorqueLayer.platform().minecraftVersion().startsWith("1.21") ? "count" : "Count";
    }

    private static void clearUnknownCopycatMaterial(CompoundTag material, CompoundTag item) {
        for (String key : new ArrayList<>(material.getAllKeys())) material.remove(key);
        material.put("Name", TagString("create:copycat_base"));
        normalizeEmptyCopycatItem(item, copycatCountKey());
    }

    private static void normalizeCopycatConsumedItem(CompoundTag item, String itemId, String countKey) {
        for (String key : new ArrayList<>(item.getAllKeys())) {
            item.remove(key);
        }
        item.put("id", TagString(itemId));
        item.put(countKey, "count".equals(countKey) ? TagInt(1) : TagByte((byte) 1));
    }

    private static void normalizeEmptyCopycatItem(CompoundTag item, String countKey) {
        for (String key : new ArrayList<>(item.getAllKeys())) {
            item.remove(key);
        }
        item.put("id", TagString("minecraft:air"));
        item.put(countKey, TagByte((byte) 0));
    }

    private static boolean isIsWhiteListMod(String id) {
        boolean Is_WhiteListMod = false;
        for (String modID : SortModId(white_list_mod)){
            if (id.contains(modID)) {
                Is_WhiteListMod = true;
                break;
            }
        }
        return Is_WhiteListMod;
    }

    public static boolean isValidTagValue(String tagValue) {
        return tagValue.matches("[0-9\"']*");
    }


    public static String[] SortModId(String[] whiteList) {
        return Arrays.stream(whiteList)
                .map(modID -> modID + ":")
                .toArray(String[]::new);
    }

    private static String BeltControllerKey(CompoundTag block) {
        CompoundTag nbt = block.getCompound("nbt");
        CompoundTag controllerCompound = nbt.getCompound("Controller");
        if (controllerCompound != null && !controllerCompound.isEmpty()) {
            return controllerCompound.toString();
        }

        Tag controllerTag = nbt.get("Controller");
        return controllerTag == null ? "{}" : controllerTag.toString();
    }

    private static String crafterTargetKey(int[] origin, CompoundTag offset) {
        Tag xTag = offset.get("X");
        Tag yTag = offset.get("Y");
        Tag zTag = offset.get("Z");
        if (xTag == null || yTag == null || zTag == null) {
            return null;
        }
        try {
            long x = (long) origin[0] + Integer.parseInt(xTag.toString());
            long y = (long) origin[1] + Integer.parseInt(yTag.toString());
            long z = (long) origin[2] + Integer.parseInt(zTag.toString());
            if (x < Integer.MIN_VALUE || x > Integer.MAX_VALUE
                    || y < Integer.MIN_VALUE || y > Integer.MAX_VALUE
                    || z < Integer.MIN_VALUE || z > Integer.MAX_VALUE) {
                return null;
            }
            return Arrays.toString(new int[]{(int) x, (int) y, (int) z});
        } catch (NumberFormatException ex) {
            return null;
        }
    }

}



