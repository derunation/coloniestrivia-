package com.derunation.coloniestrivia.combat;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.research.util.ResearchConstants;
import com.minecolonies.core.entity.other.cavalry.CavalryHorseEntity;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * First-pass simulated cavalry charge. A mounted cavalryman searches for a reachable straight
 * corridor from 10-20 blocks in front of the target to a point 3-5 blocks behind it. If found,
 * normal combat movement is replaced by a MineColonies-navigation approach followed by a
 * straight-line charge driven directly at the mount's own speed.
 *
 * <p>This is deliberately a visual/physics approximation: the Epic Fight mount attack animation
 * has no root motion, so the charge goal supplies the charge movement. The charge is gated by the
 * Whirlwind research.</p>
 */
public final class CavalryChargeGoal extends Goal {
    private static final double[] START_RADII = {10.0D, 14.0D, 18.0D, 20.0D};
    private static final int ANGLES = 12;
    private static final double BEHIND_DISTANCE = 4.0D;
    private static final double START_ARRIVAL = 1.6D;
    private static final double END_ARRIVAL = 1.6D;
    private static final double MIN_CHARGE_DISTANCE_MARGIN = 0.6D;
    private static final double TARGET_DRIFT_TOLERANCE = 2.0D;
    /**
     * The measured contact delay of SPEAR_MOUNT_ATTACK in the 0.5.9 test logs was ~0.60 s. The
     * charge goal starts the attack this much earlier (scaled by the actual mount speed).
     */
    private static final double ATTACK_LEAD_SECONDS = 0.60D;
    /**
     * Vanilla ridden-horse ground speed in blocks/second per point of MOVEMENT_SPEED. For a
     * player-ridden horse the attribute itself is the travel speed input; at 20 TPS and normal
     * ground friction that gives roughly attribute * 43 blocks/second. This is not the much slower
     * AI MoveControl walking pace.
     */
    private static final double MOUNTED_SPEED_BPS_FACTOR = 43.0D;
    private static final double DAMAGE_BONUS_PER_SPEED = 0.10D;
    private static final double MAX_DAMAGE_MULTIPLIER = 3.0D;
    private static final double MAX_MEASURED_SPEED_BPS = 30.0D;
    /** Vanilla knockback strength for Knockback II (enchantment level * 0.5). */
    public static final double KNOCKBACK_STRENGTH = 1.0D;
    private static final long ATTACK_BUFF_TICKS = 100L;
    private static final long SEARCH_INTERVAL = 20L;
    private static final long RETRY_COOLDOWN = 40L;
    private static final long MIN_APPROACH_TIMEOUT = 120L;
    private static final long MAX_APPROACH_TIMEOUT = 600L;
    private static final long CHARGE_TIMEOUT = 200L;
    private static final long VALIDATE_INTERVAL = 10L;
    private static final WeakHashMap<AbstractEntityCitizen, CavalryChargeGoal> ACTIVE =
        new WeakHashMap<>();
    private static final WeakHashMap<AbstractEntityCitizen, Long> LAST_FINISHED =
        new WeakHashMap<>();
    private static final WeakHashMap<AbstractEntityCitizen, ChargeAttack> ATTACKS =
        new WeakHashMap<>();

    private final AbstractEntityCitizen citizen;
    private CavalryHorseEntity horse;
    private LivingEntity target;
    private Vec3 targetStart;
    private BlockPos startPos;
    private BlockPos endPos;
    private Stage stage = Stage.IDLE;
    private boolean ended;
    private boolean attackAllowed;
    private boolean attackTriggered;
    private boolean endReached;
    private double plannedChargeSpeedBps;
    private double driveSpeedBps;
    private double measuredSpeedBps;
    private double lastHorseX;
    private double lastHorseZ;
    private double chargeDirectionX;
    private double chargeDirectionZ;
    private float chargeHeadingYaw;
    private long nextSearchTick;
    private long nextValidateTick;
    private long stageStartTick;
    private long lastProgressTick;
    private long approachTimeoutTicks;
    private double lastDistanceToEnd;
    private int driveTicks;

