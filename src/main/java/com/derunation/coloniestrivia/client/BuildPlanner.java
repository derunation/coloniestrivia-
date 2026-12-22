package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.tooltip.DecorationTooltip;
import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.derunation.coloniestrivia.client.tooltip.MapTooltips;
import com.derunation.coloniestrivia.mixin.MapScreenAccessor;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.jobs.IJobView;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.workorders.IWorkOrderView;
import com.minecolonies.api.util.Utils;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * The map's 建造 / 部署 planner overlay.
 *
 * <p>Both modes dim the map, intercept its mouse events and allow rectangle selection of huts.
 * 建造 additionally has 升级 / 维修 pages filtering the visible map icons to buildings which can
 * currently receive that action. 部署 is deliberately only the same selection shell for now; its
 * deploy business logic is not implemented yet.</p>
 */
public final class BuildPlanner {
    public enum Mode {
        BUILD,
        DEPLOY
    }

    public enum Page {
        UPGRADE,
        REPAIR
    }

    private static final int PADDING = 5;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 5;
    private static final int ROW_HEIGHT = 20;
    private static final int MAX_VISIBLE_ROWS = 8;
    private static final int MIN_PANEL_WIDTH = 132;
    private static final int MAX_PANEL_WIDTH = 232;
    private static final int PANEL_TOP = 44;
    private static final int TAB_HEIGHT = 16;
    private static final int TAB_GAP = 3;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 3;
    private static final int DELETE_SIZE = 12;
    private static final int BACKGROUND = 0xF0181825;
    private static final int BORDER = 0xFFB2B2D0;
    private static final int TAB_BACKGROUND = 0xFF303044;
    private static final int TAB_SELECTED = 0xFF3E3E86;
    private static final int TAB_BORDER = 0xFF55556E;
    private static final int TEXT = 0xFFE0E0E0;
    private static final int TEXT_HOVER = 0xFFFFFFFF;
    private static final int HINT = 0xFF9090A8;
    private static final int DELETE_BACKGROUND = 0xFF7A2020;
    private static final int SELECTED_BLUE = 0xFF2F9BFF;
    private static final int FOCUSED_BLUE = 0xFF8FE4FF;

    private static Mode mode;
    private static Page page = Page.UPGRADE;
    private static MapScreen owner;
    private static final Map<MarkerKey, MapIcon> selected = new LinkedHashMap<>();
    private static MarkerKey focused;
    private static int scrollOffset;
    private static boolean draggingScrollbar;
    private static boolean draggingSelection;
    private static boolean capturedPress;
    private static double dragStartX;
    private static double dragStartY;
    private static double dragCurrentX;
    private static double dragCurrentY;
    private static int hoveredRow = -1;
    private static boolean hoveredDelete;
    private static MapIcon hoveredMarker;
    private static final WeakHashMap<MapScreen, PlannerButtons> BUTTONS = new WeakHashMap<>();
    private static final Map<DecorationKey, Boolean> DECORATION_ELIGIBLE = new ConcurrentHashMap<>();
    private static final Set<DecorationKey> DECORATION_ELIGIBLE_PENDING = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> GUARD_JOBS = Set.of(
        ModJobs.ARCHER_ID, ModJobs.KNIGHT_ID, ModJobs.MARKSMAN_ID, ModJobs.HUSCARL_ID,
        ModJobs.CAVALRY_ID, ModJobs.DRUID_ID, ModJobs.ARCHER_TRAINING_ID, ModJobs.KNIGHT_TRAINING_ID
    );

    private BuildPlanner() {
    }

    private record MarkerKey(MapIcon.Kind kind, BlockPos pos) {
    }

    private record DecorationKey(
        ResourceKey<Level> dimension, BlockPos pos, String packName, String blueprintPath
    ) {
    }

    private static MarkerKey keyOf(MapIcon marker) {
        return new MarkerKey(marker.kind(), marker.pos());
    }

    private static final class PlannerButtons {
        private final WeakReference<MapScreen> screen;
        private final Button build;
        private final Button deploy;

        private PlannerButtons(MapScreen screen) {
            this.screen = new WeakReference<>(screen);
            this.build = Button.builder(Component.translatable("coloniestrivia.map.build"), button -> {
            }).size(32, 16).build();
            this.deploy = Button.builder(Component.translatable("coloniestrivia.map.deploy"), button -> {
            }).size(32, 16).build();
        }
    }

    private record MenuLayout(
        int x, int y, int width, int height,
        int tabsHeight, int rowsTop, int visibleRows, int maxRows,
        int scrollbarSpace, int contentRight, int trackX, int trackHeight
    ) {
    }

