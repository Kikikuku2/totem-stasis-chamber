package com.example.totemstasischamber.mixin;

import com.example.totemstasischamber.data.StasisLinkStorage;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BarrelBlockEntity.class)
public abstract class BarrelBlockEntityMixin extends LootableContainerBlockEntity {
    protected BarrelBlockEntityMixin(net.minecraft.block.entity.BlockEntityType<?> type, BlockPos pos, net.minecraft.block.BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "writeNbt", at = @At("TAIL"))
    private void onWriteNbt(NbtCompound nbt, CallbackInfo ci) {
        // Save our custom data
        StasisLinkStorage storage = StasisLinkStorage.getInstance();
        if (storage.hasLink(this.pos)) {
            NbtCompound customTag = new NbtCompound();
            customTag.putBoolean("totemstasischamber:has_link", true);
            nbt.put("totemstasischamber", customTag);
        }
    }

    @Inject(method = "readNbt", at = @At("TAIL"))
    private void onReadNbt(NbtCompound nbt, CallbackInfo ci) {
        if (nbt.contains("totemstasischamber")) {
            NbtCompound customTag = nbt.getCompound("totemstasischamber");
            if (customTag.getBoolean("totemstasischamber:has_link")) {
                // Link will be restored by StasisLinkStorage.getOrCreate
            }
        }
    }

    // Detect when items are removed from barrel (including by hoppers, players, etc.)
    @Inject(method = "removeStack", at = @At("HEAD"))
    private void onRemoveStack(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        if (this.world == null || this.world.isClient()) return;

        ItemStack currentStack = this.getStack(slot);
        if (currentStack.isEmpty()) return;

        StasisLinkStorage storage = StasisLinkStorage.getInstance();
        StasisLinkStorage.LinkData link = storage.getLink(this.pos);

        if (link != null && storage.isOriginalTotem(currentStack, link)) {
            // The original totem is being removed - this should only happen when it pops
            // The link will be cleaned up by the pop handler
        }
    }

    // Also check on markDirty which is called when inventory changes
    @Inject(method = "markDirty", at = @At("TAIL"))
    private void onMarkDirty(CallbackInfo ci) {
        if (this.world == null || this.world.isClient()) return;

        StasisLinkStorage storage = StasisLinkStorage.getInstance();
        StasisLinkStorage.LinkData link = storage.getLink(this.pos);

        if (link != null) {
            // Check if original totem still exists
            boolean originalExists = false;
            for (int i = 0; i < this.size(); i++) {
                ItemStack stack = this.getStack(i);
                if (stack.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING) && storage.isOriginalTotem(stack, link)) {
                    originalExists = true;
                    break;
                }
            }

            if (!originalExists) {
                // Original totem was consumed - remove the link
                storage.removeLink(this.pos);
                storage.save(this.world);
            }
        }
    }
}