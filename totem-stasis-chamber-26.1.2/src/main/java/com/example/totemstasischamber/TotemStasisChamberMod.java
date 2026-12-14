package com.example.totemstasischamber;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

public class TotemStasisChamberMod implements ModInitializer {
    @Override
    public void onInitialize() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator()) {
                return InteractionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            if (!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) {
                return InteractionResult.PASS;
            }

            return player.isSecondaryUseActive()
                    ? link(serverPlayer, level, pos, barrel, hand)
                    : takeCopy(serverPlayer, level, pos, barrel);
        });
    }

    /** Sneak + right-click with a totem: store it in the barrel as the linked totem. */
    private static InteractionResult link(ServerPlayer player, Level level, BlockPos pos,
                                          BarrelBlockEntity barrel, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.TOTEM_OF_UNDYING)) {
            return InteractionResult.PASS;
        }
        if (!hasComparator(level, pos)) {
            return fail(player, "This barrel needs a comparator next to it.");
        }
        if (StasisLinks.isCopy(held)) {
            return fail(player, "A linked copy can't be stored.");
        }
        if (findOriginal(barrel) >= 0) {
            return fail(player, "This barrel already holds a linked totem.");
        }

        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            if (!barrel.getItem(slot).isEmpty()) {
                continue;
            }
            ItemStack stored = held.copyWithCount(1);
            StasisLinks.markOriginal(stored);
            barrel.setItem(slot, stored);
            barrel.setChanged();
            held.shrink(1);
            player.sendOverlayMessage(Component.literal("§aTotem linked. Right-click the barrel to get a copy."));
            return InteractionResult.SUCCESS;
        }
        return fail(player, "The barrel is full.");
    }

    /** Right-click a barrel that holds a linked totem: receive a copy of it. */
    private static InteractionResult takeCopy(ServerPlayer player, Level level, BlockPos pos,
                                              BarrelBlockEntity barrel) {
        int slot = findOriginal(barrel);
        if (slot < 0 || !hasComparator(level, pos)) {
            return InteractionResult.PASS; // open the barrel as normal
        }

        ItemStack copy = new ItemStack(Items.TOTEM_OF_UNDYING);
        StasisLinks.markCopy(copy, StasisLinks.linkId(barrel.getItem(slot)), level, pos);
        if (!player.getInventory().add(copy)) {
            player.drop(copy, false);
        }
        player.sendOverlayMessage(Component.literal("§aLinked totem copy obtained."));
        return InteractionResult.SUCCESS;
    }

    private static int findOriginal(BarrelBlockEntity barrel) {
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            if (StasisLinks.isOriginal(barrel.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean hasComparator(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (level.getBlockState(pos.relative(direction)).getBlock() instanceof ComparatorBlock) {
                return true;
            }
        }
        return false;
    }

    private static InteractionResult fail(ServerPlayer player, String message) {
        player.sendOverlayMessage(Component.literal("§c" + message));
        return InteractionResult.FAIL;
    }
}