    private enum Stage {
        IDLE,
        APPROACH,
        CHARGE
    }

    private record Geometry(BlockPos start, BlockPos end) {
    }

    public CavalryChargeGoal(AbstractEntityCitizen citizen) {
        this.citizen = citizen;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (citizen.level().isClientSide() || !mounted()) {
            return false;
        }
        if (!GuardReach.isCavalry(citizen) || !hasWhirlwindResearch(citizen)) {
            return false;
        }
        if (combatSuppressed(citizen)) {
            return false;
        }
        // The mounted charge reuses Epic Fight's existing polearm-mount attack. Other weapons keep
        // their normal mounted behavior instead of starting a charge with a mismatched animation.
        if (!CavalryEquipmentTypes.isEpicFightPolearm(citizen.getMainHandItem())) {
            return false;
        }
        LivingEntity currentTarget = citizen.getTarget();
        double minimumDistance =
            GuardReach.mountedCavalryAttackReach(citizen) + MIN_CHARGE_DISTANCE_MARGIN;
        if (!validTarget(currentTarget)
            || citizen.distanceToSqr(currentTarget) <= minimumDistance * minimumDistance) {
            return false;
        }
        long now = citizen.level().getGameTime();
        if (now < nextSearchTick) {
            return false;
        }
        Long finished = LAST_FINISHED.get(citizen);
        if (finished != null && now - finished < RETRY_COOLDOWN) {
            return false;
        }
        nextSearchTick = now + SEARCH_INTERVAL;

        Geometry geometry = findGeometry(citizen.level(), currentTarget, citizen);
        if (geometry == null) {
            return false;
        }

        this.horse = (CavalryHorseEntity) citizen.getVehicle();
        this.target = currentTarget;
        this.targetStart = currentTarget.position();
        this.startPos = geometry.start();
        this.endPos = geometry.end();
        this.stage = Stage.APPROACH;
        this.ended = false;
        this.attackAllowed = false;
        this.attackTriggered = false;
        this.endReached = false;
        this.plannedChargeSpeedBps = 0.0D;
        this.driveSpeedBps = 0.0D;
        this.measuredSpeedBps = 0.0D;
        this.lastHorseX = horse.getX();
        this.lastHorseZ = horse.getZ();
        this.driveTicks = 0;
        this.chargeDirectionX = 1.0D;
        this.chargeDirectionZ = 0.0D;
        double startDistance = Math.sqrt(citizen.distanceToSqr(
            startPos.getX() + 0.5D, startPos.getY(), startPos.getZ() + 0.5D));
        this.approachTimeoutTicks = Mth.clamp(
            (long)Math.ceil((startDistance + 4.0D) / 0.75D * 20.0D),
            MIN_APPROACH_TIMEOUT, MAX_APPROACH_TIMEOUT);
        this.stageStartTick = now;
        this.lastProgressTick = now;
        ACTIVE.put(citizen, this);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        // Once the attack has been launched, the charge is committed: target death, knockback
        // displacement or a threat-table switch must not end the pass-through early.
        return !ended && mounted() && (attackTriggered
            || (validTarget(citizen.getTarget())
                && (stage == Stage.CHARGE || !combatSuppressed(citizen))));
    }

    @Override
    public void start() {
        // State was prepared in canUse() so the mounted attack condition can already see that a
        // charge is in progress.
        lastHorseX = horse.getX();
        lastHorseZ = horse.getZ();
    }

