package com.derunation.coloniestrivia.guard;

import com.derunation.coloniestrivia.mixin.GuardPatrolAccessor;
import com.derunation.coloniestrivia.mixin.GuardSleepInvoker;
import com.derunation.coloniestrivia.network.RemoteChunkLoader;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.claim.IChunkClaimData;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.ai.combat.CombatAIStates;
import com.minecolonies.api.entity.ai.statemachine.AIOneTimeEventTarget;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.modules.settings.GuardPatrolModeSetting;
import com.minecolonies.core.colony.buildings.modules.settings.GuardTaskSetting;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Server-side RTS guard commands.
 *
 * MOVE uses a transient, per-guard waypoint queue (our AI decide mixin drives movement).
 * HOLD writes the native MineColonies GUARD task and guard posts (persistent in building NBT).
 * DEFENSE writes native GUARD posts distributed along a polyline with mixed grouping.
 * PATROL writes native manual patrol targets or switches to native automatic patrol.
 */
public final class GuardCommandService {
    public enum OrderMode {
        MOVE,
        HOLD
    }

    public record BuildingState(
        BlockPos buildingPos,
        List<BlockPos> moveWaypoints,
        BlockPos nextMoveAnchor,
        BlockPos holdAnchor,
        List<BlockPos> defenseLine,
        BlockPos guardPos,
        boolean manualPatrol
    ) {
    }

    private static final int ARRIVE_DISTANCE = 5;
    private static final int ARRIVAL_SQR = ARRIVE_DISTANCE * ARRIVE_DISTANCE;
    private static final int SLOT_RADIUS = 8;
    private static final int MAX_BUILDINGS = 256;
    private static final int MAX_DEFENSE_ANCHORS = 256;
    private static final int WAYPOINT_WAIT_TICKS = 200;
    /** A final waypoint with missing guards now gets up to five minutes instead of one. */
    private static final int FINAL_TIMEOUT_TICKS = 6000;
    private static final int GROUP_MAX_TICKS = 6000;
    /** Radius around an attacked gate in which guards are temporarily pulled to defend it. */
    public static final double GATE_ALERT_RADIUS = 50.0D;
    private static final double GATE_ALERT_RADIUS_SQR = GATE_ALERT_RADIUS * GATE_ALERT_RADIUS;
    private static final long GATE_ALERT_COOLDOWN_TICKS = 80L;
    /** Research that unlocks the gate-under-attack guard response. */
    public static final ResourceLocation GATE_ALARM_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/alarm_bell");
    /** Gate-alarm gating is active immediately. */
    public static final boolean GATE_ALARM_GATING_ENABLED = true;

    /** Transient MOVE orders, one per guard. */
    private static final Map<GuardKey, OrderEntry> ORDERS = new HashMap<>();
    /** Last plain HOLD click centre per building (for displaying a shared hold anchor). */
    private static final Map<BuildingKey, BlockPos> HOLD_ANCHORS = new HashMap<>();
    /** Defence polyline assigned to each building (same for every building in a colony group). */
    private static final Map<BuildingKey, List<BlockPos>> DEFENSE_LINES = new HashMap<>();
    /** Last gate-alert tick per gate column, so continuous mining does not rebuild the order every tick. */
    private static final Map<GateKey, Long> GATE_ALARM_TICKS = new HashMap<>();

    private GuardCommandService() {
    }

    private record GuardKey(int colonyId, int citizenId) {
    }

    private record BuildingKey(int colonyId, BlockPos pos) {
    }

    private record GuardInfo(ICitizenData citizen, ResourceLocation jobKey, BlockPos buildingPos) {
    }

