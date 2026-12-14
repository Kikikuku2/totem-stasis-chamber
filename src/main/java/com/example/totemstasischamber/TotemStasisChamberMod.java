package com.example.totemstasischamber;

import com.example.totemstasischamber.data.StasisLinkStorage;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.slf4j.Logger;

public class TotemStasisChamberMod implements ModInitializer {
    public static final String MOD_ID = "totemstasischamber";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Totem Stasis Chamber mod...");

        // Register the right-click handler for barrels
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient()) return ActionResult.PASS;

            BlockPos pos = hitResult.getBlockPos();
            BlockState state = world.getBlockState(pos);

            if (!(state.getBlock() instanceof BarrelBlock)) return ActionResult.PASS;

            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (!(blockEntity instanceof BarrelBlockEntity barrel)) return ActionResult.PASS;

            ItemStack heldStack = player.getStackInHand(hand);

            // Check if barrel has a comparator attached (reading it)
            if (!hasComparatorAttached(world, pos)) {
                player.sendMessage(Text.literal("§cThis barrel needs a comparator attached to work as a stasis chamber!"), true);
                return ActionResult.PASS;
            }

            // Check if player is sneaking - if so, try to link/extract
            if (player.isSneaking()) {
                return handleSneakClick(player, world, barrel, pos, hand, heldStack);
            }

            // Normal click - try to get linked totem copy
            return handleNormalClick(player, world, barrel, pos, hand, heldStack);
        });

        // Clean up data on world unload
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            StasisLinkStorage.getInstance().clear();
        });

        LOGGER.info("Totem Stasis Chamber mod initialized!");
    }

    private boolean hasComparatorAttached(World world, BlockPos barrelPos) {
        // Check all 6 sides for a comparator
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = barrelPos.offset(direction);
            BlockState neighborState = world.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof net.minecraft.block.ComparatorBlock) {
                return true;
            }
        }
        return false;
    }

    private ActionResult handleNormalClick(net.minecraft.entity.player.PlayerEntity player, World world, BarrelBlockEntity barrel, BlockPos pos, Hand hand, ItemStack heldStack) {
        // Check if this barrel has a stored totem link
        StasisLinkStorage.LinkData link = StasisLinkStorage.getInstance().getLink(pos);
        if (link == null) {
            player.sendMessage(Text.literal("§cNo totem linked to this barrel. Sneak + right-click with a totem to link one!"), true);
            return ActionResult.PASS;
        }

        // Verify the original totem still exists in the barrel
        boolean originalExists = false;
        for (int i = 0; i < barrel.size(); i++) {
            ItemStack stack = barrel.getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING) && StasisLinkStorage.getInstance().isOriginalTotem(stack, link)) {
                originalExists = true;
                break;
            }
        }

        if (!originalExists) {
            // Original was consumed - clean up the link
            StasisLinkStorage.getInstance().removeLink(pos);
            player.sendMessage(Text.literal("§cThe linked totem has been consumed! Link broken."), true);
            return ActionResult.PASS;
        }

        // Give player a copy of the totem (linked copy)
        ItemStack copy = new ItemStack(Items.TOTEM_OF_UNDYING);
        StasisLinkStorage.getInstance().markAsCopy(copy, pos);

        if (heldStack.isEmpty()) {
            player.setStackInHand(hand, copy);
            player.sendMessage(Text.literal("§aLinked totem copy obtained!"), true);
        } else if (heldStack.isOf(Items.TOTEM_OF_UNDYING) && heldStack.getCount() < heldStack.getMaxCount()) {
            heldStack.increment(1);
            player.sendMessage(Text.literal("§aLinked totem copy added to stack!"), true);
        } else {
            // Try to insert into inventory
            if (!player.getInventory().insertStack(copy)) {
                player.dropItem(copy, false);
                player.sendMessage(Text.literal("§aLinked totem copy dropped at your feet!"), true);
            } else {
                player.sendMessage(Text.literal("§aLinked totem copy added to inventory!"), true);
            }
        }

        return ActionResult.SUCCESS;
    }

    private ActionResult handleSneakClick(net.minecraft.entity.player.PlayerEntity player, World world, BarrelBlockEntity barrel, BlockPos pos, Hand hand, ItemStack heldStack) {
        // Player wants to link a totem - check if they're holding one
        if (!heldStack.isOf(Items.TOTEM_OF_UNDYING)) {
            player.sendMessage(Text.literal("§cYou must hold a Totem of Undying to link it!"), true);
            return ActionResult.PASS;
        }

        // Check if barrel already has a link
        if (StasisLinkStorage.getInstance().hasLink(pos)) {
            player.sendMessage(Text.literal("§cThis barrel already has a linked totem! Break the comparator to reset."), true);
            return ActionResult.PASS;
        }

        // Check if barrel has space for the totem
        boolean hasSpace = false;
        for (int i = 0; i < barrel.size(); i++) {
            if (barrel.getStack(i).isEmpty()) {
                hasSpace = true;
                break;
            }
        }

        if (!hasSpace) {
            player.sendMessage(Text.literal("§cBarrel is full! Make space for the totem."), true);
            return ActionResult.PASS;
        }

        // Store the totem in the barrel (consume 1 from player's hand)
        ItemStack toStore = heldStack.copy();
        toStore.setCount(1);
        barrel.insertStack(toStore);
        heldStack.decrement(1);

        // Mark this totem as the "original" with a unique ID
        StasisLinkStorage.getInstance().markAsOriginal(toStore, pos);

        // Create the link
        StasisLinkStorage.getInstance().createLink(pos, player.getUuid(), toStore);

        player.sendMessage(Text.literal("§aTotem linked to stasis chamber! Right-click (not sneaking) to get a linked copy."), true);
        return ActionResult.SUCCESS;
    }
}