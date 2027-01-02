package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.permissions.Action;
import dev.diorama.MapScreen;
import dev.diorama.Projection;
import dev.diorama.drawing.Drawing;
import dev.diorama.drawing.DrawingOverlay;
import dev.diorama.render.MapViewport;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

/**
 * Administration research levels, remote-management distance checks and the two-second feedback
 * shown when a player tries to open/select a hut outside their unlocked range.
 */
public final class ResearchAccess {
    public static final ResourceLocation SANDTABLE =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/sandtable");
    public static final ResourceLocation MESSENGER =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/messenger");
    public static final ResourceLocation HERALD =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/herald");
    public static final ResourceLocation HERMES =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/hermes");
    public static final ResourceLocation CITY_PLANNING =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/city_planning");
    public static final ResourceLocation REPAIR_ORDERS =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/repair_orders");
    public static final ResourceLocation ART_OF_WAR =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/art_of_war");
    public static final ResourceLocation CONSCRIPTION =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/conscription");
    public static final ResourceLocation TROOP_COMPOSITION =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/troop_composition");
    public static final ResourceLocation JOB_PLACEMENT =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/job_placement");
    public static final ResourceLocation HOUSING_WELFARE =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/housing_welfare");
    public static final ResourceLocation LONG_TERM_PROJECTS =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/long_term_projects");
    public static final ResourceLocation FORMATION_TRAINING =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/formation_training");
    public static final ResourceLocation BATTLEFIELD_COMMAND =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/battlefield_command");
    public static final ResourceLocation INFORMATION_FILTERING =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/information_filtering");
    public static final ResourceLocation LOGISTICS_DISPATCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/logistics_dispatch");
    public static final ResourceLocation STANDARDIZED_ARMOR =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/standardized_armor");
    public static final ResourceLocation FIELD_MEDIC =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/field_medic");

    public static final String NOTICE_NEED_MESSENGER = "coloniestrivia.research.access.need_messenger";
    public static final String NOTICE_NEED_HERALD = "coloniestrivia.research.access.need_herald";
    public static final String NOTICE_NEED_HERMES = "coloniestrivia.research.access.need_hermes";
    public static final String NOTICE_NEED_BATTLEFIELD_COMMAND =
        "coloniestrivia.research.access.need_battlefield_command";
    public static final String NOTICE_NEED_TROOP_COMPOSITION =
        "coloniestrivia.research.access.need_troop_composition";

    private static final int MESSENGER_RANGE = 100;
    private static final int HERALD_RANGE = 200;
    private static final long NOTICE_MS = 2000L;
    private static final DrawingOverlay DRAWING_OVERLAY = new DrawingOverlay();
    private static final Map<ResourceLocation, GateCache> GATE_CACHE = new HashMap<>();

    private record GateCache(long checkedAt, boolean unlocked) {
    }

    private static long noticeUntilMs;
    private static String noticeKey;
    private static long rangeUntilMs;
    private static int rangeRadius;

    private ResearchAccess() {
    }

    public static boolean isResearchComplete(IColonyView colony, ResourceLocation researchId) {
        if (colony == null || colony.getResearchManager() == null) {
            return false;
        }
        var tree = colony.getResearchManager().getResearchTree();
        return tree != null && tree.isComplete(researchId);
    }

