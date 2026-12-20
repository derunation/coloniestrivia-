package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.MapLayers;
import com.ldtteam.blockui.BOScreen;
import dev.diorama.MapScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Container screens opened while the map is below (inventory, crafting, teaching, ...) are pushed
 * as layers instead of clearing the whole screen stack. Server-initiated container closes and
 * screen closes that use setScreen(null) pop the top layer for the same reason.
 */
@Mixin(value = Minecraft.class, remap = false)
public abstract class MinecraftSetScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$keepMapBelow(Screen screen, CallbackInfo ci) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (screen == null) {
            if (!MapLayers.mapIsBelow() || minecraft.screen == null || minecraft.screen instanceof MapScreen) {
                return;
            }
            if (minecraft.level == null || minecraft.player == null || minecraft.player.isDeadOrDying()) {
                return;
            }
            MapLayers.pop();
            ci.cancel();
            return;
        }
        if (!(screen instanceof AbstractContainerScreen) && !(screen instanceof BOScreen)) {
            return;
        }
        if (MapLayers.mapIsBelow() && MapLayers.contains(screen)) {
            // Return to an existing screen instance (for example WindowCrafting's request-picker
            // callback calls setScreen(originalContainerScreen)). Remove layers above it and
            // reinitialize it in place without clearing the map layer.
            MapLayers.revealAndReinitialize(screen);
            ci.cancel();
            return;
        }
        if (minecraft.screen instanceof MapScreen) {
            // A container/window requested directly from the map: keep the map below it.
            MapLayers.push(screen);
            ci.cancel();
            return;
        }
        if (!MapLayers.mapIsBelow()) {
            return;
        }
        if (minecraft.screen instanceof BOScreen) {
            if (screen instanceof BOScreen) {
                // BlockUI's normal open() would replace the current window.
                MapLayers.pop();
            }
            // A container opened from a building window stays above that window; closing the
            // container returns to the building window, closing that returns to the map.
            MapLayers.push(screen);
            ci.cancel();
            return;
        }
        if (minecraft.screen instanceof AbstractContainerScreen) {
            // Container screens use setScreen(this) to reinitialize themselves. Replace the
            // current container layer instead of stacking another copy of it.
            MapLayers.pop();
            MapLayers.push(screen);
            ci.cancel();
            return;
        }
        // Unknown screen layer above the map: preserve the map but replace the top layer.
        MapLayers.pop();
        MapLayers.push(screen);
        ci.cancel();
    }
}
