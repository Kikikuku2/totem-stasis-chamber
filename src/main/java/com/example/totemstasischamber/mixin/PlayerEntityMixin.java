package com.example.totemstasischamber.mixin;

import com.example.totemstasischamber.data.StasisLinkStorage;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void onDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        PlayerEntity player = (PlayerEntity) (Object) this;

        // Check if this would kill the player
        if (player.getHealth() - amount <= 0) {
            // Check both hands for a linked totem copy
            for (Hand hand : Hand.values()) {
                ItemStack stack = player.getStackInHand(hand);
                if (StasisLinkStorage.getInstance().isCopy(stack)) {
                    // Found a linked totem copy - trigger the stasis effect
                    StasisLinkStorage.getInstance().getLinkPosFromCopy(stack).ifPresent(barrelPos -> {
                        handleTotemPop(player, barrelPos, hand, stack);
                    });
                    return; // Let vanilla totem logic handle the rest
                }
            }
        }
    }

    // We also need to intercept the actual totem use to prevent double-consumption
    @Inject(method = "tryUseTotem", at = @At("HEAD"), cancellable = true)
    private void onTryUseTotem(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        PlayerEntity player = (PlayerEntity) (Object) this;

        // Check if we have a linked totem copy in either hand
        for (Hand hand : Hand.values()) {
            ItemStack stack = player.getStackInHand(hand);
            if (StasisLinkStorage.getInstance().isCopy(stack)) {
                StasisLinkStorage.getInstance().getLinkPosFromCopy(stack).ifPresent(barrelPos -> {
                    handleTotemPop(player, barrelPos, hand, stack);
                });
                // Let vanilla handle the actual totem pop (particles, health restoration, etc.)
                // But we've already consumed the barrel totem
                return;
            }
        }
    }

    private void handleTotemPop(PlayerEntity player, BlockPos barrelPos, Hand hand, ItemStack copyStack) {
        if (!(player.getWorld() instanceof ServerWorld serverWorld)) return;

        StasisLinkStorage storage = StasisLinkStorage.getInstance();
        StasisLinkStorage.LinkData link = storage.getLink(barrelPos);

        if (link == null) return;

        // Find and remove the original totem from the barrel
        net.minecraft.block.entity.BlockEntity blockEntity = serverWorld.getBlockEntity(barrelPos);
        if (blockEntity instanceof net.minecraft.block.entity.BarrelBlockEntity barrel) {
            for (int i = 0; i < barrel.size(); i++) {
                ItemStack stack = barrel.getStack(i);
                if (stack.isOf(Items.TOTEM_OF_UNDYING) && storage.isOriginalTotem(stack, link)) {
                    // Remove the original totem
                    stack.decrement(1);
                    if (stack.isEmpty()) {
                        barrel.setStack(i, ItemStack.EMPTY);
                    }
                    barrel.markDirty();

                    player.sendMessage(Text.literal("§6§lStasis Chamber: §rThe linked totem in the barrel has been consumed to save you!"), true);
                    break;
                }
            }
        }

        // Remove the link since the original is gone
        storage.removeLink(barrelPos);
        storage.save(serverWorld);

        // Mark the copy as "used" so it doesn't trigger again
        copyStack.getOrCreateNbt().putBoolean("totemstasischamber:used", true);
    }
}