    /** Research is colony-wide; the player sees its effect only in colonies they manage. */
    public static boolean isUnlockedInAnyManagedColony(ResourceLocation researchId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        GateCache cached = GATE_CACHE.get(researchId);
        if (cached != null && now - cached.checkedAt >= 0L && now - cached.checkedAt < 250L) {
            return cached.unlocked;
        }
        boolean unlocked = false;
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (colony == null || colony.getPermissions() == null) {
                continue;
            }
            if (!colony.getPermissions().isColonyMember(minecraft.player)
                || !colony.getPermissions().hasPermission(minecraft.player, Action.ACCESS_HUTS)) {
                continue;
            }
            if (isResearchComplete(colony, researchId)) {
                unlocked = true;
                break;
            }
        }
        GATE_CACHE.put(researchId, new GateCache(now, unlocked));
        return unlocked;
    }

    /**
     * @return 0 when remote management is not unlocked, 100/200 for Messenger/Herald, or
     *         Integer.MAX_VALUE for Hermes (unlimited within the colony).
     */
    public static int remoteRange(IColonyView colony) {
        if (!isResearchComplete(colony, MESSENGER)) {
            return 0;
        }
        if (isResearchComplete(colony, HERMES)) {
            return Integer.MAX_VALUE;
        }
        return isResearchComplete(colony, HERALD) ? HERALD_RANGE : MESSENGER_RANGE;
    }

    /** Gate for opening a hut GUI or selecting a map marker in planner mode. */
    public static boolean canUseMarker(MapIcon marker) {
        if (marker == null) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return false;
        }
        IColonyView colony = IconLookup.colony(marker);
        if (colony == null) {
            return true;
        }
        int range = remoteRange(colony);
        if (range <= 0) {
            showNotice(NOTICE_NEED_MESSENGER, 0);
            return false;
        }
        if (range == Integer.MAX_VALUE) {
            return true; // Hermes removes the distance cap; targets remain colony buildings.
        }
        // The remote-command area is a square on the XZ plane, matching the AREA shape drawn by
        // renderRangeSquare. Both horizontal axes must be strictly inside +/-range; height (Y)
        // does not matter and this is not a Euclidean/straight-line check.
        double dx = Math.abs(player.getX() - (marker.pos().getX() + 0.5D));
        double dz = Math.abs(player.getZ() - (marker.pos().getZ() + 0.5D));
        if (dx >= range || dz >= range) {
            boolean needsHermes = range >= HERALD_RANGE;
            showNotice(needsHermes ? NOTICE_NEED_HERMES : NOTICE_NEED_HERALD, range);
            return false;
        }
        return true;
    }

    private static void showNotice(String key, int radius) {
        long now = System.currentTimeMillis();
        noticeKey = key;
        noticeUntilMs = now + NOTICE_MS;
        if (radius > 0) {
            rangeRadius = radius;
            rangeUntilMs = noticeUntilMs;
        } else {
            rangeRadius = 0;
            rangeUntilMs = 0L;
        }
    }

    /** Two-second "requires Battlefield Command" feedback for the Deploy selection-mode button. */
    public static void showBattlefieldCommandNotice() {
        showNotice(NOTICE_NEED_BATTLEFIELD_COMMAND, 0);
    }

    /** Two-second "requires Troop Composition" feedback for the recruit composition button. */
    public static void showTroopCompositionNotice() {
        showNotice(NOTICE_NEED_TROOP_COMPOSITION, 0);
    }

    public static boolean isNoticeActive() {
        return noticeKey != null && System.currentTimeMillis() < noticeUntilMs;
    }

    public static Component noticeComponent() {
        return isNoticeActive() ? Component.translatable(noticeKey) : null;
    }

    public static List<FormattedCharSequence> noticeTooltip() {
        Component notice = noticeComponent();
        return notice == null ? null : List.of(notice.getVisualOrderText());
    }

    /** Draws Diorama's AREA shape around the player for the current maximum range. */
    public static void renderRangeSquare(GuiGraphics graphics, MapScreen screen) {
        long now = System.currentTimeMillis();
        if (now >= rangeUntilMs || rangeRadius <= 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        MapViewport.View view = screen.view();
        if (minecraft.player == null || minecraft.level == null || view == null
            || !minecraft.level.dimension().location().toString().equals(screen.dimension())) {
            return;
        }
        Player player = minecraft.player;
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        double r = rangeRadius;
        double[] xs = new double[]{x - r, x + r, x + r, x - r};
        double[] zs = new double[]{z - r, z - r, z + r, z + r};
        double[] points = new double[8];
        for (int i = 0; i < 4; i++) {
            points[i * 2] = Projection.u(xs[i], zs[i]);
            points[i * 2 + 1] = Projection.v(xs[i], y, zs[i]);
        }
        Drawing area = new Drawing(Drawing.Kind.AREA, screen.dimension(), 0xFFFF2A2A, points, "");
        DRAWING_OVERLAY.draw(graphics, minecraft.font, view, List.of(area), null, null, false);
    }
}
