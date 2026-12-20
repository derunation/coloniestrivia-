package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.MapLayers;
import com.ldtteam.blockui.views.BOWindow;
import dev.diorama.MapScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When a MineColonies/BlockUI window is opened from the map (or from another window above the map),
 * push it as a GUI layer instead of replacing the screen, so the map and its zoom/position survive.
 */
@Mixin(value = BOWindow.class, remap = false)
public abstract class BOWindowOpenMixin {
    @Inject(method = "open", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$openOverMap(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        BOWindow window = (BOWindow) (Object) this;
        if (MapLayers.mapIsBelow()) {
            Screen target = window.getScreen();
            if (MapLayers.contains(target)) {
                // Returning to an existing BlockUI window (for example a parent window or the
                // crafting container's callback after a request picker). Reinitialize it in place
                // rather than pushing a second copy and losing the layers above it.
                MapLayers.revealAndReinitialize(target);
                ci.cancel();
                return;
            }
        }
        if (minecraft.screen instanceof MapScreen) {
            window.openAsLayer();
            ci.cancel();
        } else if (MapLayers.mapIsBelow()) {
            if (!(minecraft.screen instanceof AbstractContainerScreen)) {
                // BlockUI's open() replaces the current screen; do the same with the top GUI layer
                // while leaving the map underneath untouched. This also keeps Back/tab navigation
                // from stacking old window instances forever.
                MapLayers.pop();
            }
            // A BlockUI dialog opened from a container (e.g. the request picker in the crafting
            // screen) is kept above that container so its callback can return to the container.
            window.openAsLayer();
            ci.cancel();
        }
    }
}