    private static PlannerButtons buttons(MapScreen screen) {
        return BUTTONS.computeIfAbsent(screen, PlannerButtons::new);
    }

    private static void layoutButtons(MapScreen screen, PlannerButtons buttons) {
        MapScreenAccessor accessor = (MapScreenAccessor) (Object) screen;
        int tabs = accessor.coloniestrivia$tabs();
        int[] tabX = accessor.coloniestrivia$tabX();
        int[] tabWidth = accessor.coloniestrivia$tabWidth();
        int buildX = tabWidth.length > 0 && tabWidth[0] > 0 ? tabX[0] : 2;
        int buildWidth = tabWidth.length > 0 && tabWidth[0] > 0 ? tabWidth[0] : 34;
        int deployX = tabs >= 2 && tabWidth.length > 1 && tabWidth[1] > 0
            ? tabX[1]
            : buildX + buildWidth;
        int deployWidth = tabs >= 2 && tabWidth.length > 1 && tabWidth[1] > 0
            ? tabWidth[1]
            : buildWidth;
        buttons.build.setPosition(buildX, 20);
        buttons.build.setWidth(buildWidth);
        buttons.deploy.setPosition(deployX, 20);
        buttons.deploy.setWidth(deployWidth);
        buttons.build.setHeight(16);
        buttons.deploy.setHeight(16);
    }

    private static boolean overButtons(MapScreen screen, double mouseX, double mouseY) {
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        return buttons.build.isMouseOver(mouseX, mouseY) || buttons.deploy.isMouseOver(mouseX, mouseY);
    }

    /** Whether any planner UI (the two buttons or the right-hand panel) is under the pointer. */
    public static boolean overPlannerUi(MapScreen screen, int mouseX, int mouseY) {
        if (overButtons(screen, mouseX, mouseY)) {
            return true;
        }
        if (!isActive() || owner != screen) {
            return false;
        }
        pruneSelection();
        MenuLayout layout = menuLayout(screen, currentEntries());
        return inside(layout, mouseX, mouseY);
    }

    public static boolean isActive() {
        return mode != null && owner != null;
    }

    public static MapIcon hoveredMarker() {
        return hoveredMarker;
    }

    public static boolean isSelected(MapIcon marker) {
        return marker != null && selected.containsKey(keyOf(marker));
    }

    public static boolean isFocused(MapIcon marker) {
        return marker != null && focused != null && focused.equals(keyOf(marker));
    }

    /**
     * Current map visibility filter. 建造 only exposes buildings which can receive the current
     * action; 部署 (placeholder) exposes every colony hut and does not yet add another filter.
     */
    public static boolean isMarkerVisible(MapIcon marker) {
        if (mode == null || marker == null) {
            return false;
        }
        if (mode == Mode.DEPLOY) {
            return marker.kind() == MapIcon.Kind.HUT && isGuardStaffed(IconLookup.building(marker));
        }
        IColonyView colony = IconLookup.colony(marker);
        if (colony == null) {
            return false;
        }
        return switch (marker.kind()) {
            case HUT -> {
                IBuildingView building = IconLookup.building(marker);
                yield page == Page.UPGRADE
                    ? canUpgrade(building)
                    : canRepair(building) && RemoteBuildingData.repairNeeded(marker.dimension(), marker.pos());
            }
            // Ordinary farm fields have no upgrade or repair action in WindowField.
            case FARM_FIELD -> false;
            // Plantation fields have a native Repair button (and no level/upgrade action).
            case PLANTATION_FIELD -> page == Page.REPAIR && !hasWorkOrderAt(colony, marker.pos());
            case DECORATION -> decorationEligible(marker, colony);
        };
    }

