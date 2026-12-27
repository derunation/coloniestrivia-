package com.derunation.coloniestrivia.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.HutPicker;
import com.derunation.coloniestrivia.client.MapIconFilters;
import com.derunation.coloniestrivia.client.MapIcons;
import com.derunation.coloniestrivia.client.MapFilterButtons;
import com.derunation.coloniestrivia.client.ResearchAccess;
import com.derunation.coloniestrivia.client.StockView;
import com.derunation.coloniestrivia.client.tooltip.MapTooltips;
import dev.diorama.MapScreen;
import dev.diorama.craft.Crafts;
import dev.diorama.craft.FarTrains;
import dev.diorama.render.MapLevel;
import dev.diorama.render.MapViewport;
import dev.diorama.render.Markers;
import dev.diorama.render.Radar;
import dev.diorama.waypoint.WaypointOverlay;
import java.util.ArrayList;
import java.util.List;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws Colonies Trivia's item icons with Diorama's map viewport and makes them clickable.
 */
@Mixin(value = MapScreen.class, remap = false)
public abstract class MapScreenMixin {
    @Shadow
    private Button export;
    @Shadow
    private Button zoomIn;
    @Shadow
    private Button zoomOut;
    @Shadow
    private Button recenter;
    @Shadow
    private Button facingButton;
    @Shadow
    private Button dayNightButton;
    @Shadow
    private Button sliceUp;
    @Shadow
    private Button sliceDown;
    @Shadow
    private Button drawButton;

    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/render/Markers;player(Lnet/minecraft/client/gui/GuiGraphics;FFFF)V",
            ordinal = 0,
            shift = At.Shift.AFTER
        ),
        remap = false
    )
    private void coloniestrivia$renderIcons(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        MapScreen self = (MapScreen) (Object) this;
        if (!BuildPlanner.isSandTableUnlocked()) {
            if (StockView.isActive()) {
                StockView.renderMapMask(self, graphics);
                graphics.flush();
                coloniestrivia$resetGuiDepth();
            }
            graphics.flush();
            return;
        }
        HutPicker.updateHover(self, mouseX, mouseY);
        if (BuildPlanner.isActive()) {
            // Draw the dark mask after Diorama's map/radar/waypoint layers and then only the
            // planner-filtered bright icons. Diorama's own bars and widgets are drawn afterwards.
            BuildPlanner.renderMapLayer(self, graphics, mouseX, mouseY);
            graphics.flush();
            coloniestrivia$resetGuiDepth();
        } else if (StockView.isActive()) {
            StockView.renderMapMask(self, graphics);
            graphics.flush();
            coloniestrivia$resetGuiDepth();
        } else {
            MapIcons.render(graphics, self);
            // GuiGraphics.renderItem draws in 3D with depth testing. Diorama's later 2D map UI is
            // affected by that depth state, so reset the GUI depth buffer before drawing overlays.
            graphics.flush();
            coloniestrivia$resetGuiDepth();
            // Keep Diorama's waypoint pins above our icons (they were drawn before the player arrow).
            MapViewport.View view = self.view();
            if (view != null && !self.pins().isEmpty()) {
                WaypointOverlay.Pin hoveredPin = WaypointOverlay.under(self.pins(), (double) mouseX, (double) mouseY);
                WaypointOverlay.draw(graphics, view, self.pins(), true, hoveredPin);
                graphics.flush();
                coloniestrivia$resetGuiDepth();
            }
        }
        MapFilterButtons.render(self, graphics, mouseX, mouseY, partialTick);
        ResearchAccess.renderRangeSquare(graphics, self);
        graphics.flush();
    }

    @Inject(method = "render", at = @At("TAIL"), remap = false)
    private void coloniestrivia$renderHutPicker(
        GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci
    ) {
        boolean sandTable = BuildPlanner.isSandTableUnlocked();
        boolean drawn = sandTable && BuildPlanner.render(
            (MapScreen) (Object) this, graphics, mouseX, mouseY, partialTick
        );
        if (StockView.render((MapScreen) (Object) this, graphics, mouseX, mouseY, partialTick)) {
            drawn = true;
        }
        if (sandTable && HutPicker.render((MapScreen) (Object) this, graphics, mouseX, mouseY)) {
            drawn = true;
        }
        if (drawn) {
            coloniestrivia$resetGuiDepth();
        }
    }

    private static void coloniestrivia$resetGuiDepth() {
        RenderSystem.depthMask(true);
        RenderSystem.clearDepth(1.0D);
        // clearDepth() only sets the value used by glClear; it does not clear the buffer itself.
        RenderSystem.clear(256, Minecraft.ON_OSX); // 256 == org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT
    }

    /**
     * Our icon tooltip outranks Diorama's entity blips. Returning no hovered blip here makes
     * Diorama fall through to spotTooltip(), which we replace with the icon tooltip. Control,
     * waypoint and train tooltips keep their existing higher priority.
     */
    @Redirect(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/render/Radar;under(Ldev/diorama/render/MapViewport$View;Ljava/util/List;DD)Ldev/diorama/render/Radar$Blip;"
        ),
        remap = false
    )
    private Radar.Blip coloniestrivia$iconTooltipOverEntity(
        MapViewport.View view, List<Radar.Blip> blips, double mouseX, double mouseY
    ) {
        MapScreen self = (MapScreen) (Object) this;
        if (ResearchAccess.isNoticeActive()) {
            return null;
        }
        if (StockView.isActive()) {
            return null;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return Radar.under(view, blips, mouseX, mouseY);
        }
        if (BuildPlanner.isActive()
            || BuildPlanner.overPlannerUi(self, (int) mouseX, (int) mouseY)
            || HutPicker.isOpen()
            || MapFilterButtons.isOver(self, mouseX, mouseY)
            || MapIcons.iconAt(self, (int) mouseX, (int) mouseY) != null) {
            return null;
        }
        return Radar.under(view, blips, mouseX, mouseY);
    }

    /** The planner darkens the map and owns its hover, so hide Diorama's waypoint tooltip too. */
    @Redirect(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/waypoint/WaypointOverlay;under(Ljava/util/List;DD)Ldev/diorama/waypoint/WaypointOverlay$Pin;"
        ),
        remap = false
    )
    private WaypointOverlay.Pin coloniestrivia$suppressPlannerWaypointHover(
        List<WaypointOverlay.Pin> pins, double mouseX, double mouseY
    ) {
        return BuildPlanner.isActive() || StockView.isActive()
            ? null : WaypointOverlay.under(pins, mouseX, mouseY);
    }

    /** Keep Diorama's train hover from leaking through the planner mask. */
    @Redirect(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/craft/FarTrains;draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/diorama/render/MapViewport$View;Ldev/diorama/render/MapLevel;Ljava/lang/String;Ldev/diorama/craft/Crafts;II)Lnet/minecraft/network/chat/Component;"
        ),
        remap = false
    )
    private Component coloniestrivia$suppressPlannerTrainHover(
        GuiGraphics graphics, MapViewport.View view, MapLevel shown, String dimension,
        Crafts crafts, int mouseX, int mouseY
    ) {
        return BuildPlanner.isActive() || StockView.isActive()
            ? null
            : FarTrains.draw(graphics, view, shown, dimension, crafts, mouseX, mouseY);
    }

    /**
     * The citizen filter button is a quick layer toggle for Diorama's MineColonies citizen blips.
     * Filtering Radar.collect's result also removes them from hover/tooltip handling because
     * MapScreen stores exactly this list in its blips field.
     */
    @Redirect(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ldev/diorama/render/Radar;collect(Ldev/diorama/render/MapViewport$View;FZ)Ljava/util/List;"
        ),
        remap = false
    )
    private List<Radar.Blip> coloniestrivia$filterCitizenBlips(
        MapViewport.View view, float partialTick, boolean fullscreen
    ) {
        List<Radar.Blip> blips = Radar.collect(view, partialTick, fullscreen);
        if (!BuildPlanner.isSandTableUnlocked()) {
            return blips;
        }
        boolean showCitizens = MapIconFilters.showCitizens(view.layer());
        boolean deploy = BuildPlanner.isDeployMode();
        if (!deploy) {
            if (showCitizens) {
                return blips;
            }
            List<Radar.Blip> filtered = new ArrayList<>(blips.size());
            for (Radar.Blip blip : blips) {
                if (!"minecolonies:citizen".equals(EntityType.getKey(blip.entity().getType()).toString())) {
                    filtered.add(blip);
                }
            }
            return filtered;
        }
        // Deploy mode normally shows only selected-building guards (if citizens are enabled) and
        // raiders. In the Hidden icon mode with citizens enabled, every guard citizen is shown
        // behind the planner mask so right-drag can select buildings through their guards.
        boolean allGuardCitizens = MapIconFilters.effectiveIconMode(view.layer())
            == MapIconFilters.IconMode.HIDDEN;
        List<Radar.Blip> filtered = new ArrayList<>(blips.size());
        for (Radar.Blip blip : blips) {
            if (blip.entity() instanceof AbstractEntityMinecoloniesRaider) {
                filtered.add(blip);
                continue;
            }
            if (!"minecolonies:citizen".equals(EntityType.getKey(blip.entity().getType()).toString())) {
                continue;
            }
            if (showCitizens && blip.entity() instanceof AbstractEntityCitizen citizen) {
                ICitizenDataView data = citizen.getCitizenDataView();
                if (data == null) {
                    continue;
                }
                boolean wanted;
                if (allGuardCitizens) {
                    var job = data.getJobView();
                    wanted = job != null && job.getEntry() != null
                        && BuildPlanner.isGuardJobKey(job.getEntry().getKey());
                } else {
                    wanted = BuildPlanner.isDeployGuardCitizen(data.getColonyId(), data.getId());
                }
                if (wanted) {
                    filtered.add(blip);
                }
            }
        }
        return filtered;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$clickFilterButtons(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        MapScreen self = (MapScreen) (Object) this;
        if (StockView.mouseClicked(self, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (BuildPlanner.mouseClicked(self, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (HutPicker.mouseClicked(self, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (MapFilterButtons.mouseClicked(self, x, y, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$dragHutPickerScrollbar(
        double x, double y, int button, double dragX, double dragY, CallbackInfoReturnable<Boolean> cir
    ) {
        if (StockView.mouseDragged((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (BuildPlanner.mouseDragged((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (HutPicker.mouseDragged((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$releaseHutPickerScrollbar(
        double x, double y, int button, CallbackInfoReturnable<Boolean> cir
    ) {
        if (StockView.mouseReleased((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (BuildPlanner.mouseReleased((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
            return;
        }
        if (HutPicker.mouseReleased((MapScreen) (Object) this, x, y, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$scrollHutPicker(
        double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir
    ) {
        if (StockView.mouseScrolled((MapScreen) (Object) this, x, y, scrollY)) {
            cir.setReturnValue(true);
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (BuildPlanner.mouseScrolled((MapScreen) (Object) this, x, y, scrollY)) {
            cir.setReturnValue(true);
            return;
        }
        if (HutPicker.mouseScrolled((MapScreen) (Object) this, x, y, scrollY)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$closeHutPicker(
        int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir
    ) {
        if (StockView.handleKeyPressed(key, scanCode, modifiers)) {
            cir.setReturnValue(true);
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (BuildPlanner.handleKeyPressed(key, scanCode, modifiers)) {
            cir.setReturnValue(true);
            return;
        }
        if (key == 256 && HutPicker.isOpen()) {
            HutPicker.close();
            cir.setReturnValue(true);
        }
    }

    /**
     * Diorama calls spotTooltip only after its own control, radar and waypoint tooltips declined.
     * Replacing its generic coordinate tooltip at the method head gives our icon the same tip
     * renderer and priority order without duplicating any tooltip drawing.
     */
    @Inject(method = "spotTooltip", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$iconTooltip(int mouseX, int mouseY, CallbackInfoReturnable<List<FormattedCharSequence>> cir) {
        if (ResearchAccess.isNoticeActive()) {
            List<FormattedCharSequence> notice = ResearchAccess.noticeTooltip();
            if (notice != null) {
                cir.setReturnValue(notice);
            }
            return;
        }
        if (StockView.isActive()) {
            cir.setReturnValue(List.of());
            return;
        }
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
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
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        if (button != 0 || BuildPlanner.isActive() || StockView.isActive()) {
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

    @Inject(method = "removed", at = @At("TAIL"), remap = false)
    private void coloniestrivia$clearPlanner(CallbackInfo ci) {
        BuildPlanner.reset();
        StockView.reset();
    }

    /**
     * While the planner owns the right edge, hide Diorama's right-side buttons (and move them
     * off-screen because Diorama draws the recenter player marker, slice carets and the pencil
     * icon directly from their positions even when the widget itself is hidden).
     */
    @Inject(method = "placeControls", at = @At("TAIL"), remap = false)
    private void coloniestrivia$hideRightControlsInPlanner(CallbackInfo ci) {
        if (!BuildPlanner.isActive() && !StockView.isActive()) {
            // Diorama's placeControls sets export/day-night/facing/slice visibility every frame,
            // but does not reset these four widgets after they have been hidden once.
            this.zoomIn.visible = true;
            this.zoomOut.visible = true;
            this.recenter.visible = true;
            this.drawButton.visible = true;
            return;
        }
        for (Button button : List.of(
            this.export, this.zoomIn, this.zoomOut, this.recenter, this.facingButton,
            this.dayNightButton, this.sliceUp, this.sliceDown, this.drawButton
        )) {
            button.visible = false;
            button.setPosition(-1000, -1000);
        }
    }
}
