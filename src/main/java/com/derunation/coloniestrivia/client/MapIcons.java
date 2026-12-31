package com.derunation.coloniestrivia.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.TriviaConfig;
import com.derunation.coloniestrivia.api.FieldCropIconContext;
import com.derunation.coloniestrivia.api.FieldCropIcons;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.derunation.coloniestrivia.mixin.TileEntityScarecrowAccessor;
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
import com.minecolonies.core.client.gui.WindowDecorationController;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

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
        if ((MapIconFilters.anyDecorationsEnabled() || BuildPlanner.isActive()
            || BuildPlanner.hasPendingDecorationUpgrades())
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
        List<com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage.DecorationData> decorations =
            RemoteBuildingData.decorations(colony.getDimension(), colony.getID());
        if (decorations.isEmpty()) {
            return;
        }
        ItemStack icon = new ItemStack(ModBlocks.blockDecorationPlaceholder.asItem());
        if (icon.isEmpty()) {
            return;
        }
        for (var decoration : decorations) {
            result.add(new MapIcon(
                colony.getDimension(), colony.getID(), decoration.pos(), null, null, icon.copy(), MapIcon.Kind.DECORATION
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
            ItemStack icon = FieldCropIcons.resolve(
                new FieldCropIconContext(
                    FieldCropIconContext.Kind.FARM, colony, field.getPosition(), List.of(field)
                )
            );
            if (icon.isEmpty()) {
                // Empty field: use the MineColonies Field block item as before.
                if (ModBlocks.blockScarecrow == null) {
                    continue;
                }
                icon = new ItemStack(ModBlocks.blockScarecrow.asItem());
            }
            if (icon.isEmpty()) {
                continue;
            }
            result.add(new MapIcon(colony.getDimension(), colony.getID(), field.getPosition(), null,
                field.getBuildingId(), icon, MapIcon.Kind.FARM_FIELD));
        }
    }

    private static void collectPlantationFields(IColonyView colony, List<MapIcon> result) {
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
            ItemStack icon = FieldCropIcons.resolve(
                new FieldCropIconContext(
                    FieldCropIconContext.Kind.PLANTATION, colony, entry.getKey(), entry.getValue()
                )
            );
            if (icon.isEmpty() && ModBlocks.blockPlantationField != null) {
                icon = new ItemStack(ModBlocks.blockPlantationField.asItem());
            }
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
            MapIcon hoveredMarker = HutPicker.hoveredMarker();
            // Decorations are drawn below fields and huts; fields stay below huts.
            for (MapIcon.Kind kind : new MapIcon.Kind[]{
                MapIcon.Kind.DECORATION, MapIcon.Kind.FARM_FIELD, MapIcon.Kind.PLANTATION_FIELD, MapIcon.Kind.HUT}) {
                for (Placed icon : placed) {
                    if (icon.marker().kind() != kind || !isVisible(icon, view)) {
                        continue;
                    }
                    if (hoveredMarker != null && sameMarker(icon.marker(), hoveredMarker)) {
                        continue; // drawn last with the hover frame and background
                    }
                    drawIcon(graphics, scale, icon);
                }
            }
            Placed highlighted = null;
            if (hoveredMarker != null) {
                for (Placed icon : placed) {
                    if (sameMarker(icon.marker(), hoveredMarker) && isVisible(icon, view)) {
                        highlighted = icon;
                        break;
                    }
                }
            }
            if (highlighted != null) {
                // Hover feedback belongs on the map icon. Flush/clear depth first so the translucent
                // background and bright frame are not occluded by previously drawn item icons.
                graphics.flush();
                RenderSystem.depthMask(true);
                RenderSystem.clearDepth(1.0D);
                RenderSystem.clear(256, Minecraft.ON_OSX);
                drawHighlightedIcon(graphics, scale, highlighted);
                graphics.flush();
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private static void drawIcon(GuiGraphics graphics, float scale, Placed icon) {
        ItemStack stack = icon.marker().icon();
        if (stack.isEmpty()) {
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(icon.x() - icon.half(), icon.y() - icon.half(), 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.renderItem(stack, 0, 0);
        TroopCompositionClient.renderMarker(graphics, icon.marker(), 0, 0);
        pose.popPose();
    }

    private static void drawHighlightedIcon(GuiGraphics graphics, float scale, Placed icon) {
        int left = (int)Math.floor(icon.x() - icon.half()) - 2;
        int top = (int)Math.floor(icon.y() - icon.half()) - 2;
        int right = (int)Math.ceil(icon.x() + icon.half()) + 2;
        int bottom = (int)Math.ceil(icon.y() + icon.half()) + 2;
        graphics.fill(left, top, right, bottom, HutPicker.HOVER_BACKGROUND);
        graphics.fill(left, top, right, top + 1, HutPicker.HOVER_BORDER);
        graphics.fill(left, bottom - 1, right, bottom, HutPicker.HOVER_BORDER);
        graphics.fill(left, top, left + 1, bottom, HutPicker.HOVER_BORDER);
        graphics.fill(right - 1, top, right, bottom, HutPicker.HOVER_BORDER);
        drawIcon(graphics, scale, icon);
    }

    /** Planner mode: eligible buildings on top of the darkened map, with blue selection frames. */
    public static void renderPlanner(GuiGraphics graphics, MapScreen screen, int mouseX, int mouseY) {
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
            for (Placed icon : placed) {
                if (isVisible(icon, view)) {
                    if (BuildPlanner.isInformationFilteringUnlocked()
                        && HiddenIcons.isHidden(icon.marker())
                        && MapIconFilters.effectiveIconMode(view.layer()) == MapIconFilters.IconMode.FULL
                        && !BuildPlanner.isSelected(icon.marker())) {
                        drawHiddenBackground(graphics, icon);
                    }
                    drawIcon(graphics, scale, icon);
                }
            }
            graphics.flush();
            RenderSystem.depthMask(true);
            RenderSystem.clearDepth(1.0D);
            RenderSystem.clear(256, Minecraft.ON_OSX);
            MapIcon hovered = BuildPlanner.hoveredMarker();
            if (hovered != null) {
                for (Placed icon : placed) {
                    if (isVisible(icon, view) && sameMarker(icon.marker(), hovered)) {
                        drawHighlightedIcon(graphics, scale, icon);
                        break;
                    }
                }
                graphics.flush();
                RenderSystem.depthMask(true);
                RenderSystem.clearDepth(1.0D);
                RenderSystem.clear(256, Minecraft.ON_OSX);
            }
            for (Placed icon : placed) {
                if (isVisible(icon, view) && BuildPlanner.isSelected(icon.marker())) {
                    drawPlannerSelectionFrame(graphics, icon, BuildPlanner.isFocused(icon.marker()));
                }
            }
            graphics.flush();
        } finally {
            graphics.disableScissor();
        }
    }

    private static void drawPlannerSelectionFrame(GuiGraphics graphics, Placed icon, boolean focused) {
        // The hover frame's outer edge is at floor/ceil(half) +/- 2 with a 1px gold border.
        // Keep the blue selection frame inside that gold border (gold size stays unchanged).
        int left = (int) Math.floor(icon.x() - icon.half()) - 1;
        int top = (int) Math.floor(icon.y() - icon.half()) - 1;
        int right = (int) Math.ceil(icon.x() + icon.half()) + 1;
        int bottom = (int) Math.ceil(icon.y() + icon.half()) + 1;
        int thickness = focused ? 2 : 1;
        int color = focused ? 0xFF8FE4FF : 0xFF2F9BFF;
        graphics.fill(left, top, right, top + thickness, color);
        graphics.fill(left, bottom - thickness, right, bottom, color);
        graphics.fill(left, top, left + thickness, bottom, color);
        graphics.fill(right - thickness, top, right, bottom, color);
    }

    /** In planner "Icons: Full" mode a hidden-but-shown marker gets a red translucent backdrop. */
    private static void drawHiddenBackground(GuiGraphics graphics, Placed icon) {
        int left = (int) Math.floor(icon.x() - icon.half()) - 2;
        int top = (int) Math.floor(icon.y() - icon.half()) - 2;
        int right = (int) Math.ceil(icon.x() + icon.half()) + 2;
        int bottom = (int) Math.ceil(icon.y() + icon.half()) + 2;
        graphics.fill(left, top, right, bottom, 0x66FF3B30);
    }

    /** Find a collected marker by kind/position (used for the selected builder's hut). */
    public static MapIcon findMarker(ResourceKey<Level> dimension, BlockPos pos, MapIcon.Kind kind) {
        for (MapIcon marker : icons) {
            if (marker.kind() == kind && marker.dimension().equals(dimension) && marker.pos().equals(pos)) {
                return marker;
            }
        }
        return null;
    }

    /** Screen-space centre of an icon in the current map view, or null without a view. */
    public static double[] screenPoint(MapScreen screen, MapIcon marker) {
        if (marker == null) {
            return null;
        }
        MapViewport.View view = screen.view();
        if (view == null) {
            return null;
        }
        Placed placed = place(view, marker, iconSize(view) / 2.0F);
        return new double[]{placed.x(), placed.y()};
    }

    /** Draw the selected builder's hut in green above the planner layer. */
    public static void renderBuilderHut(GuiGraphics graphics, MapScreen screen, MapIcon builderMarker) {
        renderBuilderHut(graphics, screen, builderMarker, 0xFF35D06A, 0x6633CC66);
    }

    /** Same highlight frame as the builder selection, with a custom border/glow colour. */
    public static void renderBuilderHut(
        GuiGraphics graphics, MapScreen screen, MapIcon builderMarker, int borderColor, int glowColor
    ) {
        if (builderMarker == null) {
            return;
        }
        MapViewport.View view = screen.view();
        if (view == null) {
            return;
        }
        Placed placed = place(view, builderMarker, iconSize(view) / 2.0F);
        float scale = iconSize(view) / ITEM_RENDER_SIZE;
        int clipTop = view.y() + TOP_BAR_HEIGHT;
        int clipBottom = view.y() + view.height() - BOTTOM_BAR_HEIGHT;
        if (clipBottom <= clipTop) {
            return;
        }
        int left = (int) Math.floor(placed.x() - placed.half()) - 3;
        int top = (int) Math.floor(placed.y() - placed.half()) - 3;
        int right = (int) Math.ceil(placed.x() + placed.half()) + 3;
        int bottom = (int) Math.ceil(placed.y() + placed.half()) + 3;
        graphics.enableScissor(view.x(), clipTop, view.x() + view.width(), clipBottom);
        try {
            graphics.fill(left, top, right, bottom, glowColor);
            int thickness = 2;
            graphics.fill(left, top, right, top + thickness, borderColor);
            graphics.fill(left, bottom - thickness, right, bottom, borderColor);
            graphics.fill(left, top, left + thickness, bottom, borderColor);
            graphics.fill(right - thickness, top, right, bottom, borderColor);
            drawIcon(graphics, scale, placed);
            graphics.flush();
            RenderSystem.depthMask(true);
            RenderSystem.clearDepth(1.0D);
            RenderSystem.clear(256, Minecraft.ON_OSX);
        } finally {
            graphics.disableScissor();
        }
    }

    /** Visible planner markers whose icon centres lie inside the dragged screen rectangle. */
    public static List<MapIcon> plannerBuildingsInRect(
        MapScreen screen, double x0, double y0, double x1, double y1
    ) {
        MapViewport.View view = screen.view();
        if (view == null) {
            return List.of();
        }
        List<MapIcon> result = new ArrayList<>();
        for (Placed icon : layout(view, screen.dimension())) {
            MapIcon marker = icon.marker();
            if (!BuildPlanner.isMarkerVisible(marker)) {
                continue;
            }
            if (icon.x() >= x0 && icon.x() <= x1 && icon.y() >= y0 && icon.y() <= y1) {
                result.add(marker);
            }
        }
        return List.copyOf(result);
    }

    private static boolean sameMarker(MapIcon first, MapIcon second) {
        return first != null && second != null
            && first.kind() == second.kind()
            && first.colonyId() == second.colonyId()
            && first.dimension().equals(second.dimension())
            && first.pos().equals(second.pos());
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
        if (!ResearchAccess.canUseMarker(marker)) {
            return true;
        }
        // Every map marker uses the same two-step mechanism: first open the picker, then open
        // the building/decoration/field GUI from the selected entry.
        HutPicker.open(screen, mouseX, mouseY, marker);
        return true;
    }

    /** Open the actual building/decoration/field GUI for a marker chosen from the picker or the map. */
    public static boolean select(MapIcon marker) {
        if (!ResearchAccess.canUseMarker(marker)) {
            return false;
        }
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
        if (!ResearchAccess.canUseMarker(marker)) {
            return false;
        }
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
                if (RemoteBuildingData.requestFarmField(marker)) {
                    return true; // opens remotely (or falls back) on response
                }
                return openFarmFieldFallback(marker);
            }
            case PLANTATION_FIELD -> {
                if (!minecraft.level.dimension().equals(marker.dimension())) {
                    return false;
                }
                if (minecraft.level.getBlockEntity(marker.pos()) instanceof AbstractTileEntityPlantationField field) {
                    new WindowPlantationField(field).openAsLayer();
                    return true;
                }
                if (RemoteBuildingData.requestPlantationField(marker)) {
                    return true; // opens remotely (or falls back to the owner building) on response
                }
                return openOwnerBuilding(marker);
            }
            case DECORATION -> {
                if (RemoteBuildingData.decoration(marker.dimension(), marker.pos()) == null) {
                    return false;
                }
                new WindowDecorationController(marker.pos()).openAsLayer();
                return true;
            }
        }
        return false;
    }

    /** Public fallback used by the remote plantation-field response handler. */
    public static boolean openOwnerBuilding(MapIcon marker) {
        if (marker == null || !ResearchAccess.canUseMarker(marker)) {
            return false;
        }
        if (marker.ownerBuildingPos() == null) {
            return false;
        }
        IBuildingView building = IColonyManager.getInstance().getBuildingView(marker.dimension(), marker.ownerBuildingPos());
        return building != null && openBuilding(building);
    }

    /**
     * Fallback for a far-away farm field when the metadata request fails: use the local FarmField
     * view's synced radii and a client-only placeholder (without a server biome), then fall back to
     * the owning building if that GUI cannot be constructed either.
     */
    public static boolean openFarmFieldFallback(MapIcon marker) {
        if (marker == null || !ResearchAccess.canUseMarker(marker)) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null
            && minecraft.level.dimension().equals(marker.dimension())
            && ModBlocks.blockScarecrow != null) {
            List<FarmField> farmFields = IconLookup.extensions(marker, FarmField.class);
            if (!farmFields.isEmpty()) {
                try {
                    FarmField view = farmFields.get(0);
                    TileEntityScarecrow placeholder = new TileEntityScarecrow(
                        marker.pos(), ModBlocks.blockScarecrow.defaultBlockState()
                    );
                    for (Direction direction : Direction.Plane.HORIZONTAL) {
                        placeholder.setFieldSize(direction, view.getRadius(direction));
                    }
                    placeholder.setLevel(minecraft.level);
                    IColonyView colonyView = IColonyManager.getInstance().getColonyView(
                        marker.colonyId(), marker.dimension()
                    );
                    if (colonyView != null) {
                        ((TileEntityScarecrowAccessor) placeholder).coloniestrivia$setCurrentColony(colonyView);
                    }
                    new WindowField(placeholder).openAsLayer();
                    return true;
                } catch (Throwable throwable) {
                    ColoniesTrivia.LOGGER.warn("Could not open fallback remote farm field GUI at {}", marker.pos(), throwable);
                }
            }
        }
        return openOwnerBuilding(marker);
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
        if (!BuildPlanner.isSandTableUnlocked()) {
            return List.of();
        }
        if (view.zoom() < TriviaConfig.minZoom()) {
            return List.of();
        }
        if (BuildPlanner.isActive()) {
            float half = iconSize(view) / 2.0F;
            List<Placed> plannerMarkers = new ArrayList<>();
            for (MapIcon marker : icons) {
                if (marker.dimension().location().toString().equals(dimension)
                    && BuildPlanner.isMarkerVisibleOnMap(marker)) {
                    if (marker.kind() == MapIcon.Kind.DECORATION
                        && !MapIconFilters.showDecorations(view.layer())) {
                        continue;
                    }
                    if (!MapIconFilters.isMarkerShownByIconMode(marker, view.layer())) {
                        continue;
                    }
                    plannerMarkers.add(place(view, marker, half));
                }
            }
            plannerMarkers.sort(Comparator
                .comparingInt((Placed placed) -> plannerKindOrder(placed.marker().kind()))
                .thenComparing(hutOrder()));
            return List.copyOf(plannerMarkers);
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

    private static int plannerKindOrder(MapIcon.Kind kind) {
        return switch (kind) {
            case DECORATION -> 0;
            case FARM_FIELD -> 1;
            case PLANTATION_FIELD -> 2;
            case HUT -> 3;
        };
    }

    /**
     * Huts listed by the picker for a click at (mouseX, mouseY): the clicked visible hut, huts
     * whose centre is within {@code radius} pixels of the pointer, and huts hidden because they
     * overlap the clicked hut. When the clicked hut is a main building, all of its descendants are
     * included regardless of distance. Only icons allowed by the current filters are considered.
     *
     * <p>The returned order is hierarchical: each main building is followed immediately by all of
     * its listed descendants. The group containing the clicked hut comes first; the clicked root
     * is placed above its children so the picker can indent every child row.</p>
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
        Map<BlockPos, MapIcon> allowedByPosition = new LinkedHashMap<>();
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
            allowedByPosition.put(marker.pos(), marker);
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
        Map<BlockPos, MapIcon> selected = new LinkedHashMap<>();
        for (Placed placed : allHuts) {
            boolean isClicked = sameHut(placed.marker(), clicked);
            double distance = Math.hypot(mouseX - placed.x(), mouseY - placed.y());
            boolean descendant = clicked.parentPos() == null
                && isDescendantOf(placed.marker(), clicked, parentByPosition);
            if (isClicked || descendant || distance <= radius || overlaps(placed, clickedPlaced, padding)) {
                selected.put(placed.marker().pos(), placed.marker());
            }
        }

        // Every listed child is shown under its main building, so include the whole ancestor chain
        // of each selected hut (even if the parent itself is outside the pointer radius).
        for (MapIcon marker : new ArrayList<>(selected.values())) {
            BlockPos parent = marker.parentPos();
            for (int depth = 0; parent != null && depth < 64; depth++) {
                MapIcon parentMarker = allowedByPosition.get(parent);
                if (parentMarker == null) {
                    break;
                }
                selected.putIfAbsent(parentMarker.pos(), parentMarker);
                parent = parentMarker.parentPos();
            }
        }

        Map<MapIcon, List<MapIcon>> groups = new LinkedHashMap<>();
        for (MapIcon marker : selected.values()) {
            MapIcon root = rootOf(marker, parentByPosition, allowedByPosition);
            groups.computeIfAbsent(root, key -> new ArrayList<>()).add(marker);
        }
        MapIcon clickedRoot = rootOf(clicked, parentByPosition, allowedByPosition);
        List<MapIcon> roots = new ArrayList<>(groups.keySet());
        roots.sort(Comparator
            .comparingInt((MapIcon root) -> sameHut(root, clickedRoot) ? 0 : 1)
            .thenComparingInt(root -> root.pos().getX())
            .thenComparingInt(root -> root.pos().getZ())
            .thenComparing(Comparator.comparingInt((MapIcon root) -> root.pos().getY()).reversed()));
        List<MapIcon> result = new ArrayList<>(selected.size());
        for (MapIcon root : roots) {
            result.add(root);
            List<MapIcon> children = new ArrayList<>(groups.get(root));
            children.removeIf(marker -> sameHut(marker, root));
            children.sort(Comparator
                .comparingInt((MapIcon marker) -> sameHut(marker, clicked) ? 0 : 1)
                .thenComparingInt(marker -> depthFromRoot(marker, root, parentByPosition))
                .thenComparingInt(marker -> marker.pos().getX())
                .thenComparingInt(marker -> marker.pos().getZ())
                .thenComparing(Comparator.comparingInt((MapIcon marker) -> marker.pos().getY()).reversed()));
            result.addAll(children);
        }
        return List.copyOf(result);
    }

    /** Decoration markers listed by the picker: clicked first, then decorations within radius. */
    public static List<MapIcon> decorationCandidatesNear(
        MapScreen screen, double mouseX, double mouseY, double radius, MapIcon clicked
    ) {
        MapViewport.View view = screen.view();
        if (view == null || view.zoom() < TriviaConfig.minZoom() || !MapIconFilters.showDecorations(view.layer())) {
            return List.of();
        }
        float half = iconSize(view) / 2.0F;
        String dimension = screen.dimension();
        List<Candidate> candidates = new ArrayList<>();
        for (MapIcon marker : icons) {
            if (marker.kind() != MapIcon.Kind.DECORATION
                || !marker.dimension().location().toString().equals(dimension)) {
                continue;
            }
            Placed placed = place(view, marker, half);
            boolean isClicked = sameMarker(marker, clicked);
            double distance = Math.hypot(mouseX - placed.x(), mouseY - placed.y());
            if (isClicked || distance <= radius) {
                candidates.add(new Candidate(marker, isClicked, distance));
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

    /** Farm/plantation-field markers listed by the picker: clicked first, then nearby fields. */
    public static List<MapIcon> fieldCandidatesNear(
        MapScreen screen, double mouseX, double mouseY, double radius, MapIcon clicked
    ) {
        MapViewport.View view = screen.view();
        if (view == null || view.zoom() < TriviaConfig.minZoom() || !MapIconFilters.showIcons(view.layer())) {
            return List.of();
        }
        float half = iconSize(view) / 2.0F;
        String dimension = screen.dimension();
        List<Candidate> candidates = new ArrayList<>();
        for (MapIcon marker : icons) {
            if ((marker.kind() != MapIcon.Kind.FARM_FIELD && marker.kind() != MapIcon.Kind.PLANTATION_FIELD)
                || !marker.dimension().location().toString().equals(dimension)) {
                continue;
            }
            Placed placed = place(view, marker, half);
            boolean isClicked = sameMarker(marker, clicked);
            double distance = Math.hypot(mouseX - placed.x(), mouseY - placed.y());
            if (isClicked || distance <= radius) {
                candidates.add(new Candidate(marker, isClicked, distance));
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

    private static MapIcon rootOf(
        MapIcon marker, Map<BlockPos, BlockPos> parentByPosition, Map<BlockPos, MapIcon> allowedByPosition
    ) {
        MapIcon current = marker;
        BlockPos parent = marker.parentPos();
        for (int depth = 0; parent != null && depth < 64; depth++) {
            MapIcon parentMarker = allowedByPosition.get(parent);
            if (parentMarker == null) {
                break;
            }
            current = parentMarker;
            parent = parentByPosition.get(parent);
        }
        return current;
    }

    private static int depthFromRoot(
        MapIcon marker, MapIcon root, Map<BlockPos, BlockPos> parentByPosition
    ) {
        BlockPos current = marker.pos();
        for (int depth = 0; depth < 64; depth++) {
            if (current.equals(root.pos())) {
                return depth;
            }
            BlockPos parent = parentByPosition.get(current);
            if (parent == null) {
                break;
            }
            current = parent;
        }
        return 64;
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
