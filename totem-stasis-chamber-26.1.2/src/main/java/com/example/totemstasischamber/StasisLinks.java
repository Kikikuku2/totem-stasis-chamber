package com.example.totemstasischamber;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/**
 * The link is stored on the totem items themselves, so it survives restarts
 * without any separate save file.
 */
public final class StasisLinks {
    private static final String ORIGINAL_ID = "totemstasischamber:original_id";
    private static final String COPY_ID = "totemstasischamber:copy_id";
    private static final String POS = "totemstasischamber:pos";
    private static final String DIMENSION = "totemstasischamber:dimension";

    private StasisLinks() {}

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static boolean isOriginal(ItemStack stack) {
        return stack.is(Items.TOTEM_OF_UNDYING) && !linkId(stack).isEmpty();
    }

    public static boolean isCopy(ItemStack stack) {
        return !data(stack).getStringOr(COPY_ID, "").isEmpty();
    }

    public static String linkId(ItemStack original) {
        return data(original).getStringOr(ORIGINAL_ID, "");
    }

    public static void markOriginal(ItemStack stack) {
        String id = UUID.randomUUID().toString();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(ORIGINAL_ID, id));
    }

    public static void markCopy(ItemStack stack, String id, Level level, BlockPos pos) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(COPY_ID, id);
            tag.putLong(POS, pos.asLong());
            tag.putString(DIMENSION, level.dimension().identifier().toString());
        });
    }

    /** Removes the stored totem this copy points to. Returns false if it is no longer there. */
    public static boolean consumeOriginal(MinecraftServer server, ItemStack copy) {
        CompoundTag tag = data(copy);
        String id = tag.getStringOr(COPY_ID, "");
        String dimension = tag.getStringOr(DIMENSION, "");
        BlockPos pos = BlockPos.of(tag.getLongOr(POS, 0L));

        for (ServerLevel level : server.getAllLevels()) {
            if (!level.dimension().identifier().toString().equals(dimension)) {
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) {
                return false;
            }
            for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                if (linkId(barrel.getItem(slot)).equals(id)) {
                    barrel.removeItem(slot, 1);
                    barrel.setChanged();
                    return true;
                }
            }
        }
        return false;
    }
}
