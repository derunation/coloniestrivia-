package com.derunation.coloniestrivia.stock;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.tileentities.TileEntityRack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Daily colony stockpile reports.
 *
 * <p>At overworld day time 0 (the vanilla sunrise/start of a day) every colony that has completed
 * the Logistics Dispatch research is queued for a background scan. Scans keep the incremental
 * mechanism: warehouses first, at most two buildings per server tick, only rack content (the same
 * inventory MineColonies' own "all inventory" window sums), no forced chunk loading. Aggregation
 * ignores only the durability damage component so stacks differing solely in remaining durability
 * share one line; enchantments and other components stay separate. Finished snapshots are
 * persisted in {@code coloniestrivia-stock-history.json} in the world folder; the newest ten days
 * per colony are kept. Opening the stock page only reads the newest stored report and never starts
 * a scan.</p>
 */
public final class StockScanService {
    private static final int BUILDINGS_PER_TICK = 2;
    private static final int MAX_ITEMS_PER_MESSAGE = 128;
    private static final int MAX_PERSISTED_ITEMS = 4096;
    private static final int MAX_HISTORY_DAYS = 10;
    private static final long TICKS_PER_DAY = 24000L;
    private static final String HISTORY_FILE = "coloniestrivia-stock-history.json";
    private static final ResourceLocation LOGISTICS_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/logistics_dispatch");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, ColonyScan> SCANS = new LinkedHashMap<>();
    private static final Map<String, ColonyHistory> HISTORIES = new LinkedHashMap<>();
    private static Path loadedFile;
    private static long lastScheduledDay = Long.MIN_VALUE;

    private StockScanService() {
    }

    private record HistoryItem(ItemStack stack, long count) {
    }

    /**
     * Aggregation key that ignores only the durability damage component. The same item with
     * different remaining durability merges; enchantments, custom names and any other components
     * still keep stacks separate.
     */
    private record MergeKey(ItemStack normalized) {
        private static MergeKey of(ItemStack stack) {
            ItemStack copy = stack.copyWithCount(1);
            copy.remove(DataComponents.DAMAGE);
            return new MergeKey(copy);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof MergeKey key
                && ItemStack.isSameItemSameComponents(this.normalized, key.normalized);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(this.normalized);
        }
    }

    private static final class Aggregate {
        private final ItemStack display;
        private long count;

        private Aggregate(ItemStack display, long count) {
            this.display = display;
            this.count = count;
        }
    }

    private record Snapshot(
        long day, int totalBuildings, int scannedBuildings, int skippedContainers,
        List<HistoryItem> items
    ) {
    }

    private static final class ColonyHistory {
        private final int colonyId;
        private final String dimension;
        private final List<Snapshot> snapshots = new ArrayList<>();

        private ColonyHistory(int colonyId, String dimension) {
            this.colonyId = colonyId;
            this.dimension = dimension;
        }

        private Snapshot latest() {
            Snapshot latest = null;
            for (Snapshot snapshot : this.snapshots) {
                if (latest == null || snapshot.day() > latest.day()) {
                    latest = snapshot;
                }
            }
            return latest;
        }

        private boolean hasDay(long day) {
            for (Snapshot snapshot : this.snapshots) {
                if (snapshot.day() == day) {
                    return true;
                }
            }
            return false;
        }

        private Snapshot previousDay(long day) {
            for (Snapshot snapshot : this.snapshots) {
                if (snapshot.day() == day - 1L) {
                    return snapshot;
                }
            }
            return null;
        }

        private void add(Snapshot snapshot) {
            this.snapshots.removeIf(existing -> existing.day() == snapshot.day());
            this.snapshots.add(snapshot);
            this.snapshots.sort(Comparator.comparingLong(Snapshot::day));
            while (this.snapshots.size() > MAX_HISTORY_DAYS) {
                this.snapshots.remove(0);
            }
        }
    }

    private static final class ColonyScan {
        private final IColony colony;
        private final String key;
        private final long day;
        private final List<IBuilding> buildings;
        private final Map<MergeKey, Aggregate> totals = new LinkedHashMap<>();
        private int nextBuilding;
        private int scannedBuildings;
        private int skippedContainers;

        private ColonyScan(IColony colony, String key, long day, List<IBuilding> buildings) {
            this.colony = colony;
            this.key = key;
            this.day = day;
            this.buildings = buildings;
        }
    }

    private static String keyOf(IColony colony) {
        return colony.getDimension().location() + "#" + colony.getID();
    }

    private static String keyOf(String dimension, int colonyId) {
        return dimension + "#" + colonyId;
    }

    private static boolean hasLogisticsResearch(IColony colony) {
        if (colony == null || colony.getResearchManager() == null) {
            return false;
        }
        var tree = colony.getResearchManager().getResearchTree();
        return tree != null && tree.isComplete(LOGISTICS_RESEARCH);
    }

    public static void clearAll() {
        SCANS.clear();
        HISTORIES.clear();
        loadedFile = null;
        lastScheduledDay = Long.MIN_VALUE;
    }

    /** Called from ServerTickEvent.Post. All work stays on the server thread. */
    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        ensureLoaded(server);
        startDailyScans(server);
        if (SCANS.isEmpty()) {
            return;
        }
        boolean historyChanged = false;
        Iterator<ColonyScan> iterator = SCANS.values().iterator();
        while (iterator.hasNext()) {
            ColonyScan scan = iterator.next();
            int processed = 0;
            while (processed < BUILDINGS_PER_TICK && scan.nextBuilding < scan.buildings.size()) {
                IBuilding building = scan.buildings.get(scan.nextBuilding++);
                scan.scannedBuildings++;
                processed++;
                collectBuilding(scan, building);
            }
            if (scan.nextBuilding >= scan.buildings.size()) {
                recordSnapshot(scan);
                historyChanged = true;
                iterator.remove();
            }
        }
        if (historyChanged) {
            save(server);
        }
    }

    private static void startDailyScans(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }
        long dayTime = overworld.getDayTime();
        long timeOfDay = Math.floorMod(dayTime, TICKS_PER_DAY);
        // ServerTickEvent.Post runs after ServerLevel.tickTime() increments dayTime, so the first
        // post-tick sample of sunrise is dayTime 1 (0 if called before the increment). Accept both
        // and deduplicate by day so every day is scanned exactly once near day time 0.
        if (timeOfDay > 1L) {
            return;
        }
        long day = Math.floorDiv(dayTime, TICKS_PER_DAY);
        if (day == lastScheduledDay) {
            return;
        }
        lastScheduledDay = day;
        for (ServerLevel level : server.getAllLevels()) {
            for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
                if (colony == null) {
                    continue;
                }
                if (!hasLogisticsResearch(colony)) {
                    continue;
                }
                String key = keyOf(colony);
                if (SCANS.containsKey(key)) {
                    continue;
                }
                ColonyHistory history = HISTORIES.get(key);
                if (history != null && history.hasDay(day)) {
                    continue;
                }
                scheduleScan(colony, key, day);
            }
        }
    }

    private static void scheduleScan(IColony colony, String key, long day) {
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
        // Warehouses first: their stock is the largest contributor and keeps report order stable
        // across days for the same colony.
        buildings.sort(Comparator
            .comparing((IBuilding building) -> !(building instanceof BuildingWareHouse))
            .thenComparingInt(building -> building.getID().getX())
            .thenComparingInt(building -> building.getID().getY())
            .thenComparingInt(building -> building.getID().getZ()));
        SCANS.put(key, new ColonyScan(colony, key, day, buildings));
    }

    private static void collectBuilding(ColonyScan scan, IBuilding building) {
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
                ItemStack display = storage.getItemStack().copyWithCount(1);
                MergeKey key = MergeKey.of(display);
                Aggregate aggregate = scan.totals.get(key);
                if (aggregate == null) {
                    scan.totals.put(key, new Aggregate(display, amount));
                } else {
                    aggregate.count += amount;
                }
            }
        }
    }

    private static void recordSnapshot(ColonyScan scan) {
        List<HistoryItem> items = new ArrayList<>();
        for (Aggregate aggregate : scan.totals.values()) {
            if (items.size() >= MAX_PERSISTED_ITEMS) {
                break;
            }
            if (aggregate.display.isEmpty() || aggregate.count <= 0) {
                continue;
            }
            items.add(new HistoryItem(aggregate.display.copyWithCount(1), aggregate.count));
        }
        Snapshot snapshot = new Snapshot(
            scan.day, scan.buildings.size(), scan.scannedBuildings, scan.skippedContainers, List.copyOf(items)
        );
        String dimension = scan.colony.getDimension().location().toString();
        ColonyHistory history = HISTORIES.computeIfAbsent(
            scan.key, ignored -> new ColonyHistory(scan.colony.getID(), dimension)
        );
        history.add(snapshot);
    }

    /**
     * Sends the newest stored report. This is a pure read: opening the stock view never scans and
     * never changes the history. A colony without any stored day receives day == -1.
     */
    public static void sendLatestReport(ServerPlayer player, int requestId, int colonyId) {
        if (player == null) {
            return;
        }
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
        if (!hasLogisticsResearch(colony)) {
            sendError(player, requestId, "coloniestrivia.stock.error.research");
            return;
        }
        ensureLoaded(player.server);
        ColonyHistory history = HISTORIES.get(keyOf(colony));
        Snapshot snapshot = history == null ? null : history.latest();
        if (snapshot == null) {
            new RemoteStockResponseMessage(
                requestId, true, "", 0, 0, 0, -1L, false, true, List.of(), new long[0], new long[0]
            ).sendToPlayer(player);
            return;
        }
        Snapshot previous = history.previousDay(snapshot.day());
        boolean hasPrevious = previous != null;
        Map<MergeKey, Long> previousCounts = new LinkedHashMap<>();
        if (previous != null) {
            for (HistoryItem item : mergeItems(previous.items())) {
                previousCounts.merge(MergeKey.of(item.stack()), item.count(), Long::sum);
            }
        }
        List<HistoryItem> items = mergeItems(snapshot.items());
        List<ItemStack> stacks = new ArrayList<>();
        long[] counts = new long[items.size()];
        long[] deltas = new long[items.size()];
        int index = 0;
        for (HistoryItem item : items) {
            if (item.stack() == null || item.stack().isEmpty() || item.count() <= 0) {
                continue;
            }
            MergeKey key = MergeKey.of(item.stack());
            stacks.add(item.stack().copyWithCount(1));
            counts[index] = item.count();
            deltas[index] = hasPrevious ? item.count() - previousCounts.getOrDefault(key, 0L) : 0L;
            index++;
        }
        counts = Arrays.copyOf(counts, index);
        deltas = Arrays.copyOf(deltas, index);
        if (index == 0) {
            new RemoteStockResponseMessage(
                requestId, true, "", snapshot.totalBuildings(), snapshot.scannedBuildings(),
                snapshot.skippedContainers(), snapshot.day(), hasPrevious, true,
                List.of(), new long[0], new long[0]
            ).sendToPlayer(player);
            return;
        }
        for (int offset = 0; offset < index; offset += MAX_ITEMS_PER_MESSAGE) {
            int end = Math.min(index, offset + MAX_ITEMS_PER_MESSAGE);
            boolean last = end == index;
            new RemoteStockResponseMessage(
                requestId, true, "", snapshot.totalBuildings(), snapshot.scannedBuildings(),
                snapshot.skippedContainers(), snapshot.day(), hasPrevious, last,
                new ArrayList<>(stacks.subList(offset, end)),
                Arrays.copyOfRange(counts, offset, end),
                Arrays.copyOfRange(deltas, offset, end)
            ).sendToPlayer(player);
        }
    }

    private static void sendError(ServerPlayer player, int requestId, String errorKey) {
        new RemoteStockResponseMessage(
            requestId, false, errorKey, 0, 0, 0, -1L, false, true, List.of(), new long[0], new long[0]
        ).sendToPlayer(player);
    }

    private static List<HistoryItem> mergeItems(List<HistoryItem> items) {
        Map<MergeKey, Aggregate> merged = new LinkedHashMap<>();
        for (HistoryItem item : items) {
            if (item == null || item.stack() == null || item.stack().isEmpty() || item.count() <= 0) {
                continue;
            }
            MergeKey key = MergeKey.of(item.stack());
            Aggregate aggregate = merged.get(key);
            if (aggregate == null) {
                merged.put(key, new Aggregate(item.stack().copyWithCount(1), item.count()));
            } else {
                aggregate.count += item.count();
            }
        }
        List<HistoryItem> result = new ArrayList<>(merged.size());
        for (Aggregate aggregate : merged.values()) {
            result.add(new HistoryItem(aggregate.display, aggregate.count));
        }
        return result;
    }

    private static void ensureLoaded(MinecraftServer server) {
        Path file = server.getWorldPath(LevelResource.ROOT).resolve(HISTORY_FILE);
        if (file.equals(loadedFile)) {
            return;
        }
        loadedFile = file;
        HISTORIES.clear();
        SCANS.clear();
        lastScheduledDay = Long.MIN_VALUE;
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonObject colonies = root.getAsJsonObject("colonies");
            if (colonies == null) {
                return;
            }
            for (Map.Entry<String, JsonElement> entry : colonies.entrySet()) {
                if (!entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject colonyObject = entry.getValue().getAsJsonObject();
                int colonyId = colonyObject.get("colonyId").getAsInt();
                String dimension = colonyObject.get("dimension").getAsString();
                ColonyHistory history = new ColonyHistory(colonyId, dimension);
                JsonArray days = colonyObject.getAsJsonArray("days");
                if (days != null) {
                    for (JsonElement dayElement : days) {
                        if (!dayElement.isJsonObject()) {
                            continue;
                        }
                        JsonObject dayObject = dayElement.getAsJsonObject();
                        List<HistoryItem> items = new ArrayList<>();
                        JsonArray itemArray = dayObject.getAsJsonArray("items");
                        if (itemArray != null) {
                            for (JsonElement itemElement : itemArray) {
                                if (!itemElement.isJsonObject() || items.size() >= MAX_PERSISTED_ITEMS) {
                                    continue;
                                }
                                try {
                                    JsonObject itemObject = itemElement.getAsJsonObject();
                                    long count = itemObject.get("count").getAsLong();
                                    if (count <= 0) {
                                        continue;
                                    }
                                    String snbt = itemObject.get("stack").getAsString();
                                    CompoundTag tag = TagParser.parseTag(snbt);
                                    ItemStack stack = ItemStack.parseOptional(server.registryAccess(), tag);
                                    if (stack.isEmpty()) {
                                        continue;
                                    }
                                    items.add(new HistoryItem(stack.copyWithCount(1), count));
                                } catch (CommandSyntaxException | RuntimeException ignored) {
                                    // Skip one malformed item entry; keep the rest of the report.
                                }
                            }
                        }
                        history.add(new Snapshot(
                            dayObject.get("day").getAsLong(),
                            Math.max(0, dayObject.get("totalBuildings").getAsInt()),
                            Math.max(0, dayObject.get("scannedBuildings").getAsInt()),
                            Math.max(0, dayObject.get("skippedContainers").getAsInt()),
                            List.copyOf(mergeItems(items))
                        ));
                    }
                }
                HISTORIES.put(keyOf(dimension, colonyId), history);
            }
        } catch (IOException | RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not read stock history from {}", file, exception);
            HISTORIES.clear();
        }
    }

    private static void save(MinecraftServer server) {
        if (loadedFile == null) {
            return;
        }
        JsonObject root = new JsonObject();
        JsonObject colonies = new JsonObject();
        for (Map.Entry<String, ColonyHistory> entry : HISTORIES.entrySet()) {
            ColonyHistory history = entry.getValue();
            JsonObject colonyObject = new JsonObject();
            colonyObject.addProperty("colonyId", history.colonyId);
            colonyObject.addProperty("dimension", history.dimension);
            JsonArray days = new JsonArray();
            for (Snapshot snapshot : history.snapshots) {
                JsonObject dayObject = new JsonObject();
                dayObject.addProperty("day", snapshot.day());
                dayObject.addProperty("totalBuildings", snapshot.totalBuildings());
                dayObject.addProperty("scannedBuildings", snapshot.scannedBuildings());
                dayObject.addProperty("skippedContainers", snapshot.skippedContainers());
                JsonArray items = new JsonArray();
                for (HistoryItem item : snapshot.items()) {
                    try {
                        Tag saved = item.stack().save(server.registryAccess());
                        JsonObject itemObject = new JsonObject();
                        itemObject.addProperty("stack", saved.toString());
                        itemObject.addProperty("count", item.count());
                        items.add(itemObject);
                    } catch (RuntimeException exception) {
                        ColoniesTrivia.LOGGER.warn("Could not save stock item {}", item.stack(), exception);
                    }
                }
                dayObject.add("items", items);
                days.add(dayObject);
            }
            colonyObject.add("days", days);
            colonies.add(entry.getKey(), colonyObject);
        }
        root.add("colonies", colonies);
        try {
            Path parent = loadedFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(loadedFile, GSON.toJson(root));
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not save stock history to {}", loadedFile, exception);
        }
    }
}
