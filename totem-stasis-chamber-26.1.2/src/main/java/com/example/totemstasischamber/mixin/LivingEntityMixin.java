package com.example.totemstasischamber.mixin;

import com.example.totemstasischamber.StasisLinks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    // Runs just before vanilla looks for a totem in the entity's hands.
    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"))
    private void totemstasischamber$checkLink(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        // Totems don't work against /kill or the void, so don't use up the stored one.
        if (!(entity.level() instanceof ServerLevel level)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (!stack.has(DataComponents.DEATH_PROTECTION)) {
                continue;
            }
            if (!StasisLinks.isCopy(stack) || StasisLinks.consumeOriginal(level.getServer(), stack)) {
                return; // vanilla pops this totem
            }
            // The stored totem is gone, so this copy no longer protects.
            stack.remove(DataComponents.DEATH_PROTECTION);
        }
    }
}
