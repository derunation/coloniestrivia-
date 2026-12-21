package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.remote.RemotePreviewReceiver;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.blockui.controls.Button;
import com.ldtteam.structurize.api.RotationMirror;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.core.client.gui.WindowBuildDecoration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * WindowBuildDecoration normally compares its blueprint with the client level. Far-away chunks
 * are not present there, so all decoration blocks look missing. This mixin requests the same
 * resource list from the server (which scans its own world/blueprint) and, on failure, lets the
 * original client-side path run again.
 */
@Mixin(value = WindowBuildDecoration.class, remap = false)
public abstract class WindowBuildDecorationMixin implements RemotePreviewReceiver {
    @Shadow
    @Final
    private BlockPos structurePos;

    @Shadow
    @Final
    private String path;

    @Shadow
    @Final
    private RotationMirror rotationMirror;

    @Shadow
    @Final
    private Map<String, ItemStorage> resources;

    @Unique
    private String coloniestrivia$packName = "";

    @Unique
    private int coloniestrivia$pendingPreviewRequest = -1;

    @Unique
    private long coloniestrivia$previewRequestedAt;

    @Unique
    private boolean coloniestrivia$remoteUnavailable;

    @Unique
    private boolean coloniestrivia$remoteCompleted;

    @Inject(
        method = "<init>(Lnet/minecraft/core/BlockPos;Ljava/lang/String;Ljava/lang/String;Lcom/ldtteam/structurize/api/RotationMirror;Ljava/util/function/Function;)V",
        at = @At("RETURN"),
        remap = false
    )
    private void coloniestrivia$capturePackName(
        BlockPos pos, String packMeta, String path, RotationMirror rotation, Function<BlockPos, AbstractServerPlayMessage> message,
        CallbackInfo ci
    ) {
        this.coloniestrivia$packName = packMeta == null ? "" : packMeta;
    }

    @Inject(method = "updateResources", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$useRemoteDecorationPreview(CallbackInfo ci) {
        if (this.coloniestrivia$remoteUnavailable) {
            return;
        }
        WindowBuildDecoration self = (WindowBuildDecoration) (Object) this;
        if (this.coloniestrivia$remoteCompleted) {
            ci.cancel();
            return;
        }
        if (this.coloniestrivia$pendingPreviewRequest >= 0
            && System.currentTimeMillis() - this.coloniestrivia$previewRequestedAt < 5000L) {
            ci.cancel();
            return;
        }
        int requestId = RemoteBuildingData.requestDecorationPreview(
            this.coloniestrivia$packName, this.path, this.rotationMirror, this.structurePos
        );
        if (requestId < 0) {
            this.coloniestrivia$remoteUnavailable = true;
            return; // let the original client-side preview try as fallback
        }
        this.coloniestrivia$pendingPreviewRequest = requestId;
        this.coloniestrivia$previewRequestedAt = System.currentTimeMillis();
        this.resources.clear();
        self.updateResourceList();
        ci.cancel();
    }

    /**
     * updateBuilders() uses IColonyManager.getIColony, which on the client reads the owning
     * colony from the chunk at the decoration position. A far-away chunk is an empty client chunk
     * with no owning-colony capability, so MineColonies prints the misleading "outside of the
     * colony" chat message and closes the window even when the decoration is inside the colony.
     * MineColonies' own getClosestColonyView first uses chunk ownership when available and then
     * falls back to the nearest synced colony view; use it when the direct lookup returns null.
     */
    @Redirect(
        method = "updateBuilders",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/api/colony/IColonyManager;getIColony(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lcom/minecolonies/api/colony/IColony;"
        ),
        remap = false
    )
    private IColony coloniestrivia$findColonyForFarDecoration(
        IColonyManager manager, net.minecraft.world.level.Level level, BlockPos pos
    ) {
        IColony colony = manager.getIColony(level, pos);
        if (colony == null) {
            colony = manager.getClosestColonyView(level, pos);
        }
        return colony;
    }

    @Override
    public BlockPos coloniestrivia$buildingPos() {
        return this.structurePos;
    }

    @Override
    public void coloniestrivia$applyRemotePreview(
        int requestId, boolean ok, List<ItemStack> stacks, int[] counts
    ) {
        if (this.coloniestrivia$remoteCompleted && this.coloniestrivia$pendingPreviewRequest < 0) {
            return;
        }
        if (requestId != this.coloniestrivia$pendingPreviewRequest) {
            return;
        }
        this.coloniestrivia$pendingPreviewRequest = -1;
        if (!ok) {
            this.coloniestrivia$remoteUnavailable = true;
            return;
        }
        WindowBuildDecoration self = (WindowBuildDecoration) (Object) this;
        this.resources.clear();
        for (int i = 0; i < stacks.size(); i++) {
            self.addNeededResource(stacks.get(i), counts[i]);
        }
        self.updateResourceList();
        self.findPaneOfTypeByID("build", Button.class).show();
        this.coloniestrivia$remoteCompleted = true;
    }
}
