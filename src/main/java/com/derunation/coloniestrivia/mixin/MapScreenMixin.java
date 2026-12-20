package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.MapIcons;
import com.derunation.coloniestrivia.client.tooltip.MapTooltips;
import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import dev.diorama.waypoint.WaypointOverlay;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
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

    /**
     * Diorama calls spotTooltip only after its own control, radar and waypoint tooltips declined.
     * Replacing its generic coordinate tooltip at the method head gives our icon the same tip
     * renderer and priority order without duplicating any tooltip drawing.
     */
    @Inject(method = "spotTooltip", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$iconTooltip(int mouseX, int mouseY, CallbackInfoReturnable<List<FormattedCharSequence>> cir) {
        List<FormattedCharSequence> lines = MapTooltips.tooltipAt((MapScreen) (Object) this, mouseX, mouseY);
        if (lines != null) {
            cir.setReturnValue(lines);
        }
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
