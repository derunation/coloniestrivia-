package com.derunation.coloniestrivia.guard;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Server-side, transient RTS movement orders for MineColonies guards.
 *
 * <p>The guard AI mixin calls {@link #targetFor(AbstractEntityCitizen)} at the head of
 * {@code AbstractEntityAIGuard.decide}; a returned target overrides the normal guard/patrol
 * decision for that tick. Combat remains in MineColonies' own state machine. MOVE orders expire
 * ten seconds after all guards reach their slots (or after a 60 second safety timeout); HOLD
 * orders stay until replaced by a newer order or the server stops. Nothing is teleported.</p>
 */
public final class GuardCommandService {
    public enum OrderMode {
        MOVE,
        HOLD
    }

    private static final int ARRIVE_DISTANCE = 5;
    private static final int MOVE_HOLD_TICKS = 200;
    private static final int MOVE_MAX_TICKS = 1200;
    private static final int SLOT_RADIUS = 8;
    private static final int MAX_BUILDINGS = 256;
    private static final Map<GuardKey, OrderEntry> ORDERS = new HashMap<>();

    private GuardCommandService() {
    }

    private record GuardKey(int colonyId, int citizenId) {
    }

    private record GuardInfo(ICitizenData citizen, ResourceLocation jobKey) {
    }

    private static final class OrderGroup {
        private final OrderMode mode;
        private final long createdTick;
        private final int expected;
        private int arrived;
        private long releaseAtTick = -1L;

        private OrderGroup(OrderMode mode, long createdTick, int expected) {
            this.mode = mode;
            this.createdTick = createdTick;
            this.expected = expected;
        }
    }

    private static final class OrderEntry {
        private final OrderGroup group;
        private final BlockPos target;
        private boolean arrived;

        private OrderEntry(OrderGroup group, BlockPos target) {
            this.group = group;
            this.target = target;
        }
    }

    /** Called by the server-bound guard order packet. */
    public static void issue(
        ServerPlayer player, BlockPos requestedTarget, OrderMode mode, List<BlockPos> buildingPositions
    ) {
        if (player == null || requestedTarget == null || mode == null
            || buildingPositions == null || buildingPositions.isEmpty()) {
            return;
        }
        ServerLevel world = player.serverLevel();
        if (!world.hasChunk(requestedTarget.getX() >> 4, requestedTarget.getZ() >> 4)) {
            message(player, "coloniestrivia.guardorder.invalid");
            return;
        }
        int groundY = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            requestedTarget.getX(), requestedTarget.getZ());
        BlockPos target = new BlockPos(requestedTarget.getX(), groundY, requestedTarget.getZ());

        Map<Integer, IColony> colonies = new LinkedHashMap<>();
        Map<Integer, List<GuardInfo>> guardsByColony = new LinkedHashMap<>();
        Set<Integer> seenBuildings = new HashSet<>();
        int inspected = 0;
        for (BlockPos rawPos : buildingPositions) {
            if (rawPos == null || ++inspected > MAX_BUILDINGS) {
                continue;
            }
            BlockPos pos = rawPos.immutable();
            if (!seenBuildings.add(pos.hashCode())) {
                continue;
            }
            IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(world, pos);
            if (colony == null || !colony.isCoordInColony(world, target)
                || !colony.getPermissions().hasPermission(player, Action.RALLY_GUARDS)) {
                continue;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(pos);
            if (!(building instanceof AbstractBuildingGuards)) {
                continue;
            }
            Set<Integer> seenCitizens = new HashSet<>();
            for (ICitizenData citizen : building.getAllAssignedCitizen()) {
                if (citizen == null || !seenCitizens.add(citizen.getId())) {
                    continue;
                }
                IJob<?> job = citizen.getJob();
                if (job == null || job.getJobRegistryEntry() == null) {
                    continue;
                }
                ResourceLocation key = job.getJobRegistryEntry().getKey();
                if (guardRank(key) < 0) {
                    continue;
                }
                guardsByColony.computeIfAbsent(colony.getID(), ignored -> new ArrayList<>())
                    .add(new GuardInfo(citizen, key));
                colonies.putIfAbsent(colony.getID(), colony);
            }
        }
        int total = guardsByColony.values().stream().mapToInt(List::size).sum();
        if (total == 0) {
            message(player, "coloniestrivia.guardorder.no_guards");
            return;
        }

        OrderGroup group = new OrderGroup(mode, world.getGameTime(), total);
        for (Map.Entry<Integer, List<GuardInfo>> entry : guardsByColony.entrySet()) {
            IColony colony = colonies.get(entry.getKey());
            if (colony == null || entry.getValue().isEmpty()) {
                continue;
            }
            List<GuardInfo> guards = new ArrayList<>(entry.getValue());
            guards.sort(Comparator.comparingInt((GuardInfo guard) -> guardRank(guard.jobKey()))
                .thenComparing(guard -> guard.citizen().getName()));
            List<BlockPos> slots = buildSlots(world, colony, target, guards.size());
            for (int i = 0; i < guards.size(); i++) {
                ICitizenData citizen = guards.get(i).citizen();
                ORDERS.put(new GuardKey(colony.getID(), citizen.getId()),
                    new OrderEntry(group, slots.get(i)));
            }
        }
        message(player, "coloniestrivia.guardorder.issued", total);
    }

    /**
     * Slot generation: random offsets in an 8-block radius, sorted by distance from the colony
     * centre descending. The guard list is sorted knight -> huscarl -> ranger -> druid -> marksman
     * (cavalry last), so melee guards take the outermost slots and marksmen the innermost.
     */
    private static List<BlockPos> buildSlots(ServerLevel world, IColony colony, BlockPos target, int count) {
        List<BlockPos> slots = new ArrayList<>(count);
        Set<Long> used = new HashSet<>();
        Random random = new Random(world.getRandom().nextLong());
        int attempts = 0;
        while (slots.size() < count && attempts++ < count * 64 + 64) {
            int dx = random.nextInt(SLOT_RADIUS * 2 + 1) - SLOT_RADIUS;
            int dz = random.nextInt(SLOT_RADIUS * 2 + 1) - SLOT_RADIUS;
            if (dx * dx + dz * dz > SLOT_RADIUS * SLOT_RADIUS || (dx == 0 && dz == 0)) {
                continue;
            }
            BlockPos candidate = target.offset(dx, 0, dz);
            if (!colony.isCoordInColony(world, candidate)) {
                continue;
            }
            long key = ((long) candidate.getX() << 32) ^ (candidate.getZ() & 0xFFFFFFFFL);
            if (!used.add(key)) {
                continue;
            }
            int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate.getX(), candidate.getZ());
            slots.add(new BlockPos(candidate.getX(), y, candidate.getZ()));
        }
        while (slots.size() < count) {
            slots.add(target.offset((slots.size() % 5) - 2, 0, (slots.size() / 5) - 2));
        }
        BlockPos centre = colony.getCenter();
        slots.sort(Comparator.comparingLong((BlockPos pos) -> distanceSq(pos, centre)).reversed());
        return slots;
    }

    private static long distanceSq(BlockPos pos, BlockPos centre) {
        long dx = pos.getX() - centre.getX();
        long dz = pos.getZ() - centre.getZ();
        return dx * dx + dz * dz;
    }

    /** -1 means "not a guard job"; lower ranks get farther slots. */
    private static int guardRank(ResourceLocation key) {
        if (ModJobs.KNIGHT_ID.equals(key)) {
            return 0;
        }
        if (ModJobs.HUSCARL_ID.equals(key)) {
            return 1;
        }
        if (ModJobs.ARCHER_ID.equals(key)) {
            return 2;
        }
        if (ModJobs.DRUID_ID.equals(key)) {
            return 3;
        }
        if (ModJobs.MARKSMAN_ID.equals(key)) {
            return 4;
        }
        if (ModJobs.CAVALRY_ID.equals(key)) {
            return 5;
        }
        return -1;
    }

    /**
     * Called from the guard AI mixin on the server. A non-null result means the normal
     * guard/patrol/follow decision is temporarily overridden for this guard.
     */
    public static BlockPos targetFor(AbstractEntityCitizen worker) {
        if (worker == null || worker.isDeadOrDying() || worker.getCivilianData() == null
            || worker.getCivilianData().getColony() == null) {
            return null;
        }
        int colonyId = worker.getCivilianData().getColony().getID();
        GuardKey key = new GuardKey(colonyId, worker.getCivilianID());
        OrderEntry entry = ORDERS.get(key);
        if (entry == null) {
            return null;
        }
        if (!(worker.level() instanceof ServerLevel world)) {
            return null;
        }
        long now = world.getGameTime();
        OrderGroup group = entry.group;
        if (group.mode == OrderMode.HOLD) {
            return entry.target;
        }
        if (group.releaseAtTick > 0L) {
            if (now >= group.releaseAtTick) {
                releaseGroup(group);
                return null;
            }
            return entry.target;
        }
        if (now - group.createdTick > MOVE_MAX_TICKS) {
            releaseGroup(group);
            return null;
        }
        if (!entry.arrived) {
            int dx = worker.getBlockX() - entry.target.getX();
            int dz = worker.getBlockZ() - entry.target.getZ();
            if (dx * dx + dz * dz <= ARRIVE_DISTANCE * ARRIVE_DISTANCE) {
                entry.arrived = true;
                group.arrived++;
                if (group.arrived >= group.expected) {
                    group.releaseAtTick = now + MOVE_HOLD_TICKS;
                }
            }
        }
        return entry.target;
    }

    private static void releaseGroup(OrderGroup group) {
        ORDERS.values().removeIf(entry -> entry.group == group);
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    /** Server stop: guards must not keep stale orders in memory for the next world. */
    public static void clearAll() {
        ORDERS.clear();
    }
}
