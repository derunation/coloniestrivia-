package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.TriviaConfig;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.network.RemoteDecorationsRequestMessage;
import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.buildingextensions.registry.BuildingExtensionRegistries;
import com.minecolonies.api.colony.buildings.ModBuildings;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.tileentities.AbstractTileEntityPlantationField;
import com.minecolonies.api.util.MessageUtils;
import com.minecolonies.core.client.gui.WindowPlantationField;
import com.minecolonies.core.client.gui.containers.WindowField;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildingextensions.PlantationField;
import com.minecolonies.core.tileentities.TileEntityScarecrow;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.diorama.MapScreen;
import dev.diorama.Projection;
import dev.diorama.render.MapViewport;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * Collects MineColonies map icons and draws/clicks them on Diorama's full map.
 */
public final class MapIcons {
    private static final int REFRESH_TICKS = 20;
    private static final int DECORATION_REFRESH_TICKS = 100;
    private static final float ITEM_RENDER_SIZE = 16.0F;
    private static final double FULL_ICON_ZOOM = 2.0D;
    private static final int TOP_BAR_HEIGHT = 16;
    private static final int BOTTOM_BAR_HEIGHT = 14;
    private static List<MapIcon> icons = List.of();
    private static long lastDecorationRequestTick = Long.MIN_VALUE / 2;
    private static boolean decorationsRefreshRequested;

