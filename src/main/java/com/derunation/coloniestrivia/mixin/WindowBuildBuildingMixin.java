package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.remote.RemotePreviewReceiver;
import com.ldtteam.blockui.views.DropDownList;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.client.gui.WindowBuildBuilding;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The build/repair resource preview normally scans the building blueprint against the client
 * world. The client does not have far-away chunks, so an unloaded building looks like it is made
 * entirely of missing blocks. For those buildings ask the server for the authoritative preview.
 */
@Mixin(value = WindowBuildBuilding.class, remap = false)
public abstract class WindowBuildBuildingMixin implements RemotePreviewReceiver {
    @Shadow
    @Final
    private IBuildingView building;

    @Shadow
    @Final
    private Map<String, ItemStorage> resources;

    @Shadow
    private List<String> styles;

    @Shadow
    private DropDownList stylesDropDownList;

    @Shadow
    private int tick;

    @Unique
    private int coloniestrivia$pendingPreviewRequest = -1;

    @Unique
    private String coloniestrivia$requestedPreviewCombo;

    @Unique
    private String coloniestrivia$completedPreviewCombo;

    @Unique
    private long coloniestrivia$previewRequestedAt;

    @Inject(method = "updateResources", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$requestRemotePreview(CallbackInfo ci) {
        BlockPos pos = this.building.getPosition();
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) {
            return;
        }
        // Do not use Level#hasChunk: ClientLevel.hasChunk(int,int) always returns true in 1.21.1.
        // In singleplayer always ask the server so the building's real block entities AND entities
        // (item frames, armor stands, ...) are considered, even if only their chunks are loaded on
        // the client but the entities are outside entity-tracking distance.
        // On a server without this mod, keep MineColonies' local calculation for loaded chunks.
        if (!minecraft.hasSingleplayerServer()
            && level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null) {
            return;
        }
        int selected = this.stylesDropDownList.getSelectedIndex();
        if (selected < 0 || selected >= this.styles.size()) {
            return;
        }
        WindowBuildBuilding self = (WindowBuildBuilding) (Object) this;
        int targetLevel = this.building.getBuildingLevel();
        if (self.canBeUpgraded()) {
            targetLevel++;
        }
        String style = this.styles.get(selected);
        String combo = style + '\u0000' + targetLevel;
        if (combo.equals(this.coloniestrivia$completedPreviewCombo)) {
            ci.cancel();
            return;
        }
        if (combo.equals(this.coloniestrivia$requestedPreviewCombo)
            && this.coloniestrivia$pendingPreviewRequest != -1
            && System.currentTimeMillis() - this.coloniestrivia$previewRequestedAt < 5000L) {
            this.tick = 20; // keep onUpdate polling so a lost response can be retried after 5s
            ci.cancel();
            return;
        }
        int requestId = RemoteBuildingData.requestPreview(this.building, style, targetLevel);
        if (requestId < 0) {
            return; // network unavailable: keep MineColonies' local fallback
        }
        ColoniesTrivia.LOGGER.info(
            "PROBE [preview request] building={} style={} targetLevel={} request={}",
            pos, style, targetLevel, requestId
        );
        this.coloniestrivia$requestedPreviewCombo = combo;
        this.coloniestrivia$pendingPreviewRequest = requestId;
        this.coloniestrivia$previewRequestedAt = System.currentTimeMillis();
        this.tick = 20;
        this.resources.clear();
        self.updateResourceList();
        ci.cancel();
    }

    @Override
    public BlockPos coloniestrivia$buildingPos() {
        return this.building.getID();
    }

    @Override
    public void coloniestrivia$applyRemotePreview(
        int requestId, boolean ok, List<ItemStack> stacks, int[] counts
    ) {
        ColoniesTrivia.LOGGER.info(
            "PROBE [preview apply] building={} request={} ok={} resources={}",
            this.building.getID(), requestId, ok, stacks.size()
        );
        if (requestId != this.coloniestrivia$pendingPreviewRequest) {
            return;
        }
        this.coloniestrivia$pendingPreviewRequest = -1;
        if (!ok) {
            this.coloniestrivia$completedPreviewCombo = this.coloniestrivia$requestedPreviewCombo;
            return;
        }
        WindowBuildBuilding self = (WindowBuildBuilding) (Object) this;
        this.resources.clear();
        for (int i = 0; i < stacks.size(); i++) {
            self.addNeededResource(stacks.get(i), counts[i]);
        }
        self.updateResourceList();
        this.coloniestrivia$completedPreviewCombo = this.coloniestrivia$requestedPreviewCombo;
    }
}
