package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Short-lived chunk tickets for a building the player explicitly opened from the map.
 * Nothing here runs for ordinary map icons: the client sends a ticket request only on click.
 */
public final class RemoteChunkLoader {
    private static final int TICKET_TIMEOUT_TICKS = 20 * 60 * 10; // ten minutes
    private static final int MAX_RADIUS = 3;
    private static final TicketType<ChunkPos> VISIT_TICKET = TicketType.create(
        "coloniestrivia:remote_visit", Comparator.comparingLong(ChunkPos::toLong), TICKET_TIMEOUT_TICKS
    );

    private RemoteChunkLoader() {
    }

    public static void loadAround(ServerLevel world, BlockPos pos, int radius) {
        if (world == null || pos == null) {
            return;
        }
        int clampedRadius = Math.max(0, Math.min(MAX_RADIUS, radius));
        ChunkPos center = new ChunkPos(pos);
        boolean loadedBefore = world.hasChunk(center.x, center.z);
        // The ticket keeps the small area loaded while the player works in the far GUI.
        world.getChunkSource().addRegionTicket(VISIT_TICKET, center, clampedRadius, center);
        // Also make the centre chunk available synchronously for the action being processed now.
        world.getChunk(center.x, center.z);
        if (!loadedBefore) {
            ColoniesTrivia.LOGGER.info(
                "PROBE [chunk] loaded centre chunk {},{} radius={} for {}",
                center.x, center.z, clampedRadius, pos
            );
        }
    }
}