    private record GateKey(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private static final class BuildingGuards {
        private final BuildingKey key;
        private final IColony colony;
        private final AbstractBuildingGuards building;
        private final List<GuardInfo> guards;

        private BuildingGuards(BuildingKey key, IColony colony, AbstractBuildingGuards building, List<GuardInfo> guards) {
            this.key = key;
            this.colony = colony;
            this.building = building;
            this.guards = guards;
        }
    }

    private static final class WaypointState {
        private final BlockPos anchor;
        private final Map<GuardKey, BlockPos> slots;
        private final Set<GuardKey> arrived = new HashSet<>();
        private long firstArrivalTick = -1L;
        private boolean released;

        private WaypointState(BlockPos anchor, Map<GuardKey, BlockPos> slots) {
            this.anchor = anchor;
            this.slots = slots;
        }
    }

    private static final class MoveGroup {
        private final List<WaypointState> waypoints = new ArrayList<>();
        private final Set<GuardKey> members = new HashSet<>();
        private final long createdTick;
        /** True for transient emergency gate-defense orders, which are hidden from manual command HUDs. */
        private final boolean gateAlarm;
        private long finalWaitStart = -1L;

        private MoveGroup(long createdTick) {
            this(createdTick, false);
        }

        private MoveGroup(long createdTick, boolean gateAlarm) {
            this.createdTick = createdTick;
            this.gateAlarm = gateAlarm;
        }
    }

    private static final class OrderEntry {
        private final MoveGroup group;
        private int index;

        private OrderEntry(MoveGroup group, int index) {
            this.group = group;
            this.index = index;
        }
    }

    // ---------------------------------------------------------------------
    // Public command entry points
    // ---------------------------------------------------------------------

    /** MOVE (replace route) or HOLD (native random-offset post). Kept for the existing packet. */
    public static void issue(
        ServerPlayer player, BlockPos requestedTarget, OrderMode mode, List<BlockPos> buildingPositions
    ) {
        if (player == null || requestedTarget == null || mode == null
            || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        if (mode == OrderMode.HOLD) {
            holdPoint(player, requestedTarget, buildingPositions);
        } else {
            issueMove(player, requestedTarget, buildingPositions, false);
        }
    }

    /** MOVE: replace=true starts a new route, replace=false (CTRL+right-click) appends a waypoint. */
    public static void issueMove(
        ServerPlayer player, BlockPos requestedTarget, List<BlockPos> buildingPositions, boolean append
    ) {
        if (player == null || requestedTarget == null || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        List<BuildingGuards> all = collectSelected(player, world, buildingPositions);
        List<BuildingGuards> valid = new ArrayList<>();
        for (BuildingGuards bg : all) {
            if (isInColony(world, bg.colony, requestedTarget)) {
                valid.add(bg);
            }
        }
        if (valid.isEmpty()) {
            return;
        }
        ensureTargetChunkLoaded(world, requestedTarget);
        BlockPos target = surface(world, requestedTarget);
        int total = totalGuards(valid);
        if (total == 0) {
            return;
        }
        Set<GuardKey> selectedKeys = guardKeys(valid);
        if (append) {
            MoveGroup common = null;
            boolean shares = true;
            for (GuardKey key : selectedKeys) {
                OrderEntry entry = ORDERS.get(key);
                if (entry == null || entry.group == null) {
                    shares = false;
                    break;
                }
                if (common == null) {
                    common = entry.group;
                } else if (common != entry.group) {
                    shares = false;
                    break;
                }
            }
            if (shares && common != null && common.members.equals(selectedKeys)) {
                common.waypoints.add(buildWaypoint(world, valid, target, total));
                common.finalWaitStart = -1L;
                return;
            }
        }
        MoveGroup group = new MoveGroup(world.getGameTime());
        group.waypoints.add(buildWaypoint(world, valid, target, total));
        for (GuardKey key : selectedKeys) {
            detachGuard(key);
            group.members.add(key);
            ORDERS.put(key, new OrderEntry(group, 0));
        }
    }

    /** HOLD: native GUARD mode with one offset post per building. Replaces any MOVE route. */
    public static void holdPoint(ServerPlayer player, BlockPos requestedTarget, List<BlockPos> buildingPositions) {
        if (player == null || requestedTarget == null || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        List<BuildingGuards> all = collectSelected(player, world, buildingPositions);
        List<BuildingGuards> valid = new ArrayList<>();
        for (BuildingGuards bg : all) {
            if (isInColony(world, bg.colony, requestedTarget)) {
                valid.add(bg);
            }
        }
        if (valid.isEmpty()) {
            return;
        }
        ensureTargetChunkLoaded(world, requestedTarget);
        BlockPos target = surface(world, requestedTarget);
        int total = totalGuards(valid);
        if (total == 0) {
            return;
        }
        Map<Integer, IColony> colonies = coloniesOf(valid);
        for (BuildingGuards bg : valid) {
            for (GuardInfo guard : bg.guards) {
                detachGuard(key(bg.colony, guard));
            }
        }
        Map<BuildingKey, BlockPos> allPosts = new LinkedHashMap<>();
        for (Map.Entry<Integer, List<GuardInfo>> entry : guardsByColony(valid).entrySet()) {
            IColony colony = colonies.get(entry.getKey());
            if (colony == null) {
                continue;
            }
            List<GuardInfo> guards = sortedGuards(entry.getValue());
            List<BlockPos> slots = buildSlots(world, colony, target, guards.size(), total);
            Map<BuildingKey, BlockPos> postByBuilding = new LinkedHashMap<>();
            for (int i = 0; i < guards.size(); i++) {
                postByBuilding.putIfAbsent(
                    new BuildingKey(colony.getID(), guards.get(i).buildingPos()), slots.get(i)
                );
            }
            for (Map.Entry<BuildingKey, BlockPos> post : postByBuilding.entrySet()) {
                AbstractBuildingGuards guardBuilding = buildingFor(valid, post.getKey());
                if (guardBuilding == null) {
                    continue;
                }
                guardBuilding.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK)
                    .set(GuardTaskSetting.GUARD);
                guardBuilding.setGuardPos(post.getValue());
                guardBuilding.markDirty();
                HOLD_ANCHORS.put(post.getKey(), target.immutable());
                DEFENSE_LINES.remove(post.getKey());
                allPosts.put(post.getKey(), post.getValue());
            }
        }
        // #5: issue one transient MOVE assist immediately, so the guards do not wait for the native
        // guardMovement 10% roll (expected ~50 s). The native GUARD task + guardPos remain the
        // persistent state; after this assist reaches/finishes its 10 s wait the mixin releases them.
        Set<GuardKey> guardKeys = new HashSet<>();
        Map<GuardKey, BlockPos> assistSlots = new HashMap<>();
        for (BuildingGuards bg : valid) {
            BlockPos post = allPosts.get(bg.key);
            if (post == null) {
                continue;
            }
            for (GuardInfo guard : bg.guards) {
                GuardKey guardKey = key(bg.colony, guard);
                guardKeys.add(guardKey);
                assistSlots.put(guardKey, post);
            }
        }
        if (!guardKeys.isEmpty()) {
            MoveGroup assist = new MoveGroup(world.getGameTime());
            assist.members.addAll(guardKeys);
            assist.waypoints.add(new WaypointState(target.immutable(), assistSlots));
            for (GuardKey guardKey : guardKeys) {
                ORDERS.put(guardKey, new OrderEntry(assist, 0));
            }
        }
        nudgeAll(valid);
    }

    /** PATROL: clearAuto=true clears nodes and switches to native AUTO; false adds a manual node. */
    public static void patrol(
        ServerPlayer player, BlockPos requestedTarget, List<BlockPos> buildingPositions, boolean clearAuto
    ) {
        if (player == null || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        List<BuildingGuards> all = collectSelected(player, world, buildingPositions);
        if (all.isEmpty()) {
            return;
        }
        if (clearAuto) {
            for (BuildingGuards bg : all) {
                bg.building.resetPatrolTargets();
                bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK)
                    .set(GuardTaskSetting.PATROL);
                bg.building.<GuardPatrolModeSetting, String>getSetting(AbstractBuildingGuards.PATROL_MODE)
                    .set(GuardPatrolModeSetting.AUTO);
                bg.building.markDirty();
                for (GuardInfo guard : bg.guards) {
                    detachGuard(key(bg.colony, guard));
                }
                HOLD_ANCHORS.remove(bg.key);
                DEFENSE_LINES.remove(bg.key);
            }
            nudgeAll(all);
            return;
        }
        if (requestedTarget == null) {
            return;
        }
        List<BuildingGuards> valid = new ArrayList<>();
        for (BuildingGuards bg : all) {
            if (isInColony(world, bg.colony, requestedTarget)) {
                valid.add(bg);
            }
        }
        if (valid.isEmpty()) {
            return;
        }
        ensureTargetChunkLoaded(world, requestedTarget);
        BlockPos target = surface(world, requestedTarget);
        // The route is "displayed" when every selected building already shares the same non-empty route.
        // If no nodes are displayed, start a fresh route (clear old ones); otherwise append.
        List<BlockPos> common = null;
        boolean append = true;
        for (BuildingGuards bg : valid) {
            // Only manual-patrol buildings actually display their route; a stale native patrol
            // target list left behind by GUARD/AUTO mode must not be appended to.
            String task = bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK).getValue();
            String mode = bg.building.<GuardPatrolModeSetting, String>getSetting(AbstractBuildingGuards.PATROL_MODE).getValue();
            if (!GuardTaskSetting.PATROL.equals(task) || !GuardPatrolModeSetting.MANUAL.equals(mode)) {
                append = false;
                break;
            }
            List<BlockPos> targets = patrolTargets(bg.building);
            if (targets.isEmpty()) {
                append = false;
                break;
            }
            if (common == null) {
                common = targets;
            } else if (!common.equals(targets)) {
                append = false;
                break;
            }
        }
        for (BuildingGuards bg : valid) {
            if (!append) {
                bg.building.resetPatrolTargets();
            }
            bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK)
                .set(GuardTaskSetting.PATROL);
            bg.building.<GuardPatrolModeSetting, String>getSetting(AbstractBuildingGuards.PATROL_MODE)
                .set(GuardPatrolModeSetting.MANUAL);
            bg.building.addPatrolTarget(target);
            bg.building.markDirty();
            for (GuardInfo guard : bg.guards) {
                detachGuard(key(bg.colony, guard));
            }
            HOLD_ANCHORS.remove(bg.key);
            DEFENSE_LINES.remove(bg.key);
        }
        nudgeAll(valid);
    }

    /** FOLLOW tab: switch selected guard buildings to native follow mode and follow this player. */
    public static void follow(ServerPlayer player, List<BlockPos> buildingPositions) {
        if (player == null || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        List<BuildingGuards> all = collectSelected(player, world, buildingPositions);
        for (BuildingGuards bg : all) {
            bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK)
                .set(GuardTaskSetting.FOLLOW);
            bg.building.setPlayerToFollow(player);
            bg.building.markDirty();
            for (GuardInfo guard : bg.guards) {
                detachGuard(key(bg.colony, guard));
            }
            HOLD_ANCHORS.remove(bg.key);
            DEFENSE_LINES.remove(bg.key);
        }
    }

    /**
     * DEFENCE LINE: multi-guard buildings each get their own node; the other (single-guard) buildings
     * are split into one melee group and one ranged group, each occupying a node. Groups are ordered
     * by their nearest point on the polyline and placed at the midpoints of equal-length sections.
     * Inside single-guard groups, melee posts are biased away from the colony centre and ranged
     * posts toward it. Native GUARD_TASK=GUARD and building-level guardPos are used.
     */
    public static void defenseLine(ServerPlayer player, List<BlockPos> rawAnchors, List<BlockPos> buildingPositions) {
        if (player == null || rawAnchors == null || rawAnchors.isEmpty()
            || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        List<BuildingGuards> all = collectSelected(player, world, buildingPositions);
        if (all.isEmpty()) {
            return;
        }
        List<BlockPos> cleanRaw = new ArrayList<>();
        int inspected = 0;
        for (BlockPos anchor : rawAnchors) {
            if (anchor == null || ++inspected > MAX_DEFENSE_ANCHORS) {
                continue;
            }
            BlockPos immutable = anchor.immutable();
            if (cleanRaw.isEmpty() || !cleanRaw.get(cleanRaw.size() - 1).equals(immutable)) {
                cleanRaw.add(immutable);
            }
        }
        if (cleanRaw.isEmpty()) {
            return;
        }
        Map<Integer, IColony> colonies = coloniesOf(all);
        Map<Integer, List<BuildingGuards>> buildingsByColony = new LinkedHashMap<>();
        Map<BuildingKey, BlockPos> assignedPosts = new LinkedHashMap<>();
        for (BuildingGuards bg : all) {
            buildingsByColony.computeIfAbsent(bg.colony.getID(), ignored -> new ArrayList<>()).add(bg);
        }
        for (Map.Entry<Integer, List<BuildingGuards>> entry : buildingsByColony.entrySet()) {
            IColony colony = colonies.get(entry.getKey());
            if (colony == null) {
                continue;
            }
            List<BlockPos> anchors = new ArrayList<>();
            for (BlockPos raw : cleanRaw) {
                // A drawn line can leave the territory; only anchors inside this colony are usable.
                if (isInColony(world, colony, raw)) {
                    BlockPos grounded = surface(world, raw);
                    anchors.add(grounded);
                }
            }
            if (anchors.isEmpty()) {
                continue;
            }
            assignDefenseForColony(world, colony, anchors, entry.getValue(), assignedPosts);
        }
        // Native GUARD only re-rolls a move toward guardPos every ~10 ticks with a 10% chance,
        // and some AI states do not roll it at all. Install the same one-shot per-guard MOVE
        // assist used by plain HOLD, with each guard's slot pointing to its assigned defense post.
        // The native GUARD task and building guardPos remain the persistent state.
        Set<GuardKey> guardKeys = new HashSet<>();
        Map<GuardKey, BlockPos> assistSlots = new HashMap<>();
        BlockPos assistAnchor = null;
        for (BuildingGuards bg : all) {
            BlockPos post = assignedPosts.get(bg.key);
            if (post == null) {
                continue;
            }
            if (assistAnchor == null) {
                assistAnchor = post;
            }
            for (GuardInfo guard : bg.guards) {
                GuardKey guardKey = key(bg.colony, guard);
                guardKeys.add(guardKey);
                assistSlots.put(guardKey, post);
            }
        }
        if (!guardKeys.isEmpty() && assistAnchor != null) {
            MoveGroup assist = new MoveGroup(world.getGameTime());
            assist.members.addAll(guardKeys);
            assist.waypoints.add(new WaypointState(assistAnchor, assistSlots));
            for (GuardKey guardKey : guardKeys) {
                ORDERS.put(guardKey, new OrderEntry(assist, 0));
            }
        }
        nudgeAll(all);
    }

    /**
     * Alert only the attacked colony's own guards when a raider's break-door goal is working on a
     * MineColonies wooden/iron gate. Requires the colony to have completed Alarm Bell. Pulls guards
     * within {@link #GATE_ALERT_RADIUS} blocks of the gate there. Native tasks, posts and combat are
     * not rewritten: a transient MOVE group drives the response and releases the guards after they
     * arrive (or on the normal five-minute command timeout). Active manual map orders are not
     * replaced. Alarms are rate-limited per gate column.
     *
     * @param colony the colony under attack (normally the raider's target colony)
     */
    public static void alertGate(ServerLevel world, IColony colony, BlockPos rawPos) {
        if (world == null || colony == null || rawPos == null || colony.getWorld() != world) {
            return;
        }
        if (GATE_ALARM_GATING_ENABLED
            && (colony.getResearchManager() == null
                || colony.getResearchManager().getResearchTree() == null
                || !colony.getResearchManager().getResearchTree().isComplete(GATE_ALARM_RESEARCH))) {
            return;
        }
        BlockPos pos = rawPos.immutable();
        if (!world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockState(pos).getBlock() instanceof AbstractBlockGate)) {
            return;
        }
        BlockPos gateBase = gateBase(world, pos);
        BlockState baseState = world.getBlockState(gateBase);
        GateKey gateKey = new GateKey(world.dimension(), gateBase);
        long now = world.getGameTime();
        Long lastAlert = GATE_ALARM_TICKS.get(gateKey);
        if (lastAlert != null && now - lastAlert < GATE_ALERT_COOLDOWN_TICKS) {
            return;
        }

        Map<GuardKey, AbstractEntityCitizen> selected = new LinkedHashMap<>();
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (!(citizen.getJob() instanceof AbstractJobGuard<?>)) {
                continue;
            }
            Optional<AbstractEntityCitizen> entity = citizen.getEntity();
            if (entity.isEmpty()) {
                continue;
            }
            AbstractEntityCitizen guard = entity.get();
            if (!guard.isAlive() || guard.level() != world
                || guard.blockPosition().distSqr(gateBase) > GATE_ALERT_RADIUS_SQR) {
                continue;
            }
            GuardKey guardKey = new GuardKey(colony.getID(), citizen.getId());
            OrderEntry existing = ORDERS.get(guardKey);
            if (existing != null && existing.group != null && !existing.group.gateAlarm) {
                // Keep a player's manual MOVE/HOLD assist route intact.
                continue;
            }
            selected.put(guardKey, guard);
        }
        if (selected.isEmpty()) {
            return;
        }
        GATE_ALARM_TICKS.put(gateKey, now);

        List<Map.Entry<GuardKey, AbstractEntityCitizen>> responders = new ArrayList<>(selected.entrySet());
        responders.sort(Comparator.comparingDouble(
            entry -> entry.getValue().blockPosition().distSqr(gateBase)
        ));
        List<AbstractEntityCitizen> guards = new ArrayList<>(responders.size());
        for (Map.Entry<GuardKey, AbstractEntityCitizen> responder : responders) {
            guards.add(responder.getValue());
        }

        BlockPos approach = gateApproach(world, gateBase, baseState, guards);
        List<BlockPos> slots = buildSlots(world, null, approach, guards.size(), guards.size());
        MoveGroup group = new MoveGroup(now, true);
        Map<GuardKey, BlockPos> slotByGuard = new HashMap<>();
        for (int i = 0; i < responders.size(); i++) {
            GuardKey guardKey = responders.get(i).getKey();
            AbstractEntityCitizen guard = responders.get(i).getValue();
            group.members.add(guardKey);
            slotByGuard.put(guardKey, slots.get(i));
            wakeSleepingGuard(guard);
        }
        group.waypoints.add(new WaypointState(approach.immutable(), slotByGuard));
        for (GuardKey guardKey : group.members) {
            detachGuard(guardKey);
            ORDERS.put(guardKey, new OrderEntry(group, 0));
        }
    }

