package com.derunation.coloniestrivia.mixin;

import dev.su5ed.somnia.SomniaObjects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Somnia Awoken CE 3.5.0 registers its Awakening/Insomnia brewing recipes with
 * {@code Ingredient.of(ItemStack...)}. In 1.21.1 a normal Ingredient only compares the item, so
 * the Night Vision requirement ignored the PotionContents component: every potion could be used
 * as the input, and the custom recipe also shadowed the vanilla Healing recipe.
 *
 * <p>This optional compatibility patch (applied only when Somnia is installed) replaces the six
 * custom registrations with exact Potion-holder mixes. Normal {@code addMix} entries compare the
 * input potion holder from {@code PotionContents}, so Healing and Strong Healing keep their
 * vanilla recipes.</p>
 */
@Mixin(value = SomniaObjects.class, remap = false)
public abstract class SomniaBrewingRecipeMixin {
    @Inject(method = "registerBrewingRecipes", at = @At("HEAD"), cancellable = true,
        remap = false)
    private static void coloniestrivia$registerExactPotionMixes(
        RegisterBrewingRecipesEvent event, CallbackInfo ci
    ) {
        PotionBrewing.Builder builder = event.getBuilder();
        builder.addMix(Potions.NIGHT_VISION, Items.GLISTERING_MELON_SLICE,
            SomniaObjects.AWAKENING_POTION);
        builder.addMix(Potions.LONG_NIGHT_VISION, Items.GLISTERING_MELON_SLICE,
            SomniaObjects.LONG_AWAKENING_POTION);
        builder.addMix(Potions.NIGHT_VISION, Items.BLAZE_POWDER,
            SomniaObjects.STRONG_AWAKENING_POTION);
        builder.addMix(SomniaObjects.AWAKENING_POTION, Items.FERMENTED_SPIDER_EYE,
            SomniaObjects.INSOMNIA_POTION);
        builder.addMix(SomniaObjects.LONG_AWAKENING_POTION, Items.FERMENTED_SPIDER_EYE,
            SomniaObjects.LONG_INSOMNIA_POTION);
        builder.addMix(SomniaObjects.STRONG_AWAKENING_POTION, Items.FERMENTED_SPIDER_EYE,
            SomniaObjects.STRONG_INSOMNIA_POTION);
        ci.cancel();
    }
}
