package com.derunation.coloniestrivia.client;

import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import dev.diorama.MapScreen;
import dev.diorama.Projection;
import dev.diorama.ServerRules;
import dev.diorama.Settings;
import dev.diorama.render.MapViewport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/**
 * Diorama's radar only knows entities the client currently has loaded. Citizens beyond the
 * server's entity-tracking / simulation range therefore disappear from the map even though the
 * colony view still knows them. Draw a small Diorama-style passive blip at each such citizen's
 * last known colony-view position so the citizen stays visible on the ordinary map.
 *
 * <p>These are last-known-position markers, not live client entities: they do not keep chunks,
 * entities or simulation running, and they are not clickable radar blips. The overlay follows the
 * existing citizen visibility toggle and is not drawn over the planner/stock dark map masks.</p>
 */
public final class FarCitizens {
    /** Diorama Radar.Kind.PASSIVE's colour, with a slight alpha so markers stay readable. */
    private static final int FILL = 0xE062D96B;
    private static final int OUTLINE = 0xB0000000;

    private FarCitizens() {
    }

    public static void render(GuiGraphics graphics, MapScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (BuildPlanner.isActive() || StockView.isActive()) {
            return;
        }
        if (!ServerRules.radarAllowed() || !Settings.get().radarOnMap || !Settings.get().radarPassive) {
            return; // Diorama's own radar is off, or passive mobs (citizens) are hidden.
        }
        MapViewport.View view = screen.view();
        if (view == null || view.width() <= 0 || view.height() <= 0) {
            return;
        }
        if (BuildPlanner.isSandTableUnlocked() && !MapIconFilters.showCitizens(view.layer())) {
            return;
        }

        graphics.enableScissor(view.x(), view.y(), view.x() + view.width(), view.y() + view.height());
        try {
            for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
                if (colony == null || colony.getCitizens() == null) {
                    continue;
                }
                for (ICitizenDataView citizen : colony.getCitizens().values()) {
                    if (citizen == null) {
                        continue;
                    }
                    Entity loaded = minecraft.level.getEntity(citizen.getEntityId());
                    if (loaded != null && !loaded.isRemoved()) {
                        continue; // Diorama already draws this citizen as a normal radar blip.
                    }
                    BlockPos pos = citizen.getPosition();
                    if (pos == null || pos.equals(BlockPos.ZERO)) {
                        continue;
                    }
                    double wx = pos.getX() + 0.5D;
                    double wy = pos.getY() + 0.1D;
                    double wz = pos.getZ() + 0.5D;
                    double u = Projection.u(wx, wz);
                    double v = Projection.v(wx, wy, wz);
                    float sx = view.screenX(u, v);
                    float sy = view.screenY(u, v);
                    if (sx < view.x() || sx > view.x() + view.width()
                        || sy < view.y() || sy > view.y() + view.height()) {
                        continue;
                    }
                    int size = Math.max(4, Math.min(9, Math.round((float) view.zoom() * 2.2F)));
                    int x = Math.round(sx - size / 2.0F);
                    int y = Math.round(sy - size / 2.0F);
                    graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, OUTLINE);
                    graphics.fill(x, y, x + size, y + size, FILL);
                }
            }
        } finally {
            graphics.disableScissor();
        }
    }
}
