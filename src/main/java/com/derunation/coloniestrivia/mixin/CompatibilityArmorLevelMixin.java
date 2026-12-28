package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.compatibility.Compatibility;
import com.minecolonies.api.util.ItemStackUtils;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies caches armor levels once during common setup. Mods that change item attributes
 * later (Property Modifier configs, Antique Legacy updates) then stay invisible: the tooltip shows
 * the new armor/toughness while guards still see the old tier. Compute armor levels live from the
 * current stack attributes instead of the startup cache.
 */
@Mixin(value = Compatibility.class, remap = false)
public abstract class CompatibilityArmorLevelMixin {
    @Inject(method = "getItemLevel", at = @At("HEAD"), cancellable = true, remap = false)
    private static void coloniestrivia$liveArmorLevel(
        ItemStack stack, CallbackInfoReturnable<Integer> cir
    ) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ArmorItem) {
            cir.setReturnValue(ItemStackUtils.getArmorLevel(stack));
        }
    }
}