    @Override
    public void tick() {
        if (ended || stage == Stage.IDLE) {
            return;
        }
        long now = citizen.level().getGameTime();
        updateMeasuredSpeed();
        if (!mounted()) {
            finish(false, now);
            return;
        }
        if (!attackTriggered
            && (!validTarget(citizen.getTarget()) || citizen.getTarget() != target)) {
            finish(false, now);
            return;
        }
        if (!hasWhirlwindResearch(citizen)) {
            finish(false, now);
            return;
        }
        if (stage != Stage.CHARGE && combatSuppressed(citizen)) {
            finish(false, now);
            return;
        }
        // Target drift only matters while lining up the hit. A charge attack that has already
        // started keeps going even when the target is knocked away or killed.
        if (!attackTriggered
            && target.position().distanceToSqr(targetStart) > TARGET_DRIFT_TOLERANCE
                * TARGET_DRIFT_TOLERANCE) {
            finish(false, now);
            return;
        }
        if (now >= nextValidateTick) {
            nextValidateTick = now + VALIDATE_INTERVAL;
            boolean clear = stage == Stage.CHARGE
                ? clearCorridorFrom(citizen.level(), horse.position(), endPos, citizen)
                : clearCorridor(citizen.level(), startPos, endPos, citizen);
            if (!clear) {
                finish(false, now);
                return;
            }
        }

        if (stage == Stage.APPROACH) {
            tickApproach(now);
        } else {
            tickCharge(now);
        }
    }

    private void tickApproach(long now) {
        if (now - stageStartTick > approachTimeoutTicks) {
            finish(false, now);
            return;
        }
        if (isNear(startPos, START_ARRIVAL)) {
            if (!refreshEndpoint()) {
                finish(false, now);
                return;
            }
            stage = Stage.CHARGE;
            stageStartTick = now;
            lastProgressTick = now;
            lastDistanceToEnd = horizontalDistance(endPos);
            stopNavigationForCharge();
            plannedChargeSpeedBps = mountedSpeedBlocksPerSecond();
            driveSpeedBps = plannedChargeSpeedBps;
            driveTicks = 0;
        } else {
            EntityNavigationUtils.walkToPos(citizen, startPos, 1, false, 1.0D);
        }
    }

    private void tickCharge(long now) {
        if (now - stageStartTick > CHARGE_TIMEOUT) {
            finish(false, now);
            return;
        }
        double speedBps = measuredSpeedBps;
        if (driveTicks > 0 && plannedChargeSpeedBps > 0.0D
            && measuredSpeedBps > plannedChargeSpeedBps * 1.02D) {
            // Defensive trim for any residual movement acceleration. The travel-input mixin
            // should already make the measured speed match the planned speed; this correction
            // still keeps the mechanical result tied to the mount-speed target if another mod
            // adds movement input while the charge is running.
            driveSpeedBps = Math.max(
                plannedChargeSpeedBps * 0.5D,
                driveSpeedBps * plannedChargeSpeedBps / measuredSpeedBps);
        }
        double targetDistance = horizontalDistanceToTarget();
        double triggerSpeedBps = plannedChargeSpeedBps > 0.0D
            ? Math.min(speedBps, plannedChargeSpeedBps) : speedBps;
        double trigger = triggerDistance(triggerSpeedBps);
        if (!attackTriggered && !attackAllowed && targetDistance <= trigger
            && Math.abs(horse.getY() - target.getY()) < citizen.getEyeHeight()) {
            attackAllowed = true;
        }

        double distanceToEnd = horizontalDistance(endPos);
        if (endReached || distanceToEnd <= END_ARRIVAL) {
            endReached = true;
            if (!attackTriggered) {
                finish(true, now);
                return;
            }
            // Keep the charge goal active (and thereby keep the ordinary chase goal blocked)
            // until the single attack animation finishes. Epic Fight's attack animation would
            // otherwise hand movement back to the chase goal during its recovery frames.
            if (!isChargeAttackActive(citizen)) {
                finish(true, now);
                return;
            }
            return;
        }
        driveStraight(driveSpeedBps);
        driveTicks++;

        if (distanceToEnd < lastDistanceToEnd - 0.05D) {
            lastDistanceToEnd = distanceToEnd;
            lastProgressTick = now;
        } else if (now - lastProgressTick > 60L) {
            finish(false, now);
            return;
        }
    }