    private MapIcons() {
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            icons = List.of();
            decorationsRefreshRequested = true;
            return;
        }
        long gameTime = minecraft.level.getGameTime();
        if (MapIconFilters.anyDecorationsEnabled()
            && (gameTime - lastDecorationRequestTick >= DECORATION_REFRESH_TICKS
                || decorationsRefreshRequested)) {
            decorationsRefreshRequested = false;
            lastDecorationRequestTick = gameTime;
            requestDecorations(minecraft);
        }
        if (gameTime % REFRESH_TICKS != 0L) {
            return;
        }
        try {
            icons = collect(minecraft);
        } catch (RuntimeException | LinkageError exception) {
            ColoniesTrivia.LOGGER.warn("Could not refresh Colonies Trivia's map icons", exception);
            icons = List.of();
        }
    }

    private static List<MapIcon> collect(Minecraft minecraft) {
        List<MapIcon> result = new ArrayList<>();
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getClientBuildingManager() == null) {
                continue;
            }
            collectBuildings(colony, result);
            collectFarmFields(colony, result);
            collectPlantationFields(colony, result);
            collectDecorations(colony, result);
        }
        return List.copyOf(result);
    }

    public static void requestDecorationsRefresh() {
        decorationsRefreshRequested = true;
    }

    private static void requestDecorations(Minecraft minecraft) {
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            try {
                new RemoteDecorationsRequestMessage(colony.getID()).sendToServer();
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.warn(
                    "Could not request decoration positions for colony {}", colony.getID(), exception
                );
            }
        }
    }

    private static void collectDecorations(IColonyView colony, List<MapIcon> result) {
        if (ModBlocks.blockDecorationPlaceholder == null) {
            return;
        }
        List<BlockPos> positions = RemoteBuildingData.decorations(colony.getDimension(), colony.getID());
        if (positions.isEmpty()) {
            return;
        }
        ItemStack icon = new ItemStack(ModBlocks.blockDecorationPlaceholder.asItem());
        if (icon.isEmpty()) {
            return;
        }
        for (BlockPos pos : positions) {
            result.add(new MapIcon(
                colony.getDimension(), colony.getID(), pos, null, null, icon.copy(), MapIcon.Kind.DECORATION
            ));
        }
    }

    private static void collectBuildings(IColonyView colony, List<MapIcon> result) {
        for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
            BuildingEntry type = building.getBuildingType();
            if (type == null || type.getBuildingBlock() == null) {
                continue;
            }
            if (type == ModBuildings.postBox.get() || type == ModBuildings.stash.get()) {
                continue;
            }
            ItemStack icon = new ItemStack(type.getBuildingBlock().asItem());
            if (icon.isEmpty()) {
                continue;
            }
            BlockPos pos = building.getID();
            BlockPos parent = building.getParent();
            if (parent == null || parent.equals(BlockPos.ZERO) || parent.equals(pos)) {
                parent = null;
            }
            result.add(new MapIcon(colony.getDimension(), colony.getID(), pos, parent, null, icon, MapIcon.Kind.HUT));
        }
    }

    private static void collectFarmFields(IColonyView colony, List<MapIcon> result) {
        for (IBuildingExtension extension : colony.getClientBuildingManager().getBuildingExtensions(
            candidate -> candidate instanceof FarmField
                && candidate.getBuildingExtensionType().equals(BuildingExtensionRegistries.farmField.get()))) {
            if (!(extension instanceof FarmField field)) {
                continue;
            }
            // The field's "hut icon" is the MineColonies Field item (the scarecrow block item).
            if (ModBlocks.blockScarecrow == null) {
                continue;
            }
            ItemStack icon = new ItemStack(ModBlocks.blockScarecrow.asItem());
            if (icon.isEmpty()) {
                continue;
            }
            result.add(new MapIcon(colony.getDimension(), colony.getID(), field.getPosition(), null,
                field.getBuildingId(), icon, MapIcon.Kind.FARM_FIELD));
        }
    }

    private static void collectPlantationFields(IColonyView colony, List<MapIcon> result) {
        if (ModBlocks.blockPlantationField == null) {
            return;
        }
        Map<BlockPos, List<PlantationField>> byPosition = new LinkedHashMap<>();
        for (IBuildingExtension extension : colony.getClientBuildingManager().getBuildingExtensions(
            candidate -> candidate instanceof PlantationField)) {
            if (!(extension instanceof PlantationField field)) {
                continue;
            }
            // A plantation building publishes field-type descriptors at the building's own position.
            // They are not placed field blocks and must not draw a second icon on the hut.
            if (colony.getClientBuildingManager().getBuilding(field.getPosition()) != null) {
                continue;
            }
            byPosition.computeIfAbsent(field.getPosition(), key -> new ArrayList<>()).add(field);
        }
        for (Map.Entry<BlockPos, List<PlantationField>> entry : byPosition.entrySet()) {
            ItemStack icon = new ItemStack(ModBlocks.blockPlantationField.asItem());
            if (icon.isEmpty()) {
                continue;
            }
            BlockPos owner = entry.getValue().stream()
                .map(PlantationField::getBuildingId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
            result.add(new MapIcon(colony.getDimension(), colony.getID(), entry.getKey(), null,
                owner, icon, MapIcon.Kind.PLANTATION_FIELD));
        }
    }

    public static void render(GuiGraphics graphics, MapScreen screen) {
        MapViewport.View view = screen.view();
        if (view == null) {
            return;
        }
        List<Placed> placed = layout(view, screen.dimension());
        if (placed.isEmpty()) {
            return;
        }
        float scale = iconSize(view) / ITEM_RENDER_SIZE;
        int clipTop = view.y() + TOP_BAR_HEIGHT;
        int clipBottom = view.y() + view.height() - BOTTOM_BAR_HEIGHT;
        if (clipBottom <= clipTop) {
            return;
        }
        graphics.enableScissor(view.x(), clipTop, view.x() + view.width(), clipBottom);
        try {
            // Decorations are drawn below fields and huts; fields stay below huts.
            for (MapIcon.Kind kind : new MapIcon.Kind[]{
                MapIcon.Kind.DECORATION, MapIcon.Kind.FARM_FIELD, MapIcon.Kind.PLANTATION_FIELD, MapIcon.Kind.HUT}) {
                for (Placed icon : placed) {
                    if (icon.marker().kind() != kind || !isVisible(icon, view)) {
                        continue;
                    }
                    ItemStack stack = icon.marker().icon();
                    if (stack.isEmpty()) {
                        continue;
                    }
                    PoseStack pose = graphics.pose();
                    pose.pushPose();
                    pose.translate(icon.x() - icon.half(), icon.y() - icon.half(), 0.0F);
                    pose.scale(scale, scale, 1.0F);
                    graphics.renderItem(stack, 0, 0);
                    pose.popPose();
                }
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private static boolean isVisible(Placed icon, MapViewport.View view) {
        return icon.x() + icon.half() > view.x()
            && icon.x() - icon.half() < view.x() + view.width()
            && icon.y() + icon.half() > view.y()
            && icon.y() - icon.half() < view.y() + view.height();
    }

    public static boolean click(MapScreen screen, MapViewport.View view, double mouseX, double mouseY) {
        MapIcon marker = iconAt(screen, view, mouseX, mouseY);
        if (marker == null) {
            return false;
        }
        if (marker.kind() == MapIcon.Kind.HUT) {
            // A first click only opens the hut picker; its entries are the second click that opens
            // the building GUI. Fields keep their direct-click behavior.
            HutPicker.open(screen, mouseX, mouseY, marker);
            return true;
        }
        return select(marker);
    }

    /** Open the actual building/field GUI for a marker chosen from the picker or the map. */
    public static boolean select(MapIcon marker) {
        RemoteBuildingData.requestChunkLoad(marker);
        return open(marker);
    }

    /**
     * Returns the visible icon under the cursor, or null when the cursor is not over a visible icon.
     * Also used by the tooltip integration, so tooltips obey the same visibility and hit rules.
     */
    public static MapIcon iconAt(MapScreen screen, int mouseX, int mouseY) {
        MapViewport.View view = screen.view();
        return view == null ? null : iconAt(screen, view, mouseX, mouseY);
    }

    private static MapIcon iconAt(MapScreen screen, MapViewport.View view, double mouseX, double mouseY) {
        if (MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            return null;
        }
        if (mouseY < view.y() + TOP_BAR_HEIGHT || mouseY > view.y() + view.height() - BOTTOM_BAR_HEIGHT) {
            return null;
        }
        List<Placed> placed = layout(view, screen.dimension());
        Placed hit = null;
        double bestDistance = Double.MAX_VALUE;
        for (Placed icon : placed) {
            if (icon.marker().kind() == MapIcon.Kind.DECORATION) {
                continue; // decoration controllers are display-only map markers
            }
            if (mouseX < icon.x() - icon.half() || mouseX > icon.x() + icon.half()
                || mouseY < icon.y() - icon.half() || mouseY > icon.y() + icon.half()) {
                continue;
            }
            double dx = mouseX - icon.x();
            double dy = mouseY - icon.y();
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                hit = icon;
            }
        }
        return hit == null ? null : hit.marker();
    }

    private static boolean open(MapIcon marker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        switch (marker.kind()) {
            case HUT -> {
                IBuildingView building = IColonyManager.getInstance().getBuildingView(marker.dimension(), marker.pos());
                return building != null && openBuilding(building);
            }
            case FARM_FIELD -> {
                if (!minecraft.level.dimension().equals(marker.dimension())) {
                    return false;
                }
                if (minecraft.level.getBlockEntity(marker.pos()) instanceof TileEntityScarecrow scarecrow) {
                    new WindowField(scarecrow).openAsLayer();
                    return true;
                }
                return openOwnerBuilding(marker);
            }
            case PLANTATION_FIELD -> {
                if (!minecraft.level.dimension().equals(marker.dimension())) {
                    return false;
                }
                if (minecraft.level.getBlockEntity(marker.pos()) instanceof AbstractTileEntityPlantationField field) {
                    new WindowPlantationField(field).openAsLayer();
                    return true;
                }
                return openOwnerBuilding(marker);
            }
            case DECORATION -> {
                return false;
            }
        }
        return false;
    }

    private static boolean openOwnerBuilding(MapIcon marker) {
        if (marker.ownerBuildingPos() == null) {
            return false;
        }
        IBuildingView building = IColonyManager.getInstance().getBuildingView(marker.dimension(), marker.ownerBuildingPos());
        return building != null && openBuilding(building);
    }

    private static boolean openBuilding(IBuildingView building) {
        Minecraft minecraft = Minecraft.getInstance();
        if (building.getColony() == null) {
            return false;
        }
        if (!building.getColony().getPermissions().hasPermission(minecraft.player, Action.ACCESS_HUTS)) {
            MessageUtils.format("com.minecolonies.coremod.permission.no").sendTo(minecraft.player);
            return true;
        }
        BOWindow window = building.getWindow();
        if (window == null) {
            return false;
        }
        // Keep the Diorama MapScreen below the MineColonies GUI as a NeoForge GUI layer.
        window.openAsLayer();
        return true;
    }

    private static List<Placed> layout(MapViewport.View view, String dimension) {
        if (view.zoom() < TriviaConfig.minZoom()) {
            return List.of();
        }
        boolean hutsVisible = MapIconFilters.showIcons(view.layer());
        float half = iconSize(view) / 2.0F;
        List<Placed> decorations = new ArrayList<>();
        List<Placed> fields = new ArrayList<>();
        List<Placed> huts = new ArrayList<>();
        for (MapIcon marker : icons) {
            if (!marker.dimension().location().toString().equals(dimension)) {
                continue;
            }
            Placed placed = place(view, marker, half);
            if (marker.kind() == MapIcon.Kind.DECORATION) {
                if (MapIconFilters.showDecorations(view.layer())) {
                    decorations.add(placed);
                }
            } else if (!hutsVisible) {
                continue;
            } else if (marker.kind() != MapIcon.Kind.HUT) {
                fields.add(placed);
            } else {
                if (marker.parentPos() != null && !MapIconFilters.showChildren(view.layer())) {
                    continue;
                }
                huts.add(placed);
            }
        }

        // Huts at the same X/Z but different heights (for example a laboratory above a house, or
        // a gatehouse next to a guard tower) project to nearby screen points. Apply one rule to
        // every hut, not only children/siblings, and keep a single representative for each cluster.
        huts.sort(hutOrder());
        List<Placed> acceptedHuts = new ArrayList<>();
        if (TriviaConfig.suppressOverlap()) {
            float padding = TriviaConfig.overlapPadding();
            for (Placed hut : huts) {
                boolean overlap = false;
                for (Placed accepted : acceptedHuts) {
                    if (overlaps(hut, accepted, padding)) {
                        overlap = true;
                        break;
                    }
                }
                if (!overlap) {
                    acceptedHuts.add(hut);
                }
            }
        } else {
            acceptedHuts.addAll(huts);
        }
        // Hovering a picker row temporarily reveals that hut on the map even when the overlap
        // rule hid it. It is appended last so it is drawn above the other huts until hover ends.
        MapIcon preview = HutPicker.hoveredMarker();
        if (hutsVisible && preview != null && preview.kind() == MapIcon.Kind.HUT
            && preview.dimension().location().toString().equals(dimension)
            && (preview.parentPos() == null || MapIconFilters.showChildren(view.layer()))) {
            boolean alreadyVisible = false;
            for (Placed accepted : acceptedHuts) {
                if (sameHut(accepted.marker(), preview)) {
                    alreadyVisible = true;
                    break;
                }
            }
            if (!alreadyVisible) {
                acceptedHuts.add(place(view, preview, half));
            }
        }

        List<Placed> visible = new ArrayList<>(decorations.size() + fields.size() + acceptedHuts.size());
        visible.addAll(decorations);
        visible.addAll(fields);
        visible.addAll(acceptedHuts);
        return List.copyOf(visible);
    }

    private static Comparator<Placed> hutOrder() {
        return Comparator
            .comparingInt((Placed placed) -> placed.marker().parentPos() == null ? 0 : 1)
            .thenComparingInt(placed -> placed.marker().pos().getX())
            .thenComparingInt(placed -> placed.marker().pos().getZ())
            .thenComparing(Comparator.comparingInt(
                (Placed placed) -> placed.marker().pos().getY()
            ).reversed());
    }

    /**
     * Huts listed by the picker for a click at (mouseX, mouseY): the clicked visible hut, huts
     * whose centre is within {@code radius} pixels of the pointer, and huts hidden because they
     * overlap the clicked hut. When the clicked hut is a main building, all of its descendants are
     * included regardless of distance. Only icons allowed by the current filters are considered.
     */
    public static List<MapIcon> hutCandidatesNear(
        MapScreen screen, double mouseX, double mouseY, double radius, MapIcon clicked
    ) {
        MapViewport.View view = screen.view();
        if (view == null || view.zoom() < TriviaConfig.minZoom() || !MapIconFilters.showIcons(view.layer())) {
            return List.of();
        }
        float half = iconSize(view) / 2.0F;
        String dimension = screen.dimension();
        List<Placed> allHuts = new ArrayList<>();
        Map<BlockPos, BlockPos> parentByPosition = new HashMap<>();
        Placed clickedPlaced = null;
        for (MapIcon marker : icons) {
            if (marker.kind() != MapIcon.Kind.HUT || !marker.dimension().location().toString().equals(dimension)) {
                continue;
            }
            if (marker.parentPos() != null && !MapIconFilters.showChildren(view.layer())) {
                continue;
            }
            Placed placed = place(view, marker, half);
            allHuts.add(placed);
            if (marker.parentPos() != null) {
                parentByPosition.put(marker.pos(), marker.parentPos());
            }
            if (sameHut(marker, clicked)) {
                clickedPlaced = placed;
            }
        }
        if (clickedPlaced == null) {
            return List.of();
        }
        float padding = TriviaConfig.overlapPadding();
        List<Candidate> candidates = new ArrayList<>();
        for (Placed placed : allHuts) {
            boolean isClicked = sameHut(placed.marker(), clicked);
            double distance = Math.hypot(mouseX - placed.x(), mouseY - placed.y());
            boolean descendant = clicked.parentPos() == null
                && isDescendantOf(placed.marker(), clicked, parentByPosition);
            if (isClicked || descendant || distance <= radius || overlaps(placed, clickedPlaced, padding)) {
                candidates.add(new Candidate(placed.marker(), isClicked, distance));
            }
        }
        candidates.sort(Comparator
            .comparingInt((Candidate candidate) -> candidate.clicked() ? 0 : 1)
            .thenComparingDouble(Candidate::distance)
            .thenComparingInt(candidate -> candidate.marker().pos().getX())
            .thenComparingInt(candidate -> candidate.marker().pos().getZ())
            .thenComparing(Comparator.comparingInt(
                (Candidate candidate) -> candidate.marker().pos().getY()
            ).reversed()));
        List<MapIcon> result = new ArrayList<>(candidates.size());
        for (Candidate candidate : candidates) {
            result.add(candidate.marker());
        }
        return List.copyOf(result);
    }

    private static boolean isDescendantOf(
        MapIcon candidate, MapIcon root, Map<BlockPos, BlockPos> parentByPosition
    ) {
        BlockPos parent = candidate.parentPos();
        for (int depth = 0; parent != null && depth < 64; depth++) {
            if (parent.equals(root.pos())) {
                return true;
            }
            parent = parentByPosition.get(parent);
        }
        return false;
    }

    private static boolean sameHut(MapIcon first, MapIcon second) {
        return first != null && second != null
            && first.kind() == MapIcon.Kind.HUT && second.kind() == MapIcon.Kind.HUT
            && first.colonyId() == second.colonyId()
            && first.dimension().equals(second.dimension())
            && first.pos().equals(second.pos());
    }

    private static float iconSize(MapViewport.View view) {
        // Diorama zoom is pixels per block. Icons grow with the map between 0.5 and 2.0,
        // then stay at the configured maximum size (the previous fixed size) at 2.0 and above.
        double scale = Math.min(1.0D, Math.max(0.0D, view.zoom() / FULL_ICON_ZOOM));
        return Math.max(1.0F, (float)(TriviaConfig.iconSize() * scale));
    }

    private static Placed place(MapViewport.View view, MapIcon marker, float half) {
        double x = marker.pos().getX() + 0.5D;
        double y = marker.pos().getY() + 0.5D;
        double z = marker.pos().getZ() + 0.5D;
        double u = Projection.u(x, z);
        double v = Projection.v(x, y, z);
        return new Placed(marker, view.screenX(u, v), view.screenY(u, v), half);
    }

    private static boolean overlaps(Placed first, Placed second, float padding) {
        float reach = first.half() + second.half() + padding;
        return Math.abs(first.x() - second.x()) < reach
            && Math.abs(first.y() - second.y()) < reach;
    }

    private record Placed(MapIcon marker, float x, float y, float half) {
    }

    private record Candidate(MapIcon marker, boolean clicked, double distance) {
    }
}
