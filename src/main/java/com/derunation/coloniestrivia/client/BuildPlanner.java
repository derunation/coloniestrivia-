package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.tooltip.DecorationTooltip;
import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.derunation.coloniestrivia.client.tooltip.MapTooltips;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.mixin.MapScreenAccessor;
import com.derunation.coloniestrivia.mixin.ScreenAccessor;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.api.RotationMirror;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.claim.IChunkClaimData;
import com.minecolonies.api.colony.buildings.HiringMode;
import com.minecolonies.api.colony.buildings.ModBuildings;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.buildings.modules.IAssignmentModuleView;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.jobs.IJobView;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.workorders.IWorkOrderView;
import com.minecolonies.api.colony.workorders.WorkOrderType;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import com.minecolonies.api.items.ModItems;
import com.minecolonies.api.util.Utils;
import com.minecolonies.api.util.MessageUtils;
import com.minecolonies.core.client.gui.WindowAssignCitizen;
import com.minecolonies.core.client.gui.WindowBuildBuilding;
import com.minecolonies.core.client.gui.WindowHireWorker;
import com.minecolonies.core.client.gui.WindowInteraction;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.network.messages.server.DecorationBuildRequestMessage;
import com.minecolonies.core.network.messages.server.PlantationFieldBuildRequestMessage;
import com.minecolonies.core.network.messages.server.colony.building.BuildRequestMessage;
import com.minecolonies.core.network.messages.server.colony.building.home.AssignUnassignMessage;
import com.minecolonies.core.colony.buildings.moduleviews.CombinedHiringLimitModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.WorkerBuildingModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.PupilBuildingModuleView;
import com.minecolonies.core.colony.buildings.views.LivingBuildingView;
import com.minecolonies.core.colony.buildingextensions.PlantationField;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteGuardOrderMessage;
import com.derunation.coloniestrivia.network.RemoteGuardPatrolMessage;
import com.derunation.coloniestrivia.network.RemoteGuardDefenseLineMessage;
import com.derunation.coloniestrivia.network.RemoteGuardFollowMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateRequestMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFormationActionMessage;
import com.derunation.coloniestrivia.network.RemoteFormationRequestMessage;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusResponseMessage;
import dev.diorama.MapScreen;
import dev.diorama.Projection;
import dev.diorama.drawing.Drawing;
import dev.diorama.drawing.DrawingOverlay;
import dev.diorama.render.MapViewport;
import dev.diorama.render.Radar;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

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
        UPGRADE,
        REPAIR,
        DEPLOY,
        RECRUIT,
        HIRE,
        HOUSING,
        LOGISTICS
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
    private static final int TOP_BUTTON_HEIGHT = 16;
    private static final int TOP_BUTTON_GAP = 3;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 3;
    private static final int DELETE_SIZE = 12;
    private static final int ARROW_SIZE = 12;
    private static final int VISIBILITY_SIZE = 12;
    private static final int ASSIGN_WIDTH = 42;
    private static final int SLIDER_VALUE_WIDTH = 14;
    private static final int BUILDER_ROW_HEIGHT = 18;
    private static final int BUILDER_TITLE_HEIGHT = 14;
    private static final int BUILDER_COLLAPSE_SIZE = 12;
    private static final int FORMATION_ACTION_SIZE = 12;
    private static final int FORMATION_ACTION_STEP = 14;
    private static final int FORMATION_NAME_HEIGHT = 18;
    private static final int FORMATION_COUNT_HEIGHT = 14;
    private static final int FORMATION_ADD_HEIGHT = 22;
    private static final int FORMATION_DETAIL_ROW_HEIGHT = 16;
    private static final int FORMATION_DIALOG_WIDTH = 240;
    private static final int KEY_ESCAPE = 256;
    private static final int KEY_ENTER = 257;
    private static final int KEY_BACKSPACE = 259;
    private static final int KEY_KP_ENTER = 335;
    private static final int KEY_DELETE = 261;
    private static final int KEY_RIGHT = 262;
    private static final int KEY_LEFT = 263;
    private static final int KEY_HOME = 268;
    private static final int KEY_END = 269;
    private static final int KEY_A = 65;
    private static final int KEY_C = 67;
    private static final int KEY_V = 86;
    private static final int KEY_X = 88;
    private static final int MOD_SHIFT = 1;
    private static final int MOD_CONTROL = 2;
    private static final ResourceLocation SANDTABLE_RESEARCH_ID = ResearchAccess.SANDTABLE;
    private static long researchGateCheckedAt;
    private static boolean researchGateUnlocked;
    private static long planningGateCheckedAt;
    private static boolean planningGateUnlocked;
    private static final int DECORATION_MAX_LEVEL = 5;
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
    private static final ResourceLocation VISIBLE_ICON =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/visible.png");
    private static final ResourceLocation INVISIBLE_ICON =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/invisible.png");
    private static final ResourceLocation TARGET_MARKER =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/target.png");
    private static final ResourceLocation GUARD_MARKER =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/guard.png");
    private static final ResourceLocation PATROL_MARKER =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/patrol.png");
    private static final ResourceLocation EDIT_ICON =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/edit.png");

    public enum DeployOrderMode {
        MOVE,
        HOLD,
        PATROL,
        FOLLOW,
        DISMISS
    }

    private static Mode mode;
    private static Mode lastPlanningMode = Mode.UPGRADE;
    private static Mode lastDefenseMode = Mode.DEPLOY;
    private static boolean deployGuardSelection = MapIconFilters.deployGuardSelection();
    private static boolean recruitFillOnly = MapIconFilters.recruitFillOnly();
    private static MapScreen owner;
    private static final Map<MarkerKey, MapIcon> selected = new LinkedHashMap<>();
    private static MarkerKey focused;
    private static int scrollOffset;
    private static boolean draggingScrollbar;
    private static boolean draggingSelection;
    private static boolean selectionErase;
    private static boolean capturedPress;
    private static double dragStartX;
    private static double dragStartY;
    private static double dragCurrentX;
    private static double dragCurrentY;
    private static int hoveredRow = -1;
    private static boolean hoveredDelete;
    private static boolean hoveredArrow;
    private static boolean hoveredVisibility;
    private static MapIcon hoveredMarker;
    private static final WeakHashMap<MapScreen, PlannerButtons> BUTTONS = new WeakHashMap<>();
    private static BuilderChoice selectedBuilder;
    private static int hoveredBuilder = -1;
    private static boolean hoveredBuilderArrow;
    private static int builderScrollOffset;
    private static boolean draggingBuilderScrollbar;
    private static boolean builderMenuCollapsed;
    private static BuilderChoice pressedLeftEntry;
    private static boolean leftDragActive;
    private static double leftPressX;
    private static double leftPressY;
    private static double leftDragX;
    private static double leftDragY;
    private static HiringPopup hiringPopup;
    private static DeployOrderMode deployOrderMode = DeployOrderMode.MOVE;
    private static final Map<BlockPos, RemoteDeployStateResponseMessage.BuildingState> deployStates = new HashMap<>();
    private static int nextDeployStateRequestId;
    private static int latestDeployStateRequestId = -1;
    private static long lastDeployStateRequestTick;
    private static String lastDeployStateSignature = "";
    private static boolean defenseDragActive;
    private static final List<double[]> defenseDragPoints = new ArrayList<>();
    private static Component deployNotice;
    private static long deployNoticeUntilTick;
    private static List<RemoteFormationStateMessage.FormationEntry> formationEntries = List.of();
    private static int formationCapacity;
    private static long lastFormationRequestTick;
    private static int formationDetailId = -1;
    private static int formationScrollOffset;
    private static int hoveredFormationIndex = -1;
    private static int hoveredFormationAction;
    private static boolean hoveredFormationAdd;
    private static boolean hoveredFormationBack;
    private static boolean formationDraggingScrollbar;
    private static long formationMissingBannerUntil;
    private static int renameFormationId = -1;
    private static String renameFormationInput = "";
    private static int renameFormationCursor;
    private static int renameFormationAnchor = -1;
    private static EditBox renameEditBox;
    private static int deleteConfirmFormationId = -1;
    private static boolean suppressFormationSelectionSync;
    private static HiringRedirect hiringRedirect;
    private static int upgradeTarget = 1;
    private static boolean draggingUpgradeSlider;
    private static final List<PendingUpgrade> PENDING_UPGRADES = new ArrayList<>();
    private static final Map<MarkerKey, Long> RECENT_ASSIGNMENTS = new HashMap<>();
    private static final Map<String, ResourceLocation> HIRING_GROUP_JOBS = Map.of(
        "coloniestrivia.citizen.student", ModJobs.STUDENT_ID,
        "coloniestrivia.citizen.knight_trainee", ModJobs.KNIGHT_TRAINING_ID,
        "coloniestrivia.citizen.archer_trainee", ModJobs.ARCHER_TRAINING_ID
    );
    private static final Map<String, int[]> HIRING_GROUP_COUNTS = new HashMap<>();
    private static long hiringGroupCountsAt;
    private static final DrawingOverlay DRAWING_OVERLAY = new DrawingOverlay();
    private static final Path PENDING_UPGRADES_DIR =
        FMLPaths.CONFIGDIR.get().resolve("coloniestrivia-pending-upgrades");
    private static final Path LEGACY_PENDING_UPGRADES_FILE =
        FMLPaths.CONFIGDIR.get().resolve("coloniestrivia-pending-upgrades.txt");
    private static boolean pendingUpgradesLoaded;
    private static long pendingUpgradesLoadedTick;
    private static String pendingUpgradesScope;
    private static Path pendingUpgradesFile;
    private static final Map<DecorationKey, Boolean> DECORATION_ELIGIBLE = new ConcurrentHashMap<>();
    private static final Set<DecorationKey> DECORATION_ELIGIBLE_PENDING = ConcurrentHashMap.newKeySet();
    private static Set<BlockPos> lastRepairDecorationPositions = Set.of();
    private static final Set<ResourceLocation> GUARD_JOBS = Set.of(
        ModJobs.ARCHER_ID, ModJobs.KNIGHT_ID, ModJobs.MARKSMAN_ID, ModJobs.HUSCARL_ID,
        ModJobs.CAVALRY_ID, ModJobs.DRUID_ID
    );
    private static final List<String> GUARD_JOB_PATHS = List.of(
        "knight", "huscarl", "ranger", "druid", "marksman", "cavalry"
    );

    private BuildPlanner() {
    }

    private record MarkerKey(MapIcon.Kind kind, BlockPos pos) {
    }

    private record DecorationKey(
        ResourceKey<Level> dimension, BlockPos pos, String packName, String blueprintPath
    ) {
    }

    private record BuilderChoice(
        int colonyId, int citizenId, BlockPos hutPos, Component name, boolean builder, boolean draggable,
        int sortRank, String groupLabelKey
    ) {
    }

    private record BuilderMenuRow(int builderIndex, Component groupTitle) {
        private boolean isHeader() {
            return this.builderIndex < 0;
        }
    }

    private enum FormationRowKind {
        DETAIL_GROUP, DETAIL_NAME, LIST_NAME, LIST_COUNT, EMPTY, DETAIL_EMPTY, ADD
    }

    private record FormationMenuRow(
        FormationRowKind kind, int formationIndex, Component text, int height,
        int colonyId, int citizenId, ResourceLocation dimension
    ) {
        private FormationMenuRow(
            FormationRowKind kind, int formationIndex, Component text, int height
        ) {
            this(kind, formationIndex, text, height, -1, -1, null);
        }
    }

    private record FormationMenuLayout(
        int x, int y, int width, int height, int rowsTop, int viewportHeight,
        int trackX, int trackHeight, int contentHeight, boolean scrollable, int contentWidth
    ) {
    }

    private record BuilderLayout(
        int x, int y, int width, int height, int rowsTop, int visibleRows,
        boolean scrollable, int trackX, int trackHeight
    ) {
    }

    private record HiringOption(IAssignmentModuleView module, Component label) {
    }

    private record WorkHutCandidate(IBuildingView building, WorkerBuildingModuleView module) {
    }

    private record HiringRedirect(
        BuilderChoice entry, IAssignmentModuleView requirementModule, String jobKey, int colonyId,
        Component workHutName, Set<MarkerKey> allowedMarkers
    ) {
    }

    private record DragLine(String text, int color) {
    }

    private record HiringPopup(BuilderChoice citizen, List<HiringOption> options, double anchorX, double anchorY) {
    }

    private record HiringPopupLayout(int x, int y, int width, int height, int rowsTop, int rowHeight) {
    }

    private record GuardRef(int colonyId, int citizenId) {
    }

    private enum UpgradeKind {
        HUT,
        DECORATION
    }

    private static final class PendingUpgrade {
        private final UpgradeKind kind;
        private final int colonyId;
        private final ResourceKey<Level> dimension;
        private final BlockPos buildingPos;
        private final int targetLevel;
        private final BlockPos builderPos;
        private int lastLevel;
        private boolean sawWorkOrder;
        private long lastSentTick;

        private PendingUpgrade(UpgradeKind kind, int colonyId, ResourceKey<Level> dimension,
                               BlockPos buildingPos, int targetLevel, BlockPos builderPos,
                               int lastLevel, boolean sawWorkOrder, long lastSentTick) {
            this.kind = kind;
            this.colonyId = colonyId;
            this.dimension = dimension;
            this.buildingPos = buildingPos;
            this.targetLevel = targetLevel;
            this.builderPos = builderPos;
            this.lastLevel = lastLevel;
            this.sawWorkOrder = sawWorkOrder;
            this.lastSentTick = lastSentTick;
        }
    }

    private static MarkerKey keyOf(MapIcon marker) {
        return new MarkerKey(marker.kind(), marker.pos());
    }

    private static final class PlannerButtons {
        private final WeakReference<MapScreen> screen;
        private final Button planning;
        private final Button exit;
        private final Button upgrade;
        private final Button repair;
        private final Button deploy;
        private final Button hire;
        private final Button housing;
        private final Button defense;
        private final Button recruit;
        private final Button logistics;

        private PlannerButtons(MapScreen screen) {
            this.screen = new WeakReference<>(screen);
            this.planning = Button.builder(Component.translatable("coloniestrivia.map.plan"), button -> {
            }).size(32, 16).build();
            this.exit = Button.builder(Component.translatable("coloniestrivia.planner.exit"), button -> {
            }).size(32, 16).build();
            this.upgrade = Button.builder(Component.translatable("coloniestrivia.planner.upgrade"), button -> {
            }).size(32, 16).build();
            this.repair = Button.builder(Component.translatable("coloniestrivia.planner.repair"), button -> {
            }).size(32, 16).build();
            this.deploy = Button.builder(Component.translatable("coloniestrivia.map.deploy"), button -> {
            }).size(32, 16).build();
            this.hire = Button.builder(Component.translatable("coloniestrivia.planner.hire"), button -> {
            }).size(32, 16).build();
            this.housing = Button.builder(Component.translatable("coloniestrivia.planner.housing"), button -> {
            }).size(32, 16).build();
            this.defense = Button.builder(Component.translatable("coloniestrivia.map.defense"), button -> {
            }).size(32, 16).build();
            this.recruit = Button.builder(Component.translatable("coloniestrivia.planner.recruit"), button -> {
            }).size(32, 16).build();
            this.logistics = Button.builder(Component.translatable("coloniestrivia.planner.logistics"), button -> {
            }).size(32, 16).build();
        }
    }

    private record MenuLayout(
        int x, int y, int width, int height,
        int topHeight, int rowsTop, int visibleRows, int maxRows,
        int scrollbarSpace, int contentRight, int trackX, int trackHeight
    ) {
    }

    private static PlannerButtons buttons(MapScreen screen) {
        return BUTTONS.computeIfAbsent(screen, PlannerButtons::new);
    }

    private static List<Button> barButtons(PlannerButtons buttons, boolean defenseGroup) {
        List<Button> result = new ArrayList<>();
        result.add(buttons.exit);
        Mode[] modes = defenseGroup
            ? new Mode[]{Mode.DEPLOY, Mode.RECRUIT, Mode.LOGISTICS}
            : new Mode[]{Mode.UPGRADE, Mode.REPAIR, Mode.HIRE, Mode.HOUSING};
        for (Mode candidate : modes) {
            if (isModeUnlocked(candidate)) {
                result.add(modeButton(buttons, candidate));
            }
        }
        return result;
    }

    private static boolean isDefenseSubmode(Mode candidate) {
        return candidate == Mode.DEPLOY || candidate == Mode.RECRUIT || candidate == Mode.LOGISTICS;
    }

    /** Hire and Recruit share the citizen-list and hiring UI; only the map building filter differs. */
    public static boolean isHiringMode() {
        return mode == Mode.HIRE || mode == Mode.RECRUIT;
    }

    public static boolean isRecruitMode() {
        return mode == Mode.RECRUIT;
    }

    public static int mainStartX(MapScreen screen) {
        MapScreenAccessor accessor = (MapScreenAccessor) (Object) screen;
        int[] tabX = accessor.coloniestrivia$tabX();
        int[] tabWidth = accessor.coloniestrivia$tabWidth();
        return tabWidth.length > 0 && tabWidth[0] > 0 ? tabX[0] : 2;
    }

    private static int mainBaseWidth(MapScreen screen) {
        MapScreenAccessor accessor = (MapScreenAccessor) (Object) screen;
        int[] tabWidth = accessor.coloniestrivia$tabWidth();
        return tabWidth.length > 0 && tabWidth[0] > 0 ? tabWidth[0] : 34;
    }

    /**
     * Every button in the top-left toolbar (Planning/Defense, the sub-mode bars and Stock) uses
     * this single width. Previously the main bar, sub-mode bars and Stock each had their own width
     * calculation, so the buttons shifted when a sub-mode was opened or a different group was
     * shown. The width is independent of the current mode and of which buttons are unlocked.
     */
    public static int topToolbarButtonWidth(MapScreen screen) {
        Font font = Minecraft.getInstance().font;
        PlannerButtons planner = buttons(screen);
        int label = Math.max(
            font.width(planner.planning.getMessage()), font.width(planner.defense.getMessage())
        );
        Button[] modeButtons = {
            planner.exit, planner.upgrade, planner.repair, planner.deploy,
            planner.recruit, planner.hire, planner.housing, planner.logistics
        };
        for (Button button : modeButtons) {
            label = Math.max(label, font.width(button.getMessage()));
        }
        label = Math.max(label, font.width(Component.translatable("coloniestrivia.map.stock")));
        return Math.max(Math.max(mainBaseWidth(screen), 32), label + 10);
    }

    private static int mainButtonWidth(MapScreen screen) {
        return topToolbarButtonWidth(screen);
    }

    /**
     * X coordinate just after the Planning/Defense main-mode buttons when they are shown. The
     * Stock view uses this so the main toolbar reads Plan, Defense, Stock from left to right.
     */
    public static int mainToolbarRightEdge(MapScreen screen) {
        int x = mainStartX(screen);
        if (!isSandTableUnlocked() || isDioramaDrawingMode(screen) || StockView.isActive()) {
            return x;
        }
        int width = mainButtonWidth(screen);
        if (isPlanningUnlocked()) {
            x += width + 2;
        }
        if (isDefenseUnlocked()) {
            x += width + 2;
        }
        return x;
    }

    private static void layoutMainButtons(MapScreen screen, PlannerButtons buttons) {
        int width = mainButtonWidth(screen);
        int x = mainStartX(screen);
        buttons.planning.setPosition(x, 20);
        buttons.planning.setWidth(width);
        buttons.planning.setHeight(16);
        if (isPlanningUnlocked()) {
            x += width + 2;
        }
        buttons.defense.setPosition(x, 20);
        buttons.defense.setWidth(width);
        buttons.defense.setHeight(16);
    }

    private static void layoutBarButtons(MapScreen screen, PlannerButtons buttons) {
        List<Button> barButtons = barButtons(buttons, isDefenseSubmode(mode));
        int modeWidth = topToolbarButtonWidth(screen);
        int x = mainStartX(screen);
        for (Button button : barButtons) {
            button.setPosition(x, 20);
            button.setWidth(modeWidth);
            button.setHeight(16);
            x += modeWidth + 2;
        }
    }

    private static void layoutButtons(MapScreen screen, PlannerButtons buttons) {
        if (isActive()) {
            layoutBarButtons(screen, buttons);
        } else {
            layoutMainButtons(screen, buttons);
        }
    }

    private static boolean overButtons(MapScreen screen, double mouseX, double mouseY) {
        if (!isSandTableUnlocked()) {
            return false;
        }
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (!isActive()) {
            if (isDioramaDrawingMode(screen) || StockView.isActive()) {
                return false;
            }
            return (isPlanningUnlocked() && buttons.planning.isMouseOver(mouseX, mouseY))
                || (isDefenseUnlocked() && buttons.defense.isMouseOver(mouseX, mouseY));
        }
        for (Button button : barButtons(buttons, isDefenseSubmode(mode))) {
            if (button.isMouseOver(mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    /** Drawing mode reuses the top-left control slot, so our planner entry button is hidden then. */
    private static boolean isDioramaDrawingMode(MapScreen screen) {
        var draw = ((MapScreenAccessor) (Object) screen).coloniestrivia$getDrawMode();
        return draw != null && draw.active();
    }

    /** Whether any planner UI (the two buttons or the right-hand panel) is under the pointer. */
    public static boolean overPlannerUi(MapScreen screen, int mouseX, int mouseY) {
        if (!isSandTableUnlocked()) {
            return false;
        }
        if (hiringPopup != null) {
            return true;
        }
        if (overButtons(screen, mouseX, mouseY)) {
            return true;
        }
        if (!isActive() || owner != screen) {
            return false;
        }
        if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
            return true;
        }
        if (mode == Mode.LOGISTICS) {
            return LogisticsPanel.isOver(screen, mouseX, mouseY);
        }
        pruneSelection();
        MenuLayout layout = menuLayout(screen, currentEntries());
        if (inside(layout, mouseX, mouseY)) {
            return true;
        }
        if (leftMenuVisible()) {
            if (formationMenuActive()) {
                return insideFormationLayout(formationMenuLayout(screen, formationRows()), mouseX, mouseY);
            }
            return insideBuilder(builderLayout(screen, builderChoices()), mouseX, mouseY);
        }
        return false;
    }

    public static boolean isActive() {
        return mode != null && owner != null && isSandTableUnlocked() && isModeUnlocked(mode);
    }

    public static Mode hiddenScopeMode() {
        if (mode != null) {
            return mode;
        }
        return lastPlanningMode == null ? Mode.UPGRADE : lastPlanningMode;
    }

    /**
     * The "Administration / Sand Table" root research is a colony-level unlock for its managers.
     * A player sees the mod's map UI only when they are a member with hut-operations permission in
     * at least one colony that has completed that research.
     */
    public static boolean isSandTableUnlocked() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (researchGateCheckedAt != 0L && now - researchGateCheckedAt >= 0L
            && now - researchGateCheckedAt < 200L) {
            return researchGateUnlocked;
        }
        boolean unlocked = ResearchAccess.isUnlockedInAnyManagedColony(SANDTABLE_RESEARCH_ID);
        researchGateCheckedAt = now;
        researchGateUnlocked = unlocked;
        return unlocked;
    }

    /** "Urban Planning" research unlocks the planner and its sub-modes (all sub-modes for now). */
    public static boolean isPlanningUnlocked() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (planningGateCheckedAt != 0L && now - planningGateCheckedAt >= 0L
            && now - planningGateCheckedAt < 200L) {
            return planningGateUnlocked;
        }
        boolean unlocked = ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.CITY_PLANNING);
        planningGateCheckedAt = now;
        planningGateUnlocked = unlocked;
        return unlocked;
    }

    public static boolean isRepairOrdersUnlocked() {
        return isPlanningUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.REPAIR_ORDERS);
    }

    /** The Art of War research (now under Messenger) unlocks Defense and its Deploy submode. */
    public static boolean isDefenseUnlocked() {
        return isSandTableUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.ART_OF_WAR);
    }

    public static boolean isDeployCommandUnlocked() {
        return isDefenseUnlocked();
    }

    public static boolean isHireCommandUnlocked() {
        return isPlanningUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.JOB_PLACEMENT);
    }

    public static boolean isHousingCommandUnlocked() {
        return isPlanningUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.HOUSING_WELFARE);
    }

    public static boolean isLongTermProjectsUnlocked() {
        return isPlanningUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.LONG_TERM_PROJECTS);
    }

    public static boolean isFormationTrainingUnlocked() {
        return isDefenseUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.FORMATION_TRAINING);
    }

    public static boolean isBattlefieldCommandUnlocked() {
        return isDefenseUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.BATTLEFIELD_COMMAND);
    }

    /** Conscription unlocks the Recruit sub-mode under Defense. */
    public static boolean isRecruitUnlocked() {
        return isDefenseUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.CONSCRIPTION);
    }

    /** Troop Composition research unlocks the composition page and its automatic hiring rule. */
    public static boolean isTroopCompositionUnlocked() {
        return !TroopCompositionService.GATING_ENABLED
            || (isRecruitUnlocked()
                && ResearchAccess.isUnlockedInAnyManagedColony(
                    ResearchAccess.TROOP_COMPOSITION));
    }

    /** Standardized Armor unlocks the Logistics sub-mode under Defense. */
    public static boolean isLogisticsUnlocked() {
        return isDefenseUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.STANDARDIZED_ARMOR);
    }

    /** Information Filtering unlocks the hut PRIMARY/FULL/OFF switch and the planner icon filter. */
    public static boolean isInformationFilteringUnlocked() {
        return isSandTableUnlocked()
            && ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.INFORMATION_FILTERING);
    }

    public static boolean isModeUnlocked(Mode candidate) {
        if (candidate == null) {
            return false;
        }
        return switch (candidate) {
            case UPGRADE -> isPlanningUnlocked();
            case REPAIR -> isRepairOrdersUnlocked();
            case DEPLOY -> isDeployCommandUnlocked();
            case RECRUIT -> isRecruitUnlocked();
            case HIRE -> isHireCommandUnlocked();
            case HOUSING -> isHousingCommandUnlocked();
            case LOGISTICS -> isLogisticsUnlocked();
        };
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

    public static boolean isDeployMode() {
        return isActive() && mode == Mode.DEPLOY;
    }

    /** Label of the button which replaces the decoration toggle in Recruit mode. */
    public static Component recruitModeLabel() {
        return Component.translatable(recruitFillOnly
            ? "coloniestrivia.recruit.mode.fill"
            : "coloniestrivia.recruit.mode.roster");
    }

    /**
     * Switches Recruit between the existing vacancy/training filter (Fill) and all guard buildings
     * which actually employ at least one guard (Reorganize; full buildings are included). The
     * composition page is scoped to the selection, so close it when that scope's filter changes.
     */
    public static void toggleRecruitDisplayMode() {
        if (mode != Mode.RECRUIT) {
            return;
        }
        recruitFillOnly = !recruitFillOnly;
        MapIconFilters.setRecruitFillOnly(recruitFillOnly);
        TroopCompositionPanel.close();
        clampScroll();
    }

    public static boolean isDeployGuardCitizen(int colonyId, int citizenId) {
        if (mode != Mode.DEPLOY) {
            return true;
        }
        for (BuilderChoice guard : builderChoices()) {
            if (guard.colonyId() == colonyId && guard.citizenId() == citizenId) {
                return true;
            }
        }
        return false;
    }

    public static boolean isGuardJobKey(ResourceLocation key) {
        return key != null && GUARD_JOBS.contains(key);
    }

    /** Deploy: right-drag selects guards (and their guard buildings) instead of building icons. */
    public static boolean isDeployGuardSelection() {
        return mode == Mode.DEPLOY && deployGuardSelection && isBattlefieldCommandUnlocked();
    }

    public static Component deploySelectionLabel() {
        return Component.translatable(isDeployGuardSelection()
            ? "coloniestrivia.deploy.selection.guards"
            : "coloniestrivia.deploy.selection.building");
    }

    public static void toggleDeploySelection() {
        if (!isDeployMode()) {
            return;
        }
        if (!isBattlefieldCommandUnlocked()) {
            ResearchAccess.showBattlefieldCommandNotice();
            return;
        }
        deployGuardSelection = !deployGuardSelection;
        MapIconFilters.setDeployGuardSelection(deployGuardSelection);
        if (formationDetailId < 0) {
            boolean previousSuppress = suppressFormationSelectionSync;
            suppressFormationSelectionSync = true;
            try {
                clearSelectedBuildingsByUser();
            } finally {
                suppressFormationSelectionSync = previousSuppress;
            }
        }
    }

    /**
     * Current map visibility filter. 建造 only exposes buildings which can receive the current
     * action; 部署 (placeholder) exposes every colony hut and does not yet add another filter.
     */
    public static boolean isMarkerVisible(MapIcon marker) {
        if (mode == null || marker == null) {
            return false;
        }
        IColonyView colony = IconLookup.colony(marker);
        if (colony == null) {
            return false;
        }
        IBuildingView building = marker.kind() == MapIcon.Kind.HUT ? IconLookup.building(marker) : null;
        return switch (mode) {
            case DEPLOY -> marker.kind() == MapIcon.Kind.HUT && isGuardStaffed(building);
            case HIRE -> marker.kind() == MapIcon.Kind.HUT && isHiringOpen(building)
                && (!isMilitaryBuilding(building) || isStable(building));
            case RECRUIT -> marker.kind() == MapIcon.Kind.HUT && isMilitaryBuilding(building)
                && (recruitFillOnly
                    ? (isHiringOpen(building)
                        || (isTrainingBuilding(building) && building.getBuildingLevel() > 0))
                    : isGuardBuilding(building) && !isTrainingBuilding(building));
            case HOUSING -> marker.kind() == MapIcon.Kind.HUT && building instanceof LivingBuildingView;
            case LOGISTICS -> false;
            case UPGRADE -> switch (marker.kind()) {
                case HUT -> canUpgrade(building);
                case DECORATION -> decorationEligible(marker, colony);
                case FARM_FIELD, PLANTATION_FIELD -> false;
            };
            case REPAIR -> switch (marker.kind()) {
                case HUT -> canRepair(building)
                    && RemoteBuildingData.repairNeeded(marker.dimension(), marker.pos());
                case PLANTATION_FIELD -> !hasWorkOrderAt(colony, marker.pos())
                    && RemoteBuildingData.repairNeeded(marker.dimension(), marker.pos());
                case DECORATION -> decorationEligible(marker, colony)
                    && RemoteBuildingData.repairNeeded(marker.dimension(), marker.pos());
                case FARM_FIELD -> false;
            };
        };
    }

    /** Map-only visibility; right menu entries/selection are not pruned by temporary Hire filters. */
    public static boolean isMarkerVisibleOnMap(MapIcon marker) {
        if (!isMarkerVisible(marker)) {
            return false;
        }
        if (!isHiringMode()) {
            return true;
        }
        if (hiringRedirect != null) {
            return marker.kind() == MapIcon.Kind.HUT
                && hiringRedirect.allowedMarkers().contains(keyOf(marker));
        }
        if (leftDragActive && pressedLeftEntry != null && isOutOfSchoolEntry(pressedLeftEntry)) {
            return marker.kind() == MapIcon.Kind.HUT
                && outOfSchoolSchoolMarkers(pressedLeftEntry).contains(keyOf(marker));
        }
        return true;
    }

    private static boolean isGuardStaffed(IBuildingView building) {
        if (building == null || building.getColony() == null) {
            return false;
        }
        if (building.getBuildingType() == ModBuildings.barracks.get()
            || building.getBuildingType() == ModBuildings.archery.get()) {
            return false; // drill / archery training buildings are hidden in Deploy mode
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

    private static boolean isStable(IBuildingView building) {
        return building != null && building.getBuildingType() == ModBuildings.stable.get();
    }

    /** Buildings which permanently employ guard jobs (their staffing is irrelevant here). */
    private static boolean isGuardBuilding(IBuildingView building) {
        if (building == null || building.getBuildingType() == null) {
            return false;
        }
        var type = building.getBuildingType();
        return type == ModBuildings.barracksTower.get()
            || type == ModBuildings.guardTower.get()
            || type == ModBuildings.gateHouse.get()
            || type == ModBuildings.stable.get();
    }

    private static boolean isMilitaryBuilding(IBuildingView building) {
        if (building == null) {
            return false;
        }
        var type = building.getBuildingType();
        return type == ModBuildings.archery.get() || type == ModBuildings.barracks.get()
            || type == ModBuildings.barracksTower.get() || type == ModBuildings.combatAcademy.get()
            || type == ModBuildings.guardTower.get() || type == ModBuildings.gateHouse.get()
            || type == ModBuildings.stable.get();
    }

    private static boolean isTrainingBuilding(IBuildingView building) {
        return building != null && building.getBuildingType() != null
            && (building.getBuildingType() == ModBuildings.combatAcademy.get()
                || building.getBuildingType() == ModBuildings.archery.get());
    }

    /**
     * Assigned apprentice count and module capacity for a training building, or null when the
     * building is not a Combat Academy / Archery.
     */
    private static int[] trainingCounts(IBuildingView building) {
        if (building == null || building.getBuildingType() == null) {
            return null;
        }
        ResourceLocation jobKey;
        if (building.getBuildingType() == ModBuildings.combatAcademy.get()) {
            jobKey = ModJobs.KNIGHT_TRAINING_ID;
        } else if (building.getBuildingType() == ModBuildings.archery.get()) {
            jobKey = ModJobs.ARCHER_TRAINING_ID;
        } else {
            return null;
        }
        Set<Integer> assigned = new LinkedHashSet<>();
        int capacity = 0;
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getJobEntry() == null || !jobKey.equals(module.getJobEntry().getKey())) {
                continue;
            }
            assigned.addAll(module.getAssignedCitizens());
            capacity += Math.max(0, module.getMaxInhabitants());
        }
        return new int[]{assigned.size(), capacity};
    }

    /**
     * Hire mode: a hut with at least one worker/assignment capacity and fewer assigned citizens
     * than that capacity. Combined hiring views repeat the same shared cap, so their maximum is
     * taken once rather than summed (same accounting as the map's worker tooltip).
     */
    private static boolean isHiringOpen(IBuildingView building) {
        if (building == null) {
            return false;
        }
        Set<Integer> workerIds = new HashSet<>();
        int combinedCapacity = 0;
        int otherCapacity = 0;
        boolean hasAssignmentModule = false;
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getJobEntry() != null
                && !includesJobInHiringMode(building, module.getJobEntry().getKey())) {
                continue;
            }
            int max = module.getMaxInhabitants();
            List<Integer> assigned = module.getAssignedCitizens();
            if (max <= 0 && assigned.isEmpty()) {
                continue;
            }
            hasAssignmentModule = true;
            workerIds.addAll(assigned);
            if (module instanceof CombinedHiringLimitModuleView) {
                combinedCapacity = Math.max(combinedCapacity, max);
            } else {
                otherCapacity += max;
            }
        }
        return hasAssignmentModule && otherCapacity + combinedCapacity > workerIds.size();
    }

    /**
     * Stable is treated as having exactly one job per hiring mode: Stablemaster in Hire and
     * Cavalry in Recruit. Stables are the only military building kept in Hire mode, so this hides
     * their Cavalry module there; Recruit mirrors it and hides Stablemaster.
     */
    public static boolean includesJobInHiringMode(IBuildingView building, ResourceLocation jobKey) {
        if (jobKey == null) {
            return false;
        }
        if (!isHiringMode() || building == null || !isStable(building)) {
            return true;
        }
        ResourceLocation expected = mode == Mode.RECRUIT
            ? ModJobs.CAVALRY_ID : ModJobs.STABLEMASTER_ID;
        return expected.equals(jobKey);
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
        if (mode == Mode.UPGRADE) {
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
        Set<BlockPos> decorationPositions = new LinkedHashSet<>();
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getClientBuildingManager() == null) {
                continue;
            }
            for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
                if (building.getBuildingLevel() > 0 && !building.hasWorkOrder() && !building.isDeconstructed()) {
                    positions.add(building.getID().immutable());
                }
            }
            for (IBuildingExtension extension : colony.getClientBuildingManager().getBuildingExtensions(
                candidate -> candidate instanceof PlantationField
            )) {
                if (extension instanceof PlantationField && !hasWorkOrderAt(colony, extension.getPosition())
                    && colony.getClientBuildingManager().getBuilding(extension.getPosition()) == null) {
                    positions.add(extension.getPosition().immutable());
                }
            }
            for (RemoteDecorationsResponseMessage.DecorationData decoration
                : RemoteBuildingData.decorations(colony.getDimension(), colony.getID())) {
                if (!hasWorkOrderAt(colony, decoration.pos())) {
                    positions.add(decoration.pos().immutable());
                    decorationPositions.add(decoration.pos().immutable());
                }
            }
        }
        lastRepairDecorationPositions = Set.copyOf(decorationPositions);
        RemoteBuildingData.requestRepairStatus(minecraft.level.dimension(), new ArrayList<>(positions));
    }

    /** Re-scan if a colony's decoration metadata arrived after the initial Repair scan. */
    public static void onDecorationsUpdated() {
        if (!isActive() || mode != Mode.REPAIR) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Set<BlockPos> decorationPositions = new LinkedHashSet<>();
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getClientBuildingManager() == null) {
                continue;
            }
            for (RemoteDecorationsResponseMessage.DecorationData decoration
                : RemoteBuildingData.decorations(colony.getDimension(), colony.getID())) {
                if (!hasWorkOrderAt(colony, decoration.pos())) {
                    decorationPositions.add(decoration.pos().immutable());
                }
            }
        }
        if (!decorationPositions.equals(lastRepairDecorationPositions)) {
            requestRepairScan();
        }
    }

    private static void enterPlanning(MapScreen screen) {
        if (!isSandTableUnlocked() || !isPlanningUnlocked()) {
            return;
        }
        Mode desired = lastPlanningMode == null || isDefenseSubmode(lastPlanningMode)
            ? Mode.UPGRADE : lastPlanningMode;
        if (!isModeUnlocked(desired)) {
            desired = Mode.UPGRADE;
        }
        if (!isModeUnlocked(desired)) {
            return;
        }
        beginMode(screen, desired);
    }

    private static void enterDefense(MapScreen screen) {
        if (!isSandTableUnlocked() || !isDefenseUnlocked()) {
            return;
        }
        Mode desired = lastDefenseMode == null || !isDefenseSubmode(lastDefenseMode)
            ? Mode.DEPLOY : lastDefenseMode;
        if (!isModeUnlocked(desired)) {
            desired = Mode.DEPLOY;
        }
        if (!isModeUnlocked(desired)) {
            return;
        }
        beginMode(screen, desired);
    }

    private static void beginMode(MapScreen screen, Mode newMode) {
        TroopCompositionPanel.close();
        mode = newMode;
        owner = screen;
        clearSelection();
        draggingScrollbar = false;
        draggingSelection = false;
        draggingUpgradeSlider = false;
        selectedBuilder = null;
        hoveredBuilder = -1;
        upgradeTarget = 1;
        deployOrderMode = DeployOrderMode.MOVE;
        builderMenuCollapsed = false;
        capturedPress = false;
        HutPicker.close();
        // Build pages must not depend on the ordinary decoration on/off filter for metadata.
        MapIcons.requestDecorationsRefresh();
        if (mode == Mode.REPAIR) {
            requestRepairScan();
        }
        if (mode == Mode.UPGRADE) {
            resetUpgradeTarget();
        }
        if (mode == Mode.LOGISTICS) {
            LogisticsPanel.onEnter();
        } else {
            LogisticsPanel.onExit();
        }
    }

    private static void setPlanningMode(MapScreen screen, Mode newMode) {
        if (mode == newMode || newMode == null || !isModeUnlocked(newMode)) {
            return;
        }
        TroopCompositionPanel.close();
        mode = newMode;
        owner = screen;
        clearSelection();
        draggingScrollbar = false;
        draggingSelection = false;
        draggingUpgradeSlider = false;
        capturedPress = false;
        if (newMode == Mode.UPGRADE || newMode == Mode.REPAIR) {
            MapIcons.requestDecorationsRefresh();
        }
        if (newMode == Mode.REPAIR) {
            requestRepairScan();
        }
        if (newMode == Mode.UPGRADE) {
            resetUpgradeTarget();
        }
        if (newMode == Mode.DEPLOY) {
            deployOrderMode = DeployOrderMode.MOVE;
        }
        if (newMode == Mode.LOGISTICS) {
            LogisticsPanel.onEnter();
        } else {
            LogisticsPanel.onExit();
        }
    }

    private static void exit() {
        TroopCompositionPanel.close();
        if (mode != null) {
            if (isDefenseSubmode(mode)) {
                lastDefenseMode = mode;
            } else {
                lastPlanningMode = mode;
            }
        }
        mode = null;
        owner = null;
        clearSelection();
        draggingScrollbar = false;
        draggingSelection = false;
        draggingUpgradeSlider = false;
        capturedPress = false;
        selectedBuilder = null;
        hoveredBuilder = -1;
        upgradeTarget = 1;
        hoveredMarker = null;
        hoveredRow = -1;
        hoveredDelete = false;
        hoveredArrow = false;
        hoveredVisibility = false;
        hoveredBuilder = -1;
        builderScrollOffset = 0;
        draggingBuilderScrollbar = false;
        defenseDragActive = false;
        defenseDragPoints.clear();
        deployStates.clear();
        latestDeployStateRequestId = -1;
        lastDeployStateSignature = "";
        formationEntries = List.of();
        formationCapacity = 0;
        lastFormationRequestTick = 0L;
        LogisticsPanel.onExit();
    }

    private static void clearSelection() {
        closeRenameDialog();
        hiringRedirect = null;
        selected.clear();
        focused = null;
        scrollOffset = 0;
        hoveredMarker = null;
        hoveredRow = -1;
        hoveredDelete = false;
        hoveredArrow = false;
        hoveredVisibility = false;
        hoveredBuilder = -1;
        builderScrollOffset = 0;
        draggingBuilderScrollbar = false;
        pressedLeftEntry = null;
        leftDragActive = false;
        hiringPopup = null;
        deployNotice = null;
        deployNoticeUntilTick = 0L;
        defenseDragActive = false;
        defenseDragPoints.clear();
        formationDetailId = -1;
        formationScrollOffset = 0;
        hoveredFormationIndex = -1;
        hoveredFormationAction = 0;
        hoveredFormationAdd = false;
        hoveredFormationBack = false;
        formationDraggingScrollbar = false;
        formationMissingBannerUntil = 0L;
        renameFormationId = -1;
        renameFormationInput = "";
        renameFormationCursor = 0;
        renameFormationAnchor = -1;
        deleteConfirmFormationId = -1;
        lastFormationRequestTick = 0L;
    }

    /** Called when the map screen is removed/replaced. */
    public static void reset() {
        exit();
    }

    private static void toggleSelected(MapIcon marker) {
        if (!isMarkerVisible(marker)) {
            return;
        }
        MarkerKey key = keyOf(marker);
        if (!selected.containsKey(key)) {
            if (!ResearchAccess.canUseMarker(marker)) {
                return;
            }
            selected.put(key, marker);
        } else {
            selected.remove(key);
            if (key.equals(focused)) {
                focused = null;
            }
        }
        clampScroll();
        resetUpgradeTarget();
        onFormationSelectionEdited();
    }

    private static void clearSelectedBuildingsByUser() {
        if (selected.isEmpty()) {
            return;
        }
        selected.clear();
        focused = null;
        scrollOffset = 0;
        hoveredRow = -1;
        hoveredDelete = false;
        hoveredVisibility = false;
        hoveredArrow = false;
        hoveredMarker = null;
        resetUpgradeTarget();
        onFormationSelectionEdited();
    }

    private static void toggleIconHidden(MapIcon marker) {
        if (!isInformationFilteringUnlocked()) {
            return;
        }
        boolean nowHidden = HiddenIcons.toggle(marker);
        if (nowHidden && isFilteringHiddenIcons()) {
            selected.remove(keyOf(marker));
            if (keyOf(marker).equals(focused)) {
                focused = null;
            }
            clampScroll();
            resetUpgradeTarget();
            onFormationSelectionEdited();
        }
    }

    private static boolean isFilteringHiddenIcons() {
        return owner != null && owner.view() != null && MapIconFilters.hidesMarkers(owner.view().layer());
    }

    /** Physical Shift (same rule as vanilla Screen#hasShiftDown) is reliable while a GUI is open. */
    private static boolean isSneakHeld() {
        return Screen.hasShiftDown();
    }

    private static void pruneSelection() {
        int before = selected.size();
        selected.values().removeIf(marker -> !isMarkerVisible(marker)
            || (isFilteringHiddenIcons() && HiddenIcons.isHidden(marker)));
        if (focused != null && !selected.containsKey(focused)) {
            focused = null;
        }
        clampScroll();
        if (selected.size() != before) {
            resetUpgradeTarget();
            onFormationSelectionEdited();
        }
    }

    private static List<MapIcon> currentEntries() {
        return List.copyOf(selected.values());
    }

    private static void resetUpgradeTarget() {
        if (mode != Mode.UPGRADE) {
            return;
        }
        if (!isLongTermProjectsUnlocked()) {
            upgradeTarget = 1;
            return;
        }
        int minimumLevel = Integer.MAX_VALUE;
        for (MapIcon marker : selected.values()) {
            if (marker.kind() == MapIcon.Kind.HUT) {
                IBuildingView building = IconLookup.building(marker);
                if (building != null) {
                    minimumLevel = Math.min(minimumLevel, building.getBuildingLevel());
                }
            } else if (marker.kind() == MapIcon.Kind.DECORATION) {
                RemoteDecorationsResponseMessage.DecorationData decoration =
                    RemoteBuildingData.decoration(marker.dimension(), marker.pos());
                if (decoration != null) {
                    int level = Utils.getBlueprintLevel(decoration.blueprintPath());
                    if (level >= 0) {
                        minimumLevel = Math.min(minimumLevel, level);
                    }
                }
            }
        }
        upgradeTarget = minimumLevel == Integer.MAX_VALUE
            ? 1
            : Math.max(1, Math.min(5, minimumLevel + 1));
    }

    private static List<BuilderChoice> builderChoices() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return List.of();
        }
        if (mode == Mode.DEPLOY) {
            return deployGuardChoices();
        }
        List<BuilderChoice> result = new ArrayList<>();
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getCitizens() == null) {
                continue;
            }
            for (ICitizenDataView citizen : colony.getCitizens().values()) {
                IJobView job = citizen.getJobView();
                ResourceLocation jobKey = job == null || job.getEntry() == null ? null : job.getEntry().getKey();
                if (isHiringMode()) {
                    if (citizen.isChild()) {
                        if (ModJobs.PUPIL_ID.equals(jobKey)) {
                            continue;
                        }
                        result.add(new BuilderChoice(
                            colony.getID(), citizen.getId(), citizen.getWorkBuilding(),
                            Component.literal(citizen.getName()), true, true, 4,
                            "coloniestrivia.citizen.out_of_school"
                        ));
                        continue;
                    }
                    String labelKey;
                    if (jobKey == null || ModJobs.PLACEHOLDER_ID.equals(jobKey)) {
                        labelKey = "coloniestrivia.citizen.unemployed";
                    } else if (ModJobs.STUDENT_ID.equals(jobKey)) {
                        labelKey = "coloniestrivia.citizen.student";
                    } else if (ModJobs.KNIGHT_TRAINING_ID.equals(jobKey)) {
                        labelKey = "coloniestrivia.citizen.knight_trainee";
                    } else if (ModJobs.ARCHER_TRAINING_ID.equals(jobKey)) {
                        labelKey = "coloniestrivia.citizen.archer_trainee";
                    } else {
                        continue;
                    }
                    int hireRank = ModJobs.PLACEHOLDER_ID.equals(jobKey) || jobKey == null ? 0
                        : ModJobs.STUDENT_ID.equals(jobKey) ? 1
                            : ModJobs.KNIGHT_TRAINING_ID.equals(jobKey) ? 2 : 3;
                    result.add(new BuilderChoice(
                        colony.getID(), citizen.getId(), citizen.getWorkBuilding(),
                        Component.literal(citizen.getName()), true, true, hireRank, labelKey
                    ));
                } else if (mode == Mode.HOUSING) {
                    BlockPos home = citizen.getHomeBuilding();
                    BlockPos work = citizen.getWorkBuilding();
                    String groupKey;
                    int housingRank;
                    if (home == null) {
                        groupKey = "coloniestrivia.citizen.homeless";
                        housingRank = 0;
                    } else if (work != null && Math.sqrt(home.distSqr(work)) > 80.0D) {
                        groupKey = "coloniestrivia.citizen.long_commute";
                        housingRank = 1;
                    } else {
                        continue;
                    }
                    result.add(new BuilderChoice(
                        colony.getID(), citizen.getId(), work,
                        Component.literal(citizen.getName()), true, true, housingRank, groupKey
                    ));
                } else if (mode == Mode.UPGRADE || mode == Mode.REPAIR) {
                    if (!ModJobs.BUILDER_ID.equals(jobKey)) {
                        continue;
                    }
                    int queueLength = builderQueueLength(colony, citizen.getWorkBuilding());
                    String statusKey = queueLength == 0
                        ? "coloniestrivia.builder.idle"
                        : queueLength < 5
                            ? "coloniestrivia.builder.working"
                            : "coloniestrivia.builder.busy";
                    int builderRank = queueLength == 0 ? 0 : queueLength < 5 ? 1 : 2;
                    result.add(new BuilderChoice(
                        colony.getID(), citizen.getId(), citizen.getWorkBuilding(),
                        Component.literal(citizen.getName()), true, true, builderRank, statusKey
                    ));
                }
            }
        }
        if (mode == Mode.UPGRADE || mode == Mode.REPAIR || isHiringMode() || mode == Mode.HOUSING) {
            result.sort(Comparator.comparingInt(BuilderChoice::sortRank)
                .thenComparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(BuilderChoice::colonyId)
                .thenComparingInt(BuilderChoice::citizenId));
        }
        return result;
    }

    private static int builderQueueLength(IColonyView colony, BlockPos builderHut) {
        if (builderHut == null) {
            return 0;
        }
        ensurePendingUpgradesLoaded();
        int count = 0;
        Iterable<IWorkOrderView> workOrders = colony.getWorkOrders();
        for (IWorkOrderView workOrder : colony.getWorkOrders()) {
            if (builderHut.equals(workOrder.getClaimedBy())) {
                count++;
            }
        }
        // Continuous upgrades only submit the next work order after the previous one completes.
        // Include the not-yet-submitted tail assigned to this builder so the busy/idle state of a
        // chained upgrade reflects the whole queue, not only the work orders currently visible.
        for (PendingUpgrade pending : PENDING_UPGRADES) {
            if (!pending.builderPos.equals(builderHut)) {
                continue;
            }
            int remaining = pending.kind == UpgradeKind.HUT
                ? pending.targetLevel - currentBuildingLevel(pending)
                : pending.targetLevel - pending.lastLevel;
            if (remaining <= 0) {
                continue;
            }
            int alreadyCounted = 0;
            for (IWorkOrderView workOrder : workOrders) {
                if (builderHut.equals(workOrder.getClaimedBy())
                    && pending.buildingPos.equals(workOrder.getLocation())) {
                    alreadyCounted++;
                }
            }
            count += Math.max(0, remaining - alreadyCounted);
        }
        return count;
    }

    private static int currentBuildingLevel(PendingUpgrade pending) {
        IBuildingView building = IColonyManager.getInstance().getBuildingView(
            pending.dimension, pending.buildingPos
        );
        return building == null ? pending.lastLevel : building.getBuildingLevel();
    }

    private static List<BuilderChoice> deployGuardChoices() {
        Map<String, BuilderChoice> result = new LinkedHashMap<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            IBuildingView building = IconLookup.building(marker);
            if (building == null || building.getColony() == null) {
                continue;
            }
            IColonyView colony = building.getColony();
            for (int citizenId : building.getAllAssignedCitizens()) {
                ICitizenDataView citizen = colony.getCitizen(citizenId);
                if (citizen == null) {
                    continue;
                }
                IJobView job = citizen.getJobView();
                if (job == null || job.getEntry() == null) {
                    continue;
                }
                ResourceLocation jobKey = job.getEntry().getKey();
                if (!GUARD_JOBS.contains(jobKey)) {
                    continue;
                }
                String key = colony.getID() + ":" + citizenId;
                result.putIfAbsent(key, new BuilderChoice(
                    colony.getID(), citizenId, building.getID().immutable(),
                    Component.literal(citizen.getName()), true, false,
                    guardJobSortRank(jobKey), "coloniestrivia.job." + jobKey.getPath()
                ));
            }
        }
        List<BuilderChoice> sorted = new ArrayList<>(result.values());
        sorted.sort(Comparator.comparingInt(BuilderChoice::sortRank)
            .thenComparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER)
            .thenComparingInt(BuilderChoice::colonyId)
            .thenComparingInt(BuilderChoice::citizenId));
        return List.copyOf(sorted);
    }

    private static int guardJobSortRank(ResourceLocation key) {
        if (key == null) {
            return 99;
        }
        return switch (key.getPath()) {
            case "knight" -> 0;
            case "huscarl" -> 1;
            case "ranger" -> 2;
            case "druid" -> 3;
            case "marksman" -> 4;
            case "cavalry" -> 5;
            default -> 99;
        };
    }

    private static boolean leftMenuVisible() {
        return isActive() && owner != null && owner.view() != null && mode != Mode.LOGISTICS;
    }

    private static Component leftMenuTitle() {
        return switch (mode) {
            case HIRE, RECRUIT -> Component.translatable("coloniestrivia.planner.left.unemployed");
            case HOUSING -> Component.translatable("coloniestrivia.planner.left.homeless");
            case DEPLOY -> Component.translatable("coloniestrivia.planner.left.guards");
            default -> Component.translatable("coloniestrivia.planner.builders");
        };
    }

    private static Component leftMenuEmpty() {
        return switch (mode) {
            case HIRE, RECRUIT -> Component.translatable("coloniestrivia.planner.left.unemployed.empty");
            case HOUSING -> Component.translatable("coloniestrivia.planner.left.homeless.empty");
            case DEPLOY -> Component.translatable("coloniestrivia.planner.left.guards.empty");
            default -> Component.translatable("coloniestrivia.planner.builders.empty");
        };
    }

    private static List<BuilderMenuRow> builderMenuRows(List<BuilderChoice> builders) {
        List<BuilderMenuRow> rows = new ArrayList<>();
        String currentGroup = null;
        for (int i = 0; i < builders.size(); i++) {
            BuilderChoice builder = builders.get(i);
            if (!builder.groupLabelKey().equals(currentGroup)) {
                currentGroup = builder.groupLabelKey();
                rows.add(new BuilderMenuRow(-1, hiringGroupTitle(currentGroup)));
            }
            rows.add(new BuilderMenuRow(i, null));
        }
        return rows;
    }

    private static Component hiringGroupTitle(String groupKey) {
        if (!isHiringMode() || !HIRING_GROUP_JOBS.containsKey(groupKey)) {
            return Component.translatable(groupKey);
        }
        ensureHiringGroupCounts();
        int[] counts = HIRING_GROUP_COUNTS.getOrDefault(groupKey, new int[2]);
        return Component.translatable("coloniestrivia.hiring.group_with_capacity",
            Component.translatable(groupKey), counts[0], counts[1]);
    }

    /**
     * Current job holders and total module capacity for library students and the two apprentice
     * jobs, across the colonies shown in the current map dimension.
     */
    private static void ensureHiringGroupCounts() {
        long now = System.currentTimeMillis();
        if (hiringGroupCountsAt != 0L && now - hiringGroupCountsAt >= 0L
            && now - hiringGroupCountsAt < 250L) {
            return;
        }
        hiringGroupCountsAt = now;
        HIRING_GROUP_COUNTS.clear();
        for (String groupKey : HIRING_GROUP_JOBS.keySet()) {
            HIRING_GROUP_COUNTS.put(groupKey, new int[2]);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony == null) {
                continue;
            }
            if (colony.getCitizens() != null) {
                for (ICitizenDataView citizen : colony.getCitizens().values()) {
                    if (citizen == null) {
                        continue;
                    }
                    IJobView jobView = citizen.getJobView();
                    ResourceLocation jobKey = jobView == null || jobView.getEntry() == null
                        ? null : jobView.getEntry().getKey();
                    if (jobKey == null) {
                        continue;
                    }
                    for (Map.Entry<String, ResourceLocation> entry : HIRING_GROUP_JOBS.entrySet()) {
                        if (jobKey.equals(entry.getValue())) {
                            HIRING_GROUP_COUNTS.get(entry.getKey())[0]++;
                            break;
                        }
                    }
                }
            }
            if (colony.getClientBuildingManager() == null) {
                continue;
            }
            for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
                if (building == null) {
                    continue;
                }
                for (IAssignmentModuleView module
                    : building.getModuleViews(IAssignmentModuleView.class)) {
                    if (module.getJobEntry() == null) {
                        continue;
                    }
                    ResourceLocation jobKey = module.getJobEntry().getKey();
                    for (Map.Entry<String, ResourceLocation> entry : HIRING_GROUP_JOBS.entrySet()) {
                        if (jobKey.equals(entry.getValue())) {
                            HIRING_GROUP_COUNTS.get(entry.getKey())[1] +=
                                Math.max(0, module.getMaxInhabitants());
                            break;
                        }
                    }
                }
            }
        }
    }

    private static int builderTotalRows(List<BuilderChoice> builders) {
        return builders.isEmpty() ? 1 : builderMenuRows(builders).size();
    }

    private static BuilderLayout builderLayout(MapScreen screen, List<BuilderChoice> builders) {
        Font font = Minecraft.getInstance().font;
        int titleWidth = font.width(leftMenuTitle());
        int width = Math.max(108, titleWidth + PADDING * 2 + 4 + BUILDER_COLLAPSE_SIZE);
        List<BuilderMenuRow> menuRows = builderMenuRows(builders);
        for (BuilderChoice builder : builders) {
            width = Math.max(width, Math.min(220,
                font.width(builder.name()) + PADDING * 2 + 6 + ARROW_SIZE + 4));
        }
        for (BuilderMenuRow row : menuRows) {
            if (row.isHeader()) {
                width = Math.max(width, Math.min(220, font.width(row.groupTitle()) + PADDING * 2 + 10));
            }
        }
        int maxRows = Math.max(1,
            (sidePanelMaxHeight(screen) - PADDING * 2 - BUILDER_TITLE_HEIGHT)
                / BUILDER_ROW_HEIGHT);
        int totalRows = builders.isEmpty() ? 1 : menuRows.size();
        boolean scrollable = totalRows > maxRows;
        int visibleRows = Math.max(1, Math.min(maxRows, totalRows));
        int scrollbarSpace = scrollable ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
        width += scrollbarSpace;
        int rowsTop = PANEL_TOP + PADDING + BUILDER_TITLE_HEIGHT;
        int trackX = 4 + width - PADDING - SCROLLBAR_WIDTH + 1;
        if (builderMenuCollapsed) {
            // Keep only the title row (and its + button); the scrollbar/body disappear.
            int collapsedHeight = PADDING * 2 + BUILDER_TITLE_HEIGHT;
            return new BuilderLayout(4, PANEL_TOP, width, collapsedHeight, rowsTop, 0,
                false, trackX, 0);
        }
        int height = scrollable
            ? sidePanelMaxHeight(screen)
            : PADDING * 2 + BUILDER_TITLE_HEIGHT + visibleRows * BUILDER_ROW_HEIGHT;
        int trackHeight = visibleRows * BUILDER_ROW_HEIGHT;
        return new BuilderLayout(4, PANEL_TOP, width, height, rowsTop, visibleRows,
            scrollable, trackX, trackHeight);
    }

    private static boolean insideBuilder(BuilderLayout layout, double mouseX, double mouseY) {
        return mouseX >= layout.x() && mouseX < layout.x() + layout.width()
            && mouseY >= layout.y() && mouseY < layout.y() + layout.height();
    }

    private static int builderContentRight(BuilderLayout layout) {
        return layout.x() + layout.width() - 1
            - (layout.scrollable() ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0);
    }

    private static int[] builderArrowRect(
        BuilderLayout layout, List<BuilderChoice> builders, int builderIndex
    ) {
        if (builderIndex < 0 || builderIndex >= builders.size() || layout.visibleRows() <= 0) {
            return null;
        }
        List<BuilderMenuRow> rows = builderMenuRows(builders);
        int rowPosition = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (!rows.get(i).isHeader() && rows.get(i).builderIndex() == builderIndex) {
                rowPosition = i;
                break;
            }
        }
        int displayRow = rowPosition - builderScrollOffset;
        if (rowPosition < 0 || displayRow < 0 || displayRow >= layout.visibleRows()) {
            return null;
        }
        int rowY = layout.rowsTop() + displayRow * BUILDER_ROW_HEIGHT;
        int ax = builderContentRight(layout) - ARROW_SIZE - 2;
        int ay = rowY + (BUILDER_ROW_HEIGHT - ARROW_SIZE) / 2;
        return new int[]{ax, ay};
    }

    private static boolean overBuilderArrow(
        BuilderLayout layout, List<BuilderChoice> builders, int builderIndex,
        double mouseX, double mouseY
    ) {
        int[] rect = builderArrowRect(layout, builders, builderIndex);
        return rect != null && mouseX >= rect[0] && mouseX < rect[0] + ARROW_SIZE
            && mouseY >= rect[1] && mouseY < rect[1] + ARROW_SIZE;
    }

    private static int builderCollapseX(BuilderLayout layout) {
        return layout.x() + layout.width() - PADDING - BUILDER_COLLAPSE_SIZE;
    }

    private static int builderCollapseY(BuilderLayout layout) {
        return layout.y() + PADDING;
    }

    private static boolean overBuilderCollapse(BuilderLayout layout, double mouseX, double mouseY) {
        int bx = builderCollapseX(layout);
        int by = builderCollapseY(layout);
        return mouseX >= bx && mouseX < bx + BUILDER_COLLAPSE_SIZE
            && mouseY >= by && mouseY < by + BUILDER_COLLAPSE_SIZE;
    }

    private static int builderRowAt(BuilderLayout layout, List<BuilderChoice> builders, double mouseX, double mouseY) {
        if (layout.visibleRows() <= 0) {
            return -1;
        }
        int contentRight = layout.x() + layout.width() - PADDING
            - (layout.scrollable() ? SCROLLBAR_GAP + SCROLLBAR_WIDTH : 0);
        if (builders.isEmpty() || mouseX < layout.x() + PADDING || mouseX >= contentRight) {
            return -1;
        }
        int relativeY = (int) mouseY - layout.rowsTop();
        if (relativeY < 0) {
            return -1;
        }
        int row = relativeY / BUILDER_ROW_HEIGHT;
        if (row >= layout.visibleRows()) {
            return -1;
        }
        int index = builderScrollOffset + row;
        List<BuilderMenuRow> rows = builderMenuRows(builders);
        if (index < 0 || index >= rows.size()) {
            return -1;
        }
        return rows.get(index).builderIndex();
    }

    private static int builderMaxScroll(List<BuilderChoice> builders, BuilderLayout layout) {
        return Math.max(0, builderTotalRows(builders) - layout.visibleRows());
    }

    private static void clampBuilderScroll(List<BuilderChoice> builders, BuilderLayout layout) {
        builderScrollOffset = Math.max(0, Math.min(builderMaxScroll(builders, layout), builderScrollOffset));
    }

    private static boolean builderScrollbarContains(BuilderLayout layout, double mouseX, double mouseY) {
        return layout.scrollable() && mouseX >= layout.trackX()
            && mouseX < layout.trackX() + SCROLLBAR_WIDTH
            && mouseY >= layout.rowsTop() && mouseY < layout.rowsTop() + layout.trackHeight();
    }

    private static int builderThumbHeight(List<BuilderChoice> builders, BuilderLayout layout) {
        if (layout.trackHeight() <= 0) {
            return 0;
        }
        int totalRows = builderTotalRows(builders);
        return Math.max(12, Math.min(layout.trackHeight(),
            layout.trackHeight() * layout.visibleRows() / totalRows));
    }

    private static void builderScrollFromMouse(BuilderLayout layout, List<BuilderChoice> builders, double mouseY) {
        int maxScroll = builderMaxScroll(builders, layout);
        if (maxScroll <= 0) {
            builderScrollOffset = 0;
            return;
        }
        int thumbHeight = builderThumbHeight(builders, layout);
        int travel = Math.max(1, layout.trackHeight() - thumbHeight);
        double relative = (mouseY - layout.rowsTop() - thumbHeight / 2.0D) / travel;
        builderScrollOffset = (int) Math.round(Math.max(0.0D, Math.min(1.0D, relative)) * maxScroll);
    }

    private static boolean sameBuilder(BuilderChoice first, BuilderChoice second) {
        return first != null && second != null
            && first.colonyId() == second.colonyId() && first.citizenId() == second.citizenId();
    }

    private static void syncSelectedBuilder(List<BuilderChoice> builders) {
        if (selectedBuilder != null && builders.stream().noneMatch(
            builder -> builder.builder() && sameBuilder(builder, selectedBuilder)
        )) {
            selectedBuilder = null;
        }
    }

    private static void renderBuilderMenu(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!leftMenuVisible()) {
            return;
        }
        if (formationMenuActive()) {
            renderFormationMenu(screen, graphics, mouseX, mouseY);
            return;
        }
        List<BuilderChoice> builders = builderChoices();
        syncSelectedBuilder(builders);
        BuilderLayout layout = builderLayout(screen, builders);
        clampBuilderScroll(builders, layout);
        Font font = Minecraft.getInstance().font;
        int x = layout.x();
        int y = layout.y();
        int w = layout.width();
        int h = layout.height();
        graphics.fill(x, y, x + w, y + h, BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
        int titleRight = builderCollapseX(layout) - 3;
        graphics.drawString(font, font.plainSubstrByWidth(leftMenuTitle().getString(),
            Math.max(8, titleRight - (x + PADDING))), x + PADDING, y + PADDING, TEXT_HOVER, false);
        renderBuilderCollapseButton(graphics, font, layout, mouseX, mouseY);
        if (builderMenuCollapsed) {
            return;
        }
        graphics.fill(x + PADDING, layout.rowsTop() - 2, x + w - PADDING, layout.rowsTop() - 1, TAB_BORDER);
        if (builders.isEmpty()) {
            graphics.drawString(font, leftMenuEmpty(),
                x + PADDING, layout.rowsTop() + 5, HINT, false);
            return;
        }
        int contentWidth = w - PADDING * 2 - 5
            - (layout.scrollable() ? SCROLLBAR_GAP + SCROLLBAR_WIDTH : 0);
        int highlightRight = builderContentRight(layout);
        List<BuilderMenuRow> menuRows = builderMenuRows(builders);
        int nameIndent = font.width(" ");
        for (int row = 0; row < layout.visibleRows(); row++) {
            int displayIndex = builderScrollOffset + row;
            if (displayIndex >= menuRows.size()) {
                break;
            }
            BuilderMenuRow menuRow = menuRows.get(displayIndex);
            int rowY = layout.rowsTop() + row * BUILDER_ROW_HEIGHT;
            if (menuRow.isHeader()) {
                String groupTitle = font.plainSubstrByWidth(
                    menuRow.groupTitle().getString(), Math.max(8, contentWidth - 2));
                graphics.drawString(font, groupTitle, x + PADDING + 1, rowY + 5, TEXT_HOVER, false);
                continue;
            }
            int builderIndex = menuRow.builderIndex();
            BuilderChoice builder = builders.get(builderIndex);
            boolean selectedRow = sameBuilder(builder, selectedBuilder);
            boolean hoveredRow = builderIndex == hoveredBuilder;
            if (selectedRow) {
                graphics.fill(x + 1, rowY, highlightRight, rowY + BUILDER_ROW_HEIGHT, 0x6633CC66);
            } else if (hoveredRow) {
                graphics.fill(x + 1, rowY, highlightRight, rowY + BUILDER_ROW_HEIGHT, HutPicker.HOVER_BACKGROUND);
            }
            if (selectedRow) {
                graphics.fill(x + 1, rowY, x + 3, rowY + BUILDER_ROW_HEIGHT, 0xFF35D06A);
            }
            int textX = x + PADDING + 3 + nameIndent;
            int maxNameWidth = Math.max(8, highlightRight - textX - ARROW_SIZE - 4);
            String name = font.plainSubstrByWidth(builder.name().getString(), maxNameWidth);
            graphics.drawString(font, name, textX, rowY + 5,
                selectedRow || hoveredRow ? TEXT_HOVER : TEXT, false);
            if (hoveredRow) {
                int ax = highlightRight - ARROW_SIZE - 2;
                int ay = rowY + (BUILDER_ROW_HEIGHT - ARROW_SIZE) / 2;
                graphics.fill(ax, ay, ax + ARROW_SIZE, ay + ARROW_SIZE,
                    hoveredBuilderArrow ? 0xFF39A64A : 0xFF2E7D32);
                String arrow = "→";
                graphics.drawString(font, arrow,
                    ax + (ARROW_SIZE - font.width(arrow)) / 2,
                    ay + (ARROW_SIZE - 8) / 2, TEXT_HOVER, false);
            }
        }
        if (layout.scrollable()) {
            int trackTop = layout.rowsTop();
            graphics.fill(layout.trackX(), trackTop,
                layout.trackX() + SCROLLBAR_WIDTH, trackTop + layout.trackHeight(), 0xFF303044);
            int thumbHeight = builderThumbHeight(builders, layout);
            int maxScroll = builderMaxScroll(builders, layout);
            int thumbY = trackTop + (maxScroll == 0 ? 0
                : (layout.trackHeight() - thumbHeight) * builderScrollOffset / maxScroll);
            graphics.fill(layout.trackX(), thumbY,
                layout.trackX() + SCROLLBAR_WIDTH, thumbY + thumbHeight,
                draggingBuilderScrollbar ? 0xFFFFFFFF : 0xFFB2B2D0);
        }
    }

    private static void renderBuilderCollapseButton(
        GuiGraphics graphics, Font font, BuilderLayout layout, int mouseX, int mouseY
    ) {
        int bx = builderCollapseX(layout);
        int by = builderCollapseY(layout);
        boolean hovered = overBuilderCollapse(layout, mouseX, mouseY);
        graphics.fill(bx, by, bx + BUILDER_COLLAPSE_SIZE, by + BUILDER_COLLAPSE_SIZE, TAB_BORDER);
        graphics.fill(bx + 1, by + 1, bx + BUILDER_COLLAPSE_SIZE - 1, by + BUILDER_COLLAPSE_SIZE - 1,
            hovered ? 0xFF3E3E86 : TAB_BACKGROUND);
        String glyph = builderMenuCollapsed ? "+" : "-";
        int gx = bx + (BUILDER_COLLAPSE_SIZE - font.width(glyph)) / 2;
        graphics.drawString(font, glyph, gx, by + 2, hovered ? TEXT_HOVER : TEXT, false);
    }

    // ---------------------------------------------------------------------
    // Formation left menu (Deploy, when no building is selected, or detail page)
    // ---------------------------------------------------------------------

    private static boolean formationMenuActive() {
        return mode == Mode.DEPLOY && isFormationTrainingUnlocked()
            && (formationDetailId >= 0 || selected.isEmpty());
    }

    private static RemoteFormationStateMessage.FormationEntry formationById(int id) {
        for (RemoteFormationStateMessage.FormationEntry formation : formationEntries) {
            if (formation.id() == id) {
                return formation;
            }
        }
        return null;
    }

    private static void pollFormationState(Minecraft minecraft, long now) {
        if (minecraft.level == null || !isActive() || owner == null || mode != Mode.DEPLOY
            || !isFormationTrainingUnlocked()) {
            return;
        }
        if (now - lastFormationRequestTick >= 20L) {
            lastFormationRequestTick = now;
            new RemoteFormationRequestMessage().sendToServer();
        }
    }

    private static void requestFormationStateSoon() {
        lastFormationRequestTick = 0L;
    }

    private static void onFormationSelectionEdited() {
        if (suppressFormationSelectionSync || formationDetailId < 0 || mode != Mode.DEPLOY) {
            return;
        }
        if (formationById(formationDetailId) == null) {
            return;
        }
        sendFormationAction(FormationAction.SET_MEMBERS, formationDetailId, "",
            formationMembersFromSelection());
    }

    private static void loadFormationDetailSelection(List<RemoteFormationStateMessage.MemberRef> members) {
        suppressFormationSelectionSync = true;
        try {
            selected.clear();
            focused = null;
            scrollOffset = 0;
            hoveredRow = -1;
            hoveredDelete = false;
            hoveredVisibility = false;
            hoveredArrow = false;
            hoveredMarker = null;
            if (members != null) {
                for (RemoteFormationStateMessage.MemberRef member : members) {
                    if (member == null || member.dimension() == null || member.pos() == null) {
                        continue;
                    }
                    ResourceKey<Level> dimension = ResourceKey.create(
                        Registries.DIMENSION, member.dimension()
                    );
                    MapIcon marker = MapIcons.findMarker(dimension, member.pos(), MapIcon.Kind.HUT);
                    if (marker != null && isMarkerVisible(marker)) {
                        selected.put(keyOf(marker), marker);
                    }
                }
            }
            clampScroll();
        } finally {
            suppressFormationSelectionSync = false;
        }
    }

    private static void enterFormationDetail(int id) {
        RemoteFormationStateMessage.FormationEntry formation = formationById(id);
        formationDetailId = id;
        formationScrollOffset = 0;
        hoveredFormationIndex = -1;
        hoveredFormationAction = 0;
        hoveredFormationAdd = false;
        hoveredFormationBack = false;
        loadFormationDetailSelection(formation == null ? List.of() : formation.members());
        requestFormationStateSoon();
    }

    private static void leaveFormationDetail() {
        suppressFormationSelectionSync = true;
        try {
            formationDetailId = -1;
            formationScrollOffset = 0;
            hoveredFormationIndex = -1;
            hoveredFormationAction = 0;
            hoveredFormationAdd = false;
            hoveredFormationBack = false;
            selected.clear();
            focused = null;
            scrollOffset = 0;
            hoveredRow = -1;
            hoveredDelete = false;
            hoveredVisibility = false;
            hoveredArrow = false;
            hoveredMarker = null;
        } finally {
            suppressFormationSelectionSync = false;
        }
    }

    public static void handleFormationState(
        List<RemoteFormationStateMessage.FormationEntry> entries, int capacity
    ) {
        formationEntries = List.copyOf(entries == null ? List.of() : entries);
        formationCapacity = Math.max(0, capacity);
        if (formationDetailId >= 0 && formationById(formationDetailId) == null) {
            formationDetailId = -1;
            formationScrollOffset = 0;
            selected.clear();
            focused = null;
        }
        if (renameFormationId >= 0 && formationById(renameFormationId) == null) {
            closeRenameDialog();
        }
        if (deleteConfirmFormationId >= 0 && formationById(deleteConfirmFormationId) == null) {
            deleteConfirmFormationId = -1;
        }
        formationScrollOffset = Math.max(0, formationScrollOffset);
    }

    private static Component formationMenuTitle() {
        if (formationDetailId >= 0) {
            RemoteFormationStateMessage.FormationEntry formation = formationById(formationDetailId);
            if (formation != null) {
                return Component.literal(formation.name());
            }
        }
        return Component.translatable("coloniestrivia.formation.title");
    }

    private static List<FormationMenuRow> formationRows() {
        List<FormationMenuRow> rows = new ArrayList<>();
        if (formationDetailId >= 0) {
            RemoteFormationStateMessage.FormationEntry formation = formationById(formationDetailId);
            boolean any = false;
            if (formation != null) {
                for (String path : GUARD_JOB_PATHS) {
                    List<RemoteFormationStateMessage.GuardEntry> members = new ArrayList<>();
                    for (RemoteFormationStateMessage.GuardEntry guard : formation.guards()) {
                        if (path.equals(guard.jobPath())) {
                            members.add(guard);
                        }
                    }
                    if (members.isEmpty()) {
                        continue;
                    }
                    members.sort(Comparator.comparing(
                            RemoteFormationStateMessage.GuardEntry::name,
                            String.CASE_INSENSITIVE_ORDER)
                        .thenComparingInt(RemoteFormationStateMessage.GuardEntry::colonyId)
                        .thenComparingInt(RemoteFormationStateMessage.GuardEntry::citizenId));
                    any = true;
                    rows.add(new FormationMenuRow(FormationRowKind.DETAIL_GROUP, -1,
                        Component.translatable("coloniestrivia.job." + path), FORMATION_NAME_HEIGHT));
                    for (RemoteFormationStateMessage.GuardEntry guard : members) {
                        rows.add(new FormationMenuRow(FormationRowKind.DETAIL_NAME, -1,
                            Component.literal(guard.name()), FORMATION_DETAIL_ROW_HEIGHT,
                            guard.colonyId(), guard.citizenId(), guard.dimension()));
                    }
                }
            }
            if (!any) {
                rows.add(new FormationMenuRow(FormationRowKind.DETAIL_EMPTY, -1,
                    Component.translatable("coloniestrivia.planner.left.guards.empty"), FORMATION_NAME_HEIGHT));
            }
            return rows;
        }
        if (formationEntries.isEmpty()) {
            rows.add(new FormationMenuRow(FormationRowKind.EMPTY, -1,
                Component.translatable("coloniestrivia.formation.empty"), FORMATION_NAME_HEIGHT));
        } else {
            for (int i = 0; i < formationEntries.size(); i++) {
                RemoteFormationStateMessage.FormationEntry formation = formationEntries.get(i);
                rows.add(new FormationMenuRow(FormationRowKind.LIST_NAME, i,
                    Component.literal(formation.name()), FORMATION_NAME_HEIGHT));
                for (Component line : formationCountLines(formation)) {
                    rows.add(new FormationMenuRow(FormationRowKind.LIST_COUNT, i, line, FORMATION_COUNT_HEIGHT));
                }
            }
        }
        rows.add(new FormationMenuRow(FormationRowKind.ADD, -1,
            Component.translatable("coloniestrivia.formation.add"), FORMATION_ADD_HEIGHT));
        return rows;
    }

    private static List<Component> formationCountLines(
        RemoteFormationStateMessage.FormationEntry formation
    ) {
        List<String> parts = new ArrayList<>();
        for (String path : GUARD_JOB_PATHS) {
            int count = 0;
            for (RemoteFormationStateMessage.GuardEntry guard : formation.guards()) {
                if (path.equals(guard.jobPath())) {
                    count++;
                }
            }
            if (count > 0) {
                parts.add(Component.translatable("coloniestrivia.formation.job_count",
                    count, Component.translatable("coloniestrivia.job." + path)).getString());
            }
        }
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < parts.size(); i += 3) {
            lines.add(Component.literal(String.join(" ",
                parts.subList(i, Math.min(i + 3, parts.size())))));
        }
        return lines;
    }

    private static FormationMenuLayout formationMenuLayout(
        MapScreen screen, List<FormationMenuRow> rows
    ) {
        Font font = Minecraft.getInstance().font;
        int titleWidth = font.width(formationMenuTitle());
        int width = Math.max(108, titleWidth + PADDING * 2 + 4 + BUILDER_COLLAPSE_SIZE);
        for (FormationMenuRow row : rows) {
            int extra = row.kind() == FormationRowKind.LIST_NAME
                ? 2 * FORMATION_ACTION_SIZE + 2 + 4
                : row.kind() == FormationRowKind.DETAIL_NAME ? ARROW_SIZE + 4 : 0;
            if (row.kind() == FormationRowKind.ADD) {
                width = Math.max(width, font.width(row.text()) + PADDING * 2 + 12);
            } else {
                width = Math.max(width, Math.min(240, font.width(row.text()) + PADDING * 2 + 12 + extra));
            }
        }
        int contentHeight = 0;
        for (FormationMenuRow row : rows) {
            contentHeight += row.height();
        }
        int maxContentHeight = Math.max(20,
            sidePanelMaxHeight(screen) - PADDING * 2 - BUILDER_TITLE_HEIGHT);
        boolean scrollable = contentHeight > maxContentHeight;
        int scrollbarSpace = scrollable ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
        width += scrollbarSpace;
        int rowsTop = PANEL_TOP + PADDING + BUILDER_TITLE_HEIGHT;
        int trackX = 4 + width - PADDING - SCROLLBAR_WIDTH + 1;
        if (formationDetailId < 0 && builderMenuCollapsed) {
            int collapsedHeight = PADDING * 2 + BUILDER_TITLE_HEIGHT;
            return new FormationMenuLayout(4, PANEL_TOP, width, collapsedHeight, rowsTop, 0,
                trackX, 0, contentHeight, false, width - PADDING * 2);
        }
        int viewportHeight = Math.min(contentHeight, maxContentHeight);
        int height = PADDING * 2 + BUILDER_TITLE_HEIGHT + viewportHeight;
        int contentWidth = width - PADDING * 2 - scrollbarSpace;
        return new FormationMenuLayout(4, PANEL_TOP, width, height, rowsTop, viewportHeight,
            trackX, viewportHeight, contentHeight, scrollable, contentWidth);
    }

    private static BuilderLayout formationCollapseAdapter(FormationMenuLayout layout) {
        return new BuilderLayout(layout.x(), layout.y(), layout.width(), layout.height(),
            layout.rowsTop(), 0, false, layout.trackX(), layout.trackHeight());
    }

    private static int formationContentRight(FormationMenuLayout layout) {
        return layout.x() + layout.width() - PADDING
            - (layout.scrollable() ? SCROLLBAR_GAP + SCROLLBAR_WIDTH : 0);
    }

    private static boolean insideFormationLayout(FormationMenuLayout layout, double mouseX, double mouseY) {
        return mouseX >= layout.x() && mouseX < layout.x() + layout.width()
            && mouseY >= layout.y() && mouseY < layout.y() + layout.height();
    }

    private static int formationMaxScroll(FormationMenuLayout layout) {
        return Math.max(0, layout.contentHeight() - layout.viewportHeight());
    }

    private static void clampFormationScroll(FormationMenuLayout layout) {
        formationScrollOffset = Math.max(0, Math.min(formationMaxScroll(layout), formationScrollOffset));
    }

    private static int formationThumbHeight(FormationMenuLayout layout) {
        if (!layout.scrollable() || layout.trackHeight() <= 0 || layout.contentHeight() <= 0) {
            return 0;
        }
        return Math.max(12, Math.min(layout.trackHeight(),
            layout.trackHeight() * layout.viewportHeight() / layout.contentHeight()));
    }

    private static boolean formationScrollbarContains(
        FormationMenuLayout layout, double mouseX, double mouseY
    ) {
        return layout.scrollable() && mouseX >= layout.trackX()
            && mouseX < layout.trackX() + SCROLLBAR_WIDTH
            && mouseY >= layout.rowsTop() && mouseY < layout.rowsTop() + layout.trackHeight();
    }

    private static void formationScrollFromMouse(FormationMenuLayout layout, double mouseY) {
        int maxScroll = formationMaxScroll(layout);
        if (maxScroll <= 0) {
            formationScrollOffset = 0;
            return;
        }
        int thumbHeight = formationThumbHeight(layout);
        int travel = Math.max(1, layout.trackHeight() - thumbHeight);
        double relative = (mouseY - layout.rowsTop() - thumbHeight / 2.0D) / travel;
        formationScrollOffset = (int) Math.round(Math.max(0.0D, Math.min(1.0D, relative)) * maxScroll);
    }

    private static int formationActionX(FormationMenuLayout layout, int actionIndex) {
        return formationContentRight(layout) - (2 * FORMATION_ACTION_SIZE + 2)
            + actionIndex * FORMATION_ACTION_STEP;
    }

    private static int formationDetailArrowX(FormationMenuLayout layout) {
        return formationContentRight(layout) - ARROW_SIZE - 2;
    }

    private static int[] formationBackButtonRect(
        FormationMenuLayout layout, List<FormationMenuRow> rows
    ) {
        if (formationDetailId < 0) {
            return null;
        }
        BuilderLayout adapter = formationCollapseAdapter(layout);
        return new int[]{builderCollapseX(adapter), builderCollapseY(adapter)};
    }

    private static int formationActionAt(
        FormationMenuLayout layout, int nameRowY, double mouseX, double mouseY
    ) {
        int by = nameRowY + (FORMATION_NAME_HEIGHT - FORMATION_ACTION_SIZE) / 2;
        if (mouseY < by || mouseY >= by + FORMATION_ACTION_SIZE) {
            return 0;
        }
        for (int i = 0; i < 2; i++) {
            int bx = formationActionX(layout, i);
            if (mouseX >= bx && mouseX < bx + FORMATION_ACTION_SIZE) {
                return i + 1;
            }
        }
        return 0;
    }

    private static void updateFormationHover(
        FormationMenuLayout layout, List<FormationMenuRow> rows, int mouseX, int mouseY
    ) {
        hoveredFormationIndex = -1;
        hoveredFormationAction = 0;
        hoveredFormationAdd = false;
        hoveredFormationBack = false;
        boolean detail = formationDetailId >= 0;
        if ((!detail && builderMenuCollapsed) || !insideFormationLayout(layout, mouseX, mouseY)) {
            return;
        }
        int[] back = formationBackButtonRect(layout, rows);
        if (back != null && mouseX >= back[0] && mouseX < back[0] + BUILDER_COLLAPSE_SIZE
            && mouseY >= back[1] && mouseY < back[1] + BUILDER_COLLAPSE_SIZE) {
            hoveredFormationBack = true;
            return;
        }
        if (mouseY < layout.rowsTop() || mouseY >= layout.rowsTop() + layout.viewportHeight()) {
            return;
        }
        int y = layout.rowsTop() - formationScrollOffset;
        for (FormationMenuRow row : rows) {
            int top = y;
            int bottom = y + row.height();
            y = bottom;
            if (mouseY < top || mouseY >= bottom) {
                continue;
            }
            if (row.kind() == FormationRowKind.LIST_NAME || row.kind() == FormationRowKind.LIST_COUNT) {
                hoveredFormationIndex = row.formationIndex();
                if (row.kind() == FormationRowKind.LIST_NAME) {
                    hoveredFormationAction = formationActionAt(layout, top, mouseX, mouseY);
                }
            } else if (row.kind() == FormationRowKind.ADD) {
                int bx = layout.x() + PADDING;
                int by = top + 3;
                hoveredFormationAdd = mouseX >= bx && mouseX < bx + layout.contentWidth()
                    && mouseY >= by && mouseY < by + TAB_HEIGHT;
            }
            break;
        }
    }

    private static void renderFormationMenu(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY
    ) {
        List<FormationMenuRow> rows = formationRows();
        FormationMenuLayout layout = formationMenuLayout(screen, rows);
        clampFormationScroll(layout);
        Font font = Minecraft.getInstance().font;
        int x = layout.x();
        int y = layout.y();
        int w = layout.width();
        int h = layout.height();
        graphics.fill(x, y, x + w, y + h, BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
        BuilderLayout collapseAdapter = formationCollapseAdapter(layout);
        int titleRight = builderCollapseX(collapseAdapter) - 3;
        graphics.drawString(font, font.plainSubstrByWidth(formationMenuTitle().getString(),
            Math.max(8, titleRight - (x + PADDING))), x + PADDING, y + PADDING, TEXT_HOVER, false);
        boolean detail = formationDetailId >= 0;
        if (detail) {
            int backX = builderCollapseX(collapseAdapter);
            int backY = builderCollapseY(collapseAdapter);
            int backSize = BUILDER_COLLAPSE_SIZE;
            graphics.fill(backX, backY, backX + backSize, backY + backSize,
                hoveredFormationBack ? 0xFFFFE04D : 0xFFD8A31A);
            String arrow = "←";
            graphics.drawString(font, arrow,
                backX + (backSize - font.width(arrow)) / 2,
                backY + (backSize - 8) / 2, 0xFF201800, false);
        } else {
            renderBuilderCollapseButton(graphics, font, collapseAdapter, mouseX, mouseY);
        }
        if (!detail && builderMenuCollapsed) {
            return;
        }
        graphics.fill(x + PADDING, layout.rowsTop() - 2, x + w - PADDING, layout.rowsTop() - 1, TAB_BORDER);
        int contentRight = formationContentRight(layout);
        int indent = font.width(" ");
        boolean formationCitizenArrowHovered = false;
        graphics.enableScissor(x, layout.rowsTop(), x + w, layout.rowsTop() + layout.viewportHeight());
        try {
            int rowY = layout.rowsTop() - formationScrollOffset;
            for (FormationMenuRow row : rows) {
                int top = rowY;
                rowY += row.height();
                if (rowY <= layout.rowsTop() || top >= layout.rowsTop() + layout.viewportHeight()) {
                    continue;
                }
                switch (row.kind()) {
                    case LIST_NAME -> {
                        boolean hovered = row.formationIndex() == hoveredFormationIndex;
                        if (hovered) {
                            graphics.fill(x + 1, top, contentRight, top + row.height(), 0x803E3E86);
                        }
                        int textX = x + PADDING + 1;
                        int maxText = Math.max(8, contentRight - textX - 2 * FORMATION_ACTION_SIZE - 8);
                        graphics.drawString(font, font.plainSubstrByWidth(row.text().getString(), maxText),
                            textX, top + 5, hovered ? TEXT_HOVER : TEXT, false);
                        if (hovered) {
                            RemoteFormationStateMessage.FormationEntry formation =
                                formationEntries.get(row.formationIndex());
                            renderFormationActions(graphics, font, layout, top, formation);
                        }
                    }
                    case LIST_COUNT -> {
                        boolean hovered = row.formationIndex() == hoveredFormationIndex;
                        graphics.drawString(font, font.plainSubstrByWidth(row.text().getString(),
                            Math.max(8, layout.contentWidth() - indent - 4)),
                            x + PADDING + 3 + indent, top + 3, hovered ? TEXT_HOVER : TEXT, false);
                    }
                    case DETAIL_GROUP -> {
                        graphics.drawString(font, font.plainSubstrByWidth(row.text().getString(),
                            Math.max(8, layout.contentWidth() - FORMATION_ACTION_SIZE - 8)),
                            x + PADDING + 1, top + 5, TEXT_HOVER, false);
                    }
                    case DETAIL_NAME -> {
                        int textX = x + PADDING + 3 + indent;
                        boolean hovered = mouseX >= x + PADDING && mouseX < contentRight
                            && mouseY >= top && mouseY < top + row.height();
                        int maxText = Math.max(8, contentRight - textX - ARROW_SIZE - 4);
                        graphics.drawString(font,
                            font.plainSubstrByWidth(row.text().getString(), maxText),
                            textX, top + 4, hovered ? TEXT_HOVER : TEXT, false);
                        if (hovered) {
                            int ax = formationDetailArrowX(layout);
                            int ay = top + (row.height() - ARROW_SIZE) / 2;
                            boolean overArrow = mouseX >= ax && mouseX < ax + ARROW_SIZE
                                && mouseY >= ay && mouseY < ay + ARROW_SIZE;
                            formationCitizenArrowHovered = overArrow;
                            graphics.fill(ax, ay, ax + ARROW_SIZE, ay + ARROW_SIZE,
                                overArrow ? 0xFF39A64A : 0xFF2E7D32);
                            String arrow = "→";
                            graphics.drawString(font, arrow,
                                ax + (ARROW_SIZE - font.width(arrow)) / 2,
                                ay + (ARROW_SIZE - 8) / 2, TEXT_HOVER, false);
                        }
                    }
                    case EMPTY, DETAIL_EMPTY -> graphics.drawString(font,
                        font.plainSubstrByWidth(row.text().getString(), Math.max(8, layout.contentWidth() - 4)),
                        x + PADDING + 3, top + 5, HINT, false);
                    case ADD -> drawTab(graphics, font, x + PADDING, top + 3, layout.contentWidth(),
                        row.text(), hoveredFormationAdd);
                }
            }
        } finally {
            graphics.disableScissor();
        }
        if (layout.scrollable()) {
            int trackTop = layout.rowsTop();
            graphics.fill(layout.trackX(), trackTop, layout.trackX() + SCROLLBAR_WIDTH,
                trackTop + layout.trackHeight(), 0xFF303044);
            int thumbHeight = formationThumbHeight(layout);
            int maxScroll = formationMaxScroll(layout);
            int thumbY = trackTop + (maxScroll == 0 ? 0
                : (layout.trackHeight() - thumbHeight) * formationScrollOffset / maxScroll);
            graphics.fill(layout.trackX(), thumbY, layout.trackX() + SCROLLBAR_WIDTH,
                thumbY + thumbHeight, formationDraggingScrollbar ? 0xFFFFFFFF : 0xFFB2B2D0);
        }
        if (hoveredFormationAdd) {
            Minecraft minecraft = Minecraft.getInstance();
            long now = minecraft.level == null ? 0L : minecraft.level.getGameTime();
            boolean freeSlot = minecraft.player != null
                && (minecraft.player.isCreative() || formationEntries.size() < formationCapacity);
            String key;
            if (freeSlot) {
                key = "coloniestrivia.formation.add.free_tooltip";
            } else if (now < formationMissingBannerUntil) {
                key = "coloniestrivia.formation.missing_banner";
            } else {
                key = "coloniestrivia.formation.add.tooltip";
            }
            screen.setTooltipForNextRenderPass(Component.translatable(key));
        } else if (hoveredFormationIndex >= 0 && hoveredFormationIndex < formationEntries.size()) {
            if (hoveredFormationAction == 1) {
                screen.setTooltipForNextRenderPass(Component.translatable("coloniestrivia.formation.tooltip.rename"));
            } else if (hoveredFormationAction == 2) {
                screen.setTooltipForNextRenderPass(Component.translatable("coloniestrivia.formation.tooltip.delete"));
            }
        } else if (formationCitizenArrowHovered) {
            screen.setTooltipForNextRenderPass(Component.translatable(
                "coloniestrivia.planner.tooltip.citizen_info"));
        }
    }

    private static void renderFormationActions(
        GuiGraphics graphics, Font font, FormationMenuLayout layout, int rowTop,
        RemoteFormationStateMessage.FormationEntry formation
    ) {
        int by = rowTop + (FORMATION_NAME_HEIGHT - FORMATION_ACTION_SIZE) / 2;
        int renameX = formationActionX(layout, 0);
        graphics.fill(renameX, by, renameX + FORMATION_ACTION_SIZE, by + FORMATION_ACTION_SIZE,
            hoveredFormationAction == 1 ? 0xFFFFD24D : 0xFFD8A31A);
        graphics.blit(EDIT_ICON, renameX, by, 0, 0,
            FORMATION_ACTION_SIZE, FORMATION_ACTION_SIZE,
            FORMATION_ACTION_SIZE, FORMATION_ACTION_SIZE);
        int deleteX = formationActionX(layout, 1);
        graphics.fill(deleteX, by, deleteX + FORMATION_ACTION_SIZE, by + FORMATION_ACTION_SIZE,
            hoveredFormationAction == 2 ? 0xFFB03A3A : DELETE_BACKGROUND);
        graphics.drawString(font, "×",
            deleteX + (FORMATION_ACTION_SIZE - font.width("×")) / 2,
            by + (FORMATION_ACTION_SIZE - 8) / 2, TEXT_HOVER, false);
    }

    private static boolean formationMouseClicked(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        List<FormationMenuRow> rows = formationRows();
        FormationMenuLayout layout = formationMenuLayout(screen, rows);
        clampFormationScroll(layout);
        if (button != 0) {
            return true;
        }
        BuilderLayout collapseAdapter = formationCollapseAdapter(layout);
        if (overBuilderCollapse(collapseAdapter, mouseX, mouseY)) {
            if (formationDetailId >= 0) {
                leaveFormationDetail();
                return true;
            }
            builderMenuCollapsed = !builderMenuCollapsed;
            formationDraggingScrollbar = false;
            formationScrollOffset = 0;
            hoveredFormationIndex = -1;
            hoveredFormationAction = 0;
            hoveredFormationAdd = false;
            hoveredFormationBack = false;
            return true;
        }
        if (formationDetailId < 0 && builderMenuCollapsed) {
            return true;
        }
        if (formationScrollbarContains(layout, mouseX, mouseY)) {
            formationDraggingScrollbar = true;
            formationScrollFromMouse(layout, mouseY);
            return true;
        }
        if (!insideFormationLayout(layout, mouseX, mouseY)
            || mouseY < layout.rowsTop() || mouseY >= layout.rowsTop() + layout.viewportHeight()) {
            return true;
        }
        int rowY = layout.rowsTop() - formationScrollOffset;
        for (FormationMenuRow row : rows) {
            int top = rowY;
            int bottom = rowY + row.height();
            rowY = bottom;
            if (mouseY < top || mouseY >= bottom) {
                continue;
            }
            if (row.kind() == FormationRowKind.ADD) {
                int bx = layout.x() + PADDING;
                int by = top + 3;
                if (mouseX >= bx && mouseX < bx + layout.contentWidth()
                    && mouseY >= by && mouseY < by + TAB_HEIGHT) {
                    handleFormationAdd();
                }
                return true;
            }
            if (row.kind() == FormationRowKind.LIST_NAME) {
                int action = formationActionAt(layout, top, mouseX, mouseY);
                RemoteFormationStateMessage.FormationEntry formation = formationEntries.get(row.formationIndex());
                if (action == 1) {
                    openRenameDialog(screen, formation);
                } else if (action == 2) {
                    closeRenameDialog();
                    deleteConfirmFormationId = formation.id();
                } else {
                    enterFormationDetail(formation.id());
                }
                return true;
            }
            if (row.kind() == FormationRowKind.LIST_COUNT) {
                if (row.formationIndex() >= 0 && row.formationIndex() < formationEntries.size()) {
                    enterFormationDetail(formationEntries.get(row.formationIndex()).id());
                }
                return true;
            }
            if (row.kind() == FormationRowKind.DETAIL_NAME) {
                int ax = formationDetailArrowX(layout);
                int ay = top + (row.height() - ARROW_SIZE) / 2;
                if (mouseX >= ax && mouseX < ax + ARROW_SIZE
                    && mouseY >= ay && mouseY < ay + ARROW_SIZE) {
                    openFormationCitizen(row);
                }
                return true;
            }
            return true;
        }
        return true;
    }

    private static List<RemoteFormationStateMessage.MemberRef> formationMembersFromSelection() {
        List<RemoteFormationStateMessage.MemberRef> members = new ArrayList<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            members.add(new RemoteFormationStateMessage.MemberRef(
                marker.colonyId(), marker.pos().immutable(), marker.dimension().location()
            ));
        }
        return members;
    }

    private static boolean hasFormationBanner() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return false;
        }
        var inventory = minecraft.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.is(ModItems.bannerRallyGuards)) {
                return true;
            }
        }
        return false;
    }

    private static void handleFormationAdd() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        boolean freeSlot = minecraft.player.isCreative()
            || formationEntries.size() < formationCapacity;
        if (!freeSlot) {
            if (!hasFormationBanner()) {
                long now = minecraft.level == null ? 0L : minecraft.level.getGameTime();
                formationMissingBannerUntil = now + 20L;
                return;
            }
        }
        sendFormationAction(FormationAction.CREATE, 0, "", List.of());
    }

    private static void sendFormationAction(
        int action, int formationId, String name,
        List<RemoteFormationStateMessage.MemberRef> members
    ) {
        if (!isFormationTrainingUnlocked()) {
            return;
        }
        new RemoteFormationActionMessage(action, formationId, name, members).sendToServer();
        requestFormationStateSoon();
    }

    private static final class FormationAction {
        private static final int CREATE = 0;
        private static final int RENAME = 1;
        private static final int DELETE = 2;
        private static final int SET_MEMBERS = 3;
        private static final int ADD_MEMBERS = 4;
    }

    private static void applyFormationHotkey(int zeroBasedIndex, boolean append) {
        if (!isFormationTrainingUnlocked()) {
            return;
        }
        RemoteFormationStateMessage.FormationEntry formation = formationById(zeroBasedIndex + 1);
        if (formation == null) {
            return;
        }
        List<RemoteFormationStateMessage.MemberRef> selectedMembers = formationMembersFromSelection();
        if (append && selectedMembers.isEmpty()) {
            enterFormationDetail(formation.id());
            return;
        }
        List<RemoteFormationStateMessage.MemberRef> result = new ArrayList<>();
        if (append) {
            result.addAll(formation.members());
            for (RemoteFormationStateMessage.MemberRef member : selectedMembers) {
                if (!result.contains(member)) {
                    result.add(member);
                }
            }
        } else {
            result.addAll(selectedMembers);
        }
        sendFormationAction(append ? FormationAction.ADD_MEMBERS : FormationAction.SET_MEMBERS,
            formation.id(), "", selectedMembers);
        formationDetailId = formation.id();
        formationScrollOffset = 0;
        hoveredFormationIndex = -1;
        hoveredFormationAction = 0;
        hoveredFormationAdd = false;
        hoveredFormationBack = false;
        loadFormationDetailSelection(result);
        requestFormationStateSoon();
    }

    /** Dialog keyboard input (rename/delete confirmation). Called from MapScreen keyPressed. */
    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!isSandTableUnlocked()) {
            return false;
        }
        if (isActive() && mode == Mode.RECRUIT
            && TroopCompositionPanel.handleKeyPressed(key, scanCode, modifiers)) {
            return true;
        }
        if (isActive() && mode == Mode.LOGISTICS
            && LogisticsPanel.handleKeyPressed(key, scanCode, modifiers)) {
            return true;
        }
        if (renameFormationId >= 0) {
            if (key == KEY_ESCAPE) {
                closeRenameDialog();
            } else if (key == KEY_ENTER || key == KEY_KP_ENTER) {
                confirmFormationRename();
            } else if (renameEditBox != null) {
                renameEditBox.keyPressed(key, scanCode, modifiers);
            }
            return true;
        }
        if (deleteConfirmFormationId >= 0) {
            if (key == KEY_ESCAPE) {
                deleteConfirmFormationId = -1;
            } else if (key == KEY_ENTER || key == KEY_KP_ENTER) {
                confirmFormationDelete();
            }
            return true;
        }
        if (isActive() && mode == Mode.DEPLOY && hiringPopup == null && isFormationTrainingUnlocked()
            && key >= 49 && key <= 57) {
            int index = key - 49;
            boolean ctrl = (modifiers & MOD_CONTROL) != 0;
            boolean shift = (modifiers & MOD_SHIFT) != 0;
            if (ctrl && !shift) {
                applyFormationHotkey(index, false);
                return true;
            }
            if (shift && !ctrl) {
                applyFormationHotkey(index, true);
                return true;
            }
        }
        return handleEscape(key);
    }

    /** Character input while the rename dialog is open. Registered via ScreenEvent.CharacterTyped.Pre. */
    public static boolean handleCharTyped(char character, int modifiers) {
        if (!isSandTableUnlocked()) {
            return false;
        }
        if (isActive() && mode == Mode.RECRUIT
            && TroopCompositionPanel.handleCharTyped(character, modifiers)) {
            return true;
        }
        if (isActive() && mode == Mode.LOGISTICS
            && LogisticsPanel.handleCharTyped(character, modifiers)) {
            return true;
        }
        if (renameFormationId >= 0) {
            if (renameEditBox != null) {
                renameEditBox.charTyped(character, modifiers);
            } else if (!Character.isISOControl(character)) {
                renameInsertText(String.valueOf(character));
            }
            return true;
        }
        return deleteConfirmFormationId >= 0;
    }

    private static void openRenameDialog(
        MapScreen screen, RemoteFormationStateMessage.FormationEntry formation
    ) {
        closeRenameDialog();
        renameFormationId = formation.id();
        deleteConfirmFormationId = -1;
        renameFormationInput = formation.name();
        renameFormationCursor = renameFormationInput.length();
        renameFormationAnchor = -1;
        // A borderless EditBox draws its text at (x, y) with no padding; inset it inside our field.
        int x = Math.max(0, (screen.width - FORMATION_DIALOG_WIDTH) / 2) + 16;
        int y = Math.max(0, (screen.height - formationDialogHeight()) / 2) + 31;
        int width = FORMATION_DIALOG_WIDTH - 32;
        EditBox box = new EditBox(Minecraft.getInstance().font, x, y, width, 12,
            Component.translatable("coloniestrivia.formation.dialog.rename"));
        box.setBordered(false);
        box.setMaxLength(48);
        box.setTextColor(TEXT_HOVER);
        box.setTextColorUneditable(TEXT_HOVER);
        box.setValue(formation.name());
        box.moveCursorToEnd(false);
        box.setFocused(true);
        renameEditBox = box;
        ((ScreenAccessor) (Object) screen).coloniestrivia$addRenderableWidget(box);
        screen.setFocused(box);
    }

    private static void closeRenameDialog() {
        if (renameEditBox != null) {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                ((ScreenAccessor) (Object) screen).coloniestrivia$removeWidget(renameEditBox);
                if (screen.getFocused() == renameEditBox) {
                    screen.setFocused(null);
                }
            }
            renameEditBox.setFocused(false);
            renameEditBox = null;
        }
        renameFormationId = -1;
        renameFormationInput = "";
        renameFormationCursor = 0;
        renameFormationAnchor = -1;
    }

    private static void handleFormationRenameKey(int key, int modifiers) {
        boolean ctrl = (modifiers & MOD_CONTROL) != 0;
        boolean shift = (modifiers & MOD_SHIFT) != 0;
        int length = renameFormationInput.length();
        renameFormationCursor = Math.max(0, Math.min(renameFormationCursor, length));
        if (ctrl && key == KEY_A) {
            renameFormationAnchor = 0;
            renameFormationCursor = length;
            return;
        }
        if (ctrl && key == KEY_C) {
            String selected = renameSelectedText();
            if (!selected.isEmpty()) {
                Minecraft.getInstance().keyboardHandler.setClipboard(selected);
            }
            return;
        }
        if (ctrl && key == KEY_X) {
            String selected = renameSelectedText();
            if (!selected.isEmpty()) {
                Minecraft.getInstance().keyboardHandler.setClipboard(selected);
                renameDeleteSelection();
            }
            return;
        }
        if (ctrl && key == KEY_V) {
            String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
            renameInsertText(clipboard);
            return;
        }
        if (key == KEY_BACKSPACE) {
            if (!renameDeleteSelection() && renameFormationCursor > 0) {
                int previous = renameFormationInput.offsetByCodePoints(renameFormationCursor, -1);
                renameDeleteRange(previous, renameFormationCursor);
            }
            return;
        }
        if (key == KEY_DELETE) {
            if (!renameDeleteSelection() && renameFormationCursor < length) {
                int next = renameFormationInput.offsetByCodePoints(renameFormationCursor, 1);
                renameDeleteRange(renameFormationCursor, next);
            }
            return;
        }
        if (key == KEY_LEFT) {
            if (renameFormationCursor > 0) {
                renameMoveCursor(renameFormationInput.offsetByCodePoints(renameFormationCursor, -1), shift);
            } else if (!shift) {
                renameFormationAnchor = -1;
            }
            return;
        }
        if (key == KEY_RIGHT) {
            if (renameFormationCursor < length) {
                renameMoveCursor(renameFormationInput.offsetByCodePoints(renameFormationCursor, 1), shift);
            } else if (!shift) {
                renameFormationAnchor = -1;
            }
            return;
        }
        if (key == KEY_HOME) {
            renameMoveCursor(0, shift);
            return;
        }
        if (key == KEY_END) {
            renameMoveCursor(length, shift);
        }
    }

    private static void renameMoveCursor(int position, boolean extendSelection) {
        int clamped = Math.max(0, Math.min(renameFormationInput.length(), position));
        if (extendSelection) {
            if (renameFormationAnchor < 0) {
                renameFormationAnchor = renameFormationCursor;
            }
            renameFormationCursor = clamped;
            if (renameFormationAnchor == renameFormationCursor) {
                renameFormationAnchor = -1;
            }
        } else {
            renameFormationAnchor = -1;
            renameFormationCursor = clamped;
        }
    }

    private static String renameSelectedText() {
        int start = Math.min(renameFormationCursor, renameFormationAnchor);
        int end = Math.max(renameFormationCursor, renameFormationAnchor);
        if (renameFormationAnchor < 0 || start < 0 || end > renameFormationInput.length() || start >= end) {
            return "";
        }
        return renameFormationInput.substring(start, end);
    }

    private static boolean renameDeleteSelection() {
        if (renameFormationAnchor < 0 || renameFormationAnchor == renameFormationCursor) {
            return false;
        }
        int start = Math.min(renameFormationCursor, renameFormationAnchor);
        int end = Math.max(renameFormationCursor, renameFormationAnchor);
        renameDeleteRange(start, end);
        return true;
    }

    private static void renameDeleteRange(int start, int end) {
        int length = renameFormationInput.length();
        int from = Math.max(0, Math.min(start, length));
        int to = Math.max(from, Math.min(end, length));
        renameFormationInput = renameFormationInput.substring(0, from)
            + renameFormationInput.substring(to);
        renameFormationCursor = from;
        renameFormationAnchor = -1;
    }

    private static void renameInsertText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < text.length() && cleaned.length() < 48; i++) {
            char c = text.charAt(i);
            if (!Character.isISOControl(c)) {
                cleaned.append(c);
            }
        }
        if (cleaned.isEmpty()) {
            return;
        }
        renameDeleteSelection();
        int available = 48 - renameFormationInput.length();
        if (available <= 0) {
            return;
        }
        String insert = cleaned.substring(0, Math.min(available, cleaned.length()));
        int cursor = Math.max(0, Math.min(renameFormationCursor, renameFormationInput.length()));
        renameFormationInput = renameFormationInput.substring(0, cursor) + insert
            + renameFormationInput.substring(cursor);
        renameFormationCursor = cursor + insert.length();
        renameFormationAnchor = -1;
    }

    private static void confirmFormationRename() {
        int id = renameFormationId;
        String name = (renameEditBox != null ? renameEditBox.getValue() : renameFormationInput).trim();
        closeRenameDialog();
        if (id >= 0 && !name.isEmpty()) {
            sendFormationAction(FormationAction.RENAME, id, name, List.of());
        }
    }

    private static void confirmFormationDelete() {
        int id = deleteConfirmFormationId;
        deleteConfirmFormationId = -1;
        if (id >= 0) {
            sendFormationAction(FormationAction.DELETE, id, "", List.of());
        }
    }

    private static boolean formationDialogOpen() {
        return renameFormationId >= 0 || deleteConfirmFormationId >= 0;
    }

    private static int formationDialogHeight() {
        return 86;
    }

    private static int[] formationDialogConfirmRect(MapScreen screen) {
        int x = (screen.width - FORMATION_DIALOG_WIDTH) / 2;
        int y = (screen.height - formationDialogHeight()) / 2;
        int confirmWidth = renameFormationId >= 0 ? 48 : 60;
        int cancelX = x + FORMATION_DIALOG_WIDTH - 12 - 48;
        int confirmX = cancelX - 4 - confirmWidth;
        int buttonY = y + formationDialogHeight() - 26;
        return new int[]{confirmX, buttonY, confirmWidth, 16};
    }

    private static int[] formationDialogCancelRect(MapScreen screen) {
        int x = (screen.width - FORMATION_DIALOG_WIDTH) / 2;
        int y = (screen.height - formationDialogHeight()) / 2;
        return new int[]{x + FORMATION_DIALOG_WIDTH - 12 - 48, y + formationDialogHeight() - 26, 48, 16};
    }

    private static void renderFormationDialog(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY
    ) {
        if (!formationDialogOpen()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        graphics.fill(0, 0, screen.width, screen.height, 0x66000000);
        int x = (screen.width - FORMATION_DIALOG_WIDTH) / 2;
        int y = (screen.height - formationDialogHeight()) / 2;
        int w = FORMATION_DIALOG_WIDTH;
        int h = formationDialogHeight();
        graphics.fill(x, y, x + w, y + h, BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
        Component title;
        if (renameFormationId >= 0) {
            title = Component.translatable("coloniestrivia.formation.dialog.rename");
        } else {
            title = Component.translatable("coloniestrivia.formation.dialog.delete");
        }
        graphics.drawString(font, title, x + 12, y + 10, TEXT_HOVER, false);
        if (renameFormationId >= 0) {
            int fx = x + 12;
            int fy = y + 27;
            int fw = w - 24;
            graphics.fill(fx, fy, fx + fw, fy + 16, 0xFF10101A);
            graphics.fill(fx, fy, fx + fw, fy + 1, TAB_BORDER);
            graphics.fill(fx, fy + 15, fx + fw, fy + 16, TAB_BORDER);
            graphics.fill(fx, fy, fx + 1, fy + 16, TAB_BORDER);
            graphics.fill(fx + fw - 1, fy, fx + fw, fy + 16, TAB_BORDER);
            if (renameEditBox != null) {
                renameEditBox.render(graphics, mouseX, mouseY, 0.0F);
            } else {
                graphics.drawString(font, renameFormationInput + "_", fx + 4, fy + 4, TEXT_HOVER, false);
            }
        } else {
            RemoteFormationStateMessage.FormationEntry formation = formationById(deleteConfirmFormationId);
            String name = formation == null ? "?" : formation.name();
            graphics.drawString(font, Component.translatable("coloniestrivia.formation.delete.confirm", name),
                x + 12, y + 29, TEXT, false);
        }
        int[] confirm = formationDialogConfirmRect(screen);
        int[] cancel = formationDialogCancelRect(screen);
        boolean confirmHover = mouseX >= confirm[0] && mouseX < confirm[0] + confirm[2]
            && mouseY >= confirm[1] && mouseY < confirm[1] + 16;
        boolean cancelHover = mouseX >= cancel[0] && mouseX < cancel[0] + cancel[2]
            && mouseY >= cancel[1] && mouseY < cancel[1] + 16;
        drawTab(graphics, font, confirm[0], confirm[1], confirm[2],
            Component.translatable(renameFormationId >= 0
                ? "coloniestrivia.formation.dialog.confirm" : "coloniestrivia.formation.dialog.confirm_delete"),
            confirmHover);
        drawTab(graphics, font, cancel[0], cancel[1], cancel[2],
            Component.translatable("coloniestrivia.formation.dialog.cancel"), cancelHover);
    }

    private static void handleFormationDialogClick(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!formationDialogOpen() || button != 0) {
            return;
        }
        if (renameFormationId >= 0 && renameEditBox != null) {
            int fx = Math.max(0, (screen.width - FORMATION_DIALOG_WIDTH) / 2) + 12;
            int fy = Math.max(0, (screen.height - formationDialogHeight()) / 2) + 27;
            int fw = FORMATION_DIALOG_WIDTH - 24;
            if (mouseX >= fx && mouseX < fx + fw && mouseY >= fy && mouseY < fy + 16) {
                renameEditBox.mouseClicked(mouseX, mouseY, button);
                renameEditBox.setFocused(true);
                screen.setFocused(renameEditBox);
                return;
            }
        }
        int[] confirm = formationDialogConfirmRect(screen);
        int[] cancel = formationDialogCancelRect(screen);
        if (mouseX >= confirm[0] && mouseX < confirm[0] + confirm[2]
            && mouseY >= confirm[1] && mouseY < confirm[1] + 16) {
            if (renameFormationId >= 0) {
                confirmFormationRename();
            } else {
                confirmFormationDelete();
            }
        } else if (mouseX >= cancel[0] && mouseX < cancel[0] + cancel[2]
            && mouseY >= cancel[1] && mouseY < cancel[1] + 16) {
            closeRenameDialog();
            deleteConfirmFormationId = -1;
        }
    }

    private static void renderLeftDragGhost(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY
    ) {
        Font font = Minecraft.getInstance().font;
        List<DragLine> lines = new ArrayList<>();
        if (isHiringMode()) {
            lines.addAll(hiringDragAttributeLines(screen, pressedLeftEntry, mouseX, mouseY));
        }
        if (lines.isEmpty() && (mode == Mode.UPGRADE || mode == Mode.REPAIR)) {
            String distance = builderDropDistanceText(screen, pressedLeftEntry, mouseX, mouseY);
            if (distance != null) {
                lines.add(new DragLine(distance, TEXT_HOVER));
            }
        }
        if (lines.isEmpty() && mode == Mode.HOUSING) {
            String distance = housingDropDistanceText(screen, pressedLeftEntry, mouseX, mouseY);
            if (distance != null) {
                lines.add(new DragLine(distance, TEXT_HOVER));
            }
        }
        if (lines.isEmpty()) {
            lines.add(new DragLine(pressedLeftEntry.name().getString(), TEXT_HOVER));
        }
        int textHeight = lines.size() * font.lineHeight;
        int x = mouseX + 8;
        int y = mouseY - 6;
        // When a building tooltip is visible, place the dragged entry above its top edge
        // instead of overlapping it. This applies to every citizen drag (builder/citizen).
        var tooltipLines = MapTooltips.tooltipAt(screen, mouseX, mouseY);
        if (tooltipLines != null && !tooltipLines.isEmpty()) {
            int tooltipHeight = tooltipLines.size() * (font.lineHeight + 2) + 12;
            int guiHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
            int tooltipTop = mouseY - 12;
            if (tooltipTop + tooltipHeight > guiHeight) {
                tooltipTop = guiHeight - tooltipHeight - 3;
            }
            y = Math.max(2, tooltipTop - textHeight - 6);
        }
        int width = 0;
        for (DragLine line : lines) {
            width = Math.max(width, font.width(line.text()));
        }
        width = Math.min(220, width);
        int bottom = y + textHeight + 2;
        graphics.fill(x - 3, y - 3, x + width + 3, bottom, 0xD0181825);
        graphics.fill(x - 3, y - 3, x + width + 3, y - 2, HutPicker.HOVER_BORDER);
        graphics.fill(x - 3, bottom - 1, x + width + 3, bottom, HutPicker.HOVER_BORDER);
        for (int i = 0; i < lines.size(); i++) {
            DragLine line = lines.get(i);
            graphics.drawString(font, font.plainSubstrByWidth(line.text(), Math.max(8, width)),
                x, y + i * font.lineHeight, line.color(), false);
        }
    }

    /** HIRE drag ghost: only the target hut's primary (green) and secondary (yellow) skills. */
    private static List<DragLine> hiringDragAttributeLines(
        MapScreen screen, BuilderChoice entry, double mouseX, double mouseY
    ) {
        MapIcon target = leftDropTarget(screen, mouseX, mouseY);
        if (target == null || target.kind() != MapIcon.Kind.HUT) {
            return List.of();
        }
        IBuildingView building = IconLookup.building(target);
        if (building == null || building.getColony() == null
            || building.getColony().getID() != entry.colonyId() || !isHiringOpen(building)) {
            return List.of();
        }
        ICitizenDataView citizen = building.getColony().getCitizen(entry.citizenId());
        if (citizen == null) {
            return List.of();
        }
        List<WorkerBuildingModuleView> modules = new ArrayList<>();
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module instanceof WorkerBuildingModuleView worker && module.getMaxInhabitants() > 0
                && !module.isFull() && module.getJobEntry() != null) {
                if (!includesJobInHiringMode(building, module.getJobEntry().getKey())) {
                    continue;
                }
                if (citizen.isChild()) {
                    if (!(module instanceof PupilBuildingModuleView)) {
                        continue;
                    }
                } else if (ModJobs.PUPIL_ID.equals(module.getJobEntry().getKey())) {
                    continue;
                }
                modules.add(worker);
            }
        }
        if (modules.isEmpty()) {
            return List.of();
        }
        WorkerBuildingModuleView chosen = modules.get(0);
        boolean preferredChosen = false;
        if (isStable(building)) {
            ResourceLocation preferredJob = mode == Mode.RECRUIT
                ? ModJobs.CAVALRY_ID : ModJobs.STABLEMASTER_ID;
            for (WorkerBuildingModuleView module : modules) {
                if (module.getJobEntry() != null && preferredJob.equals(module.getJobEntry().getKey())) {
                    chosen = module;
                    preferredChosen = true;
                    break;
                }
            }
        }
        if (!preferredChosen) {
            for (WorkerBuildingModuleView module : modules) {
                if (module.canAssign(citizen)) {
                    chosen = module;
                    break;
                }
            }
        }
        List<DragLine> lines = new ArrayList<>(2);
        lines.add(new DragLine(skillText(citizen, chosen.getPrimarySkill()), 0xFF55FF55));
        lines.add(new DragLine(skillText(citizen, chosen.getSecondarySkill()), 0xFFFFFF55));
        return lines;
    }

    private static String skillText(ICitizenDataView citizen, Skill skill) {
        String name = Component.translatable(
            "com.minecolonies.coremod.gui.citizen.skills." + skill.name().toLowerCase(Locale.US)
        ).getString();
        return name + ": " + citizen.getCitizenSkillHandler().getLevel(skill);
    }

    private static String builderDropDistanceText(
        MapScreen screen, BuilderChoice entry, double mouseX, double mouseY
    ) {
        if (entry.hutPos() == null) {
            return null;
        }
        MapIcon target = leftDropTarget(screen, mouseX, mouseY);
        if (target == null) {
            return null;
        }
        double distance = Math.sqrt(entry.hutPos().distSqr(target.pos()));
        return Component.translatable("coloniestrivia.drag.distance",
            (int) Math.round(distance)).getString();
    }

    private static String housingDropDistanceText(
        MapScreen screen, BuilderChoice entry, double mouseX, double mouseY
    ) {
        MapIcon target = leftDropTarget(screen, mouseX, mouseY);
        if (target == null || target.kind() != MapIcon.Kind.HUT) {
            return null;
        }
        IBuildingView building = IconLookup.building(target);
        if (!(building instanceof LivingBuildingView)) {
            return null;
        }
        ICitizenDataView citizen = findClientCitizen(entry);
        if (citizen == null || citizen.getWorkBuilding() == null) {
            return null;
        }
        double distance = Math.sqrt(citizen.getWorkBuilding().distSqr(target.pos()));
        return Component.translatable("coloniestrivia.drag.distance",
            (int) Math.round(distance)).getString();
    }

    private static ICitizenDataView findClientCitizen(BuilderChoice entry) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        IColonyView colony = IColonyManager.getInstance().getColonyView(
            entry.colonyId(), minecraft.level.dimension()
        );
        return colony == null ? null : colony.getCitizen(entry.citizenId());
    }

    private static void openCitizenInfo(BuilderChoice entry) {
        ICitizenDataView citizen = findClientCitizen(entry);
        if (citizen == null) {
            return;
        }
        // Same window MineColonies opens when clicking a citizen in the world.
        new WindowInteraction(citizen).openAsLayer();
    }

    private static void openFormationCitizen(FormationMenuRow row) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || row.dimension() == null) {
            return;
        }
        IColonyView colony = IColonyManager.getInstance().getColonyView(
            row.colonyId(), ResourceKey.create(Registries.DIMENSION, row.dimension()));
        ICitizenDataView citizen = colony == null ? null : colony.getCitizen(row.citizenId());
        if (citizen != null) {
            new WindowInteraction(citizen).openAsLayer();
        }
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
            Component label = Component.translatable(
                "coloniestrivia.tooltip.hut",
                Component.translatable(building.getBuildingDisplayName()),
                building.getBuildingLevel()
            );
            if (mode == Mode.RECRUIT) {
                int[] training = trainingCounts(building);
                if (training != null) {
                    label = label.copy().append(Component.literal(
                        " " + training[0] + "/" + training[1]));
                }
            }
            return label;
        }
        return marker.icon().getHoverName();
    }

    private static MenuLayout menuLayout(MapScreen screen, List<MapIcon> entries) {
        Font font = Minecraft.getInstance().font;
        int maxLabelWidth = 0;
        for (MapIcon marker : entries) {
            maxLabelWidth = Math.max(maxLabelWidth, font.width(labelFor(marker)));
        }
        List<HiringMode> topModes = topModes();
        boolean hasTaskBar = !topModes.isEmpty() || mode == Mode.UPGRADE || mode == Mode.REPAIR
            || mode == Mode.DEPLOY;
        int topHeight = hasTaskBar ? TOP_BUTTON_HEIGHT + TOP_BUTTON_GAP : 0;
        int available = screen.height - PANEL_TOP - 16 - PADDING * 2 - topHeight;
        // Same vertical budget as the left list: allow the right menu to grow to the screen's
        // available height instead of stopping at the old eight-row cap.
        int maxRows = Math.max(1, available / ROW_HEIGHT);
        int visibleRows = Math.min(maxRows, entries.size());
        int bodyHeight = entries.isEmpty() ? ROW_HEIGHT : visibleRows * ROW_HEIGHT;
        boolean scrollable = entries.size() > maxRows;
        int scrollbarSpace = scrollable ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
        int desired = maxLabelWidth + PADDING * 2 + ICON_SIZE + ICON_GAP
            + DELETE_SIZE + VISIBILITY_SIZE + ARROW_SIZE + 8 + scrollbarSpace;
        if (!topModes.isEmpty()) {
            int maxTopLabel = 0;
            for (HiringMode hiringMode : topModes) {
                maxTopLabel = Math.max(maxTopLabel, font.width(hiringModeLabel(hiringMode)));
            }
            desired = Math.max(desired, PADDING * 2
                + topModes.size() * (maxTopLabel + 6)
                + (topModes.size() - 1) * TOP_BUTTON_GAP);
        }
        if (mode == Mode.UPGRADE || mode == Mode.REPAIR) {
            desired = Math.max(desired, 178);
        }
        if (mode == Mode.DEPLOY) {
            int maxTopLabel = 0;
            for (DeployOrderMode deployMode : List.of(
                DeployOrderMode.MOVE, DeployOrderMode.HOLD,
                DeployOrderMode.PATROL, DeployOrderMode.FOLLOW, DeployOrderMode.DISMISS
            )) {
                maxTopLabel = Math.max(maxTopLabel, font.width(deployOrderLabel(deployMode)));
            }
            desired = Math.max(desired, PADDING * 2
                + DeployOrderMode.values().length * (maxTopLabel + 6)
                + (DeployOrderMode.values().length - 1) * TOP_BUTTON_GAP);
        }
        int maxWidth = Math.max(100, screen.width - 8);
        int width = Math.min(Math.min(MAX_PANEL_WIDTH, maxWidth), Math.max(MIN_PANEL_WIDTH, desired));
        int height = PADDING * 2 + topHeight + bodyHeight;
        int x = Math.max(4, screen.width - width); // dock to the right edge
        int y = PANEL_TOP;
        if (y + height > screen.height - 14) {
            y = Math.max(18, screen.height - 14 - height);
        }
        int rowsTop = y + PADDING + topHeight;
        int contentRight = x + width - 1 - scrollbarSpace;
        int trackX = x + width - PADDING - SCROLLBAR_WIDTH + 1;
        int trackHeight = visibleRows * ROW_HEIGHT;
        return new MenuLayout(
            x, y, width, height, topHeight, rowsTop, visibleRows, maxRows,
            scrollbarSpace, contentRight, trackX, trackHeight
        );
    }

    /** Horizontal edges of the two Recruit side menus which flank the composition middle menu. */
    public static int[] troopCompositionSideBounds(MapScreen screen) {
        int leftEdge = 4;
        if (leftMenuVisible()) {
            BuilderLayout builders = builderLayout(screen, builderChoices());
            leftEdge = Math.max(leftEdge, builders.x() + builders.width());
        }
        MenuLayout right = menuLayout(screen, currentEntries());
        return new int[]{leftEdge, right.x};
    }

    /** Top y shared by every side panel in the planner modes. */
    public static int sidePanelTop() {
        return PANEL_TOP;
    }

    /**
     * Maximum height shared by every same-screen side panel. It is the right-hand building menu's
     * vertical budget: top task bar, panel padding and whole rows beneath the upper screen margin.
     */
    public static int sidePanelMaxHeight(MapScreen screen) {
        int topHeight = TOP_BUTTON_HEIGHT + TOP_BUTTON_GAP;
        int available = screen.height - PANEL_TOP - 16 - PADDING * 2 - topHeight;
        int maxRows = Math.max(1, available / ROW_HEIGHT);
        return PADDING * 2 + topHeight + maxRows * ROW_HEIGHT;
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

    private static int arrowX(MenuLayout layout) {
        return visibilityX(layout) - ARROW_SIZE - 2;
    }

    private static int visibilityX(MenuLayout layout) {
        return deleteX(layout) - VISIBILITY_SIZE - 2;
    }

    private static boolean overArrow(MenuLayout layout, int index, double mouseX, double mouseY) {
        if (index < scrollOffset || index >= scrollOffset + layout.visibleRows) {
            return false;
        }
        int row = index - scrollOffset;
        int x = arrowX(layout);
        int y = layout.rowsTop + row * ROW_HEIGHT + (ROW_HEIGHT - ARROW_SIZE) / 2;
        return mouseX >= x && mouseX < x + ARROW_SIZE && mouseY >= y && mouseY < y + ARROW_SIZE;
    }

    private static boolean overVisibility(MenuLayout layout, int index, double mouseX, double mouseY) {
        if (!isInformationFilteringUnlocked()) {
            return false;
        }
        if (index < scrollOffset || index >= scrollOffset + layout.visibleRows) {
            return false;
        }
        int row = index - scrollOffset;
        int x = visibilityX(layout);
        int y = layout.rowsTop + row * ROW_HEIGHT + (ROW_HEIGHT - VISIBILITY_SIZE) / 2;
        return mouseX >= x && mouseX < x + VISIBILITY_SIZE && mouseY >= y && mouseY < y + VISIBILITY_SIZE;
    }

    private static List<HiringMode> topModes() {
        if (isHiringMode()) {
            return List.of(HiringMode.DEFAULT, HiringMode.AUTO, HiringMode.MANUAL);
        }
        if (mode == Mode.HOUSING) {
            return List.of(HiringMode.DEFAULT, HiringMode.AUTO, HiringMode.MANUAL, HiringMode.LOCKED);
        }
        return List.of();
    }

    private static Component hiringModeLabel(HiringMode hiringMode) {
        return Component.translatable("coloniestrivia.hiring." + hiringMode.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static Component deployOrderLabel(DeployOrderMode orderMode) {
        return Component.translatable("coloniestrivia.deploy." + orderMode.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static void renderDeployTabs(GuiGraphics graphics, Font font, MenuLayout layout) {
        int buttonWidth = topButtonWidth(layout, DeployOrderMode.values().length);
        for (int i = 0; i < DeployOrderMode.values().length; i++) {
            DeployOrderMode orderMode = DeployOrderMode.values()[i];
        boolean selected = orderMode != DeployOrderMode.FOLLOW && orderMode != DeployOrderMode.DISMISS
            && orderMode == deployOrderMode;
            drawTab(graphics, font,
                layout.x + PADDING + i * (buttonWidth + TOP_BUTTON_GAP),
                layout.y + PADDING, buttonWidth, deployOrderLabel(orderMode), selected);
        }
    }

    private static int topButtonWidth(MenuLayout layout, int count) {
        if (count <= 0) {
            return 0;
        }
        int available = layout.width - PADDING * 2 - (count - 1) * TOP_BUTTON_GAP;
        return Math.max(18, available / count);
    }

    private static int topButtonIndex(MenuLayout layout, int count, double mouseX, double mouseY) {
        if (count <= 0 || mouseY < layout.y + PADDING || mouseY >= layout.y + PADDING + TOP_BUTTON_HEIGHT) {
            return -1;
        }
        int width = topButtonWidth(layout, count);
        for (int i = 0; i < count; i++) {
            int x = layout.x + PADDING + i * (width + TOP_BUTTON_GAP);
            if (mouseX >= x && mouseX < x + width) {
                return i;
            }
        }
        return -1;
    }

    private static int assignX(MenuLayout layout) {
        return layout.x + layout.width - PADDING - ASSIGN_WIDTH;
    }

    private static int assignWidth(MenuLayout layout) {
        return ASSIGN_WIDTH;
    }

    private static boolean overAssign(MenuLayout layout, double mouseX, double mouseY) {
        int x = assignX(layout);
        int y = layout.y + PADDING;
        return mouseX >= x && mouseX < x + assignWidth(layout)
            && mouseY >= y && mouseY < y + TOP_BUTTON_HEIGHT;
    }

    private static int sliderLeft(MenuLayout layout) {
        return layout.x + PADDING;
    }

    private static int sliderRight(MenuLayout layout) {
        return assignX(layout) - 4 - SLIDER_VALUE_WIDTH;
    }

    private static int sliderValueX(MenuLayout layout) {
        return sliderRight(layout) + 3;
    }

    private static boolean overSlider(MenuLayout layout, double mouseX, double mouseY) {
        if (mode != Mode.UPGRADE || !isLongTermProjectsUnlocked()) {
            return false;
        }
        int y = layout.y + PADDING;
        return mouseY >= y && mouseY < y + TOP_BUTTON_HEIGHT
            && mouseX >= sliderLeft(layout) - 2 && mouseX < sliderValueX(layout) + SLIDER_VALUE_WIDTH;
    }

    private static void setUpgradeTargetFromMouse(MenuLayout layout, double mouseX) {
        if (!isLongTermProjectsUnlocked()) {
            return;
        }
        int left = sliderLeft(layout);
        int right = sliderRight(layout);
        if (right <= left) {
            return;
        }
        double t = (mouseX - left) / (double) (right - left);
        int value = (int) Math.round(1.0D + Math.max(0.0D, Math.min(1.0D, t)) * 4.0D);
        upgradeTarget = Math.max(1, Math.min(5, value));
    }

    private static void renderAssignControls(GuiGraphics graphics, MenuLayout layout, Font font, int mouseX, int mouseY) {
        int x = assignX(layout);
        int y = layout.y + PADDING;
        boolean hovered = overAssign(layout, mouseX, mouseY);
        graphics.fill(x, y, x + assignWidth(layout), y + TOP_BUTTON_HEIGHT,
            hovered ? 0xFF327C99 : 0xFF245A70);
        graphics.fill(x, y, x + assignWidth(layout), y + 1, HutPicker.HOVER_BORDER);
        graphics.fill(x, y + TOP_BUTTON_HEIGHT - 1, x + assignWidth(layout), y + TOP_BUTTON_HEIGHT,
            HutPicker.HOVER_BORDER);
        graphics.fill(x, y, x + 1, y + TOP_BUTTON_HEIGHT, HutPicker.HOVER_BORDER);
        graphics.fill(x + assignWidth(layout) - 1, y, x + assignWidth(layout), y + TOP_BUTTON_HEIGHT,
            HutPicker.HOVER_BORDER);
        String assignLabel = Component.translatable("coloniestrivia.planner.assign").getString();
        graphics.drawString(font, font.plainSubstrByWidth(assignLabel, Math.max(8, assignWidth(layout) - 4)),
            x + (assignWidth(layout) - font.width(assignLabel)) / 2, y + 4, TEXT_HOVER, false);
        if (mode != Mode.UPGRADE || !isLongTermProjectsUnlocked()) {
            return;
        }
        int left = sliderLeft(layout);
        int right = sliderRight(layout);
        int trackY = y + (TOP_BUTTON_HEIGHT - 4) / 2;
        graphics.fill(left, trackY, right + 1, trackY + 4, 0xFF303044);
        int thumbX = left + (int) Math.round((upgradeTarget - 1) / 4.0D * Math.max(0, right - left));
        graphics.fill(left, trackY, thumbX + 1, trackY + 4, 0xFF5C8CFF);
        int thumbHovered = overSlider(layout, mouseX, mouseY) ? 0xFFFFFFFF : 0xFFDDE6FF;
        graphics.fill(thumbX - 1, trackY - 4, thumbX + 3, trackY + 8, thumbHovered);
        String value = String.valueOf(upgradeTarget);
        int valueX = sliderValueX(layout);
        graphics.drawString(font, value,
            valueX + (SLIDER_VALUE_WIDTH - font.width(value)) / 2, y + 4, TEXT_HOVER, false);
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
            hoveredArrow = false;
            hoveredVisibility = false;
            hoveredBuilder = -1;
            hoveredBuilderArrow = false;
            return;
        }
        if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
            hoveredMarker = null;
            hoveredRow = -1;
            hoveredDelete = false;
            hoveredArrow = false;
            hoveredVisibility = false;
            hoveredBuilder = -1;
            hoveredBuilderArrow = false;
            return;
        }
        hoveredBuilder = -1;
        hoveredBuilderArrow = false;
        hoveredFormationIndex = -1;
        hoveredFormationAction = 0;
        hoveredFormationAdd = false;
        hoveredFormationBack = false;
        pruneSelection();
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (leftMenuVisible()) {
            if (formationMenuActive()) {
                List<FormationMenuRow> rows = formationRows();
                FormationMenuLayout formationLayout = formationMenuLayout(screen, rows);
                if (insideFormationLayout(formationLayout, mouseX, mouseY)) {
                    clampFormationScroll(formationLayout);
                    updateFormationHover(formationLayout, rows, mouseX, mouseY);
                    hoveredRow = -1;
                    hoveredDelete = false;
                    hoveredArrow = false;
                    hoveredVisibility = false;
                    hoveredMarker = null;
                    return;
                }
            } else {
            List<BuilderChoice> builders = builderChoices();
            syncSelectedBuilder(builders);
            BuilderLayout builderLayout = builderLayout(screen, builders);
            if (insideBuilder(builderLayout, mouseX, mouseY)) {
                clampBuilderScroll(builders, builderLayout);
                hoveredBuilder = builderRowAt(builderLayout, builders, mouseX, mouseY);
                hoveredBuilderArrow = hoveredBuilder >= 0
                    && overBuilderArrow(builderLayout, builders, hoveredBuilder, mouseX, mouseY);
                hoveredRow = -1;
                hoveredDelete = false;
                hoveredArrow = false;
                hoveredVisibility = false;
                hoveredMarker = null;
                return;
            }
            }
        }
        hoveredRow = entryAt(layout, entries, mouseX, mouseY);
        hoveredDelete = hoveredRow >= 0 && overDelete(layout, hoveredRow, mouseX, mouseY);
        hoveredArrow = hoveredRow >= 0 && overArrow(layout, hoveredRow, mouseX, mouseY);
        hoveredVisibility = hoveredRow >= 0 && overVisibility(layout, hoveredRow, mouseX, mouseY);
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
        if (!isSandTableUnlocked()) {
            if (mode != null || owner != null) {
                reset();
            }
            return false;
        }
        if (StockView.isActive()) {
            return false;
        }
        if (mode != null && !isModeUnlocked(mode)) {
            reset();
            return false;
        }
        if (owner != null && owner != screen) {
            reset();
        }
        if (HutPicker.isOpen()) {
            return false; // let the picker consume its own click/close first
        }
        if (formationDialogOpen()) {
            handleFormationDialogClick(screen, mouseX, mouseY, button);
            return true;
        }
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (button == 0) {
            if (!isActive()) {
                if (!isDioramaDrawingMode(screen) && !StockView.isActive()) {
                    if (isPlanningUnlocked() && buttons.planning.isMouseOver(mouseX, mouseY)) {
                        enterPlanning(screen);
                        capturedPress = true;
                        return true;
                    }
                    if (isDefenseUnlocked() && buttons.defense.isMouseOver(mouseX, mouseY)) {
                        enterDefense(screen);
                        capturedPress = true;
                        return true;
                    }
                }
            } else {
                if (buttons.exit.isMouseOver(mouseX, mouseY)) {
                    exit();
                    capturedPress = false;
                    return true;
                }
                Mode[] modes = isDefenseSubmode(mode)
                    ? new Mode[]{Mode.DEPLOY, Mode.RECRUIT, Mode.LOGISTICS}
                    : new Mode[]{Mode.UPGRADE, Mode.REPAIR, Mode.HIRE, Mode.HOUSING};
                for (Mode candidate : modes) {
                    if (isModeUnlocked(candidate)
                        && modeButton(buttons, candidate).isMouseOver(mouseX, mouseY)) {
                        setPlanningMode(screen, candidate);
                        capturedPress = true;
                        return true;
                    }
                }
            }
        }
        if (!isActive()) {
            return false;
        }
        if (mode == Mode.RECRUIT && MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            capturedPress = false;
            return false;
        }
        if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
            capturedPress = false;
            return TroopCompositionPanel.mouseClicked(screen, mouseX, mouseY, button);
        }
        if (hiringPopup != null) {
            if (button == 0) {
                int index = hiringPopupOptionAt(screen, hiringPopup, mouseX, mouseY);
                if (index >= 0) {
                    applyHiringPopupChoice(screen, index);
                } else {
                    hiringPopup = null;
                }
            }
            capturedPress = true;
            return true;
        }
        if (mode == Mode.LOGISTICS) {
            capturedPress = false;
            return LogisticsPanel.mouseClicked(screen, mouseX, mouseY, button);
        }
        capturedPress = true;
        pruneSelection();
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (leftMenuVisible()) {
            if (formationMenuActive()) {
                List<FormationMenuRow> rows = formationRows();
                FormationMenuLayout formationLayout = formationMenuLayout(screen, rows);
                clampFormationScroll(formationLayout);
                if (insideFormationLayout(formationLayout, mouseX, mouseY)) {
                    return formationMouseClicked(screen, mouseX, mouseY, button);
                }
            } else {
            List<BuilderChoice> builders = builderChoices();
            BuilderLayout builderLayout = builderLayout(screen, builders);
            if (insideBuilder(builderLayout, mouseX, mouseY)) {
                clampBuilderScroll(builders, builderLayout);
                if (button == 0) {
                    if (overBuilderCollapse(builderLayout, mouseX, mouseY)) {
                        builderMenuCollapsed = !builderMenuCollapsed;
                        draggingBuilderScrollbar = false;
                        hoveredBuilder = -1;
                        builderScrollOffset = 0;
                        return true;
                    }
                    if (builderScrollbarContains(builderLayout, mouseX, mouseY)) {
                        draggingBuilderScrollbar = true;
                        builderScrollFromMouse(builderLayout, builders, mouseY);
                        return true;
                    }
                    int builderIndex = builderRowAt(builderLayout, builders, mouseX, mouseY);
                    if (builderIndex >= 0) {
                        BuilderChoice entry = builders.get(builderIndex);
                        if (overBuilderArrow(builderLayout, builders, builderIndex, mouseX, mouseY)) {
                            openCitizenInfo(entry);
                            return true;
                        }
                        if (entry.builder()) {
                            selectedBuilder = sameBuilder(selectedBuilder, entry) ? null : entry;
                        }
                        if (entry.draggable()) {
                            pressedLeftEntry = entry;
                            leftPressX = mouseX;
                            leftPressY = mouseY;
                            leftDragX = mouseX;
                            leftDragY = mouseY;
                            leftDragActive = false;
                        }
                    }
                }
                return true;
            }
            }
        }
        if (inside(layout, mouseX, mouseY)) {
            if (button == 0) {
                if (mode == Mode.UPGRADE || mode == Mode.REPAIR) {
                    if (overAssign(layout, mouseX, mouseY)) {
                        assignSelected(screen);
                        return true;
                    }
                    if (mode == Mode.UPGRADE && overSlider(layout, mouseX, mouseY)) {
                        draggingUpgradeSlider = true;
                        setUpgradeTargetFromMouse(layout, mouseX);
                        return true;
                    }
                }
                if (mode == Mode.DEPLOY && mouseY < layout.rowsTop) {
                    int deployIndex = topButtonIndex(layout, DeployOrderMode.values().length, mouseX, mouseY);
                    if (deployIndex == 0) {
                        deployOrderMode = DeployOrderMode.MOVE;
                    } else if (deployIndex == 1) {
                        deployOrderMode = DeployOrderMode.HOLD;
                    } else if (deployIndex == 2) {
                        deployOrderMode = DeployOrderMode.PATROL;
                    } else if (deployIndex == 3) {
                        issueFollowCommand();
                    } else if (deployIndex == 4) {
                        issueDismissCommand();
                    }
                    return true;
                }
                List<HiringMode> topModes = topModes();
                if (!topModes.isEmpty() && mouseY < layout.rowsTop) {
                    int topIndex = topButtonIndex(layout, topModes.size(), mouseX, mouseY);
                    if (topIndex >= 0) {
                        if (mode == Mode.RECRUIT && topModes.get(topIndex) == HiringMode.AUTO) {
                            if (!isTroopCompositionUnlocked()) {
                                applyBatchMode(HiringMode.AUTO);
                                ResearchAccess.showTroopCompositionNotice();
                            } else {
                                TroopCompositionPanel.open(currentEntries());
                            }
                        } else {
                            applyBatchMode(topModes.get(topIndex));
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
                        resetUpgradeTarget();
                        onFormationSelectionEdited();
                    } else if (overVisibility(layout, index, mouseX, mouseY)) {
                        toggleIconHidden(entries.get(index));
                    } else if (overArrow(layout, index, mouseX, mouseY)) {
                        capturedPress = false;
                        activateArrow(entries.get(index));
                    } else {
                        focused = keyOf(entries.get(index));
                    }
                }
            }
            return true;
        }
        if (MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            capturedPress = false;
            return false; // allow our citizen / decoration / icon-mode buttons while planning
        }
        if (overButtons(screen, mouseX, mouseY)) {
            return true;
        }
        if (((MapScreenAccessor) (Object) screen).coloniestrivia$overControls(mouseX, mouseY)) {
            capturedPress = false;
            return false; // Diorama's top bar, layer tabs and side control buttons stay usable
        }
        if (button == 2) {
            clearSelectedBuildingsByUser();
            capturedPress = false;
            return true;
        }
        if (isHiringMode() && hiringRedirect != null) {
            if (button == 1) {
                hiringRedirect = null;
                capturedPress = false;
                return true;
            }
            if (button == 0) {
                MapIcon icon = MapIcons.iconAt(screen, (int) mouseX, (int) mouseY);
                if (icon != null && icon.kind() == MapIcon.Kind.HUT
                    && hiringRedirect.allowedMarkers().contains(keyOf(icon))) {
                    completeHiringRedirect(icon);
                }
                capturedPress = false;
                return true;
            }
        }
        if (button == 0) {
            if (isDeployGuardSelection()) {
                MapIcon guardMarker = guardBuildingAtCursor(screen, mouseX, mouseY);
                if (guardMarker != null) {
                    if (ResearchAccess.canUseMarker(guardMarker)) {
                        toggleSelected(guardMarker);
                        capturedPress = true;
                    } else {
                        capturedPress = false;
                    }
                    return true;
                }
                capturedPress = false;
                return false;
            }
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
        // Minecraft's Screen mouse API uses GLFW numbering: 0 = left, 1 = right, 2 = middle.
        if (button == 1) {
            if (mode == Mode.DEPLOY && deployOrderMode == DeployOrderMode.HOLD
                && Screen.hasControlDown()) {
                defenseDragActive = true;
                defenseDragPoints.clear();
                addDefenseDragPoint(mouseX, mouseY);
                draggingSelection = false;
                selectionErase = false;
                capturedPress = false;
                return true;
            }
            draggingSelection = true;
            selectionErase = isSneakHeld();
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
        if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
            return TroopCompositionPanel.mouseDragged(screen, mouseX, mouseY, button);
        }
        if (formationDialogOpen()) {
            return true;
        }
        if (formationDraggingScrollbar && button == 0) {
            FormationMenuLayout formationLayout = formationMenuLayout(screen, formationRows());
            formationScrollFromMouse(formationLayout, mouseY);
            return true;
        }
        if (defenseDragActive && button == 1) {
            addDefenseDragPoint(mouseX, mouseY);
            return true;
        }
        if (pressedLeftEntry != null && button == 0) {
            leftDragX = mouseX;
            leftDragY = mouseY;
            if (Math.hypot(mouseX - leftPressX, mouseY - leftPressY) >= 4.0D) {
                leftDragActive = true;
            }
            return true;
        }
        if (draggingScrollbar && button == 0) {
            List<MapIcon> entries = currentEntries();
            MenuLayout layout = menuLayout(screen, entries);
            scrollFromMouse(layout, entries, mouseY);
            return true;
        }
        if (draggingBuilderScrollbar && button == 0) {
            List<BuilderChoice> builders = builderChoices();
            BuilderLayout builderLayout = builderLayout(screen, builders);
            clampBuilderScroll(builders, builderLayout);
            builderScrollFromMouse(builderLayout, builders, mouseY);
            return true;
        }
        if (draggingUpgradeSlider && button == 0) {
            setUpgradeTargetFromMouse(menuLayout(screen, currentEntries()), mouseX);
            return true;
        }
        if (draggingSelection && button == 1) {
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
        if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
            return TroopCompositionPanel.mouseReleased(screen, mouseX, mouseY, button);
        }
        if (formationDialogOpen()) {
            return true;
        }
        if (formationDraggingScrollbar && button == 0) {
            formationDraggingScrollbar = false;
            return true;
        }
        if (defenseDragActive && button == 1) {
            addDefenseDragPoint(mouseX, mouseY);
            defenseDragActive = false;
            finishDefenseDrag(screen);
            return true;
        }
        if (pressedLeftEntry != null && button == 0) {
            BuilderChoice dragged = pressedLeftEntry;
            boolean wasDragging = leftDragActive;
            pressedLeftEntry = null;
            leftDragActive = false;
            capturedPress = false;
            if (wasDragging) {
                dropLeftEntry(screen, dragged, mouseX, mouseY);
            }
            return true;
        }
        if (draggingScrollbar && button == 0) {
            draggingScrollbar = false;
            return true;
        }
        if (draggingBuilderScrollbar && button == 0) {
            draggingBuilderScrollbar = false;
            return true;
        }
        if (draggingUpgradeSlider && button == 0) {
            setUpgradeTargetFromMouse(menuLayout(screen, currentEntries()), mouseX);
            draggingUpgradeSlider = false;
            return true;
        }
        if (draggingSelection && button == 1) {
            boolean tinyClick = Math.hypot(mouseX - dragStartX, mouseY - dragStartY) < 3.0D;
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            draggingSelection = false;
            capturedPress = false;
            if (tinyClick && mode == Mode.DEPLOY && !selectionErase
                && deployOrderMode != DeployOrderMode.FOLLOW && deployOrderMode != DeployOrderMode.DISMISS) {
                boolean ctrl = Screen.hasControlDown();
                if (deployOrderMode == DeployOrderMode.PATROL) {
                    issuePatrolOrder(screen, mouseX, mouseY, ctrl);
                } else if (deployOrderMode == DeployOrderMode.MOVE) {
                    issueMoveOrder(screen, mouseX, mouseY, ctrl);
                } else {
                    issueHoldOrder(screen, mouseX, mouseY);
                }
            } else {
                finishRectangleSelection(screen);
            }
            selectionErase = false;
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
        if (mode == Mode.DEPLOY && isDeployGuardSelection()) {
            // Guard selection: a right-drag selects the guard buildings owning the guard entities
            // inside the box (one building once even with several guard entities).
            List<MapIcon> entityMarkers = guardBuildingsForEntitiesInRect(screen, x0, y0, x1, y1);
            if (selectionErase) {
                int before = selected.size();
                for (MapIcon marker : entityMarkers) {
                    selected.remove(keyOf(marker));
                }
                if (selected.size() != before) {
                    if (focused != null && !selected.containsKey(focused)) {
                        focused = null;
                    }
                    clampScroll();
                    resetUpgradeTarget();
                    onFormationSelectionEdited();
                }
            } else {
                boolean changed = false;
                for (MapIcon marker : entityMarkers) {
                    if (!ResearchAccess.canUseMarker(marker)) {
                        continue;
                    }
                    if (selected.putIfAbsent(keyOf(marker), marker) == null) {
                        changed = true;
                    }
                }
                if (changed) {
                    List<MapIcon> entries = currentEntries();
                    MenuLayout layout = menuLayout(screen, entries);
                    scrollOffset = maxScroll(entries, layout);
                    resetUpgradeTarget();
                    onFormationSelectionEdited();
                }
            }
            return;
        }
        if (selectionErase) {
            int before = selected.size();
            selected.values().removeIf(marker -> {
                double[] point = MapIcons.screenPoint(screen, marker);
                return point != null && point[0] >= x0 && point[0] <= x1
                    && point[1] >= y0 && point[1] <= y1;
            });
            if (selected.size() != before) {
                if (focused != null && !selected.containsKey(focused)) {
                    focused = null;
                }
                clampScroll();
                resetUpgradeTarget();
                onFormationSelectionEdited();
            }
            return;
        }
        boolean changed = false;
        for (MapIcon marker : MapIcons.plannerBuildingsInRect(screen, x0, y0, x1, y1)) {
            if (!ResearchAccess.canUseMarker(marker)) {
                continue;
            }
            if (selected.putIfAbsent(keyOf(marker), marker) == null) {
                changed = true;
            }
        }
        if (changed) {
            List<MapIcon> entries = currentEntries();
            MenuLayout layout = menuLayout(screen, entries);
            scrollOffset = maxScroll(entries, layout);
            resetUpgradeTarget();
            onFormationSelectionEdited();
        }
    }

    private static List<MapIcon> guardBuildingsForEntitiesInRect(
        MapScreen screen, double x0, double y0, double x1, double y1
    ) {
        if (screen.blips() == null) {
            return List.of();
        }
        Map<MarkerKey, MapIcon> result = new LinkedHashMap<>();
        for (Radar.Blip blip : screen.blips()) {
            if (!(blip.entity() instanceof AbstractEntityCitizen citizen)) {
                continue;
            }
            if (blip.x() < x0 || blip.x() > x1 || blip.y() < y0 || blip.y() > y1) {
                continue;
            }
            ICitizenDataView data = citizen.getCitizenDataView();
            if (data == null) {
                continue;
            }
            IJobView job = data.getJobView();
            if (job == null || job.getEntry() == null || !isGuardJobKey(job.getEntry().getKey())) {
                continue;
            }
            BlockPos workBuilding = data.getWorkBuilding();
            if (workBuilding == null || workBuilding.equals(BlockPos.ZERO)) {
                continue;
            }
            MapIcon marker = MapIcons.findMarker(
                citizen.level().dimension(), workBuilding, MapIcon.Kind.HUT
            );
            if (marker != null && isMarkerVisible(marker)) {
                result.putIfAbsent(keyOf(marker), marker);
            }
        }
        return new ArrayList<>(result.values());
    }

    /** The guard building owning the guard entity currently under the cursor (guard-selection mode). */
    private static MapIcon guardBuildingAtCursor(MapScreen screen, double mouseX, double mouseY) {
        if (screen.view() == null || screen.blips() == null) {
            return null;
        }
        Radar.Blip blip = Radar.under(screen.view(), screen.blips(), mouseX, mouseY);
        if (blip == null || !(blip.entity() instanceof AbstractEntityCitizen citizen)) {
            return null;
        }
        ICitizenDataView data = citizen.getCitizenDataView();
        if (data == null) {
            return null;
        }
        IJobView job = data.getJobView();
        if (job == null || job.getEntry() == null || !isGuardJobKey(job.getEntry().getKey())) {
            return null;
        }
        BlockPos workBuilding = data.getWorkBuilding();
        if (workBuilding == null || workBuilding.equals(BlockPos.ZERO)) {
            return null;
        }
        MapIcon marker = MapIcons.findMarker(
            citizen.level().dimension(), workBuilding, MapIcon.Kind.HUT
        );
        return marker != null && isMarkerVisible(marker) ? marker : null;
    }

    public static boolean mouseScrolled(MapScreen screen, double mouseX, double mouseY, double scrollY) {
        if (!isActive() || owner != screen) {
            return false;
        }
        if (formationDialogOpen()) {
            return true;
        }
        if (mode == Mode.RECRUIT && TroopCompositionPanel.mouseScrolled(
            screen, mouseX, mouseY, scrollY)) {
            return true;
        }
        if (mode == Mode.LOGISTICS) {
            return LogisticsPanel.mouseScrolled(screen, mouseX, mouseY, scrollY);
        }
        if (leftMenuVisible()) {
            if (formationMenuActive()) {
                FormationMenuLayout formationLayout = formationMenuLayout(screen, formationRows());
                if (insideFormationLayout(formationLayout, mouseX, mouseY)) {
                    if (!builderMenuCollapsed && scrollY != 0.0D) {
                        formationScrollOffset += scrollY > 0.0D ? -18 : 18;
                        formationScrollOffset = Math.max(0,
                            Math.min(formationMaxScroll(formationLayout), formationScrollOffset));
                    }
                    return true;
                }
            } else {
            List<BuilderChoice> builders = builderChoices();
            BuilderLayout builderLayout = builderLayout(screen, builders);
            if (insideBuilder(builderLayout, mouseX, mouseY)) {
                if (builderMenuCollapsed) {
                    return true;
                }
                clampBuilderScroll(builders, builderLayout);
                if (scrollY != 0.0D) {
                    int max = builderMaxScroll(builders, builderLayout);
                    builderScrollOffset = Math.max(0, Math.min(max,
                        builderScrollOffset + (scrollY > 0.0D ? -1 : 1)));
                }
                return true;
            }
            }
        }
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (inside(layout, mouseX, mouseY)) {
            if (mode == Mode.UPGRADE && overSlider(layout, mouseX, mouseY) && scrollY != 0.0D) {
                upgradeTarget = Math.max(1, Math.min(5, upgradeTarget + (scrollY > 0.0D ? 1 : -1)));
                return true;
            }
            if (scrollY != 0.0D && scrollable(entries, layout)) {
                scrollOffset = Math.max(0, Math.min(maxScroll(entries, layout),
                    scrollOffset + (scrollY > 0.0D ? -1 : 1)));
            }
            return true; // wheel over the panel scrolls the list, not the map behind it
        }
        return false; // elsewhere restore Diorama's wheel zoom
    }

    public static boolean handleEscape(int key) {
        if (!isSandTableUnlocked()) {
            return false;
        }
        if (key == 256 && hiringRedirect != null) {
            hiringRedirect = null;
            return true;
        }
        if (key == 256 && hiringPopup != null) {
            hiringPopup = null;
            return true;
        }
        if (key == 256 && isActive()) {
            exit();
            return true;
        }
        return false;
    }

    private static RotationMirror rotationMirror(int ordinal) {
        RotationMirror[] values = RotationMirror.values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    private static PendingUpgrade pendingUpgrade(ResourceKey<Level> dimension, BlockPos pos) {
        for (PendingUpgrade pending : PENDING_UPGRADES) {
            if (pending.dimension.equals(dimension) && pending.buildingPos.equals(pos)) {
                return pending;
            }
        }
        return null;
    }

    /**
     * Sends the normal MineColonies request for each selected target. Chosen builder hut position
     * (or BlockPos.ZERO for automatic assignment) is passed exactly as WindowBuildBuilding does.
     */
    private static void assignSelected(MapScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (mode != Mode.UPGRADE && mode != Mode.REPAIR) {
            return;
        }
        List<MapIcon> entries = currentEntries();
        if (entries.isEmpty()) {
            return;
        }
        ensurePendingUpgradesLoaded();
        ResourceKey<Level> dimension = minecraft.level.dimension();
        long now = minecraft.level.getGameTime();
        boolean pendingChanged = false;
        BlockPos builderPos = selectedBuilder != null && selectedBuilder.hutPos() != null
            ? selectedBuilder.hutPos() : BlockPos.ZERO;
        for (MapIcon marker : entries) {
            pendingChanged |= assignTarget(marker, builderPos, dimension, now, false);
        }
        if (pendingChanged) {
            savePendingUpgrades();
        }
    }

    /** Assign one target (used both by the Assign button and by a builder dropped on an icon/row). */
    private static boolean assignTarget(
        MapIcon marker, BlockPos builderPos, ResourceKey<Level> dimension, long now, boolean forceNextLevel
    ) {
        MarkerKey key = keyOf(marker);
        if (RECENT_ASSIGNMENTS.containsKey(key) && now - RECENT_ASSIGNMENTS.get(key) < 100L) {
            return false;
        }
        boolean pendingChanged = false;
        try {
            if (marker.kind() == MapIcon.Kind.HUT) {
                IBuildingView building = IconLookup.building(marker);
                if (building == null || building.hasWorkOrder()) {
                    return false;
                }
                if (mode == Mode.UPGRADE) {
                    int target;
                    if (isLongTermProjectsUnlocked()) {
                        target = Math.min(upgradeTarget, building.getBuildingMaxLevel());
                        if (forceNextLevel) {
                            target = Math.max(target,
                                Math.min(building.getBuildingMaxLevel(), building.getBuildingLevel() + 1));
                        }
                    } else {
                        // Without Long-term Projects an upgrade order always means exactly one level.
                        target = Math.min(building.getBuildingMaxLevel(), building.getBuildingLevel() + 1);
                    }
                    if (building.getBuildingLevel() >= target || pendingUpgrade(dimension, marker.pos()) != null) {
                        return false;
                    }
                    new BuildRequestMessage(building, BuildRequestMessage.Mode.BUILD, builderPos).sendToServer();
                    RECENT_ASSIGNMENTS.put(key, now);
                    if (isLongTermProjectsUnlocked() && target > building.getBuildingLevel() + 1) {
                        PENDING_UPGRADES.add(new PendingUpgrade(
                            UpgradeKind.HUT, marker.colonyId(), dimension, marker.pos().immutable(),
                            target, builderPos.immutable(), building.getBuildingLevel(), false, now
                        ));
                        pendingChanged = true;
                    }
                } else {
                    new BuildRequestMessage(building, BuildRequestMessage.Mode.REPAIR, builderPos).sendToServer();
                    RECENT_ASSIGNMENTS.put(key, now);
                }
            } else if (marker.kind() == MapIcon.Kind.DECORATION) {
                RemoteDecorationsResponseMessage.DecorationData data =
                    RemoteBuildingData.decoration(marker.dimension(), marker.pos());
                if (data == null) {
                    return false;
                }
                RotationMirror rotation = rotationMirror(data.rotationMirrorOrdinal());
                if (mode == Mode.UPGRADE) {
                    int level = Utils.getBlueprintLevel(data.blueprintPath());
                    int target;
                    if (isLongTermProjectsUnlocked()) {
                        target = Math.min(upgradeTarget, DECORATION_MAX_LEVEL);
                        if (forceNextLevel) {
                            target = Math.max(target, Math.min(DECORATION_MAX_LEVEL, level + 1));
                        }
                    } else {
                        target = Math.min(DECORATION_MAX_LEVEL, level + 1);
                    }
                    if (level < 0 || target <= level || pendingUpgrade(dimension, marker.pos()) != null) {
                        return false;
                    }
                    String nextPath = data.blueprintPath().replace(
                        level + ".blueprint", (level + 1) + ".blueprint"
                    );
                    new DecorationBuildRequestMessage(
                        WorkOrderType.BUILD, marker.pos(), data.packName(), nextPath,
                        marker.dimension(), rotation, builderPos
                    ).sendToServer();
                    RECENT_ASSIGNMENTS.put(key, now);
                    if (isLongTermProjectsUnlocked() && target > level + 1) {
                        PENDING_UPGRADES.add(new PendingUpgrade(
                            UpgradeKind.DECORATION, marker.colonyId(), dimension, marker.pos().immutable(),
                            target, builderPos.immutable(), level, false, now
                        ));
                        pendingChanged = true;
                        MapIcons.requestDecorationsRefresh();
                    }
                } else {
                    new DecorationBuildRequestMessage(
                        WorkOrderType.REPAIR, marker.pos(), data.packName(), data.blueprintPath(),
                        marker.dimension(), rotation, builderPos
                    ).sendToServer();
                    RECENT_ASSIGNMENTS.put(key, now);
                }
            } else if (marker.kind() == MapIcon.Kind.PLANTATION_FIELD && mode == Mode.REPAIR) {
                RemoteRepairStatusResponseMessage.PlantationFieldInfo info =
                    RemoteBuildingData.plantationFieldMeta(marker.dimension(), marker.pos());
                if (info == null) {
                    return false;
                }
                new PlantationFieldBuildRequestMessage(
                    WorkOrderType.REPAIR, marker.pos(), info.packName(), info.blueprintPath(),
                    marker.dimension(), rotationMirror(info.rotationMirrorOrdinal()), builderPos
                ).sendToServer();
                RECENT_ASSIGNMENTS.put(key, now);
            }
        } catch (Throwable throwable) {
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.warn(
                "Could not send planner assignment for {} at {}", marker.kind(), marker.pos(), throwable
            );
        }
        return pendingChanged;
    }

    private static MapIcon leftDropTarget(MapScreen screen, double mouseX, double mouseY) {
        if (leftMenuVisible()) {
            if (formationMenuActive()) {
                if (insideFormationLayout(formationMenuLayout(screen, formationRows()), mouseX, mouseY)) {
                    return null;
                }
            } else if (insideBuilder(builderLayout(screen, builderChoices()), mouseX, mouseY)) {
                return null;
            }
        }
        if (overButtons(screen, mouseX, mouseY) || MapFilterButtons.isOver(screen, mouseX, mouseY)
            || ((MapScreenAccessor) (Object) screen).coloniestrivia$overControls(mouseX, mouseY)) {
            return null;
        }
        List<MapIcon> entries = currentEntries();
        MenuLayout layout = menuLayout(screen, entries);
        if (inside(layout, mouseX, mouseY)) {
            int index = entryAt(layout, entries, mouseX, mouseY);
            return index >= 0 ? entries.get(index) : null;
        }
        MapIcon icon = MapIcons.iconAt(screen, (int) mouseX, (int) mouseY);
        return icon != null && isMarkerVisible(icon) ? icon : null;
    }

    private static void dropLeftEntry(MapScreen screen, BuilderChoice entry, double mouseX, double mouseY) {
        if (entry == null || !entry.draggable()) {
            return;
        }
        MapIcon target = leftDropTarget(screen, mouseX, mouseY);
        if (target == null) {
            return;
        }
        if (mode == Mode.UPGRADE || mode == Mode.REPAIR) {
            if (!entry.builder() || entry.hutPos() == null) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                return;
            }
            ensurePendingUpgradesLoaded();
            long now = minecraft.level.getGameTime();
            if (assignTarget(target, entry.hutPos().immutable(), minecraft.level.dimension(), now, true)) {
                savePendingUpgrades();
            }
        } else if (isHiringMode()) {
            assignHireDrop(entry, target, mouseX, mouseY);
            clearSelectedCitizenAfterDrop(entry, target);
        } else if (mode == Mode.HOUSING) {
            assignHousingDrop(entry, target);
            clearSelectedCitizenAfterDrop(entry, target);
        }
    }

    /**
     * A citizen dropped onto a building in Hire, Recruit or Housing mode has committed to that
     * action, so the left-list selection highlight should not stay behind. Popup and redirect flows
     * already carry their own BuilderChoice and are not affected by clearing the general selection.
     */
    private static void clearSelectedCitizenAfterDrop(BuilderChoice entry, MapIcon target) {
        if (target == null || target.kind() != MapIcon.Kind.HUT
            || target.colonyId() != entry.colonyId()) {
            return;
        }
        if (sameBuilder(selectedBuilder, entry)) {
            selectedBuilder = null;
        }
    }

    private static boolean isOutOfSchoolEntry(BuilderChoice entry) {
        return entry != null
            && "coloniestrivia.citizen.out_of_school".equals(entry.groupLabelKey());
    }

    private static Set<MarkerKey> outOfSchoolSchoolMarkers(BuilderChoice entry) {
        Set<MarkerKey> result = new HashSet<>();
        Minecraft minecraft = Minecraft.getInstance();
        if (entry == null || minecraft.level == null) {
            return result;
        }
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony.getID() != entry.colonyId() || colony.getClientBuildingManager() == null) {
                continue;
            }
            for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
                PupilBuildingModuleView pupil = pupilModule(building);
                if (pupil != null && pupil.getMaxInhabitants() > 0 && !pupil.isFull()) {
                    result.add(new MarkerKey(MapIcon.Kind.HUT, building.getID()));
                }
            }
        }
        return result;
    }

    private static PupilBuildingModuleView pupilModule(IBuildingView building) {
        if (building == null) {
            return null;
        }
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module instanceof PupilBuildingModuleView pupil && module.getJobEntry() != null
                && ModJobs.PUPIL_ID.equals(module.getJobEntry().getKey())) {
                return pupil;
            }
        }
        return null;
    }

    private static List<WorkHutCandidate> workHutsForJob(IBuildingView target, ResourceLocation jobKey) {
        List<WorkHutCandidate> result = new ArrayList<>();
        if (target == null || target.getColony() == null || jobKey == null
            || target.getColony().getClientBuildingManager() == null) {
            return result;
        }
        for (IBuildingView building : target.getColony().getClientBuildingManager().getBuildings().values()) {
            for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
                if (module instanceof WorkerBuildingModuleView worker
                    && module.getJobEntry() != null && jobKey.equals(module.getJobEntry().getKey())
                    && module.getMaxInhabitants() > 0) {
                    result.add(new WorkHutCandidate(building, worker));
                    break;
                }
            }
        }
        return result;
    }

    private static WorkerBuildingModuleView workerModuleFor(IBuildingView building, String jobKey) {
        if (building == null || jobKey == null) {
            return null;
        }
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module instanceof WorkerBuildingModuleView worker && module.getJobEntry() != null
                && jobKey.equals(module.getJobEntry().getKey().toString())
                && module.getMaxInhabitants() > 0) {
                return worker;
            }
        }
        return null;
    }

    private static IAssignmentModuleView openAssignmentModule(IBuildingView building, ResourceLocation jobKey) {
        if (building == null || jobKey == null) {
            return null;
        }
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getJobEntry() != null && jobKey.equals(module.getJobEntry().getKey())
                && module.getMaxInhabitants() > 0 && !module.isFull()) {
                return module;
            }
        }
        return null;
    }

    private static void completeHiringRedirect(MapIcon marker) {
        HiringRedirect redirect = hiringRedirect;
        if (redirect == null || marker == null || marker.kind() != MapIcon.Kind.HUT
            || !redirect.allowedMarkers().contains(keyOf(marker))) {
            return;
        }
        IBuildingView workHut = IconLookup.building(marker);
        if (workHut == null || workHut.getColony() == null
            || workHut.getColony().getID() != redirect.colonyId()) {
            return;
        }
        ICitizenDataView citizen = workHut.getColony().getCitizen(redirect.entry().citizenId());
        if (citizen == null || citizen.isChild()) {
            hiringRedirect = null;
            return;
        }
        WorkerBuildingModuleView workerModule = workerModuleFor(workHut, redirect.jobKey());
        if (workerModule == null || workerModule.isFull()) {
            hiringRedirect = null;
            return;
        }
        workerModule.addCitizen(citizen);
        if (redirect.requirementModule() != null && !redirect.requirementModule().isFull()) {
            redirect.requirementModule().addCitizen(citizen);
        }
        hiringRedirect = null;
    }

    private static void assignHireDrop(
        BuilderChoice entry, MapIcon target, double anchorX, double anchorY
    ) {
        if (target.kind() != MapIcon.Kind.HUT) {
            return;
        }
        IBuildingView building = IconLookup.building(target);
        if (building == null || building.getColony() == null || !isHiringOpen(building)) {
            return;
        }
        if (mode == Mode.HIRE && isMilitaryBuilding(building) && !isStable(building)) {
            return;
        }
        if (mode == Mode.RECRUIT && !isMilitaryBuilding(building)) {
            return;
        }
        IColonyView colony = building.getColony();
        if (colony.getID() != entry.colonyId()) {
            return;
        }
        ICitizenDataView citizen = colony.getCitizen(entry.citizenId());
        if (citizen == null) {
            return;
        }
        if (citizen.isChild()) {
            IJobView job = citizen.getJobView();
            if (job != null && job.getEntry() != null && ModJobs.PUPIL_ID.equals(job.getEntry().getKey())) {
                return;
            }
            PupilBuildingModuleView pupil = pupilModule(building);
            if (pupil == null || pupil.getMaxInhabitants() <= 0 || pupil.isFull()) {
                return;
            }
            pupil.addCitizen(citizen);
            return;
        }
        var troopPlan = mode == Mode.RECRUIT ? TroopCompositionClient.rule(target) : null;
        Set<String> troopDeficits = troopPlan == null ? null
            : TroopCompositionClient.deficitJobs(building, troopPlan);
        if (isStable(building)) {
            ResourceLocation preferredJob = mode == Mode.RECRUIT
                ? ModJobs.CAVALRY_ID : ModJobs.STABLEMASTER_ID;
            if (troopDeficits != null && !troopDeficits.contains(preferredJob.toString())) {
                return;
            }
            IAssignmentModuleView preferred = openAssignmentModule(building, preferredJob);
            if (preferred != null) {
                preferred.addCitizen(citizen);
                return;
            }
        }
        // Job selection menu: all open job modules in a multi-job hut are offered to every
        // adult citizen, not only the modules where MineColonies' canAssign() returns true.
        // A single-job hut still hires directly.
        List<HiringOption> options = new ArrayList<>();
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getMaxInhabitants() <= 0 || module.isFull() || module.getJobEntry() == null) {
                continue;
            }
            if (!includesJobInHiringMode(building, module.getJobEntry().getKey())) {
                continue;
            }
            if (troopDeficits != null
                && !troopDeficits.contains(module.getJobEntry().getKey().toString())) {
                continue;
            }
            if (ModJobs.PUPIL_ID.equals(module.getJobEntry().getKey())) {
                continue; // pupil jobs are only offered through the out-of-school-children drag path
            }
            options.add(new HiringOption(
                module, Component.translatable(module.getJobEntry().getTranslationKey())
            ));
        }
        if (options.isEmpty()) {
            return;
        }
        boolean hasWorkerHutOption = false;
        for (HiringOption option : options) {
            if (option.module() instanceof WorkerBuildingModuleView) {
                hasWorkerHutOption = true;
                break;
            }
        }
        if (!hasWorkerHutOption) {
            HiringOption requirement = options.get(0);
            ResourceLocation jobKey = requirement.module().getJobEntry().getKey();
            List<WorkHutCandidate> candidates = workHutsForJob(building, jobKey);
            Component workHutName;
            if (!candidates.isEmpty()) {
                workHutName = Component.translatable(candidates.get(0).building().getBuildingDisplayName());
            } else if (ModJobs.DELIVERY_ID.equals(jobKey)) {
                workHutName = Component.translatable(ModBuildings.deliveryman.get().getTranslationKey());
            } else {
                workHutName = requirement.label();
            }
            Set<MarkerKey> allowed = new HashSet<>();
            for (WorkHutCandidate candidate : candidates) {
                if (candidate.module().getMaxInhabitants() > 0 && !candidate.module().isFull()) {
                    allowed.add(new MarkerKey(MapIcon.Kind.HUT, candidate.building().getID()));
                }
            }
            hiringPopup = null;
            hiringRedirect = new HiringRedirect(entry, requirement.module(), jobKey.toString(),
                entry.colonyId(), workHutName, Set.copyOf(allowed));
            return;
        }
        if (options.size() == 1) {
            options.get(0).module().addCitizen(citizen);
            return;
        }
        hiringPopup = new HiringPopup(entry, List.copyOf(options), anchorX, anchorY);
    }

    private static HiringPopupLayout hiringPopupLayout(MapScreen screen, HiringPopup popup) {
        Font font = Minecraft.getInstance().font;
        int titleWidth = font.width(Component.translatable("coloniestrivia.planner.hiring.title"));
        int width = Math.max(120, titleWidth + PADDING * 2);
        for (HiringOption option : popup.options()) {
            width = Math.max(width, Math.min(240, font.width(option.label()) + PADDING * 2 + 6));
        }
        int height = PADDING * 2 + BUILDER_TITLE_HEIGHT + popup.options().size() * BUILDER_ROW_HEIGHT;
        int x = Math.max(4, Math.min((int) Math.round(popup.anchorX() + 8), screen.width - width - 4));
        int y = Math.max(4, Math.min((int) Math.round(popup.anchorY() + 8), screen.height - height - 4));
        return new HiringPopupLayout(
            x, y, width, height, y + PADDING + BUILDER_TITLE_HEIGHT, BUILDER_ROW_HEIGHT
        );
    }

    private static int hiringPopupOptionAt(MapScreen screen, HiringPopup popup, double mouseX, double mouseY) {
        HiringPopupLayout layout = hiringPopupLayout(screen, popup);
        if (mouseX < layout.x() || mouseX >= layout.x() + layout.width()
            || mouseY < layout.rowsTop() || mouseY >= layout.y() + layout.height()) {
            return -1;
        }
        int index = (int) ((mouseY - layout.rowsTop()) / layout.rowHeight());
        return index >= 0 && index < popup.options().size() ? index : -1;
    }

    private static void renderHiringPopup(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (hiringPopup == null) {
            return;
        }
        HiringPopupLayout layout = hiringPopupLayout(screen, hiringPopup);
        Font font = Minecraft.getInstance().font;
        int x = layout.x();
        int y = layout.y();
        int w = layout.width();
        int h = layout.height();
        graphics.fill(x, y, x + w, y + h, BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
        graphics.drawString(font, Component.translatable("coloniestrivia.planner.hiring.title"),
            x + PADDING, y + PADDING, TEXT_HOVER, false);
        graphics.fill(x + PADDING, layout.rowsTop() - 2, x + w - PADDING, layout.rowsTop() - 1, TAB_BORDER);
        int hovered = hiringPopupOptionAt(screen, hiringPopup, mouseX, mouseY);
        for (int i = 0; i < hiringPopup.options().size(); i++) {
            HiringOption option = hiringPopup.options().get(i);
            int rowY = layout.rowsTop() + i * layout.rowHeight();
            if (i == hovered) {
                graphics.fill(x + 1, rowY, x + w - 1, rowY + layout.rowHeight(),
                    HutPicker.HOVER_BACKGROUND);
            }
            String label = font.plainSubstrByWidth(option.label().getString(), w - PADDING * 2);
            graphics.drawString(font, label, x + PADDING + 2, rowY + 5,
                i == hovered ? TEXT_HOVER : TEXT, false);
        }
    }

    private static void applyHiringPopupChoice(MapScreen screen, int index) {
        HiringPopup popup = hiringPopup;
        hiringPopup = null;
        if (popup == null || index < 0 || index >= popup.options().size()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        IColonyView colony = IColonyManager.getInstance().getColonyView(
            popup.citizen().colonyId(), minecraft.level.dimension()
        );
        ICitizenDataView citizen = colony == null ? null : colony.getCitizen(popup.citizen().citizenId());
        if (citizen != null && !citizen.isChild()) {
            IAssignmentModuleView module = popup.options().get(index).module();
            if (!module.isFull() && module.getJobEntry() != null
                && !ModJobs.PUPIL_ID.equals(module.getJobEntry().getKey())) {
                module.addCitizen(citizen);
            }
        }
    }

    private static void assignHousingDrop(BuilderChoice entry, MapIcon target) {
        if (target.kind() != MapIcon.Kind.HUT) {
            return;
        }
        IBuildingView building = IconLookup.building(target);
        if (!(building instanceof LivingBuildingView home) || building.getColony() == null) {
            return;
        }
        if (building.getColony().getID() != entry.colonyId()) {
            return;
        }
        if (home.getResidents().size() >= home.getMax()) {
            return;
        }
        ICitizenDataView citizen = building.getColony().getCitizen(entry.citizenId());
        if (citizen == null) {
            return;
        }
        BlockPos oldHome = citizen.getHomeBuilding();
        if (oldHome != null && home.getPosition().equals(oldHome)) {
            return; // native assign message would unassign when sent to the current home
        }
        if (!"coloniestrivia.citizen.homeless".equals(entry.groupLabelKey())
            && !"coloniestrivia.citizen.long_commute".equals(entry.groupLabelKey())) {
            return;
        }
        new AssignUnassignMessage(home, true, citizen.getId(), null).sendToServer();
        citizen.setHomeBuilding(home.getPosition());
    }

    private static List<GuardRef> collectSelectedGuardRefs() {
        Map<String, GuardRef> refs = new LinkedHashMap<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            IBuildingView building = IconLookup.building(marker);
            if (building == null || building.getColony() == null) {
                continue;
            }
            IColonyView colony = building.getColony();
            for (int citizenId : building.getAllAssignedCitizens()) {
                ICitizenDataView citizen = colony.getCitizen(citizenId);
                if (citizen == null) {
                    continue;
                }
                IJobView job = citizen.getJobView();
                if (job == null || job.getEntry() == null || !GUARD_JOBS.contains(job.getEntry().getKey())) {
                    continue;
                }
                refs.putIfAbsent(colony.getID() + ":" + citizenId,
                    new GuardRef(colony.getID(), citizenId));
            }
        }
        return List.copyOf(refs.values());
    }

    private static List<BlockPos> selectedGuardBuildingPositions() {
        List<BlockPos> buildings = new ArrayList<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() == MapIcon.Kind.HUT) {
                buildings.add(marker.pos().immutable());
            }
        }
        return buildings;
    }

    private static Map<BlockPos, List<GuardRef>> collectGuardRefsByBuilding() {
        Map<BlockPos, List<GuardRef>> result = new LinkedHashMap<>();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return result;
        }
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            IBuildingView building = IconLookup.building(marker);
            if (building == null || building.getColony() == null) {
                continue;
            }
            IColonyView colony = building.getColony();
            List<GuardRef> refs = new ArrayList<>();
            for (int citizenId : building.getAllAssignedCitizens()) {
                ICitizenDataView citizen = colony.getCitizen(citizenId);
                if (citizen == null) {
                    continue;
                }
                IJobView job = citizen.getJobView();
                if (job == null || job.getEntry() == null || !GUARD_JOBS.contains(job.getEntry().getKey())) {
                    continue;
                }
                refs.add(new GuardRef(colony.getID(), citizenId));
            }
            if (!refs.isEmpty()) {
                result.put(marker.pos().immutable(), List.copyOf(refs));
            }
        }
        return result;
    }

    /** Checks ownership from MineColonies' synced claim data instead of a client chunk. */
    private static boolean isInSelectedColony(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || pos == null) {
            return false;
        }
        IChunkClaimData claim = IColonyManager.getInstance().getClaimData(
            minecraft.level.dimension(), new ChunkPos(pos));
        if (claim == null || claim.getOwningColony() == 0) {
            return false;
        }
        int owner = claim.getOwningColony();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() == MapIcon.Kind.HUT && marker.colonyId() == owner) {
                return true;
            }
        }
        return false;
    }

    private static BlockPos validatedMapTarget(MapScreen screen, double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        BlockPos raw = ((MapScreenAccessor) (Object) screen).coloniestrivia$roughSpot(mouseX, mouseY);
        if (raw == null) {
            return null;
        }
        if (!isInSelectedColony(raw)) {
            showDeployNotice("coloniestrivia.guardorder.too_far");
            return null;
        }
        return raw.immutable();
    }

    private static void issueMoveOrder(MapScreen screen, double mouseX, double mouseY, boolean append) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || mode != Mode.DEPLOY
            || deployOrderMode != DeployOrderMode.MOVE || selected.isEmpty()) {
            return;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        if (buildings.isEmpty()) {
            return;
        }
        BlockPos target = validatedMapTarget(screen, mouseX, mouseY);
        if (target == null) {
            return;
        }
        List<GuardRef> guards = collectSelectedGuardRefs();
        if (guards.isEmpty()) {
            showDeployNotice("coloniestrivia.guardorder.no_guards");
            return;
        }
        new RemoteGuardOrderMessage(false, append, target, buildings).sendToServer();
        showCommandSuccess(guards.size());
        requestDeployStateSoon();
    }

    private static void issueHoldOrder(MapScreen screen, double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || mode != Mode.DEPLOY
            || deployOrderMode != DeployOrderMode.HOLD || selected.isEmpty()) {
            return;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        if (buildings.isEmpty()) {
            return;
        }
        BlockPos target = validatedMapTarget(screen, mouseX, mouseY);
        if (target == null) {
            return;
        }
        List<GuardRef> guards = collectSelectedGuardRefs();
        if (guards.isEmpty()) {
            showDeployNotice("coloniestrivia.guardorder.no_guards");
            return;
        }
        new RemoteGuardOrderMessage(true, false, target, buildings).sendToServer();
        showCommandSuccess(guards.size());
        requestDeployStateSoon();
    }

    private static void issuePatrolOrder(MapScreen screen, double mouseX, double mouseY, boolean clearAuto) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || mode != Mode.DEPLOY
            || deployOrderMode != DeployOrderMode.PATROL || selected.isEmpty()) {
            return;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        if (buildings.isEmpty()) {
            return;
        }
        List<GuardRef> guards = collectSelectedGuardRefs();
        if (guards.isEmpty()) {
            showDeployNotice("coloniestrivia.guardorder.no_guards");
            return;
        }
        if (clearAuto) {
            new RemoteGuardPatrolMessage(true, BlockPos.ZERO, buildings).sendToServer();
            showCommandSuccess(guards.size());
            requestDeployStateSoon();
            return;
        }
        BlockPos target = validatedMapTarget(screen, mouseX, mouseY);
        if (target == null) {
            return;
        }
        new RemoteGuardPatrolMessage(false, target, buildings).sendToServer();
        showCommandSuccess(guards.size());
        requestDeployStateSoon();
    }

    /** The former "Form" tab now disbands: all selected guard buildings switch to native AUTO patrol. */
    private static void issueFollowCommand() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || mode != Mode.DEPLOY
            || selected.isEmpty()) {
            return;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        if (buildings.isEmpty()) {
            return;
        }
        int guardCount = collectSelectedGuardRefs().size();
        new RemoteGuardFollowMessage(buildings).sendToServer();
        showCommandSuccess(guardCount);
        requestDeployStateSoon();
    }

    /** Disband: all selected guard buildings switch to native AUTO patrol. */
    private static void issueDismissCommand() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || mode != Mode.DEPLOY
            || selected.isEmpty()) {
            return;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        if (buildings.isEmpty()) {
            return;
        }
        int guardCount = collectSelectedGuardRefs().size();
        new RemoteGuardPatrolMessage(true, BlockPos.ZERO, buildings).sendToServer();
        showCommandSuccess(guardCount);
        requestDeployStateSoon();
    }

    private static void showCommandSuccess(int guardCount) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        deployNotice = Component.translatable("coloniestrivia.guardorder.issued_count", guardCount);
        deployNoticeUntilTick = minecraft.level.getGameTime() + 20L;
    }

    private static void showDeployNotice(String key) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        deployNotice = Component.translatable(key);
        deployNoticeUntilTick = minecraft.level.getGameTime() + 20L;
    }

    private static void requestDeployStateSoon() {
        lastDeployStateSignature = "";
        lastDeployStateRequestTick = 0L;
    }

    private static String selectedHutSignature() {
        List<String> keys = new ArrayList<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() == MapIcon.Kind.HUT) {
                keys.add(marker.pos().asLong() + ":" + marker.pos().getX() + "," + marker.pos().getZ());
            }
        }
        keys.sort(String::compareTo);
        return String.join("|", keys);
    }

    private static void pollDeployState(Minecraft minecraft, long now) {
        if (minecraft.level == null || !isActive() || owner == null || mode != Mode.DEPLOY) {
            return;
        }
        String signature = selectedHutSignature();
        if (signature.isEmpty()) {
            if (!lastDeployStateSignature.isEmpty()) {
                deployStates.clear();
                lastDeployStateSignature = "";
            }
            return;
        }
        if (!signature.equals(lastDeployStateSignature) || now - lastDeployStateRequestTick >= 20L) {
            List<BlockPos> buildings = selectedGuardBuildingPositions();
            if (buildings.isEmpty()) {
                return;
            }
            int requestId = ++nextDeployStateRequestId;
            latestDeployStateRequestId = requestId;
            lastDeployStateRequestTick = now;
            lastDeployStateSignature = signature;
            new RemoteDeployStateRequestMessage(requestId, buildings).sendToServer();
        }
    }

    public static void handleDeployStateResponse(
        int requestId, List<RemoteDeployStateResponseMessage.BuildingState> states
    ) {
        if (requestId != latestDeployStateRequestId || !isActive() || mode != Mode.DEPLOY) {
            return;
        }
        deployStates.clear();
        for (RemoteDeployStateResponseMessage.BuildingState state : states) {
            deployStates.put(state.buildingPos().immutable(), state);
        }
    }

    private static List<RemoteDeployStateResponseMessage.BuildingState> selectedDeployStates() {
        List<RemoteDeployStateResponseMessage.BuildingState> states = new ArrayList<>();
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            RemoteDeployStateResponseMessage.BuildingState state = deployStates.get(marker.pos());
            if (state == null) {
                return null;
            }
            states.add(state);
        }
        return states.isEmpty() ? null : states;
    }

    private static List<BlockPos> commonMoveRoute() {
        List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
        if (states == null) {
            return List.of();
        }
        List<BlockPos> first = states.get(0).moveWaypoints();
        if (first.isEmpty()) {
            return List.of();
        }
        for (int i = 1; i < states.size(); i++) {
            if (!first.equals(states.get(i).moveWaypoints())) {
                return List.of();
            }
        }
        return first;
    }

    private static BlockPos commonNextMoveAnchor() {
        List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
        if (states == null) {
            return null;
        }
        BlockPos first = states.get(0).nextMoveAnchor();
        if (first == null) {
            return null;
        }
        for (int i = 1; i < states.size(); i++) {
            if (!first.equals(states.get(i).nextMoveAnchor())) {
                return null;
            }
        }
        return first;
    }

    private static List<BlockPos> commonDefenseLine() {
        List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
        if (states == null) {
            return List.of();
        }
        List<BlockPos> first = states.get(0).defenseLine();
        if (first.isEmpty()) {
            return List.of();
        }
        for (int i = 1; i < states.size(); i++) {
            if (!first.equals(states.get(i).defenseLine())) {
                return List.of();
            }
        }
        return first;
    }

    private static Set<BlockPos> selectedGuardPosts() {
        Set<BlockPos> posts = new LinkedHashSet<>();
        List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
        if (states != null) {
            for (RemoteDeployStateResponseMessage.BuildingState state : states) {
                if (state.guardPos() != null) {
                    posts.add(state.guardPos());
                }
            }
        }
        return posts;
    }

    private static List<BlockPos> commonPatrolTargets() {
        List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
        if (states == null) {
            return List.of();
        }
        for (RemoteDeployStateResponseMessage.BuildingState state : states) {
            if (!state.manualPatrol()) {
                return List.of();
            }
        }
        List<BlockPos> first = null;
        for (MapIcon marker : selected.values()) {
            if (marker.kind() != MapIcon.Kind.HUT) {
                continue;
            }
            IBuildingView building = IconLookup.building(marker);
            if (!(building instanceof AbstractBuildingGuards.View guardView)) {
                continue;
            }
            List<BlockPos> targets = guardView.getPatrolTargets();
            if (first == null) {
                first = targets;
            } else if (!first.equals(targets)) {
                return List.of();
            }
        }
        return first == null ? List.of() : first;
    }

    private static void addDefenseDragPoint(double mouseX, double mouseY) {
        if (!defenseDragPoints.isEmpty()) {
            double[] last = defenseDragPoints.get(defenseDragPoints.size() - 1);
            if (Math.hypot(mouseX - last[0], mouseY - last[1]) < 3.0D) {
                return;
            }
        }
        defenseDragPoints.add(new double[]{mouseX, mouseY});
    }

    private static void finishDefenseDrag(MapScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || defenseDragPoints.isEmpty()) {
            defenseDragPoints.clear();
            return;
        }
        List<double[]> simplified = simplifyDefensePoints(defenseDragPoints, 1.25D);
        if (simplified.size() > 128) {
            List<double[]> reduced = new ArrayList<>();
            for (int i = 0; i < 128; i++) {
                reduced.add(simplified.get((int) Math.round(i * (simplified.size() - 1) / 127.0D)));
            }
            simplified = reduced;
        }
        List<BlockPos> buildings = selectedGuardBuildingPositions();
        List<GuardRef> guards = collectSelectedGuardRefs();
        List<BlockPos> anchors = new ArrayList<>();
        boolean inAnySelectedColony = false;
        for (double[] point : simplified) {
            BlockPos raw = ((MapScreenAccessor) (Object) screen)
                .coloniestrivia$roughSpot(point[0], point[1]);
            if (raw == null) {
                continue;
            }
            if (anchors.isEmpty() || !anchors.get(anchors.size() - 1).equals(raw)) {
                anchors.add(raw.immutable());
            }
            if (isInSelectedColony(raw)) {
                inAnySelectedColony = true;
            }
        }
        defenseDragPoints.clear();
        if (buildings.isEmpty() || guards.isEmpty()) {
            if (guards.isEmpty() && !buildings.isEmpty()) {
                showDeployNotice("coloniestrivia.guardorder.no_guards");
            }
            return;
        }
        if (anchors.isEmpty() || !inAnySelectedColony) {
            showDeployNotice("coloniestrivia.guardorder.too_far");
            return;
        }
        new RemoteGuardDefenseLineMessage(anchors, buildings).sendToServer();
        showCommandSuccess(guards.size());
        requestDeployStateSoon();
    }

    private static List<double[]> simplifyDefensePoints(List<double[]> points, double tolerance) {
        if (points.size() <= 2) {
            return new ArrayList<>(points);
        }
        boolean[] keep = new boolean[points.size()];
        keep[0] = true;
        keep[points.size() - 1] = true;
        simplifyDefenseSegment(points, 0, points.size() - 1, tolerance, keep);
        List<double[]> result = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (keep[i]) {
                result.add(points.get(i));
            }
        }
        return result;
    }

    private static void simplifyDefenseSegment(
        List<double[]> points, int start, int end, double tolerance, boolean[] keep
    ) {
        if (end <= start + 1) {
            return;
        }
        double ax = points.get(start)[0];
        double ay = points.get(start)[1];
        double bx = points.get(end)[0];
        double by = points.get(end)[1];
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSqr = dx * dx + dy * dy;
        double maxDistance = -1.0D;
        int maxIndex = -1;
        for (int i = start + 1; i < end; i++) {
            double px = points.get(i)[0];
            double py = points.get(i)[1];
            double t = lengthSqr <= 0.0D ? 0.0D
                : Math.max(0.0D, Math.min(1.0D, ((px - ax) * dx + (py - ay) * dy) / lengthSqr));
            double qx = ax + dx * t;
            double qy = ay + dy * t;
            double distance = Math.hypot(px - qx, py - qy);
            if (distance > maxDistance) {
                maxDistance = distance;
                maxIndex = i;
            }
        }
        if (maxDistance > tolerance && maxIndex > start) {
            keep[maxIndex] = true;
            simplifyDefenseSegment(points, start, maxIndex, tolerance, keep);
            simplifyDefenseSegment(points, maxIndex, end, tolerance, keep);
        }
    }

    private static double[] worldPointToScreen(MapViewport.View view, double x, double y, double z) {
        double u = Projection.u(x, z);
        double v = Projection.v(x, y, z);
        return new double[]{view.screenX(u, v), view.screenY(u, v)};
    }

    private static Drawing mapLine(
        MapScreen screen, MapViewport.View view, int color, double[] start, double[] end
    ) {
        return new Drawing(
            Drawing.Kind.STROKE, screen.dimension(), color,
            new double[]{
                mapU(view, start[0]), mapV(view, start[1]),
                mapU(view, end[0]), mapV(view, end[1])
            },
            ""
        );
    }

    private static void addWorldLine(
        List<Drawing> lines, MapScreen screen, MapViewport.View view, int color,
        double x1, double y1, double z1, double x2, double y2, double z2
    ) {
        double[] start = worldPointToScreen(view, x1, y1, z1);
        double[] end = worldPointToScreen(view, x2, y2, z2);
        lines.add(mapLine(screen, view, color, start, end));
    }

    private static List<double[]> representativeEntityPoints(
        MapViewport.View view, List<GuardRef> refs, double destinationX, double destinationY
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || refs == null || refs.isEmpty()) {
            return List.of();
        }
        List<double[]> points = new ArrayList<>();
        for (GuardRef ref : refs) {
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (!(entity instanceof AbstractEntityCitizen citizen)) {
                    continue;
                }
                ICitizenDataView data = citizen.getCitizenDataView();
                if (data == null || data.getColonyId() != ref.colonyId() || data.getId() != ref.citizenId()) {
                    continue;
                }
                points.add(worldPointToScreen(view, citizen.getX(), citizen.getY() + 0.8D, citizen.getZ()));
                break;
            }
        }
        if (points.size() <= 1) {
            return points;
        }
        boolean[] used = new boolean[points.size()];
        List<double[]> representatives = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (used[i]) {
                continue;
            }
            List<Integer> cluster = new ArrayList<>();
            List<Integer> queue = new ArrayList<>();
            cluster.add(i);
            queue.add(i);
            used[i] = true;
            for (int q = 0; q < queue.size(); q++) {
                double[] point = points.get(queue.get(q));
                for (int j = 0; j < points.size(); j++) {
                    if (used[j]) {
                        continue;
                    }
                    double[] other = points.get(j);
                    if (Math.hypot(point[0] - other[0], point[1] - other[1]) <= 32.0D) {
                        used[j] = true;
                        cluster.add(j);
                        queue.add(j);
                    }
                }
            }
            int best = cluster.get(0);
            double bestDistance = Double.MAX_VALUE;
            for (int index : cluster) {
                double[] point = points.get(index);
                double distance = Math.hypot(point[0] - destinationX, point[1] - destinationY);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = index;
                }
            }
            representatives.add(points.get(best));
        }
        return representatives;
    }

    private static void addEntityDestinationLines(
        List<Drawing> lines, MapScreen screen, MapViewport.View view, List<GuardRef> refs,
        BlockPos destination, int color
    ) {
        if (refs == null || refs.isEmpty()) {
            return;
        }
        double[] dest = worldPointToScreen(view,
            destination.getX() + 0.5D, destination.getY() + 0.5D, destination.getZ() + 0.5D);
        for (double[] source : representativeEntityPoints(view, refs, dest[0], dest[1])) {
            if (Math.hypot(source[0] - dest[0], source[1] - dest[1]) < 1.0D) {
                continue;
            }
            lines.add(mapLine(screen, view, color, source, dest));
        }
    }

    /** Diorama stroke overlay for route/patrol/defence lines and entity->next-destination links. */
    private static void renderDeployLines(MapScreen screen, GuiGraphics graphics) {
        if (mode != Mode.DEPLOY) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        MapViewport.View view = screen.view();
        if (minecraft.level == null || view == null) {
            return;
        }
        List<Drawing> lines = new ArrayList<>();
        final int moveColor = 0xFFFFD24D;
        final int holdColor = 0xFFFF9A4D;
        final int patrolColor = 0xFF54E0FF;
        if (defenseDragActive && defenseDragPoints.size() >= 2) {
            double[] previous = defenseDragPoints.get(0);
            for (int i = 1; i < defenseDragPoints.size(); i++) {
                double[] current = defenseDragPoints.get(i);
                lines.add(mapLine(screen, view, holdColor, previous, current));
                previous = current;
            }
        }
        if (deployOrderMode == DeployOrderMode.MOVE) {
            List<BlockPos> route = commonMoveRoute();
            for (int i = 1; i < route.size(); i++) {
                BlockPos a = route.get(i - 1);
                BlockPos b = route.get(i);
                addWorldLine(lines, screen, view, moveColor,
                    a.getX() + 0.5D, a.getY() + 0.5D, a.getZ() + 0.5D,
                    b.getX() + 0.5D, b.getY() + 0.5D, b.getZ() + 0.5D);
            }
        } else if (deployOrderMode == DeployOrderMode.HOLD) {
            List<BlockPos> defense = commonDefenseLine();
            for (int i = 1; i < defense.size(); i++) {
                BlockPos a = defense.get(i - 1);
                BlockPos b = defense.get(i);
                addWorldLine(lines, screen, view, holdColor,
                    a.getX() + 0.5D, a.getY() + 0.5D, a.getZ() + 0.5D,
                    b.getX() + 0.5D, b.getY() + 0.5D, b.getZ() + 0.5D);
            }
        } else if (deployOrderMode == DeployOrderMode.PATROL) {
            List<BlockPos> route = commonPatrolTargets();
            if (route.size() >= 2) {
                for (int i = 0; i < route.size(); i++) {
                    BlockPos a = route.get(i);
                    BlockPos b = route.get((i + 1) % route.size());
                    addWorldLine(lines, screen, view, patrolColor,
                        a.getX() + 0.5D, a.getY() + 0.5D, a.getZ() + 0.5D,
                        b.getX() + 0.5D, b.getY() + 0.5D, b.getZ() + 0.5D);
                }
            }
        }
        if (!lines.isEmpty()) {
            DRAWING_OVERLAY.draw(graphics, minecraft.font, view, lines, null, null, false);
        }
    }

    private static void renderDeployMarkers(MapScreen screen, GuiGraphics graphics) {
        if (mode != Mode.DEPLOY) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        MapViewport.View view = screen.view();
        if (minecraft.level == null || view == null) {
            return;
        }
        List<BlockPos> markers;
        ResourceLocation texture;
        if (deployOrderMode == DeployOrderMode.PATROL) {
            markers = commonPatrolTargets();
            texture = PATROL_MARKER;
        } else if (deployOrderMode == DeployOrderMode.MOVE) {
            markers = commonMoveRoute();
            texture = TARGET_MARKER;
        } else if (deployOrderMode == DeployOrderMode.HOLD) {
            markers = new ArrayList<>(selectedGuardPosts());
            if (markers.isEmpty()) {
                List<RemoteDeployStateResponseMessage.BuildingState> states = selectedDeployStates();
                if (states != null) {
                    Set<BlockPos> anchors = new LinkedHashSet<>();
                    for (RemoteDeployStateResponseMessage.BuildingState state : states) {
                        if (state.holdAnchor() != null) {
                            anchors.add(state.holdAnchor());
                        }
                    }
                    markers = new ArrayList<>(anchors);
                }
            }
            texture = GUARD_MARKER;
        } else {
            return;
        }
        if (markers.isEmpty()) {
            return;
        }
        graphics.enableScissor(view.x(), view.y() + 16,
            view.x() + view.width(), view.y() + view.height() - 14);
        try {
            for (BlockPos point : markers) {
                drawDeployMarker(graphics, view, point, texture);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private static void drawDeployMarker(
        GuiGraphics graphics, MapViewport.View view, BlockPos pos, ResourceLocation texture
    ) {
        double[] point = worldPointToScreen(view,
            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        int size = 12;
        graphics.blit(texture, (int) Math.round(point[0]) - size / 2,
            (int) Math.round(point[1]) - size / 2, 0, 0, size, size, size, size);
    }

    /** Runs every client tick: advances chained upgrades after each completed work order. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        ensurePendingUpgradesLoaded();
        long now = minecraft.level.getGameTime();
        pollDeployState(minecraft, now);
        pollFormationState(minecraft, now);
        RECENT_ASSIGNMENTS.entrySet().removeIf(entry -> now - entry.getValue() > 300L);
        if (PENDING_UPGRADES.isEmpty()) {
            return;
        }
        if (!isLongTermProjectsUnlocked()) {
            return;
        }
        boolean changed = false;
        Iterator<PendingUpgrade> iterator = PENDING_UPGRADES.iterator();
        while (iterator.hasNext()) {
            PendingUpgrade pending = iterator.next();
            long referenceTick = Math.max(pending.lastSentTick, pendingUpgradesLoadedTick);
            if (pending.kind == UpgradeKind.DECORATION) {
                int result = updateDecorationUpgrade(pending, now);
                if (result != 0) {
                    changed = true;
                }
                if (result == 2) {
                    iterator.remove();
                }
                continue;
            }
            IBuildingView building = IColonyManager.getInstance().getBuildingView(
                pending.dimension, pending.buildingPos
            );
            if (building == null) {
                if (now - referenceTick > 6000L) {
                    iterator.remove();
                    changed = true;
                }
                continue;
            }
            int level = building.getBuildingLevel();
            if (pending.sawWorkOrder) {
                if (building.hasWorkOrder()) {
                    if (pending.lastLevel != level) {
                        pending.lastLevel = level;
                        changed = true;
                    }
                    continue;
                }
                if (level > pending.lastLevel) {
                    pending.lastLevel = level;
                    changed = true;
                    if (level < pending.targetLevel && level < building.getBuildingMaxLevel()) {
                        pending.sawWorkOrder = false;
                        pending.lastSentTick = now;
                        new BuildRequestMessage(building, BuildRequestMessage.Mode.BUILD, pending.builderPos).sendToServer();
                    } else {
                        iterator.remove();
                    }
                } else {
                    // Work order vanished without a level change: cancelled/rejected, stop the chain.
                    iterator.remove();
                    changed = true;
                }
            } else if (building.hasWorkOrder()) {
                pending.sawWorkOrder = true;
                pending.lastLevel = level;
                changed = true;
            } else if (level > pending.lastLevel) {
                pending.lastLevel = level;
                changed = true;
                if (level < pending.targetLevel && level < building.getBuildingMaxLevel()) {
                    pending.lastSentTick = now;
                    new BuildRequestMessage(building, BuildRequestMessage.Mode.BUILD, pending.builderPos).sendToServer();
                } else {
                    iterator.remove();
                }
            } else if (now - referenceTick > 600L) {
                iterator.remove();
                changed = true;
            }
        }
        if (changed) {
            savePendingUpgrades();
        }
    }

    /** @return 0 = unchanged, 1 = state changed, 2 = remove this pending task. */
    private static int updateDecorationUpgrade(PendingUpgrade pending, long now) {
        long referenceTick = Math.max(pending.lastSentTick, pendingUpgradesLoadedTick);
        IColonyView colony = IColonyManager.getInstance().getColonyView(pending.colonyId, pending.dimension);
        boolean hasOrder = false;
        if (colony != null) {
            for (IWorkOrderView workOrder : colony.getWorkOrders()) {
                if (workOrder.getLocation().equals(pending.buildingPos)) {
                    hasOrder = true;
                    break;
                }
            }
        }
        RemoteDecorationsResponseMessage.DecorationData data =
            RemoteBuildingData.decoration(pending.dimension, pending.buildingPos);
        int level = data == null ? -1 : Utils.getBlueprintLevel(data.blueprintPath());
        if (hasOrder) {
            pending.lastSentTick = now;
            if (!pending.sawWorkOrder) {
                pending.sawWorkOrder = true;
                return 1;
            }
            return 0;
        }
        if (pending.sawWorkOrder) {
            if (data != null && level > pending.lastLevel) {
                pending.lastLevel = level;
                if (level < pending.targetLevel && level < DECORATION_MAX_LEVEL) {
                    sendDecorationUpgrade(pending, data, level);
                    pending.sawWorkOrder = false;
                    pending.lastSentTick = now;
                    MapIcons.requestDecorationsRefresh();
                } else {
                    return 2;
                }
                return 1;
            }
            if (data == null && now - referenceTick > 1200L) {
                return 2;
            }
            // Give the asynchronous decoration metadata refresh time to observe the new level.
            if (data != null && now - referenceTick > 1200L) {
                return 2;
            }
            return 0;
        }
        if (data != null && level > pending.lastLevel) {
            pending.lastLevel = level;
            if (level < pending.targetLevel && level < DECORATION_MAX_LEVEL) {
                sendDecorationUpgrade(pending, data, level);
                pending.lastSentTick = now;
                MapIcons.requestDecorationsRefresh();
            } else {
                return 2;
            }
            return 1;
        }
        if (now - referenceTick > 600L) {
            return 2;
        }
        return 0;
    }

    private static void sendDecorationUpgrade(
        PendingUpgrade pending, RemoteDecorationsResponseMessage.DecorationData data, int level
    ) {
        String nextPath = data.blueprintPath().replace(level + ".blueprint", (level + 1) + ".blueprint");
        new DecorationBuildRequestMessage(
            WorkOrderType.BUILD, pending.buildingPos, data.packName(), nextPath, pending.dimension,
            rotationMirror(data.rotationMirrorOrdinal()), pending.builderPos
        ).sendToServer();
    }

    /** Used by MapIcons.tick to keep requesting decoration metadata while a chain is pending. */
    public static boolean hasPendingDecorationUpgrades() {
        ensurePendingUpgradesLoaded();
        for (PendingUpgrade pending : PENDING_UPGRADES) {
            if (pending.kind == UpgradeKind.DECORATION) {
                return true;
            }
        }
        return false;
    }

    /** A stable per-save scope: local world folder+path for singleplayer, server address online. */
    private static String currentSaveScope(Minecraft minecraft) {
        if (minecraft == null) {
            return null;
        }
        IntegratedServer integrated = minecraft.getSingleplayerServer();
        if (integrated != null && minecraft.level != null) {
            Path root = integrated.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            String folder = root.getFileName() == null ? "world" : root.getFileName().toString();
            return "singleplayer_" + scopeSlug(folder) + "_" + shortScopeHash(root.toString());
        }
        ServerData server = minecraft.getCurrentServer();
        if (server != null) {
            String ip = server.ip == null ? "" : server.ip.trim().toLowerCase(java.util.Locale.ROOT);
            return "server_" + scopeSlug(ip) + "_" + shortScopeHash(ip);
        }
        return null;
    }

    private static String scopeSlug(String value) {
        String slug = value.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        if (slug.isEmpty()) {
            slug = "world";
        }
        return slug.length() > 40 ? slug.substring(0, 40) : slug;
    }

    private static String shortScopeHash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException exception) {
            return Integer.toHexString(value.hashCode());
        }
    }

    private static void ensurePendingUpgradesLoaded() {
        Minecraft minecraft = Minecraft.getInstance();
        String scope = currentSaveScope(minecraft);
        if (scope == null) {
            scope = "unknown";
        }
        if (pendingUpgradesLoaded && scope.equals(pendingUpgradesScope)) {
            return;
        }
        if (pendingUpgradesLoaded && pendingUpgradesFile != null) {
            // Leaving one save/world and joining another: write the old queue to its own file first.
            savePendingUpgrades();
            PENDING_UPGRADES.clear();
        }
        pendingUpgradesLoaded = true;
        pendingUpgradesScope = scope;
        pendingUpgradesLoadedTick = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        pendingUpgradesFile = PENDING_UPGRADES_DIR.resolve(scope + ".txt");
        Path source = pendingUpgradesFile;
        boolean migrateLegacy = !Files.isRegularFile(source)
            && Files.isRegularFile(LEGACY_PENDING_UPGRADES_FILE);
        if (migrateLegacy) {
            source = LEGACY_PENDING_UPGRADES_FILE;
        }
        if (!Files.isRegularFile(source)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(source, StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length != 13) {
                    continue;
                }
                try {
                    UpgradeKind kind = UpgradeKind.valueOf(parts[0]);
                    int colonyId = Integer.parseInt(parts[1]);
                    ResourceLocation dimensionId = ResourceLocation.tryParse(parts[2]);
                    if (dimensionId == null) {
                        continue;
                    }
                    ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimensionId);
                    BlockPos buildingPos = new BlockPos(
                        Integer.parseInt(parts[3]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5])
                    );
                    int target = Integer.parseInt(parts[6]);
                    BlockPos builderPos = new BlockPos(
                        Integer.parseInt(parts[7]), Integer.parseInt(parts[8]), Integer.parseInt(parts[9])
                    );
                    int lastLevel = Integer.parseInt(parts[10]);
                    boolean sawWorkOrder = Boolean.parseBoolean(parts[11]);
                    long lastSentTick = Long.parseLong(parts[12]);
                    PENDING_UPGRADES.add(new PendingUpgrade(
                        kind, colonyId, dimension, buildingPos, target, builderPos,
                        lastLevel, sawWorkOrder, lastSentTick
                    ));
                } catch (RuntimeException exception) {
                    com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.warn(
                        "Skipping malformed pending upgrade line: {}", line
                    );
                }
            }
            if (migrateLegacy) {
                savePendingUpgrades();
                Files.move(LEGACY_PENDING_UPGRADES_FILE,
                    LEGACY_PENDING_UPGRADES_FILE.resolveSibling("coloniestrivia-pending-upgrades.txt.migrated"),
                    StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.warn(
                "Could not read pending upgrades from {}", source, exception
            );
        }
    }

    private static void savePendingUpgrades() {
        Path file = pendingUpgradesFile;
        if (file == null) {
            return;
        }
        StringBuilder text = new StringBuilder();
        for (PendingUpgrade pending : PENDING_UPGRADES) {
            text.append(pending.kind.name()).append('\t')
                .append(pending.colonyId).append('\t')
                .append(pending.dimension.location()).append('\t')
                .append(pending.buildingPos.getX()).append('\t')
                .append(pending.buildingPos.getY()).append('\t')
                .append(pending.buildingPos.getZ()).append('\t')
                .append(pending.targetLevel).append('\t')
                .append(pending.builderPos.getX()).append('\t')
                .append(pending.builderPos.getY()).append('\t')
                .append(pending.builderPos.getZ()).append('\t')
                .append(pending.lastLevel).append('\t')
                .append(pending.sawWorkOrder).append('\t')
                .append(pending.lastSentTick).append('\n');
        }
        try {
            Files.createDirectories(PENDING_UPGRADES_DIR);
            Files.writeString(file, text.toString(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.warn(
                "Could not save pending upgrades to {}", file, exception
            );
        }
    }

    /**
     * Applies a hiring-mode button to every building currently in the right-hand menu.
     * Worker huts use all worker-capacity assignment modules; housing uses LivingBuildingView's
     * setter (which sends the housing-mode packet itself).
     */
    private static void applyBatchMode(HiringMode hiringMode) {
        if (!isHiringMode() && mode != Mode.HOUSING) {
            return;
        }
        for (MapIcon marker : currentEntries()) {
            IBuildingView building = IconLookup.building(marker);
            if (building == null) {
                continue;
            }
            if (mode == Mode.HOUSING) {
                if (building instanceof LivingBuildingView home) {
                    home.setHiringMode(hiringMode);
                }
            } else {
                for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
                    if (module.getMaxInhabitants() > 0) {
                        module.setHiringMode(hiringMode);
                    }
                }
            }
        }
    }

    private static HiringMode commonHiringMode(List<MapIcon> entries) {
        if (entries.isEmpty()) {
            return null;
        }
        HiringMode common = null;
        boolean found = false;
        for (MapIcon marker : entries) {
            IBuildingView building = IconLookup.building(marker);
            if (building == null) {
                return null;
            }
            if (mode == Mode.HOUSING) {
                if (!(building instanceof LivingBuildingView home)) {
                    return null;
                }
                HiringMode current = home.getHiringMode();
                if (!found) {
                    common = current;
                    found = true;
                } else if (current != common) {
                    return null;
                }
            } else {
                for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
                    if (module.getMaxInhabitants() <= 0) {
                        continue;
                    }
                    HiringMode current = module.getHiringMode();
                    if (!found) {
                        common = current;
                        found = true;
                    } else if (current != common) {
                        return null;
                    }
                }
            }
        }
        return found ? common : null;
    }

    /** Per-mode green → action: build window, settings page, manage workers or manage housing. */
    private static void activateArrow(MapIcon marker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (!ResearchAccess.canUseMarker(marker)) {
            return;
        }
        IBuildingView building = marker.kind() == MapIcon.Kind.HUT ? IconLookup.building(marker) : null;
        if (building != null) {
            if (building.getColony() == null) {
                return;
            }
            if (!building.getColony().getPermissions().hasPermission(minecraft.player, Action.ACCESS_HUTS)) {
                MessageUtils.format("com.minecolonies.coremod.permission.no").sendTo(minecraft.player);
                return;
            }
        }
        switch (mode) {
            case UPGRADE, REPAIR -> {
                if (marker.kind() == MapIcon.Kind.HUT && building != null) {
                    new WindowBuildBuilding(building.getColony(), building).openAsLayer();
                } else if (marker.kind() == MapIcon.Kind.DECORATION
                    || marker.kind() == MapIcon.Kind.PLANTATION_FIELD) {
                    MapIcons.select(marker);
                }
            }
            case DEPLOY -> {
                if (building != null) {
                    SettingsModuleView settings = building.getModuleViewByType(SettingsModuleView.class);
                    if (settings != null && settings.getWindow() != null) {
                        settings.getWindow().openAsLayer();
                    } else if (building.getWindow() != null) {
                        building.getWindow().openAsLayer();
                    }
                }
            }
            case HIRE, RECRUIT -> {
                if (building != null) {
                    new WindowHireWorker(building.getColony(), building.getID()).openAsLayer();
                }
            }
            case HOUSING -> {
                if (building instanceof LivingBuildingView home) {
                    new WindowAssignCitizen(building.getColony(), home).openAsLayer();
                }
            }
        }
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
        if (mode == Mode.LOGISTICS) {
            return true;
        }
        if (mode == Mode.DEPLOY) {
            List<Radar.Blip> blips = screen.blips();
            if (blips != null && !blips.isEmpty()) {
                Set<String> selectedGuards = new HashSet<>();
                for (BuilderChoice guard : deployGuardChoices()) {
                    selectedGuards.add(guard.colonyId() + ":" + guard.citizenId());
                }
                List<Radar.Blip> highlighted = new ArrayList<>();
                for (Radar.Blip blip : blips) {
                    if (blip.entity() instanceof AbstractEntityMinecoloniesRaider) {
                        highlighted.add(blip);
                    } else if (blip.entity() instanceof AbstractEntityCitizen citizen) {
                        ICitizenDataView data = citizen.getCitizenDataView();
                        if (data != null && selectedGuards.contains(
                            data.getColonyId() + ":" + data.getId())) {
                            highlighted.add(blip);
                        }
                    }
                }
                if (!highlighted.isEmpty()) {
                    // Unselected guards stay visible but dimmer under the planner mask; only
                    // selected-building guards and raiders are drawn above it.
                    Radar.draw(graphics, view, highlighted, true, false);
                }
            }
        }
        if (draggingSelection) {
            int x0 = (int) Math.round(Math.min(dragStartX, dragCurrentX));
            int x1 = (int) Math.round(Math.max(dragStartX, dragCurrentX));
            int y0 = (int) Math.round(Math.min(dragStartY, dragCurrentY));
            int y1 = (int) Math.round(Math.max(dragStartY, dragCurrentY));
            int rectangleColor = selectionErase ? 0xFFFF5555 : SELECTED_BLUE;
            graphics.fill(x0, y0, x1, y0 + 1, rectangleColor);
            graphics.fill(x0, y1 - 1, x1, y1, rectangleColor);
            graphics.fill(x0, y0, x0 + 1, y1, rectangleColor);
            graphics.fill(x1 - 1, y0, x1, y1, rectangleColor);
        }
        renderBuilderGuide(screen, graphics);
        renderDeployLines(screen, graphics);
        renderDeployMarkers(screen, graphics);
        return true;
    }

    private static void renderBuilderGuide(MapScreen screen, GuiGraphics graphics) {
        if (mode == Mode.DEPLOY && formationMenuActive()) {
            return;
        }
        if (selectedBuilder == null || (mode != Mode.UPGRADE && mode != Mode.REPAIR
            && mode != Mode.DEPLOY && !isHiringMode() && mode != Mode.HOUSING)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        syncSelectedBuilder(builderChoices());
        if (selectedBuilder == null) {
            return;
        }
        MapIcon hut = selectedBuilder.hutPos() == null ? null
            : MapIcons.findMarker(minecraft.level.dimension(), selectedBuilder.hutPos(), MapIcon.Kind.HUT);
        if (hut != null) {
            MapIcons.renderBuilderHut(graphics, screen, hut);
        }
        boolean orangeHome = isHiringMode()
            || (mode == Mode.HOUSING
                && "coloniestrivia.citizen.long_commute".equals(selectedBuilder.groupLabelKey()));
        if (orangeHome) {
            ICitizenDataView citizen = findClientCitizen(selectedBuilder);
            if (citizen != null && citizen.getHomeBuilding() != null) {
                MapIcon homeMarker = MapIcons.findMarker(minecraft.level.dimension(),
                    citizen.getHomeBuilding(), MapIcon.Kind.HUT);
                if (homeMarker != null) {
                    MapIcons.renderBuilderHut(graphics, screen, homeMarker, 0xFFFF8C1A, 0x66FF9A2D);
                }
            }
        }
        if (mode != Mode.UPGRADE && mode != Mode.REPAIR) {
            return;
        }
        if (hut == null) {
            return;
        }
        List<MapIcon> entries = currentEntries();
        if (entries.isEmpty()) {
            return;
        }
        MapViewport.View view = screen.view();
        double[] start = MapIcons.screenPoint(screen, hut);
        if (view == null || start == null) {
            return;
        }
        // Group target icon centres by 16x16 GUI-pixel cells and aim at each cell's centre.
        Map<Long, double[]> groups = new LinkedHashMap<>();
        for (MapIcon marker : entries) {
            double[] point = MapIcons.screenPoint(screen, marker);
            if (point == null) {
                continue;
            }
            long cellX = (long) Math.floor(point[0] / 16.0D);
            long cellZ = (long) Math.floor(point[1] / 16.0D);
            long key = (cellX << 32) ^ (cellZ & 0xFFFFFFFFL);
            double[] group = groups.computeIfAbsent(key, ignored -> new double[]{0.0D, 0.0D, 0.0D});
            group[0] += point[0];
            group[1] += point[1];
            group[2] += 1.0D;
        }
        if (groups.isEmpty()) {
            return;
        }
        List<Drawing> lines = new ArrayList<>();
        for (double[] group : groups.values()) {
            double targetX = group[0] / group[2];
            double targetY = group[1] / group[2];
            lines.add(new Drawing(
                Drawing.Kind.STROKE, screen.dimension(), 0xFF33DD66,
                new double[]{
                    mapU(view, start[0]), mapV(view, start[1]),
                    mapU(view, targetX), mapV(view, targetY)
                },
                ""
            ));
        }
        DRAWING_OVERLAY.draw(graphics, minecraft.font, view, lines, null, null, false);
    }

    private static double mapU(MapViewport.View view, double screenX) {
        return view.centerU() + (screenX - view.x() - view.width() / 2.0D) / view.zoom();
    }

    private static double mapV(MapViewport.View view, double screenY) {
        return view.centerV() + (screenY - view.y() - view.height() / 2.0D) / view.zoom();
    }

    /** Called at MapScreen render TAIL: the two persistent buttons and, when active, the panel. */
    public static boolean render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!isSandTableUnlocked()) {
            if (mode != null || owner != null) {
                reset();
            }
            return false;
        }
        if (mode != null && !isModeUnlocked(mode)) {
            reset();
            return false;
        }
        PlannerButtons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (!isActive()) {
            if (!isDioramaDrawingMode(screen) && !StockView.isActive()) {
                if (isPlanningUnlocked()) {
                    buttons.planning.render(graphics, mouseX, mouseY, partialTick);
                }
                if (isDefenseUnlocked()) {
                    buttons.defense.render(graphics, mouseX, mouseY, partialTick);
                }
            }
        } else {
            Button active = modeButton(buttons, mode);
            for (Button button : barButtons(buttons, isDefenseSubmode(mode))) {
                button.render(graphics, mouseX, mouseY, partialTick);
            }
            drawActiveFrame(graphics, active);
        }
        if (isActive()) {
            if (owner != screen) {
                reset();
            } else {
                updateHover(screen, mouseX, mouseY);
                if (mode == Mode.LOGISTICS) {
                    LogisticsPanel.render(screen, graphics, mouseX, mouseY, partialTick);
                } else {
                    renderMenu(screen, graphics, mouseX, mouseY);
                    renderBuilderMenu(screen, graphics, mouseX, mouseY);
                }
                if (leftDragActive && pressedLeftEntry != null) {
                    renderLeftDragGhost(screen, graphics, mouseX, mouseY);
                }
                renderHiringPopup(screen, graphics, mouseX, mouseY);
                if (hoveredRow >= 0) {
                    if (hoveredDelete) {
                        screen.setTooltipForNextRenderPass(
                            Component.translatable("coloniestrivia.planner.tooltip.delete")
                        );
                    } else if (hoveredVisibility) {
                        List<MapIcon> hoveredEntries = currentEntries();
                        if (hoveredRow >= 0 && hoveredRow < hoveredEntries.size()) {
                            boolean hidden = HiddenIcons.isHidden(hoveredEntries.get(hoveredRow));
                            screen.setTooltipForNextRenderPass(Component.translatable(
                                hidden
                                    ? "coloniestrivia.planner.tooltip.visibility.hidden"
                                    : "coloniestrivia.planner.tooltip.visibility.visible"
                            ));
                        }
                    } else if (hoveredArrow) {
                        screen.setTooltipForNextRenderPass(
                            Component.translatable("coloniestrivia.planner.tooltip.details")
                        );
                    }
                }
                if (hoveredBuilderArrow) {
                    screen.setTooltipForNextRenderPass(
                        Component.translatable("coloniestrivia.planner.tooltip.citizen_info")
                    );
                }
                long deployNow = Minecraft.getInstance().level == null
                    ? 0L : Minecraft.getInstance().level.getGameTime();
                if (deployNotice != null && deployNow < deployNoticeUntilTick) {
                    screen.setTooltipForNextRenderPass(deployNotice);
                } else {
                    if (deployNotice != null) {
                        deployNotice = null;
                    }
                    if (mode == Mode.DEPLOY) {
                        MenuLayout deployLayout = menuLayout(screen, currentEntries());
                        if (inside(deployLayout, mouseX, mouseY) && mouseY < deployLayout.rowsTop) {
                            int tabIndex = topButtonIndex(deployLayout,
                                DeployOrderMode.values().length, mouseX, mouseY);
                            String tooltipKey = switch (tabIndex) {
                                case 0 -> "coloniestrivia.deploy.tooltip.move";
                                case 1 -> "coloniestrivia.deploy.tooltip.hold";
                                case 2 -> "coloniestrivia.deploy.tooltip.patrol";
                                case 3 -> "coloniestrivia.deploy.tooltip.follow";
                                case 4 -> "coloniestrivia.deploy.tooltip.dismiss";
                                default -> null;
                            };
                            if (tooltipKey != null) {
                                screen.setTooltipForNextRenderPass(Component.translatable(tooltipKey));
                            }
                        }
                    }
                    if (isHiringMode() && hiringRedirect != null
                        && !overPlannerUi(screen, mouseX, mouseY)
                        && !MapFilterButtons.isOver(screen, mouseX, mouseY)
                        && !overButtons(screen, mouseX, mouseY)
                        && !((MapScreenAccessor) (Object) screen).coloniestrivia$overControls(mouseX, mouseY)) {
                        screen.setTooltipForNextRenderPass(Component.translatable(
                            "coloniestrivia.hire.choose_workplace", hiringRedirect.workHutName()
                        ));
                    }
                }
                Font font = Minecraft.getInstance().font;
                String help = Component.translatable(mode == Mode.LOGISTICS
                    ? "coloniestrivia.logistics.help" : "coloniestrivia.planner.help").getString();
                // Cover Diorama's normal bottom-left help while the planner owns map drag/wheel.
                // Fully opaque so Diorama's native bottom help cannot show through underneath.
                graphics.fill(0, screen.height - 14, screen.width, screen.height, 0xFF000000);
                graphics.drawString(font, help, 6, screen.height - 11, -3616550, false);
                Component researchNotice = ResearchAccess.noticeComponent();
                if (researchNotice != null) {
                    screen.setTooltipForNextRenderPass(researchNotice);
                }
                renderFormationDialog(screen, graphics, mouseX, mouseY);
                if (mode == Mode.RECRUIT && TroopCompositionPanel.isOpen()) {
                    TroopCompositionPanel.render(
                        screen, graphics, mouseX, mouseY, partialTick);
                }
            }
        }
        graphics.flush();
        return true;
    }

    private static Button modeButton(PlannerButtons buttons, Mode current) {
        return switch (current) {
            case UPGRADE -> buttons.upgrade;
            case REPAIR -> buttons.repair;
            case DEPLOY -> buttons.deploy;
            case RECRUIT -> buttons.recruit;
            case HIRE -> buttons.hire;
            case HOUSING -> buttons.housing;
            case LOGISTICS -> buttons.logistics;
        };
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

        List<HiringMode> topModes = topModes();
        if (!topModes.isEmpty()) {
            int buttonWidth = topButtonWidth(layout, topModes.size());
            HiringMode common = commonHiringMode(entries);
            for (int i = 0; i < topModes.size(); i++) {
                drawTab(
                    graphics, font,
                    x + PADDING + i * (buttonWidth + TOP_BUTTON_GAP),
                    y + PADDING, buttonWidth,
                    hiringModeLabel(topModes.get(i)), topModes.get(i) == common
                );
            }
        }
        if (mode == Mode.DEPLOY) {
            renderDeployTabs(graphics, font, layout);
        }
        if (mode == Mode.UPGRADE || mode == Mode.REPAIR) {
            renderAssignControls(graphics, layout, font, mouseX, mouseY);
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
                    TroopCompositionClient.renderMarker(graphics, marker, contentX, rowY + 2);
                }
                int textX = contentX + ICON_SIZE + ICON_GAP;
                int maxTextWidth = Math.max(8, arrowX(layout) - textX - 2);
                String text = font.plainSubstrByWidth(labelFor(marker).getString(), maxTextWidth);
                graphics.drawString(font, text, textX, rowY + 5, hovered ? TEXT_HOVER : TEXT, false);
                if (hovered) {
                    int arrowX = arrowX(layout);
                    int arrowY = rowY + (ROW_HEIGHT - ARROW_SIZE) / 2;
                    graphics.fill(arrowX, arrowY, arrowX + ARROW_SIZE, arrowY + ARROW_SIZE,
                        hoveredArrow ? 0xFF39A64A : 0xFF2E7D32);
                    String arrow = "→";
                    graphics.drawString(font, arrow,
                        arrowX + (ARROW_SIZE - font.width(arrow)) / 2,
                        arrowY + (ARROW_SIZE - 8) / 2,
                        TEXT_HOVER, false);
                    if (isInformationFilteringUnlocked()) {
                        int visibilityX = visibilityX(layout);
                        int visibilityY = rowY + (ROW_HEIGHT - VISIBILITY_SIZE) / 2;
                        boolean hiddenIcon = HiddenIcons.isHidden(marker);
                        graphics.fill(visibilityX, visibilityY,
                            visibilityX + VISIBILITY_SIZE, visibilityY + VISIBILITY_SIZE,
                            hiddenIcon ? 0xFFD8A31A : 0xFF2468C8);
                        graphics.blit(
                            hiddenIcon ? INVISIBLE_ICON : VISIBLE_ICON,
                            visibilityX, visibilityY, 0, 0,
                            VISIBILITY_SIZE, VISIBILITY_SIZE, VISIBILITY_SIZE, VISIBILITY_SIZE
                        );
                    }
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