    private static boolean isGuardStaffed(IBuildingView building) {
        if (building == null || building.getColony() == null) {
            return false;
        }
        IColonyView colony = building.getColony();
        for (int citizenId : building.getAllAssignedCitizens()) {
            ICitizenDataView citizen = colony.getCitizen(citizenId);
            if (citizen == null) {
                continue;
            }
            IJobView job = citizen.getJobView();
            if (job != null && job.getEntry() != null && GUARD_JOBS.contains(job.getEntry().getKey())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasWorkOrderAt(IColonyView colony, BlockPos pos) {
        for (IWorkOrderView order : colony.getWorkOrders()) {
            if (order != null && pos.equals(order.getLocation())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Decorations are eligible for the native 建造 (next-level blueprint has a decoration
     * placeholder primary block) or 维修 (current blueprint has one) button; an active work order
     * at the controller hides both native buttons. Blueprint probing is async because it reads
     * client structure-pack files, and the result is cached per pack/path.
     */
    private static boolean decorationEligible(MapIcon marker, IColonyView colony) {
        RemoteDecorationsResponseMessage.DecorationData data =
            RemoteBuildingData.decoration(marker.dimension(), marker.pos());
        if (data == null || hasWorkOrderAt(colony, marker.pos())) {
            return false;
        }
        String path = data.blueprintPath();
        if (path == null || path.isEmpty()) {
            return false;
        }
        if (page == Page.UPGRADE) {
            int level = Utils.getBlueprintLevel(path);
            if (level < 0) {
                return false;
            }
            path = path.replace(level + ".blueprint", (level + 1) + ".blueprint");
            if (path.equals(data.blueprintPath())) {
                return false;
            }
        }
        DecorationKey key = new DecorationKey(
            marker.dimension(), marker.pos(), data.packName() == null ? "" : data.packName(), path
        );
        Boolean cached = DECORATION_ELIGIBLE.get(key);
        if (cached != null) {
            return cached;
        }
        if (DECORATION_ELIGIBLE_PENDING.add(key)) {
            loadDecorationEligibility(key);
        }
        return false;
    }

    private static void loadDecorationEligibility(DecorationKey key) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) {
                DECORATION_ELIGIBLE_PENDING.remove(key);
                return;
            }
            String cleanedPack = key.packName().replace(minecraft.player.getUUID().toString(), "");
            var meta = StructurePacks.getStructurePack(cleanedPack);
            if (meta == null) {
                DECORATION_ELIGIBLE.put(key, false);
                DECORATION_ELIGIBLE_PENDING.remove(key);
                return;
            }
            var future = StructurePacks.getBlueprintFuture(
                cleanedPack, meta.getPath().resolve(key.blueprintPath()), minecraft.level.registryAccess()
            );
            future.whenComplete((blueprint, error) -> {
                boolean eligible = false;
                try {
                    if (error == null && blueprint != null) {
                        var state = blueprint.getBlockState(blueprint.getPrimaryBlockOffset());
                        eligible = state != null && state.getBlock() == ModBlocks.blockDecorationPlaceholder;
                    }
                } catch (Throwable ignored) {
                    eligible = false;
                }
                DECORATION_ELIGIBLE.put(key, eligible);
                DECORATION_ELIGIBLE_PENDING.remove(key);
            });
        } catch (Throwable throwable) {
            DECORATION_ELIGIBLE.put(key, false);
            DECORATION_ELIGIBLE_PENDING.remove(key);
        }
    }

    private static boolean canUpgrade(IBuildingView building) {
        if (building == null || building.hasWorkOrder() || building.isDeconstructed()
            || building.getBuildingLevel() >= building.getBuildingMaxLevel()) {
            return false;
        }
        IBuildingView parent = null;
        if (building.getParent() != null && building.getColony() != null
            && building.getColony().getClientBuildingManager() != null) {
            parent = building.getColony().getClientBuildingManager().getBuilding(building.getParent());
        }
        // Matches WindowBuildBuilding#canBeUpgraded (including the parent-level rule), but
        // excludes a building which is already busy with a work order.
        return parent == null
            || building.getBuildingLevel() < parent.getBuildingLevel()
            || parent.getBuildingLevel() >= parent.getBuildingMaxLevel();
    }

    private static boolean canRepair(IBuildingView building) {
        // WindowBuildBuilding only hides Repair for level 0. A building with an active work order
        // cannot receive a repair order; deconstructed buildings are not standing repair targets.
        return building != null && building.getBuildingLevel() > 0
            && !building.hasWorkOrder() && !building.isDeconstructed();
    }

    /**
     * The server-side blueprint comparison for the 维修 page is only meaningful for buildings
     * that are built and currently idle. Send each candidate once when the page is opened; the
     * response marks positions whose current blueprint differs from the real server world.
     */
    private static void requestRepairScan() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Set<BlockPos> positions = new LinkedHashSet<>();
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getClientBuildingManager() == null) {
                continue;
            }
            for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
                if (building.getBuildingLevel() > 0 && !building.hasWorkOrder() && !building.isDeconstructed()) {
                    positions.add(building.getID().immutable());
                }
            }
        }
        RemoteBuildingData.requestRepairStatus(minecraft.level.dimension(), new ArrayList<>(positions));
    }

    private static void enter(MapScreen screen, Mode newMode) {
        mode = newMode;
        owner = screen;
        page = Page.UPGRADE;
        clearSelection();
        draggingScrollbar = false;
        draggingSelection = false;
        capturedPress = false;
        HutPicker.close();
        if (newMode == Mode.BUILD) {
            // Build mode must not depend on the ordinary decoration on/off filter for metadata.
            MapIcons.requestDecorationsRefresh();
        }
    }

    private static void exit() {
        mode = null;
        owner = null;
        clearSelection();
        draggingScrollbar = false;
        draggingSelection = false;
        capturedPress = false;
        hoveredMarker = null;
        hoveredRow = -1;
        hoveredDelete = false;
    }

    private static void clearSelection() {
        selected.clear();
        focused = null;
        scrollOffset = 0;
        hoveredMarker = null;
        hoveredRow = -1;
        hoveredDelete = false;
    }

    /** Called when the map screen is removed/replaced. */
    public static void reset() {
        exit();
    }

    private static void toggleMode(MapScreen screen, Mode clicked) {
        if (mode == clicked) {
            exit();
        } else {
            enter(screen, clicked);
        }
    }

    private static void toggleSelected(MapIcon marker) {
        if (!isMarkerVisible(marker)) {
            return;
        }
        MarkerKey key = keyOf(marker);
        if (selected.remove(key) == null) {
            selected.put(key, marker);
        } else if (key.equals(focused)) {
            focused = null;
        }
        clampScroll();
    }

    private static void pruneSelection() {
        selected.values().removeIf(marker -> !isMarkerVisible(marker));
        if (focused != null && !selected.containsKey(focused)) {
            focused = null;
        }
        clampScroll();
    }

    private static List<MapIcon> currentEntries() {
        return List.copyOf(selected.values());
    }

    private static Component labelFor(MapIcon marker) {
        if (marker.kind() == MapIcon.Kind.DECORATION) {
            return DecorationTooltip.title(marker);
        }
        if (marker.kind() == MapIcon.Kind.FARM_FIELD || marker.kind() == MapIcon.Kind.PLANTATION_FIELD) {
            List<Component> lines = MapTooltips.linesFor(marker);
            if (!lines.isEmpty()) {
                net.minecraft.network.chat.MutableComponent label = Component.empty();
                for (int i = 0; i < lines.size(); i++) {
                    if (i > 0) {
                        label.append(Component.translatable("coloniestrivia.tooltip.separator"));
                    }
                    label.append(lines.get(i));
                }
                return label;
            }
            return marker.icon().getHoverName();
        }
        IBuildingView building = IconLookup.building(marker);
        if (building != null && building.getBuildingType() != null) {
            return Component.translatable(
                "coloniestrivia.tooltip.hut",
                Component.translatable(building.getBuildingDisplayName()),
                building.getBuildingLevel()
            );
        }
        return marker.icon().getHoverName();
    }

    private static MenuLayout menuLayout(MapScreen screen, List<MapIcon> entries) {
        Font font = Minecraft.getInstance().font;
        int maxLabelWidth = 0;
        for (MapIcon marker : entries) {
            maxLabelWidth = Math.max(maxLabelWidth, font.width(labelFor(marker)));
        }
        int tabsHeight = mode == Mode.BUILD ? TAB_HEIGHT + TAB_GAP : 0;
        int available = screen.height - PANEL_TOP - 16 - PADDING * 2 - tabsHeight;
        int maxRows = Math.max(1, Math.min(MAX_VISIBLE_ROWS, available / ROW_HEIGHT));
        int visibleRows = Math.min(maxRows, entries.size());
        int bodyHeight = entries.isEmpty() ? ROW_HEIGHT : visibleRows * ROW_HEIGHT;
        boolean scrollable = entries.size() > maxRows;
        int scrollbarSpace = scrollable ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
        int desired = maxLabelWidth + PADDING * 2 + ICON_SIZE + ICON_GAP
            + DELETE_SIZE + 4 + scrollbarSpace;
        int maxWidth = Math.max(100, screen.width - 8);
        int width = Math.min(Math.min(MAX_PANEL_WIDTH, maxWidth), Math.max(MIN_PANEL_WIDTH, desired));
        int height = PADDING * 2 + tabsHeight + bodyHeight;
        int x = Math.max(4, screen.width - width); // dock to the right edge
        int y = PANEL_TOP;
        if (y + height > screen.height - 14) {
            y = Math.max(18, screen.height - 14 - height);
        }
        int rowsTop = y + PADDING + tabsHeight;
        int contentRight = x + width - 1 - scrollbarSpace;
        int trackX = x + width - PADDING - SCROLLBAR_WIDTH + 1;
        int trackHeight = visibleRows * ROW_HEIGHT;
        return new MenuLayout(
            x, y, width, height, tabsHeight, rowsTop, visibleRows, maxRows,
            scrollbarSpace, contentRight, trackX, trackHeight
        );
    }

    private static boolean inside(MenuLayout layout, double mouseX, double mouseY) {
        return mouseX >= layout.x && mouseX < layout.x + layout.width
            && mouseY >= layout.y && mouseY < layout.y + layout.height;
    }

    private static int entryAt(MenuLayout layout, List<MapIcon> entries, double mouseX, double mouseY) {
        if (entries.isEmpty() || mouseX < layout.x + PADDING || mouseX >= layout.contentRight) {
            return -1;
        }
        int relativeY = (int) mouseY - layout.rowsTop;
        if (relativeY < 0) {
            return -1;
        }
        int row = relativeY / ROW_HEIGHT;
        if (row >= layout.visibleRows) {
            return -1;
        }
        int index = scrollOffset + row;
        return index >= 0 && index < entries.size() ? index : -1;
    }

    private static int deleteX(MenuLayout layout) {
        return layout.contentRight - DELETE_SIZE - 2;
    }

    private static boolean overDelete(MenuLayout layout, int index, double mouseX, double mouseY) {
        if (index < scrollOffset || index >= scrollOffset + layout.visibleRows) {
            return false;
        }
        int row = index - scrollOffset;
        int x = deleteX(layout);
        int y = layout.rowsTop + row * ROW_HEIGHT + (ROW_HEIGHT - DELETE_SIZE) / 2;
        return mouseX >= x && mouseX < x + DELETE_SIZE && mouseY >= y && mouseY < y + DELETE_SIZE;
    }

    private static boolean scrollable(List<MapIcon> entries, MenuLayout layout) {
        return entries.size() > layout.maxRows;
    }

    private static int maxScroll(List<MapIcon> entries, MenuLayout layout) {
        return Math.max(0, entries.size() - layout.maxRows);
    }

    private static void clampScroll() {
        if (owner == null) {
            scrollOffset = 0;
            return;
        }
        pruneSelectionOnly();
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(owner, entries);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll(entries, layout)));
    }

    private static void pruneSelectionOnly() {
        selected.values().removeIf(marker -> !isMarkerVisible(marker));
        if (focused != null && !selected.containsKey(focused)) {
            focused = null;
        }
    }

    private static boolean scrollbarContains(MenuLayout layout, double mouseX, double mouseY) {
        return mouseX >= layout.trackX - 2 && mouseX <= layout.x + layout.width - PADDING + 2
            && mouseY >= layout.rowsTop && mouseY <= layout.rowsTop + layout.trackHeight;
    }

    private static int thumbHeight(MenuLayout layout, List<MapIcon> entries) {
        return Math.max(14, layout.trackHeight * layout.visibleRows / Math.max(1, entries.size()));
    }

    private static int thumbY(MenuLayout layout, List<MapIcon> entries) {
        if (!scrollable(entries, layout)) {
            return layout.rowsTop;
        }
        int range = layout.trackHeight - thumbHeight(layout, entries);
        int denominator = Math.max(1, maxScroll(entries, layout));
        return layout.rowsTop + (int) Math.round(range * (scrollOffset / (double) denominator));
    }

    private static void scrollFromMouse(MenuLayout layout, List<MapIcon> entries, double mouseY) {
        int range = layout.trackHeight - thumbHeight(layout, entries);
        if (range <= 0) {
            scrollOffset = 0;
            return;
        }
        double fraction = (mouseY - layout.rowsTop - thumbHeight(layout, entries) / 2.0D) / range;
        scrollOffset = Math.max(0, Math.min(maxScroll(entries, layout),
            (int) Math.round(fraction * maxScroll(entries, layout))));
    }

    private static void updateHover(MapScreen screen, int mouseX, int mouseY) {
        if (!isActive() || owner != screen) {
            hoveredMarker = null;
            hoveredRow = -1;
            hoveredDelete = false;
            return;
        }
        pruneSelection();
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        hoveredRow = entryAt(layout, entries, mouseX, mouseY);
        hoveredDelete = hoveredRow >= 0 && overDelete(layout, hoveredRow, mouseX, mouseY);
        if (hoveredRow >= 0) {
            hoveredMarker = entries.get(hoveredRow);
            return;
        }
        if (inside(layout, mouseX, mouseY) || overButtons(screen, mouseX, mouseY)
            || MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            hoveredMarker = null;
            return;
        }
        hoveredMarker = MapIcons.iconAt(screen, mouseX, mouseY);
    }

    /**
     * Handles clicks before Diorama's own mouseClicked. Returns true when the planner consumed the
     * click. Diorama's top bar, layer tabs and side control buttons remain usable.
     */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        if (owner != null && owner != screen) {
            reset();
        }
        if (HutPicker.isOpen() && mode == null) {
            return false; // let the picker consume its own click/close first
        }
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (button == 0) {
            if (buttons.build.isMouseOver(mouseX, mouseY)) {
                toggleMode(screen, Mode.BUILD);
                capturedPress = isActive();
                return true;
            }
            if (buttons.deploy.isMouseOver(mouseX, mouseY)) {
                toggleMode(screen, Mode.DEPLOY);
                capturedPress = isActive();
                return true;
            }
        }
        if (!isActive()) {
            return false;
        }
        capturedPress = true;
        pruneSelection();
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (inside(layout, mouseX, mouseY)) {
            if (button == 0) {
                if (mode == Mode.BUILD && mouseY < layout.rowsTop) {
                    int tabAreaWidth = layout.width - PADDING * 2 - 2;
                    int tabWidth = Math.max(20, tabAreaWidth / 2);
                    int tabY = layout.y + PADDING;
                    if (mouseY >= tabY && mouseY < tabY + TAB_HEIGHT) {
                        Page clicked = mouseX < layout.x + PADDING + tabWidth ? Page.UPGRADE : Page.REPAIR;
                        if (clicked != page) {
                            page = clicked;
                            clearSelection();
                            if (page == Page.REPAIR) {
                                requestRepairScan();
                            }
                        }
                        return true;
                    }
                }
                if (scrollable(entries, layout) && scrollbarContains(layout, mouseX, mouseY)) {
                    draggingScrollbar = true;
                    scrollFromMouse(layout, entries, mouseY);
                    return true;
                }
                int index = entryAt(layout, entries, mouseX, mouseY);
                if (index >= 0) {
                    if (overDelete(layout, index, mouseX, mouseY)) {
                        MapIcon removed = entries.get(index);
                        selected.remove(keyOf(removed));
                        if (keyOf(removed).equals(focused)) {
                            focused = null;
                        }
                        clampScroll();
                    } else {
                        focused = keyOf(entries.get(index));
                    }
                }
            }
            return true;
        }
        if (overButtons(screen, mouseX, mouseY) || MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            return true;
        }
        if (((MapScreenAccessor) (Object) screen).coloniestrivia$overControls(mouseX, mouseY)) {
            capturedPress = false;
            return false; // Diorama's top bar, layer tabs and side control buttons stay usable
        }
        if (button == 0) {
            MapIcon icon = MapIcons.iconAt(screen, (int) mouseX, (int) mouseY);
            if (icon != null && isMarkerVisible(icon)) {
                toggleSelected(icon);
                capturedPress = true;
                return true;
            }
            // No visible icon: let Diorama handle left-button map panning normally.
            capturedPress = false;
            return false;
        }
        if (button == 2) {
            draggingSelection = true;
            capturedPress = true;
            dragStartX = mouseX;
            dragStartY = mouseY;
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            return true;
        }
        capturedPress = true;
        return true;
    }

    public static boolean mouseDragged(MapScreen screen, double mouseX, double mouseY, int button) {
        if (!isActive() || owner != screen) {
            return false;
        }
        if (draggingScrollbar && button == 0) {
            List<MapIcon> entries = currentEntries();
            MenuLayout layout = menuLayout(screen, entries);
            scrollFromMouse(layout, entries, mouseY);
            return true;
        }
        if (draggingSelection && button == 2) {
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            return true;
        }
        return capturedPress;
    }

    public static boolean mouseReleased(MapScreen screen, double mouseX, double mouseY, int button) {
        if (!isActive() || owner != screen) {
            return false;
        }
        if (draggingScrollbar && button == 0) {
            draggingScrollbar = false;
            return true;
        }
        if (draggingSelection && button == 2) {
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            draggingSelection = false;
            capturedPress = false;
            finishRectangleSelection(screen);
            return true;
        }
        if (capturedPress) {
            capturedPress = false;
            return true;
        }
        return false;
    }

    private static void finishRectangleSelection(MapScreen screen) {
        double x0 = Math.min(dragStartX, dragCurrentX);
        double x1 = Math.max(dragStartX, dragCurrentX);
        double y0 = Math.min(dragStartY, dragCurrentY);
        double y1 = Math.max(dragStartY, dragCurrentY);
        if (x1 - x0 < 3.0D && y1 - y0 < 3.0D) {
            return; // a plain empty-map click, not a rectangle drag
        }
        boolean changed = false;
        for (MapIcon marker : MapIcons.plannerBuildingsInRect(screen, x0, y0, x1, y1)) {
            if (selected.putIfAbsent(keyOf(marker), marker) == null) {
                changed = true;
            }
        }
        if (changed) {
            List<MapIcon> entries = currentEntries();
            MenuLayout layout = menuLayout(screen, entries);
            scrollOffset = maxScroll(entries, layout);
        }
    }

    public static boolean mouseScrolled(MapScreen screen, double mouseX, double mouseY, double scrollY) {
        if (!isActive() || owner != screen) {
            return false;
        }
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (inside(layout, mouseX, mouseY)) {
            if (scrollY != 0.0D && scrollable(entries, layout)) {
                scrollOffset = Math.max(0, Math.min(maxScroll(entries, layout),
                    scrollOffset + (scrollY > 0.0D ? -1 : 1)));
            }
            return true; // wheel over the panel scrolls the list, not the map behind it
        }
        return false; // elsewhere restore Diorama's wheel zoom
    }

    public static boolean handleEscape(int key) {
        if (key == 256 && isActive()) {
            exit();
            return true;
        }
        return false;
    }

    /** Draws the dark map overlay, the filtered bright icons, selected frames and drag rectangle. */
    public static boolean renderMapLayer(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isActive() || owner != screen || screen.view() == null) {
            return false;
        }
        MapViewport.View view = screen.view();
        int top = view.y() + 16;
        int bottom = view.y() + view.height() - 14;
        if (bottom > top) {
            // ARGB black at ~60% opacity: map stays visible but our bright icons stand out.
            graphics.fill(view.x(), top, view.x() + view.width(), bottom, 0x99000000);
        }
        MapIcons.renderPlanner(graphics, screen, mouseX, mouseY);
        if (draggingSelection) {
            int x0 = (int) Math.round(Math.min(dragStartX, dragCurrentX));
            int x1 = (int) Math.round(Math.max(dragStartX, dragCurrentX));
            int y0 = (int) Math.round(Math.min(dragStartY, dragCurrentY));
            int y1 = (int) Math.round(Math.max(dragStartY, dragCurrentY));
            graphics.fill(x0, y0, x1, y0 + 1, SELECTED_BLUE);
            graphics.fill(x0, y1 - 1, x1, y1, SELECTED_BLUE);
            graphics.fill(x0, y0, x0 + 1, y1, SELECTED_BLUE);
            graphics.fill(x1 - 1, y0, x1, y1, SELECTED_BLUE);
        }
        return true;
    }

    /** Called at MapScreen render TAIL: the two persistent buttons and, when active, the panel. */
    public static boolean render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        buttons.build.render(graphics, mouseX, mouseY, partialTick);
        buttons.deploy.render(graphics, mouseX, mouseY, partialTick);
        if (mode == Mode.BUILD) {
            drawActiveFrame(graphics, buttons.build);
        } else if (mode == Mode.DEPLOY) {
            drawActiveFrame(graphics, buttons.deploy);
        }
        if (isActive()) {
            if (owner != screen) {
                reset();
            } else {
                updateHover(screen, mouseX, mouseY);
                renderMenu(screen, graphics, mouseX, mouseY);
                Font font = Minecraft.getInstance().font;
                String help = Component.translatable("coloniestrivia.planner.help").getString();
                int helpRight = Math.min(screen.width, 6 + font.width(help) + 6);
                // Cover Diorama's normal bottom-left help while the planner owns map drag/wheel.
                graphics.fill(0, screen.height - 14, helpRight, screen.height, 0x90000000);
                graphics.drawString(font, help, 6, screen.height - 11, -3616550, false);
            }
        }
        graphics.flush();
        return true;
    }

    private static void drawActiveFrame(GuiGraphics graphics, Button button) {
        int x = button.getX();
        int y = button.getY();
        int w = button.getWidth();
        int h = button.getHeight();
        graphics.fill(x, y, x + w, y + 1, SELECTED_BLUE);
        graphics.fill(x, y + h - 1, x + w, y + h, SELECTED_BLUE);
        graphics.fill(x, y, x + 1, y + h, SELECTED_BLUE);
        graphics.fill(x + w - 1, y, x + w, y + h, SELECTED_BLUE);
    }

    private static void renderMenu(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        Font font = Minecraft.getInstance().font;
        int x = layout.x;
        int y = layout.y;
        int w = layout.width;
        int h = layout.height;
        graphics.fill(x, y, x + w, y + h, BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);

        if (mode == Mode.BUILD) {
            int tabAreaWidth = w - PADDING * 2 - 2;
            int tabWidth = Math.max(20, tabAreaWidth / 2);
            int tabY = y + PADDING;
            drawTab(graphics, font, x + PADDING, tabY, tabWidth, Component.translatable("coloniestrivia.planner.upgrade"), page == Page.UPGRADE);
            drawTab(graphics, font, x + PADDING + tabWidth + 2, tabY, tabWidth, Component.translatable("coloniestrivia.planner.repair"), page == Page.REPAIR);
        }

        if (entries.isEmpty()) {
            Component hint = Component.translatable("coloniestrivia.planner.empty");
            String text = font.plainSubstrByWidth(hint.getString(), w - PADDING * 2);
            graphics.drawString(font, text,
                x + (w - font.width(text)) / 2,
                layout.rowsTop + (ROW_HEIGHT - 8) / 2,
                HINT, false);
        } else {
            for (int row = 0; row < layout.visibleRows; row++) {
                int index = scrollOffset + row;
                if (index >= entries.size()) {
                    break;
                }
                MapIcon marker = entries.get(index);
                int rowY = layout.rowsTop + row * ROW_HEIGHT;
                boolean hovered = index == hoveredRow;
                if (hovered || isFocused(marker)) {
                    graphics.fill(x + 1, rowY, layout.contentRight, rowY + ROW_HEIGHT,
                        hovered ? HutPicker.HOVER_BACKGROUND : 0x803E3E86);
                }
                int contentX = x + PADDING;
                if (!marker.icon().isEmpty()) {
                    graphics.renderItem(marker.icon(), contentX, rowY + 2);
                }
                int textX = contentX + ICON_SIZE + ICON_GAP;
                int maxTextWidth = Math.max(8, deleteX(layout) - textX - 2);
                String text = font.plainSubstrByWidth(labelFor(marker).getString(), maxTextWidth);
                graphics.drawString(font, text, textX, rowY + 5, hovered ? TEXT_HOVER : TEXT, false);
                if (hovered) {
                    int deleteX = deleteX(layout);
                    int deleteY = rowY + (ROW_HEIGHT - DELETE_SIZE) / 2;
                    graphics.fill(deleteX, deleteY, deleteX + DELETE_SIZE, deleteY + DELETE_SIZE, DELETE_BACKGROUND);
                    String cross = "×";
                    graphics.drawString(font, cross,
                        deleteX + (DELETE_SIZE - font.width(cross)) / 2,
                        deleteY + (DELETE_SIZE - 8) / 2,
                        TEXT_HOVER, false);
                }
            }
        }

        if (scrollable(entries, layout)) {
            int trackTop = layout.rowsTop;
            graphics.fill(layout.trackX, trackTop, layout.trackX + SCROLLBAR_WIDTH, trackTop + layout.trackHeight, 0xFF303044);
            int thumbHeight = thumbHeight(layout, entries);
            int thumbY = thumbY(layout, entries);
            graphics.fill(layout.trackX, thumbY, layout.trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight,
                draggingScrollbar ? 0xFFFFFFFF : 0xFFB2B2D0);
        }
        graphics.flush();
    }

    private static void drawTab(GuiGraphics graphics, Font font, int x, int y, int width, Component label, boolean selected) {
        graphics.fill(x, y, x + width, y + TAB_HEIGHT, selected ? TAB_SELECTED : TAB_BACKGROUND);
        graphics.fill(x, y, x + width, y + 1, selected ? HutPicker.HOVER_BORDER : TAB_BORDER);
        graphics.fill(x, y + TAB_HEIGHT - 1, x + width, y + TAB_HEIGHT, selected ? HutPicker.HOVER_BORDER : TAB_BORDER);
        graphics.fill(x, y, x + 1, y + TAB_HEIGHT, selected ? HutPicker.HOVER_BORDER : TAB_BORDER);
        graphics.fill(x + width - 1, y, x + width, y + TAB_HEIGHT, selected ? HutPicker.HOVER_BORDER : TAB_BORDER);
        String text = font.plainSubstrByWidth(label.getString(), width - 4);
        graphics.drawString(font, text,
            x + (width - font.width(text)) / 2,
            y + (TAB_HEIGHT - 8) / 2,
            selected ? 0xFFFFFFFF : 0xFFB8B8C8,
            false);
    }
}