    // ---------------------------------------------------------------------
    // AI target lookup (MOVE only)
    // ---------------------------------------------------------------------

    /** Returns the next move target for the guard, or null to let native AI run. */
    public static BlockPos targetFor(AbstractEntityCitizen worker) {
        if (worker == null || worker.getCivilianData() == null) {
            return null;
        }
        int colonyId;
        int citizenId;
        try {
            colonyId = worker.getCivilianData().getColony().getID();
            citizenId = worker.getCivilianID();
        } catch (RuntimeException ignored) {
            return null;
        }
        GuardKey key = new GuardKey(colonyId, citizenId);
        OrderEntry entry = ORDERS.get(key);
        if (entry == null || entry.group == null) {
            return null;
        }
        MoveGroup group = entry.group;
        if (!group.members.contains(key)) {
            ORDERS.remove(key);
            return null;
        }
        if (!(worker.level() instanceof ServerLevel world)) {
            return null;
        }
        long now = world.getGameTime();
        if (now - group.createdTick > GROUP_MAX_TICKS) {
            releaseGroup(group);
            return null;
        }
        if (entry.index < 0 || entry.index >= group.waypoints.size()) {
            entry.index = Math.max(0, group.waypoints.size() - 1);
        }
        while (entry.index < group.waypoints.size()) {
            int index = entry.index;
            WaypointState waypoint = group.waypoints.get(index);
            BlockPos target = waypoint.slots.get(key);
            if (target == null) {
                ORDERS.remove(key);
                return null;
            }
            if (!withinArrival(worker, target)) {
                return target;
            }
            if (waypoint.arrived.add(key)) {
                if (waypoint.firstArrivalTick < 0L) {
                    waypoint.firstArrivalTick = now;
                }
            }
            boolean isFinal = index == group.waypoints.size() - 1;
            if (isFinal) {
                if (waypoint.arrived.size() >= group.members.size()) {
                    if (group.finalWaitStart < 0L) {
                        group.finalWaitStart = now;
                    }
                    if (now - group.finalWaitStart >= WAYPOINT_WAIT_TICKS) {
                        releaseGroup(group);
                        return null;
                    }
                } else if (waypoint.firstArrivalTick >= 0L
                    && now - waypoint.firstArrivalTick >= FINAL_TIMEOUT_TICKS) {
                    releaseGroup(group);
                    return null;
                }
                return target;
            }
            if (!waypoint.released) {
                if (waypoint.arrived.size() >= group.members.size()) {
                    waypoint.released = true;
                } else if (waypoint.firstArrivalTick >= 0L
                    && now - waypoint.firstArrivalTick >= WAYPOINT_WAIT_TICKS) {
                    waypoint.released = true;
                }
            }
            if (!waypoint.released) {
                return target;
            }
            entry.index = index + 1;
            if (entry.index >= group.waypoints.size()) {
                ORDERS.remove(key);
                return null;
            }
            // Return the next slot immediately; the next decide will negotiate its arrival gate.
            return group.waypoints.get(entry.index).slots.get(key);
        }
        ORDERS.remove(key);
        return null;
    }

