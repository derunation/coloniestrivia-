package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.MapIcons;
import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import dev.diorama.waypoint.WaypointOverlay;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws Colonies Trivia's item icons with Diorama's map viewport and makes them clickable.
 */
@Mixin(value = MapScreen.class, remap = false)
public abstract class MapScreenMixin {
    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/waypoint/WaypointOverlay;draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/diorama/render/MapViewport$View;Ljava/util/List;ZLdev/diorama/waypoint/WaypointOverlay$Pin;)V",
            shift = At.Shift.BEFORE
        ),
        remap = false
    )
    private void coloniestrivia$renderIcons(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        MapIcons.render(graphics, (MapScreen) (Object) this);
    }

    @Inject(
        method = "released",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/waypoint/WaypointOverlay;under(Ljava/util/List;DD)Ldev/diorama/waypoint/WaypointOverlay$Pin;"
        ),
        cancellable = true,
        remap = false
    )
    private void coloniestrivia$clickIcon(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        MapScreen self = (MapScreen) (Object) this;
        if (button != 0) {
            return;
        }
        MapViewport.View view = self.view();
        if (view == null) {
            return;
        }
        if (WaypointOverlay.under(self.pins(), x, y) != null) {
            return; // Diorama's waypoints are drawn above our icons and keep click priority.
        }
        if (MapIcons.click(self, view, x, y)) {
            cir.setReturnValue(true);
        }
    }
}
