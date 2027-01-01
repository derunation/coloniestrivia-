package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingAlchemist;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies registers blueprint brewing stands on every construction/upgrade pass and loads
 * the persisted list verbatim. The same stand can therefore appear many times in the list. The
 * alchemist AI iterates that list for inventory counts, bubbling-stand counts, fuel requests and
 * brewing acceleration, so duplicates distort all of those values (and can make a partially
 * filled stand stall after two potion bottles).
 *
 * <p>This removes only duplicate positions, preserving MineColonies' design of registering
 * brewing stands from building blueprints. It intentionally does not discover stands placed
 * manually by players.</p>
 */
@Mixin(value = BuildingAlchemist.class, remap = false)
public abstract class BuildingAlchemistBrewingStandDedupeMixin {
    @Shadow
    @Final
    private List<BlockPos> brewingStands;

    @Unique
    private void coloniestrivia$dedupeBrewingStands() {
        if (this.brewingStands == null || this.brewingStands.size() <= 1) {
            return;
        }
        Set<BlockPos> unique = new LinkedHashSet<>(this.brewingStands);
        int removed = this.brewingStands.size() - unique.size();
        if (removed <= 0) {
            return;
        }
        this.brewingStands.clear();
        this.brewingStands.addAll(unique);
        ColoniesTrivia.LOGGER.info(
            "Removed {} duplicate alchemist brewing-stand registration(s)", removed);
    }

    @Inject(
        method = "registerBlockPosition(Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Level;)V",
        at = @At("TAIL"),
        remap = false
    )
    private void coloniestrivia$dedupeAfterRegister(
        BlockState block, BlockPos pos, Level world, CallbackInfo ci
    ) {
        this.coloniestrivia$dedupeBrewingStands();
    }

    @Inject(
        method = "deserializeNBT(Lnet/minecraft/core/HolderLookup$Provider;"
            + "Lnet/minecraft/nbt/CompoundTag;)V",
        at = @At("TAIL"),
        remap = false
    )
    private void coloniestrivia$dedupeAfterDeserialize(
        HolderLookup.Provider provider, CompoundTag compound, CallbackInfo ci
    ) {
        this.coloniestrivia$dedupeBrewingStands();
    }

    @Inject(method = "getAllBrewingStandPositions", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$dedupeReturnedPositions(
        CallbackInfoReturnable<List<BlockPos>> cir
    ) {
        if (this.brewingStands == null || this.brewingStands.size() <= 1) {
            return;
        }
        cir.setReturnValue(new ArrayList<>(new LinkedHashSet<>(this.brewingStands)));
    }
}
