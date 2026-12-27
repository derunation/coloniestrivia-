package com.derunation.coloniestrivia.stock;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.tileentities.TileEntityRack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Server-side, incremental stockpile scan for the map's stock overview. Only rack content is
 * summed, matching MineColonies' own "all inventory" window. Scans are advanced a couple of
 * buildings per server tick so a large colony never blocks a tick; no chunks are force-loaded and
 * unloaded container positions are counted as skipped instead.
 */
public final class StockScanService {
    private static final int BUILDINGS_PER_TICK = 2;
    private static final int MAX_ITEMS_PER_MESSAGE = 128;
    private static final Map<UUID, Scan> SCANS = new HashMap<>();

    private StockScanService() {
    }

    private static final class Scan {
        private final UUID playerId;
        private final int requestId;
        private final IColony colony;
        private final List<IBuilding> buildings;
        private final Map<ItemStorage, Long> totals = new LinkedHashMap<>();
        private int nextBuilding;
        private int scannedBuildings;
        private int skippedContainers;

        private Scan(UUID playerId, int requestId, IColony colony, List<IBuilding> buildings) {
            this.playerId = playerId;
            this.requestId = requestId;
            this.colony = colony;
            this.buildings = buildings;
        }
    }

    public static void start(ServerPlayer player, int requestId, int colonyId) {
        if (player == null) {
            return;
        }
        SCANS.remove(player.getUUID()); // a new request replaces any previous scan of this player
        IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, player.serverLevel());
        if (colony == null) {
            sendError(player, requestId, "coloniestrivia.stock.error.not_found");
            return;
        }
        if (colony.getPermissions() == null || !colony.getPermissions().isColonyMember(player)
            || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            sendError(player, requestId, "coloniestrivia.stock.error.permission");
            return;
        }
        List<IBuilding> buildings = new ArrayList<>();
        Map<BlockPos, IBuilding> allBuildings = colony.getServerBuildingManager().getBuildings();
        if (allBuildings != null) {
            for (IBuilding building : allBuildings.values()) {
                if (building == null) {
                    continue;
                }
                List<BlockPos> containers = building.getContainers();
                if ((containers == null || containers.isEmpty()) && !(building instanceof BuildingWareHouse)) {
                    continue;
                }
                buildings.add(building);
            }
        }
        // Warehouses are scanned first so their stock appears at the top of the list and the
        // biggest contributor is processed before smaller workshops.
        buildings.sort(Comparator
            .comparing((IBuilding building) -> !(building instanceof BuildingWareHouse))
            .thenComparingInt(building -> building.getID().getX())
            .thenComparingInt(building -> building.getID().getY())
            .thenComparingInt(building -> building.getID().getZ()));
        if (buildings.isEmpty()) {
            new RemoteStockResponseMessage(
                requestId, true, "", 0, 0, 0, true, List.of(), new long[0]
            ).sendToPlayer(player);
            return;
        }
        new RemoteStockResponseMessage(
            requestId, true, "", buildings.size(), 0, 0, false, List.of(), new long[0]
        ).sendToPlayer(player);
        SCANS.put(player.getUUID(), new Scan(player.getUUID(), requestId, colony, buildings));
    }

    public static void cancel(ServerPlayer player, int requestId) {
        if (player == null) {
            return;
        }
        Scan scan = SCANS.get(player.getUUID());
        if (scan != null && (requestId == 0 || scan.requestId == requestId)) {
            SCANS.remove(player.getUUID());
        }
    }

    public static void clearAll() {
        SCANS.clear();
    }

    /** Called from ServerTickEvent.Post; work stays on the server thread, spread over ticks. */
    public static void tick(MinecraftServer server) {
        if (server == null || SCANS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Scan>> iterator = SCANS.entrySet().iterator();
        while (iterator.hasNext()) {
            Scan scan = iterator.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(scan.playerId);
            if (player == null || player.isRemoved()) {
                iterator.remove();
                continue;
            }
            Map<ItemStorage, Long> changed = new LinkedHashMap<>();
            int processed = 0;
            while (processed < BUILDINGS_PER_TICK && scan.nextBuilding < scan.buildings.size()) {
                IBuilding building = scan.buildings.get(scan.nextBuilding++);
                scan.scannedBuildings++;
                processed++;
                collectBuilding(scan, building, changed);
            }
            boolean done = scan.nextBuilding >= scan.buildings.size();
            try {
                send(player, scan, changed, done);
            } catch (Throwable throwable) {
                ColoniesTrivia.LOGGER.warn(
                    "Could not send stock scan update for colony {}", scan.colony.getID(), throwable
                );
                iterator.remove();
                continue;
            }
            if (done) {
                iterator.remove();
            }
        }
    }

    private static void collectBuilding(Scan scan, IBuilding building, Map<ItemStorage, Long> changed) {
        Set<BlockPos> containers = new HashSet<>(building.getContainers());
        containers.add(building.getID());
        Level world = scan.colony.getWorld();
        if (world == null) {
            scan.skippedContainers += containers.size();
            return;
        }
        for (BlockPos pos : containers) {
            if (pos == null) {
                continue;
            }
            if (!world.isLoaded(pos)) {
                scan.skippedContainers++;
                continue;
            }
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (!(blockEntity instanceof TileEntityRack rack)) {
                continue;
            }
            for (Map.Entry<ItemStorage, Integer> entry : rack.getAllContent().entrySet()) {
                ItemStorage storage = entry.getKey();
                Integer amount = entry.getValue();
                if (storage == null || amount == null || amount <= 0 || storage.getItemStack().isEmpty()) {
                    continue;
                }
                long total = scan.totals.merge(storage, (long) amount, Long::sum);
                changed.put(storage, total);
            }
        }
    }

    private static void sendError(ServerPlayer player, int requestId, String errorKey) {
        new RemoteStockResponseMessage(
            requestId, false, errorKey, 0, 0, 0, true, List.of(), new long[0]
        ).sendToPlayer(player);
    }

    private static void send(
        ServerPlayer player, Scan scan, Map<ItemStorage, Long> changed, boolean done
    ) {
        List<ItemStack> stacks = new ArrayList<>(changed.size());
        long[] counts = new long[changed.size()];
        int index = 0;
        for (Map.Entry<ItemStorage, Long> entry : changed.entrySet()) {
            ItemStack stack = entry.getKey().getItemStack().copyWithCount(1);
            if (stack.isEmpty()) {
                continue;
            }
            stacks.add(stack);
            counts[index++] = Math.max(0L, entry.getValue());
        }
        counts = Arrays.copyOf(counts, index);
        if (index == 0) {
            new RemoteStockResponseMessage(
                scan.requestId, true, "", scan.buildings.size(), scan.scannedBuildings,
                scan.skippedContainers, done, List.of(), new long[0]
            ).sendToPlayer(player);
            return;
        }
        for (int offset = 0; offset < index; offset += MAX_ITEMS_PER_MESSAGE) {
            int end = Math.min(index, offset + MAX_ITEMS_PER_MESSAGE);
            boolean last = end == index;
            new RemoteStockResponseMessage(
                scan.requestId, true, "", scan.buildings.size(), scan.scannedBuildings,
                scan.skippedContainers, done && last,
                new ArrayList<>(stacks.subList(offset, end)),
                Arrays.copyOfRange(counts, offset, end)
            ).sendToPlayer(player);
        }
    }
}
