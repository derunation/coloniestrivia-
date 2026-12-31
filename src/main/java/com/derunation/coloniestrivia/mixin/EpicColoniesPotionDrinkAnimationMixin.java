package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.kenji.epic_colonies.api.CitizenPatchData;
import net.kenji.epic_colonies.gameasset.patch.CitizenEntityPatch;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.UseAnim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.animation.LivingMotions;

/**
 * Epic Colonies maps every item use to its generic USE motion. For potion drinking, override only
 * the optional motion before {@code onCitizenTick} copies it to the previous-motion field, using
 * the DRINK motion that Epic Colonies already registered (LivingMotions.DRINK -> BIPED_DRINK).
 * The injection runs on the logical client only; all other item uses keep USE.
 */
@Mixin(value = CitizenEntityPatch.class, remap = false)
public abstract class EpicColoniesPotionDrinkAnimationMixin {
    @Inject(method = "onCitizenTick", at = @At(
        value = "INVOKE",
        target = "Lnet/kenji/epic_colonies/gameasset/patch/CitizenEntityPatch;tickCurrentOptionalMotion()V",
        shift = At.Shift.AFTER), remap = false)
    private void coloniestrivia$useDrinkMotion(CallbackInfo ci) {
        CitizenEntityPatch<?> self = (CitizenEntityPatch<?>) (Object) this;
        if (!(self.getOriginal() instanceof AbstractEntityCitizen citizen)
            || !citizen.level().isClientSide || !citizen.isUsingItem()) {
            return;
        }
        // Main-hand equipment is always synced; useItem is only populated on the client after the
        // using flag arrives, so check the hand here to avoid missing the first animation tick.
        ItemStack useItem = citizen.getMainHandItem();
        if (!(useItem.getItem() instanceof PotionItem)
            || useItem.getUseAnimation() != UseAnim.DRINK) {
            return;
        }
        CitizenPatchData data = self.getCitizenPatchData();
        if (data != null) {
            data.currentOptionalCompositeMotion = LivingMotions.DRINK;
        }
    }
}
