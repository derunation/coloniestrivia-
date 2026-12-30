package com.derunation.coloniestrivia.combat;

import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.modules.GuardBuildingModule;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Elite Scouts: guards whose guard-job primary skill is at least 20 use a wider, faster and
 * door-aware target search. The research node exists now, but its gate is intentionally disabled
 * for this version; only the primary-skill threshold is active.
 */
public final class EliteScout {
    public static final ResourceLocation RESEARCH_ID =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/elite_scouts");

    /** Temporarily disabled: the primary-skill threshold alone enables the enhanced search. */
    public static final boolean GATING_ENABLED = false;

    public static final int MIN_PRIMARY_SKILL = 20;
    public static final int ENHANCED_SEARCH_INTERVAL_TICKS = 40;
    public static final double SEARCH_RANGE_MULTIPLIER = 2.0D;
    public static final double TASK_DISTANCE_MULTIPLIER = 2.0D;

    private EliteScout() {
    }

    public static boolean isEnhancedGuard(Mob user) {
        return user instanceof AbstractEntityCitizen citizen && isEnhanced(citizen);
    }

    public static boolean isEnhanced(AbstractEntityCitizen citizen) {
        if (citizen == null || citizen.getCitizenData() == null) {
            return false;
        }
        ICitizenData data = citizen.getCitizenData();
        IJob<?> job = data.getJob();
        if (job == null) {
            return false;
        }
        IAssignsJob workModule = job.getWorkModule();
        if (!(workModule instanceof GuardBuildingModule worker)) {
            return false;
        }
        int primarySkill = data.getCitizenSkillHandler().getLevel(worker.getPrimarySkill());
        if (primarySkill < MIN_PRIMARY_SKILL) {
            return false;
        }
        if (!GATING_ENABLED) {
            return true;
        }
        IColony colony = data.getColony();
        if (colony == null || colony.getResearchManager() == null) {
            return false;
        }
        var tree = colony.getResearchManager().getResearchTree();
        return tree != null && tree.isComplete(RESEARCH_ID);
    }

    /**
     * Same eye-to-eye collision test as LivingEntity#hasLineOfSight, but doors and gates that the
     * guard can open are transparent. Foot guards can see through doors, fence gates, trapdoors and
     * MineColonies gates; mounted guards only through gates (fence gates and MineColonies gates).
     */
    public static boolean hasLineOfSight(AbstractEntityCitizen guard, Entity target) {
        if (guard == null || target == null || guard.level() != target.level()) {
            return false;
        }
        Vec3 from = new Vec3(guard.getX(), guard.getEyeY(), guard.getZ());
        Vec3 to = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        if (to.distanceToSqr(from) > 128.0D * 128.0D) {
            return false;
        }
        ClipContext context = new ClipContext(
            from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guard);
        BlockHitResult hit = new SightBlockGetter(guard.level(), GuardReach.isCavalry(guard))
            .clip(context);
        return hit.getType() == HitResult.Type.MISS;
    }

    private static boolean isTransparentSightBlock(BlockState state, boolean mounted) {
        Block block = state.getBlock();
        if (block instanceof FenceGateBlock || block instanceof AbstractBlockGate) {
            return true;
        }
        return !mounted && (block instanceof DoorBlock || block instanceof TrapDoorBlock);
    }

    private static final class SightBlockGetter implements BlockGetter {
        private final BlockGetter delegate;
        private final boolean mounted;

        private SightBlockGetter(BlockGetter delegate, boolean mounted) {
            this.delegate = delegate;
            this.mounted = mounted;
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return this.delegate.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState state = this.delegate.getBlockState(pos);
            return isTransparentSightBlock(state, this.mounted)
                ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return this.delegate.getFluidState(pos);
        }

        @Override
        public int getHeight() {
            return this.delegate.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return this.delegate.getMinBuildHeight();
        }
    }
}
