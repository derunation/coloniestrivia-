package com.derunation.coloniestrivia.curfew;

import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.claim.IChunkClaimData;
import com.minecolonies.api.research.ILocalResearchTree;
import com.minecolonies.api.util.WorldUtil;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Server-side effect of the Curfew research. Once the colony's day period (MineColonies'
 * {@link WorldUtil#isDayTime(net.minecraft.world.level.Level)} working day) has ended, every
 * tick closes open gates in the colony's claimed chunks.
 *
 * <p>Gate positions are discovered from loaded claimed chunks by scanning each section's palette
 * for gate blocks, then cached per colony. Normal block placement/removal invalidates the
 * affected chunk and every ten seconds the cache is rebuilt so changes made by other means
 * are picked up as well. Only cached gate positions are checked each tick, so the common case
 * costs O(number of gates in the colony), not O(number of claimed chunks).</p>
 */
public final class CurfewService {
    public static final ResourceLocation CURFEW_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/curfew");
    private static final int RESCAN_INTERVAL_TICKS = 200;
    private static final Map<ResourceKey<Level>, LevelCache> CACHES = new HashMap<>();
    private static MinecraftServer cachedServer;

    private static final class ColonyCache {
        private final Set<BlockPos> gates = new HashSet<>();
        private final Set<Long> scannedChunks = new HashSet<>();
    }

    private static final class LevelCache {
        private final Map<Integer, ColonyCache> colonies = new HashMap<>();
    }

    private CurfewService() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (cachedServer != server) {
            CACHES.clear();
            cachedServer = server;
        }
        for (ServerLevel level : server.getAllLevels()) {
            LevelCache levelCache = CACHES.computeIfAbsent(
                level.dimension(), key -> new LevelCache());
            if (level.getGameTime() % RESCAN_INTERVAL_TICKS == 0L) {
                levelCache.colonies.clear();
            }
            List<IColony> colonies = IColonyManager.getInstance().getColonies(level);
            if (colonies == null || colonies.isEmpty()) {
                continue;
            }
            for (IColony colony : colonies) {
                if (colony == null || !colony.isActive() || !hasCurfew(colony)) {
                    continue;
                }
                if (WorldUtil.isDayTime(level)) {
                    continue;
                }
                ColonyCache colonyCache = levelCache.colonies.computeIfAbsent(
                    colony.getID(), key -> new ColonyCache());
                discoverGates(level, colony, colonyCache);
                closeOpenGates(level, colonyCache);
            }
        }
    }

    private static boolean hasCurfew(IColony colony) {
        var research = colony.getResearchManager();
        if (research == null) {
            return false;
        }
        ILocalResearchTree tree = research.getResearchTree();
        return tree != null && tree.isComplete(CURFEW_RESEARCH);
    }

    /**
     * Adds gate blocks from claimed chunks that have become loaded since the last scan. Unloaded
     * chunks stay unscanned; scanning never forces a chunk to load.
     */
    private static void discoverGates(ServerLevel level, IColony colony, ColonyCache cache) {
        Map<ChunkPos, IChunkClaimData> claims =
            IColonyManager.getInstance().getClaimData(level.dimension());
        if (claims == null || claims.isEmpty()) {
            return;
        }
        int minSection = level.getMinBuildHeight() >> 4;
        for (Map.Entry<ChunkPos, IChunkClaimData> entry : claims.entrySet()) {
            IChunkClaimData claim = entry.getValue();
            if (claim == null || claim.getOwningColony() != colony.getID()) {
                continue;
            }
            ChunkPos chunkPos = entry.getKey();
            long key = chunkPos.toLong();
            if (cache.scannedChunks.contains(key)
                || !level.hasChunk(chunkPos.x, chunkPos.z)) {
                continue;
            }
            LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
            LevelChunkSection[] sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection section = sections[i];
                if (section.hasOnlyAir()
                    || !section.maybeHas(state -> state.getBlock() instanceof AbstractBlockGate)) {
                    continue;
                }
                int baseY = (minSection + i) << 4;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (state.getBlock() instanceof AbstractBlockGate) {
                                cache.gates.add(new BlockPos(
                                    (chunkPos.x << 4) + x, baseY + y, (chunkPos.z << 4) + z));
                            }
                        }
                    }
                }
            }
            cache.scannedChunks.add(key);
        }
    }

    /**
     * Closes open gates. MineColonies' gate toggle changes all blocks of one gate together, so the
     * first open block closes the whole gate; the remaining cached blocks then see OPEN=false.
     */
    private static void closeOpenGates(ServerLevel level, ColonyCache cache) {
        Iterator<BlockPos> iterator = cache.gates.iterator();
        while (iterator.hasNext()) {
            BlockPos pos = iterator.next();
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AbstractBlockGate gate)) {
                iterator.remove();
                continue;
            }
            if (state.hasProperty(BlockStateProperties.OPEN)
                && state.getValue(BlockStateProperties.OPEN)) {
                gate.setOpen(null, level, state, pos, false);
            }
        }
    }

    /** Drops cached gate positions for the chunk containing {@code pos} so it will be rescanned. */
    public static void invalidate(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof ServerLevel level) || pos == null) {
            return;
        }
        LevelCache levelCache = CACHES.get(level.dimension());
        if (levelCache == null || levelCache.colonies.isEmpty()) {
            return;
        }
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        long key = new ChunkPos(chunkX, chunkZ).toLong();
        for (ColonyCache cache : levelCache.colonies.values()) {
            cache.scannedChunks.remove(key);
            cache.gates.removeIf(gatePos ->
                (gatePos.getX() >> 4) == chunkX && (gatePos.getZ() >> 4) == chunkZ);
        }
    }

    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getPlacedBlock().getBlock() instanceof AbstractBlockGate) {
            invalidate(event.getLevel(), event.getPos());
        }
    }

    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof AbstractBlockGate) {
            invalidate(event.getLevel(), event.getPos());
        }
    }

    public static void clear() {
        CACHES.clear();
        cachedServer = null;
    }
}