    private static boolean withinArrival(AbstractEntityCitizen worker, BlockPos target) {
        double dx = worker.getX() - (target.getX() + 0.5D);
        double dz = worker.getZ() - (target.getZ() + 0.5D);
        return dx * dx + dz * dz <= ARRIVAL_SQR;
    }

    private static void releaseGroup(MoveGroup group) {
        ORDERS.entrySet().removeIf(entry -> entry.getValue().group == group);
    }

    private static void detachGuard(GuardKey key) {
        OrderEntry old = ORDERS.remove(key);
        if (old == null || old.group == null) {
            return;
        }
        MoveGroup group = old.group;
        group.members.remove(key);
        for (WaypointState waypoint : group.waypoints) {
            waypoint.slots.remove(key);
            waypoint.arrived.remove(key);
        }
    }

    // ---------------------------------------------------------------------
    // Read-only state for the client HUD/markers/lines
    // ---------------------------------------------------------------------

    public static List<BuildingState> displayStates(ServerPlayer player, List<BlockPos> buildingPositions) {
        if (player == null || buildingPositions == null || buildingPositions.isEmpty()) {
            return List.of();
        }
        ServerLevel world = player.serverLevel();
        List<BuildingState> states = new ArrayList<>();
        for (BuildingGuards bg : collectSelected(player, world, buildingPositions)) {
            List<BlockPos> waypoints = List.of();
            BlockPos nextAnchor = null;
            MoveGroup common = null;
            boolean sameGroup = !bg.guards.isEmpty();
            int minIndex = Integer.MAX_VALUE;
            for (GuardInfo guard : bg.guards) {
                OrderEntry entry = ORDERS.get(key(bg.colony, guard));
                if (entry == null || entry.group == null) {
                    sameGroup = false;
                    break;
                }
                if (common == null) {
                    common = entry.group;
                } else if (common != entry.group) {
                    sameGroup = false;
                    break;
                }
                minIndex = Math.min(minIndex, entry.index);
            }
            if (sameGroup && common != null && !common.gateAlarm) {
                List<BlockPos> anchors = new ArrayList<>();
                for (WaypointState waypoint : common.waypoints) {
                    anchors.add(waypoint.anchor);
                }
                waypoints = List.copyOf(anchors);
                if (minIndex >= 0 && minIndex < common.waypoints.size()) {
                    nextAnchor = common.waypoints.get(minIndex).anchor;
                }
            }
            boolean guarding;
            boolean manualPatrol;
            try {
                String task = bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK).getValue();
                String patrolMode = bg.building.<GuardPatrolModeSetting, String>getSetting(AbstractBuildingGuards.PATROL_MODE).getValue();
                guarding = GuardTaskSetting.GUARD.equals(task);
                manualPatrol = GuardTaskSetting.PATROL.equals(task) && GuardPatrolModeSetting.MANUAL.equals(patrolMode);
            } catch (RuntimeException ignored) {
                guarding = false;
                manualPatrol = false;
            }
            BlockPos guardPos = guarding
                ? ((GuardPatrolAccessor) (Object) bg.building).coloniestrivia$getGuardPos() : null;
            BlockPos holdAnchor = guarding ? HOLD_ANCHORS.get(bg.key) : null;
            List<BlockPos> defense = guarding
                ? DEFENSE_LINES.getOrDefault(bg.key, List.of()) : List.of();
            states.add(new BuildingState(bg.key.pos(), waypoints, nextAnchor, holdAnchor,
                List.copyOf(defense), guardPos, manualPatrol));
        }
        return states;
    }

    // ---------------------------------------------------------------------
    // Collection / validation helpers
    // ---------------------------------------------------------------------

    private static BlockPos surface(ServerLevel world, BlockPos pos) {
        int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    /** Checks chunk ownership from synchronised claim data without loading or touching a chunk. */
    private static boolean isInColony(ServerLevel world, IColony colony, BlockPos pos) {
        if (world == null || colony == null || pos == null) {
            return false;
        }
        IChunkClaimData claim = IColonyManager.getInstance().getClaimData(
            world.dimension(), new ChunkPos(pos));
        return claim != null && claim.getOwningColony() == colony.getID();
    }

    /**
     * A point order does not require the target chunk on the client. If the server lacks it too,
     * load only the 3x3 chunk area around the target with the existing temporary visit ticket
     * before resolving the surface height and guard slots. Already loaded chunks do no extra work.
     */
    private static void ensureTargetChunkLoaded(ServerLevel world, BlockPos target) {
        if (!world.hasChunk(target.getX() >> 4, target.getZ() >> 4)) {
            RemoteChunkLoader.loadAround(world, target, 1);
        }
    }

    private static List<BuildingGuards> collectSelected(
        ServerPlayer player, ServerLevel world, List<BlockPos> buildingPositions
    ) {
        Map<BuildingKey, BuildingGuards> result = new LinkedHashMap<>();
        int inspected = 0;
        for (BlockPos raw : buildingPositions) {
            if (raw == null || ++inspected > MAX_BUILDINGS) {
                continue;
            }
            BlockPos pos = raw.immutable();
            IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(world, pos);
            if (colony == null || !colony.getPermissions().hasPermission(player, Action.RALLY_GUARDS)) {
                continue;
            }
            BuildingKey buildingKey = new BuildingKey(colony.getID(), pos);
            if (result.containsKey(buildingKey)) {
                continue;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(pos);
            if (!(building instanceof AbstractBuildingGuards guardBuilding)) {
                continue;
            }
            List<GuardInfo> guards = new ArrayList<>();
            Set<Integer> seen = new HashSet<>();
            for (ICitizenData citizen : guardBuilding.getAllAssignedCitizen()) {
                if (citizen == null || !seen.add(citizen.getId())) {
                    continue;
                }
                IJob<?> job = citizen.getJob();
                if (job == null || job.getJobRegistryEntry() == null) {
                    continue;
                }
                ResourceLocation jobKey = job.getJobRegistryEntry().getKey();
                if (guardRank(jobKey) < 0) {
                    continue;
                }
                guards.add(new GuardInfo(citizen, jobKey, pos));
            }
            if (!guards.isEmpty()) {
                result.put(buildingKey, new BuildingGuards(buildingKey, colony, guardBuilding, guards));
            }
        }
        return new ArrayList<>(result.values());
    }

    private static Map<Integer, IColony> coloniesOf(List<BuildingGuards> buildings) {
        Map<Integer, IColony> map = new LinkedHashMap<>();
        for (BuildingGuards bg : buildings) {
            map.putIfAbsent(bg.colony.getID(), bg.colony);
        }
        return map;
    }

    private static Map<Integer, List<GuardInfo>> guardsByColony(List<BuildingGuards> buildings) {
        Map<Integer, List<GuardInfo>> map = new LinkedHashMap<>();
        for (BuildingGuards bg : buildings) {
            map.computeIfAbsent(bg.colony.getID(), ignored -> new ArrayList<>()).addAll(bg.guards);
        }
        return map;
    }

    private static int totalGuards(List<BuildingGuards> buildings) {
        int total = 0;
        for (BuildingGuards bg : buildings) {
            total += bg.guards.size();
        }
        return total;
    }

    private static Set<GuardKey> guardKeys(List<BuildingGuards> buildings) {
        Set<GuardKey> keys = new HashSet<>();
        for (BuildingGuards bg : buildings) {
            for (GuardInfo guard : bg.guards) {
                keys.add(key(bg.colony, guard));
            }
        }
        return keys;
    }

    private static GuardKey key(IColony colony, GuardInfo guard) {
        return new GuardKey(colony.getID(), guard.citizen.getId());
    }

    private static AbstractBuildingGuards buildingFor(List<BuildingGuards> buildings, BuildingKey key) {
        for (BuildingGuards bg : buildings) {
            if (bg.key.equals(key)) {
                return bg.building;
            }
        }
        return null;
    }

    private static List<BlockPos> patrolTargets(AbstractBuildingGuards building) {
        List<BlockPos> targets =
            ((GuardPatrolAccessor) (Object) building).coloniestrivia$getPatrolTargets();
        return new ArrayList<>(targets);
    }

    private static List<GuardInfo> sortedGuards(List<GuardInfo> source) {
        List<GuardInfo> guards = new ArrayList<>(source);
        guards.sort(Comparator.comparingInt((GuardInfo guard) -> guardRank(guard.jobKey()))
            .thenComparing(guard -> guard.citizen().getName()));
        return guards;
    }

    private static int guardRank(ResourceLocation key) {
        if (key == null) {
            return -1;
        }
        return switch (key.getPath()) {
            case "knight" -> 0;
            case "huscarl" -> 1;
            case "ranger" -> 2;
            case "druid" -> 3;
            case "marksman" -> 4;
            case "cavalry" -> 5;
            default -> -1;
        };
    }

    /** True for melee single-guard classes: knight, huscarl, cavalry. */
    private static boolean isMelee(ResourceLocation key) {
        if (key == null) {
            return false;
        }
        return switch (key.getPath()) {
            case "knight", "huscarl", "cavalry" -> true;
            default -> false;
        };
    }

    private static WaypointState buildWaypoint(
        ServerLevel world, List<BuildingGuards> buildings, BlockPos target, int total
    ) {
        Map<GuardKey, BlockPos> slots = new HashMap<>();
        Map<Integer, IColony> colonies = coloniesOf(buildings);
        for (Map.Entry<Integer, List<GuardInfo>> entry : guardsByColony(buildings).entrySet()) {
            IColony colony = colonies.get(entry.getKey());
            if (colony == null) {
                continue;
            }
            List<GuardInfo> guards = sortedGuards(entry.getValue());
            List<BlockPos> generated = buildSlots(world, colony, target, guards.size(), total);
            for (int i = 0; i < guards.size(); i++) {
                slots.put(new GuardKey(colony.getID(), guards.get(i).citizen().getId()), generated.get(i));
            }
        }
        return new WaypointState(target.immutable(), slots);
    }

    private static BlockPos gateBase(ServerLevel world, BlockPos pos) {
        BlockPos base = pos.immutable();
        Object gateBlock = world.getBlockState(base).getBlock();
        while (base.getY() > world.getMinBuildHeight()) {
            BlockPos below = base.below();
            if (world.getBlockState(below).getBlock() != gateBlock) {
                break;
            }
            base = below;
        }
        return base;
    }

    /**
     * Picks a standable spot beside the gate on the side where more responding guards currently
     * stand, so the alarm normally gathers them on their own side of a closed gate.
     */
    private static BlockPos gateApproach(
        ServerLevel world, BlockPos base, BlockState state, List<AbstractEntityCitizen> guards
    ) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos best = null;
        int bestScore = -1;
        for (Direction side : new Direction[]{facing, facing.getOpposite()}) {
            for (int distance = 1; distance <= 3; distance++) {
                BlockPos candidate = base.relative(side, distance);
                if (!isStandable(world, candidate)) {
                    continue;
                }
                int score = 0;
                for (AbstractEntityCitizen guard : guards) {
                    double dx = guard.getX() - (base.getX() + 0.5D);
                    double dz = guard.getZ() - (base.getZ() + 0.5D);
                    if (dx * side.getStepX() + dz * side.getStepZ() > 0.0D) {
                        score++;
                    }
                }
                if (score > bestScore) {
                    best = candidate;
                    bestScore = score;
                }
                break;
            }
        }
        return best == null ? base : best;
    }

    private static boolean isStandable(ServerLevel world, BlockPos pos) {
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
            && world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()
            && !world.getBlockState(pos.below()).getCollisionShape(world, pos.below()).isEmpty();
    }

    /** Wakes a sleeping guard and returns it to NO_TARGET so the transient gate order can drive it. */
    private static void wakeSleepingGuard(AbstractEntityCitizen guard) {
        IJob<?> job = guard.getCitizenData() == null ? null : guard.getCitizenData().getJob();
        if (job == null || !(job.getWorkerAI() instanceof AbstractEntityAIGuard<?, ?> ai)) {
            return;
        }
        if (ai.getState() == AIWorkerState.GUARD_SLEEP) {
            ((GuardSleepInvoker) ai).coloniestrivia$stopSleeping();
            ai.registerTarget(new AIOneTimeEventTarget<>(CombatAIStates.NO_TARGET));
        }
    }

    /**
     * Build distinct random slots; radius scales with command size; out-of-colony slots are pulled
     * inward when a colony is supplied (gate alarms pass null and keep their slots at the gate).
     */
    private static List<BlockPos> buildSlots(
        ServerLevel world, IColony colony, BlockPos target, int count, int totalCommandSize
    ) {
        List<BlockPos> slots = new ArrayList<>(count);
        Set<Long> used = new HashSet<>();
        Random random = new Random(world.getRandom().nextLong());
        int radius = totalCommandSize <= 1
            ? 0
            : Math.max(1, (int) Math.round(SLOT_RADIUS * Math.sqrt(totalCommandSize / 40.0D)));
        int attempts = 0;
        while (slots.size() < count && attempts++ < count * 64 + 64) {
            int dx = radius == 0 ? 0 : random.nextInt(radius * 2 + 1) - radius;
            int dz = radius == 0 ? 0 : random.nextInt(radius * 2 + 1) - radius;
            if (dx * dx + dz * dz > radius * radius) {
                continue;
            }
            BlockPos candidate = target.offset(dx, 0, dz);
            double scale = 1.0D;
            if (colony != null && !isInColony(world, colony, candidate)) {
                while (scale > 0.01D && !isInColony(world, colony, candidate)) {
                    scale *= 0.75D;
                    candidate = target.offset(
                        (int) Math.round(dx * scale), 0, (int) Math.round(dz * scale)
                    );
                }
                if (!isInColony(world, colony, candidate)) {
                    candidate = target;
                }
            }
            long packed = BlockPos.asLong(candidate.getX(), 0, candidate.getZ());
            if (used.add(packed)) {
                slots.add(candidate.immutable());
            }
        }
        while (slots.size() < count) {
            slots.add(target);
        }
        if (colony != null) {
            slots.sort(Comparator
                .comparingDouble((BlockPos pos) -> pos.distSqr(colony.getCenter())).reversed());
        }
        return slots;
    }

    // ---------------------------------------------------------------------
    // Defence line assignment
    // ---------------------------------------------------------------------

    private static void assignDefenseForColony(
        ServerLevel world, IColony colony, List<BlockPos> anchors, List<BuildingGuards> buildings,
        Map<BuildingKey, BlockPos> assignedPosts
    ) {
        List<DefenseGroup> multiGroups = new ArrayList<>();
        List<BuildingGuards> meleeSingles = new ArrayList<>();
        List<BuildingGuards> rangedSingles = new ArrayList<>();
        for (BuildingGuards bg : buildings) {
            if (bg.guards.size() > 1) {
                DefenseGroup group = new DefenseGroup(true);
                group.members.add(bg);
                multiGroups.add(group);
            } else if (bg.guards.size() == 1) {
                if (isMelee(bg.guards.get(0).jobKey())) {
                    meleeSingles.add(bg);
                } else {
                    rangedSingles.add(bg);
                }
            }
        }
        Comparator<BuildingGuards> singleComparator = Comparator
            .comparingInt((BuildingGuards bg) -> guardRank(bg.guards.get(0).jobKey()))
            .thenComparing(bg -> bg.guards.get(0).citizen().getName());
        meleeSingles.sort(singleComparator);
        rangedSingles.sort(singleComparator);
        Polyline line = new Polyline(anchors);
        // Dynamic node capacity: at most one node per 8 blocks, rounded up, minimum one.
        int maxNodes = Math.max(1, (int) Math.ceil(line.total / 8.0D));
        int multiCount = multiGroups.size();
        // Multi-guard buildings fill complete rounds across all X nodes; a partial last round is
        // spread evenly over the line instead of taking only the first few nodes. This keeps
        // the groups visually distributed even when Y < X (e.g. Y=2, X=6 -> nodes 1 and 4).
        List<Integer> multiNodeSlots = new ArrayList<>(multiCount);
        int fullRounds = multiCount / maxNodes;
        for (int round = 0; round < fullRounds; round++) {
            for (int k = 0; k < maxNodes; k++) {
                multiNodeSlots.add(k);
            }
        }
        int partialRound = multiCount % maxNodes;
        for (int j = 0; j < partialRound; j++) {
            multiNodeSlots.add((int) Math.floor((j + 0.5D) * maxNodes / partialRound));
        }
        for (int i = 0; i < multiCount; i++) {
            multiGroups.get(i).nodeIndex = multiNodeSlots.get(i);
        }
        int remainder = multiCount % maxNodes;
        // When Y is an exact multiple of X (including Y=0), a new full round of X nodes is opened
        // for single-guard groups. Otherwise only the unfilled tail of the current round is free.
        int freeSlots = remainder == 0 ? maxNodes : maxNodes - remainder;
        // The partial round of multi-guard groups is evenly spread, so compute the actual free
        // node indices (not a contiguous tail) before placing single-guard groups.
        List<Integer> freeNodeIndices = new ArrayList<>(freeSlots);
        if (remainder == 0) {
            for (int k = 0; k < maxNodes; k++) {
                freeNodeIndices.add(k);
            }
        } else {
            Set<Integer> occupied = new HashSet<>();
            for (int i = multiCount - remainder; i < multiCount; i++) {
                occupied.add(multiNodeSlots.get(i));
            }
            for (int k = 0; k < maxNodes; k++) {
                if (!occupied.contains(k)) {
                    freeNodeIndices.add(k);
                }
            }
        }
        int singleGroupCount = Math.min(freeNodeIndices.size(), Math.max(meleeSingles.size(), rangedSingles.size()));
        List<DefenseGroup> singleGroups =
            buildSingleDefenseGroups(meleeSingles, rangedSingles, singleGroupCount);
        if (singleGroupCount > 1) {
            for (DefenseGroup group : singleGroups) {
                group.centerFraction = groupCenterFraction(group, line);
            }
            singleGroups.sort(Comparator.comparingDouble(group -> group.centerFraction));
        }
        for (int j = 0; j < singleGroupCount; j++) {
            // With fewer single groups than free nodes, spread them over the actual free nodes
            // evenly instead of leaving an uncovered part of the line; if they fill all free
            // nodes, every free index is used exactly once.
            int slot = (int) Math.floor((j + 0.5D) * freeNodeIndices.size() / singleGroupCount);
            singleGroups.get(j).nodeIndex = freeNodeIndices.get(Math.min(freeNodeIndices.size() - 1, slot));
        }
        if (multiGroups.isEmpty() && singleGroups.isEmpty()) {
            return;
        }
        BlockPos[] nodes = new BlockPos[maxNodes];
        for (int k = 0; k < maxNodes; k++) {
            double[] nodeXZ = line.at((k + 0.5D) / maxNodes);
            BlockPos node = new BlockPos((int) Math.round(nodeXZ[0]), 0, (int) Math.round(nodeXZ[1]));
            node = surface(world, node);
            nodes[k] = correctInside(colony, world, node, anchors.get(0));
        }
        List<DefenseGroup> allGroups = new ArrayList<>(multiGroups);
        allGroups.addAll(singleGroups);
        for (DefenseGroup group : allGroups) {
            BlockPos node = nodes[group.nodeIndex];
            double awayX = node.getX() - colony.getCenter().getX();
            double awayZ = node.getZ() - colony.getCenter().getZ();
            double length = Math.sqrt(awayX * awayX + awayZ * awayZ);
            if (length < 1.0E-4D) {
                awayX = 0.0D;
                awayZ = 1.0D;
                length = 1.0D;
            }
            awayX /= length;
            awayZ /= length;
            double perpX = -awayZ;
            double perpZ = awayX;
            if (group.multiBuilding) {
                for (BuildingGuards bg : group.members) {
                    applyGuardPost(world, colony, bg, node, anchors);
                    assignedPosts.put(bg.key, node);
                }
                continue;
            }
            // Single-guard groups: melee rows move away from the colony centre, ranged rows
            // toward it. A group can be pure (only majority category) as long as pure melee and
            // pure ranged groups never coexist.
            assignCategoryPosts(world, colony, group.meleeMembers, node,
                awayX, awayZ, perpX, perpZ, 1.0D, anchors, assignedPosts);
            assignCategoryPosts(world, colony, group.rangedMembers, node,
                awayX, awayZ, perpX, perpZ, -1.0D, anchors, assignedPosts);
        }
    }

    /**
     * Split single-guard buildings into groupCount non-empty groups. All groups get one majority
     * building first; minority buildings are then placed in min(groupCount, minorityCount) groups
     * so the remaining pure groups can only belong to the majority category. Therefore a pure
     * melee group and a pure ranged group never coexist. Further majority/minority members are
     * repeatedly added to the currently smallest group to keep total group sizes as even as possible.
     */
    private static List<DefenseGroup> buildSingleDefenseGroups(
        List<BuildingGuards> melee, List<BuildingGuards> ranged, int groupCount
    ) {
        List<DefenseGroup> groups = new ArrayList<>(groupCount);
        for (int i = 0; i < groupCount; i++) {
            groups.add(new DefenseGroup(false));
        }
        if (groupCount == 0) {
            return groups;
        }
        boolean majorityMelee = melee.size() >= ranged.size();
        List<BuildingGuards> majority = majorityMelee ? melee : ranged;
        List<BuildingGuards> minority = majorityMelee ? ranged : melee;
        int majorityIndex = 0;
        for (DefenseGroup group : groups) {
            addSingleMember(group, majority.get(majorityIndex++), majorityMelee);
        }
        int mixedGroups = Math.min(groupCount, minority.size());
        for (int i = 0; i < mixedGroups; i++) {
            addSingleMember(groups.get(i), minority.get(i), !majorityMelee);
        }
        while (majorityIndex < majority.size()) {
            addSingleMember(smallestGroup(groups), majority.get(majorityIndex++), majorityMelee);
        }
        for (int i = mixedGroups; i < minority.size(); i++) {
            addSingleMember(smallestGroup(groups), minority.get(i), !majorityMelee);
        }
        return groups;
    }

    private static DefenseGroup smallestGroup(List<DefenseGroup> groups) {
        DefenseGroup smallest = groups.get(0);
        for (int i = 1; i < groups.size(); i++) {
            DefenseGroup candidate = groups.get(i);
            if (candidate.members.size() < smallest.members.size()) {
                smallest = candidate;
            }
        }
        return smallest;
    }

    private static void addSingleMember(DefenseGroup group, BuildingGuards bg, boolean melee) {
        group.members.add(bg);
        if (melee) {
            group.meleeMembers.add(bg);
        } else {
            group.rangedMembers.add(bg);
        }
    }

    private static final class DefenseGroup {
        private final boolean multiBuilding;
        private final List<BuildingGuards> members = new ArrayList<>();
        private final List<BuildingGuards> meleeMembers = new ArrayList<>();
        private final List<BuildingGuards> rangedMembers = new ArrayList<>();
        private double centerFraction;
        private int nodeIndex;

        private DefenseGroup(boolean multiBuilding) {
            this.multiBuilding = multiBuilding;
        }
    }

    private static void assignCategoryPosts(
        ServerLevel world, IColony colony, List<BuildingGuards> members, BlockPos node,
        double awayX, double awayZ, double perpX, double perpZ, double sign, List<BlockPos> anchors,
        Map<BuildingKey, BlockPos> assignedPosts
    ) {
        for (int j = 0; j < members.size(); j++) {
            int row = j / 3;
            int column = j % 3;
            double radial = 2.0D + row * 2.0D;
            double lateral = (column - 1) * 2.5D;
            double x = node.getX() + 0.5D + awayX * radial * sign + perpX * lateral;
            double z = node.getZ() + 0.5D + awayZ * radial * sign + perpZ * lateral;
            BlockPos post = new BlockPos((int) Math.floor(x), 0, (int) Math.floor(z));
            post = surface(world, post);
            post = correctInside(colony, world, post, node);
            applyGuardPost(world, colony, members.get(j), post, anchors);
            assignedPosts.put(members.get(j).key, post);
        }
    }

    private static void applyGuardPost(
        ServerLevel world, IColony colony, BuildingGuards bg, BlockPos post, List<BlockPos> anchors
    ) {
        bg.building.<GuardTaskSetting, String>getSetting(AbstractBuildingGuards.GUARD_TASK)
            .set(GuardTaskSetting.GUARD);
        bg.building.setGuardPos(post.immutable());
        bg.building.markDirty();
        HOLD_ANCHORS.remove(bg.key);
        DEFENSE_LINES.put(bg.key, List.copyOf(anchors));
        for (GuardInfo guard : bg.guards) {
            detachGuard(key(colony, guard));
        }
    }

    private static double groupCenterFraction(DefenseGroup group, Polyline line) {
        double sum = 0.0D;
        int count = 0;
        for (BuildingGuards bg : group.members) {
            BlockPos center = bg.building.getID();
            sum += line.nearestFraction(center.getX() + 0.5D, center.getZ() + 0.5D);
            count++;
        }
        return count == 0 ? 0.0D : sum / count;
    }

    private static BlockPos correctInside(IColony colony, ServerLevel world, BlockPos candidate, BlockPos fallback) {
        if (isInColony(world, colony, candidate)) {
            return candidate;
        }
        double dx = candidate.getX() - fallback.getX();
        double dz = candidate.getZ() - fallback.getZ();
        double scale = 1.0D;
        BlockPos corrected = candidate;
        while (scale > 0.01D) {
            scale *= 0.75D;
            corrected = surface(world, fallback.offset(
                (int) Math.round(dx * scale), 0, (int) Math.round(dz * scale)
            ));
            if (isInColony(world, colony, corrected)) {
                return corrected;
            }
        }
        return fallback;
    }

    private static final class Polyline {
        private final List<BlockPos> points;
        private final double[] cumulative;
        private final double total;

        private Polyline(List<BlockPos> points) {
            this.points = points;
            this.cumulative = new double[points.size()];
            double sum = 0.0D;
            for (int i = 1; i < points.size(); i++) {
                BlockPos a = points.get(i - 1);
                BlockPos b = points.get(i);
                sum += Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
                cumulative[i] = sum;
            }
            this.total = sum;
        }

        private double[] at(double fraction) {
            if (points.size() == 1 || total <= 0.0D) {
                BlockPos only = points.get(0);
                return new double[]{only.getX() + 0.5D, only.getZ() + 0.5D};
            }
            double distance = Math.max(0.0D, Math.min(1.0D, fraction)) * total;
            for (int i = 1; i < points.size(); i++) {
                if (distance <= cumulative[i] || i == points.size() - 1) {
                    double segment = cumulative[i] - cumulative[i - 1];
                    double t = segment <= 0.0D ? 0.0D : (distance - cumulative[i - 1]) / segment;
                    t = Math.max(0.0D, Math.min(1.0D, t));
                    BlockPos a = points.get(i - 1);
                    BlockPos b = points.get(i);
                    return new double[]{
                        a.getX() + 0.5D + (b.getX() - a.getX()) * t,
                        a.getZ() + 0.5D + (b.getZ() - a.getZ()) * t
                    };
                }
            }
            BlockPos last = points.get(points.size() - 1);
            return new double[]{last.getX() + 0.5D, last.getZ() + 0.5D};
        }

        private double nearestFraction(double x, double z) {
            if (points.size() == 1 || total <= 0.0D) {
                return 0.0D;
            }
            double bestDistance = Double.MAX_VALUE;
            double bestArc = 0.0D;
            for (int i = 1; i < points.size(); i++) {
                BlockPos a = points.get(i - 1);
                BlockPos b = points.get(i);
                double ax = a.getX() + 0.5D;
                double az = a.getZ() + 0.5D;
                double bx = b.getX() + 0.5D;
                double bz = b.getZ() + 0.5D;
                double vx = bx - ax;
                double vz = bz - az;
                double lengthSqr = vx * vx + vz * vz;
                double t = lengthSqr <= 0.0D ? 0.0D : ((x - ax) * vx + (z - az) * vz) / lengthSqr;
                t = Math.max(0.0D, Math.min(1.0D, t));
                double px = ax + vx * t;
                double pz = az + vz * t;
                double dist = (px - x) * (px - x) + (pz - z) * (pz - z);
                if (dist < bestDistance) {
                    bestDistance = dist;
                    double seg = cumulative[i] - cumulative[i - 1];
                    bestArc = cumulative[i - 1] + seg * t;
                }
            }
            return bestArc / total;
        }
    }

    // ---------------------------------------------------------------------
    // Command response nudge: ask native guard AI to re-evaluate soon.
    // The native guardMovement still has its own 10% roll each decide; this
    // only avoids waiting for an unrelated state transition first.
    // ---------------------------------------------------------------------

    private static void nudgeAll(List<BuildingGuards> buildings) {
        for (BuildingGuards bg : buildings) {
            for (GuardInfo guard : bg.guards) {
                try {
                    if (guard.citizen().getEntity().isPresent()) {
                        AbstractEntityCitizen worker = guard.citizen().getEntity().get();
                        worker.getNavigation().stop();
                    }
                } catch (RuntimeException ignored) {
                    // Best-effort only; never let a guard entity lookup fail a command.
                }
            }
        }
    }

    public static void clearAll() {
        ORDERS.clear();
        HOLD_ANCHORS.clear();
        DEFENSE_LINES.clear();
        GATE_ALARM_TICKS.clear();
    }
}