    private boolean refreshEndpoint() {
        Vec3 from = horse.position();
        BlockPos fresh = findBehindEndpoint(citizen.level(), from, target);
        if (fresh == null || !clearCorridorFrom(citizen.level(), from, fresh, citizen)) {
            return false;
        }
        this.endPos = fresh;
        double dx = (fresh.getX() + 0.5D) - horse.getX();
        double dz = (fresh.getZ() + 0.5D) - horse.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.001D) {
            return false;
        }
        this.chargeDirectionX = dx / length;
        this.chargeDirectionZ = dz / length;
        this.chargeHeadingYaw = (float)(
            Mth.atan2(chargeDirectionZ, chargeDirectionX) * (180.0F / Math.PI)) - 90.0F;
        return true;
    }

    private double triggerDistance(double speedBps) {
        return GuardReach.mountedCavalryAttackReach(citizen) + speedBps * ATTACK_LEAD_SECONDS;
    }

    private void updateMeasuredSpeed() {
        if (horse == null) {
            measuredSpeedBps = 0.0D;
            return;
        }
        double dx = horse.getX() - lastHorseX;
        double dz = horse.getZ() - lastHorseZ;
        measuredSpeedBps = Math.min(
            MAX_MEASURED_SPEED_BPS, Math.sqrt(dx * dx + dz * dz) * 20.0D);
        lastHorseX = horse.getX();
        lastHorseZ = horse.getZ();
    }

    private double horseAttributeSpeed() {
        return horse == null ? 0.0D : horse.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    private double mountedSpeedBlocksPerSecond() {
        return horseAttributeSpeed() * MOUNTED_SPEED_BPS_FACTOR;
    }

    private void driveStraight(double speedBps) {
        if (horse == null || speedBps <= 0.0D) {
            return;
        }
        double blocksPerTick = speedBps / 20.0D;
        horse.setYRot(chargeHeadingYaw);
        horse.yBodyRot = chargeHeadingYaw;
        horse.yHeadRot = chargeHeadingYaw;
        // Point the horse's AI at a spot ahead on the charge line with zero speed. This keeps its
        // facing aligned with the locked direction, but leaves the actual velocity entirely to
        // the direct charge drive below. Pointing at the old position instead made MoveControl
        // try to turn back toward a point that fell behind the moving horse.
        horse.getMoveControl().setWantedPosition(
            horse.getX() + chargeDirectionX * 8.0D, horse.getY(),
            horse.getZ() + chargeDirectionZ * 8.0D, 0.0D);
        Vec3 motion = horse.getDeltaMovement();
        horse.setDeltaMovement(
            chargeDirectionX * blocksPerTick, motion.y, chargeDirectionZ * blocksPerTick);
        horse.hasImpulse = true;
        horse.hurtMarked = true;
    }

    private void stopNavigationForCharge() {
        citizen.getNavigation().stop();
        if (horse != null) {
            horse.getNavigation().stop();
        }
    }

    private double horizontalDistanceToTarget() {
        if (target == null) {
            return -1.0D;
        }
        double dx = citizen.getX() - target.getX();
        double dz = citizen.getZ() - target.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void finish(boolean coastAtEndpoint, long now) {
        if (ended) {
            return;
        }
        ended = true;
        if (horse != null && !coastAtEndpoint) {
            Vec3 motion = horse.getDeltaMovement();
            horse.setDeltaMovement(0.0D, motion.y, 0.0D);
        }
        ACTIVE.remove(citizen, this);
        LAST_FINISHED.put(citizen, now);
    }

    @Override
    public void stop() {
        if (!ended) {
            finish(false, citizen.level().getGameTime());
        }
        ACTIVE.remove(citizen, this);
        stage = Stage.IDLE;
        ended = true;
        horse = null;
        target = null;
        startPos = null;
        endPos = null;
    }

    private boolean mounted() {
        return citizen.isPassenger() && citizen.getVehicle() instanceof CavalryHorseEntity h
            && h.isAlive() && h.isReadyForCombat();
    }

    private static boolean validTarget(LivingEntity target) {
        return target != null && target.isAlive();
    }

    private static boolean hasWhirlwindResearch(AbstractEntityCitizen citizen) {
        ICitizenData data = citizen.getCitizenData();
        return data != null && data.getColony() != null
            && data.getColony().getResearchManager().getResearchEffects()
                .getEffectStrength(ResearchConstants.KNIGHT_WHIRLWIND) > 0.0D;
    }

    private static boolean combatSuppressed(AbstractEntityCitizen citizen) {
        if (citizen.getCitizenJobHandler() == null) {
            return false;
        }
        IJob<?> job = citizen.getCitizenJobHandler().getColonyJob();
        if (job == null || job.getWorkerAI() == null) {
            return false;
        }
        var state = job.getWorkerAI().getState();
        return state == AIWorkerState.GUARD_FLEE || state == AIWorkerState.GUARD_REGEN;
    }

    private boolean isNear(BlockPos pos, double distance) {
        double dx = citizen.getX() - (pos.getX() + 0.5D);
        double dz = citizen.getZ() - (pos.getZ() + 0.5D);
        return dx * dx + dz * dz <= distance * distance
            && Math.abs(citizen.getY() - pos.getY()) <= 2.0D;
    }

    private double horizontalDistance(BlockPos pos) {
        double dx = citizen.getX() - (pos.getX() + 0.5D);
        double dz = citizen.getZ() - (pos.getZ() + 0.5D);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Finds a start 10-20 blocks around the target and a pass-through point 4 blocks behind it.
     * The candidate corridor must be open across the horse's width and at two body heights.
     */
    private static Geometry findGeometry(
        Level level, LivingEntity target, AbstractEntityCitizen context
    ) {
        int startY = target.blockPosition().getY();
        Geometry best = null;
        double bestDistanceSqr = Double.MAX_VALUE;
        for (double radius : START_RADII) {
            for (int index = 0; index < ANGLES; index++) {
                double angle = (Math.PI * 2.0D * index) / ANGLES;
                int x = Mth.floor(target.getX() + Math.cos(angle) * radius);
                int z = Mth.floor(target.getZ() + Math.sin(angle) * radius);
                BlockPos start = findStandable(level, x, z, startY);
                if (start == null) {
                    continue;
                }
                BlockPos end = findBehindEndpoint(level, start, target);
                if (end == null || !clearCorridor(level, start, end, context)) {
                    continue;
                }
                double distanceSqr = context.distanceToSqr(
                    start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
                if (distanceSqr < bestDistanceSqr) {
                    bestDistanceSqr = distanceSqr;
                    best = new Geometry(start, end);
                }
            }
        }
        return best;
    }

    private static BlockPos findBehindEndpoint(Level level, BlockPos start, LivingEntity target) {
        return findBehindEndpoint(
            level, new Vec3(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D), target);
    }

    private static BlockPos findBehindEndpoint(Level level, Vec3 from, LivingEntity target) {
        double dx = target.getX() - from.x;
        double dz = target.getZ() - from.z;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.001D) {
            return null;
        }
        dx /= length;
        dz /= length;
        int x = Mth.floor(target.getX() + dx * BEHIND_DISTANCE);
        int z = Mth.floor(target.getZ() + dz * BEHIND_DISTANCE);
        return findStandable(level, x, z, target.blockPosition().getY());
    }

    private static BlockPos findStandable(Level level, int x, int z, int aroundY) {
        for (int offset = 0; offset <= 4; offset++) {
            for (int sign : offset == 0 ? new int[]{1} : new int[]{1, -1}) {
                BlockPos pos = new BlockPos(x, aroundY + offset * sign, z);
                BlockState state = level.getBlockState(pos);
                BlockState below = level.getBlockState(pos.below());
                if (
                    state.getCollisionShape(level, pos).isEmpty()
                        && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                        && below.getFluidState().isEmpty()
                        && below.isFaceSturdy(level, pos.below(), Direction.UP)
                        && level.getFluidState(pos).isEmpty()
                ) {
                    return pos.immutable();
                }
            }
        }
        return null;
    }

    /**
     * Conservative corridor check: three lateral lines at two body heights. This rejects walls,
     * fences, water and steep terrain but does not try to validate every stair-step the horse can
     * physically climb.
     */
    private static boolean clearCorridor(
        Level level, BlockPos start, BlockPos end, AbstractEntityCitizen context
    ) {
        return clearCorridorFrom(
            level, new Vec3(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D),
            end, context);
    }

    private static boolean clearCorridorFrom(
        Level level, Vec3 a, BlockPos end, AbstractEntityCitizen context
    ) {
        Vec3 b = new Vec3(end.getX() + 0.5D, end.getY(), end.getZ() + 0.5D);
        Vec3 direction = new Vec3(b.x - a.x, 0.0D, b.z - a.z).normalize();
        Vec3 side = new Vec3(-direction.z, 0.0D, direction.x);
        for (double lateral : new double[]{-0.7D, 0.0D, 0.7D}) {
            for (double height : new double[]{0.9D, 1.8D}) {
                Vec3 from = a.add(side.scale(lateral)).add(0.0D, height, 0.0D);
                Vec3 to = b.add(side.scale(lateral)).add(0.0D, height, 0.0D);
                if (level.clip(new ClipContext(
                    from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, context
                )).getType() != HitResult.Type.MISS) {
                    return false;
                }
            }
        }
        return hasGroundSupport(level, a, b);
    }

    /**
     * Direct charge movement does not use the pathfinder, so every sampled point must still have
     * solid support underneath. This rejects cliffs, holes and most drops that a navigation path
     * would otherwise avoid.
     */
    private static boolean hasGroundSupport(Level level, Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double length = Math.sqrt(dx * dx + dz * dz);
        int steps = Math.max(1, (int)Math.ceil(length / 0.75D));
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            Vec3 point = a.add(dx * t, (b.y - a.y) * t, dz * t);
            BlockPos sample = BlockPos.containing(point.x, point.y, point.z);
            BlockPos below = sample.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.getFluidState().isEmpty()
                && belowState.isFaceSturdy(level, below, Direction.UP)
                && level.getFluidState(sample).isEmpty()) {
                continue;
            }
            return false;
        }
        return true;
    }

    public static boolean isChargeInProgress(AbstractEntityCitizen citizen) {
        if (!serverCitizen(citizen)) {
            return false;
        }
        CavalryChargeGoal goal = ACTIVE.get(citizen);
        return goal != null && !goal.ended && goal.stage != Stage.IDLE;
    }

    public static boolean isAttackAllowed(AbstractEntityCitizen citizen) {
        if (!serverCitizen(citizen)) {
            return false;
        }
        CavalryChargeGoal goal = ACTIVE.get(citizen);
        return goal != null && !goal.ended && goal.stage == Stage.CHARGE
            && goal.attackAllowed && !goal.attackTriggered;
    }

    /** True for the whole committed charge: approach, charge, hit and attack recovery. */
    public static boolean isChargeProtected(AbstractEntityCitizen citizen) {
        return isChargeInProgress(citizen);
    }

    /**
     * True once the horse has actually started the straight charge. During this short window the
     * charge ignores a damage-driven GUARD_FLEE / GUARD_REGEN goal switch so the stroke finishes.
     */
    public static boolean isChargeCommitted(AbstractEntityCitizen citizen) {
        if (!serverCitizen(citizen)) {
            return false;
        }
        CavalryChargeGoal goal = ACTIVE.get(citizen);
        return goal != null && !goal.ended && goal.stage == Stage.CHARGE;
    }

    /** True while the charge-triggered attack animation still owns damage/knockback state. */
    public static boolean isChargeAttackActive(AbstractEntityCitizen citizen) {
        return activeAttack(citizen) != null;
    }

    /**
     * Called by the mounted attack behavior right before the Epic Fight animation starts. The
     * snapshot is kept separately from the charge goal so damage and knockback still work if the
     * charge finishes while the attack animation is still playing.
     */
    public static void onAttackStarted(AbstractEntityCitizen citizen, Object animation) {
        if (!serverCitizen(citizen)) {
            return;
        }
        CavalryChargeGoal goal = ACTIVE.get(citizen);
        if (goal == null || goal.ended || goal.attackTriggered || !goal.attackAllowed) {
            return;
        }
        goal.attackTriggered = true;
        goal.attackAllowed = false;
        // measuredSpeedBps can contain a one-tick overshoot while the speed feedback trims the
        // drive. Cap the damage calculation at the mount's intended charge speed so that
        // transient overshoot never inflates the multiplier.
        double speedBps = goal.measuredSpeedBps;
        if (goal.plannedChargeSpeedBps > 0.0D) {
            speedBps = Math.min(speedBps, goal.plannedChargeSpeedBps);
        }
        double rawMultiplier = 1.0D + speedBps * DAMAGE_BONUS_PER_SPEED;
        double multiplier = Math.min(MAX_DAMAGE_MULTIPLIER, rawMultiplier);
        Vec3 direction = new Vec3(goal.chargeDirectionX, 0.0D, goal.chargeDirectionZ);
        long now = citizen.level().getGameTime();
        ATTACKS.put(citizen, new ChargeAttack(animation, multiplier, direction, now));
    }

    /**
     * Returns the active charge-attack snapshot, expiring it if the animation-end hook was missed.
     */
    public static ChargeAttack activeAttack(AbstractEntityCitizen citizen) {
        if (!serverCitizen(citizen)) {
            return null;
        }
        ChargeAttack attack = ATTACKS.get(citizen);
        if (attack == null) {
            return null;
        }
        long now = citizen.level().getGameTime();
        if (now > attack.expiresAt) {
            ATTACKS.remove(citizen);
            return null;
        }
        return attack;
    }

    /**
     * Clears the attack snapshot when the matching Epic Fight animation ends. The animation object
     * is used as identity so a previous animation's end event cannot clear the new attack's buff.
     */
    public static void onAttackAnimationEnd(AbstractEntityCitizen citizen, Object animation) {
        ChargeAttack attack = activeAttack(citizen);
        if (attack == null || attack.animation == null
            || !attack.animation.equals(animation)) {
            return;
        }
        ATTACKS.remove(citizen);
    }

    private static boolean serverCitizen(AbstractEntityCitizen citizen) {
        return citizen != null && citizen.level() != null && !citizen.level().isClientSide();
    }

    /** Clears cross-world runtime state; called when the integrated/dedicated server stops. */
    public static void clearAll() {
        ACTIVE.clear();
        LAST_FINISHED.clear();
        ATTACKS.clear();
    }

    /**
     * Per-attack snapshot for damage and knockback. It intentionally does not reference the
     * citizen, so the WeakHashMap key can still be collected if an entity unloads mid-attack.
     */
    public static final class ChargeAttack {
        public final Object animation;
        public final double damageMultiplier;
        public final Vec3 knockbackDirection;
        public final long expiresAt;
        public final Set<Integer> knockedTargets = new HashSet<>();

        private ChargeAttack(
            Object animation, double damageMultiplier, Vec3 knockbackDirection, long now
        ) {
            this.animation = animation;
            this.damageMultiplier = damageMultiplier;
            this.knockbackDirection = knockbackDirection;
            this.expiresAt = now + ATTACK_BUFF_TICKS;
        }
    }
}
