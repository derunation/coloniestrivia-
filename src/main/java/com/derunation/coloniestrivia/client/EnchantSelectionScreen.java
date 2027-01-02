package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.enchant.EnchanterItemCategories;
import com.derunation.coloniestrivia.enchant.EnchanterItemCategories.Category;
import com.derunation.coloniestrivia.network.EnchantItemRequestMessage;
import com.minecolonies.core.colony.buildings.workerbuildings.PostBox;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Enchantment picker opened from the mailbox "附魔物品" button.
 *
 * <p>This deliberately reuses the geometry, palette and interaction layout of
 * {@link LogisticsPanel}: the outer three-column {@code Layout} and the centre {@code CenterMetrics}
 * (slot list column, item picker column, search field, pager, confirm/cancel buttons) are computed
 * with the same formulas. Only the middle and right panels are shown, and the logistics "Auto" /
 * "Empty" buttons are omitted. The category list replaces the equipment-slot list; the right
 * panel keeps the logistics title/subtitle/bordered-content-box layout and hosts the enchantment
 * rows.</p>
 */
public final class EnchantSelectionScreen extends net.minecraft.client.gui.screens.Screen {
    // Geometry and palette copied from LogisticsPanel so both screens line up exactly.
    private static final int MARGIN = 6;
    private static final int GAP = 6;
    private static final int PANEL_Y = 44;
    private static final int ROW_HEIGHT = 18;
    private static final int SLOT_ROW_HEIGHT = 22;
    private static final int SLOT_ROW_STEP = 23;
    private static final int BG = 0xE6101024;
    private static final int BORDER = 0xFF5A5A7A;
    private static final int TEXT = 0xFFE4E4F4;
    private static final int HINT = 0xFF9A9AB0;
    private static final int SELECTED = 0xFF2E4A8A;
    private static final int HOVER = 0xFF3A3A5A;
    private static final int ROW = 0xFF1C1C32;
    private static final int DISABLED_BG = 0xFF151520;
    private static final int DISABLED_TEXT = 0xFF67677C;
    private static final int EXACT = 0xFFFFD27A;
    private static final int ACCENT = 0xFF7FA0E0;
    private static final int ENCHANT_ROW_H = 18;
    private static final int RIGHT_BOX = 0xFF141426;
    private static final int SELECTED_ITEM_BG = 0xFF253C5C;

    private record Layout(
        int leftX, int centerX, int rightX, int y, int height,
        int leftW, int centerW, int rightW, int gap
    ) {
    }

    private record CenterMetrics(
        int x, int y, int w, int h, int contentTop, int slotW, int itemX, int itemW,
        int optionY, int searchY, int listTop, int bottomY, int rows,
        int slotVisibleRows, int slotBottom
    ) {
    }

    private record EnchantRow(ResourceLocation id, Holder<Enchantment> holder, int level, String name) {
    }

    private final PostBox.View postBoxView;
    private final net.minecraft.client.gui.screens.Screen parent;
    private final Map<Category, List<ItemStack>> itemCache = new EnumMap<>(Category.class);
    private final Map<Item, Boolean> applicableCache = new HashMap<>();
    private final Map<ResourceLocation, Integer> selected = new LinkedHashMap<>();
    private final List<Category> categories = List.of(Category.values());
    private List<EnchantRow> available = List.of();
    private List<ItemStack> filteredItems = List.of();
    private String filteredKey = "";
    private Category category = Category.HELMET;
    private ItemStack selectedItem = ItemStack.EMPTY;
    private EditBox searchBox;
    private int page;
    private int slotScroll;
    private int enchantScroll;

    public EnchantSelectionScreen(PostBox.View postBoxView, net.minecraft.client.gui.screens.Screen parent) {
        super(Component.translatable("coloniestrivia.enchant.screen_title"));
        this.postBoxView = postBoxView;
        this.parent = parent;
    }

    /** Opens the picker above the mailbox window. */
    public static void open(PostBox.View view) {
        if (view == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.setScreen(new EnchantSelectionScreen(view, minecraft.screen));
    }

    @Override
    protected void init() {
        super.init();
        String previousQuery = this.searchBox == null ? "" : this.searchBox.getValue();
        this.searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 14,
            Component.translatable("coloniestrivia.logistics.search"));
        this.searchBox.setBordered(true);
        this.searchBox.setMaxLength(64);
        this.searchBox.setHint(Component.translatable("coloniestrivia.logistics.search.hint"));
        this.searchBox.setResponder(value -> {
            this.page = 0;
            this.filteredKey = "";
        });
        this.searchBox.setFocused(true);
        if (!previousQuery.isEmpty()) {
            this.searchBox.setValue(previousQuery);
        }
    }

    // ------------------------------------------------------------------
    // Layout (identical formulas to LogisticsPanel)
    // ------------------------------------------------------------------

    private Layout layout() {
        int y = PANEL_Y;
        int height = Math.max(120, sidePanelMaxHeight());
        int total = Math.max(200, this.width - MARGIN * 2 - GAP * 2);
        int side = Math.max(100, Math.min(280, total / 5));
        if (total - side * 2 < 260) {
            side = Math.max(100, (total - 260) / 2);
        }
        int center = Math.max(140, total - side * 2);
        int leftX = MARGIN;
        int centerX = leftX + side + GAP;
        int rightX = centerX + center + GAP;
        return new Layout(leftX, centerX, rightX, y, height, side, center, side, GAP);
    }

    /** Same formula as BuildPlanner.sidePanelMaxHeight(MapScreen). */
    private int sidePanelMaxHeight() {
        int topHeight = 16 + 3;
        int available = this.height - PANEL_Y - 16 - 5 * 2 - topHeight;
        int maxRows = Math.max(1, available / 20);
        return 5 * 2 + topHeight + maxRows * 20;
    }

    private CenterMetrics centerMetrics(Layout layout) {
        int x = layout.centerX;
        int y = layout.y;
        int w = layout.centerW;
        int slotW = Math.max(72, (int) ((w - 18) * 0.38));
        int itemW = w - 18 - slotW;
        if (itemW < 96) {
            itemW = Math.max(56, Math.min(120, w - 18 - 72));
            slotW = Math.max(60, w - 18 - itemW);
        }
        int itemX = x + 6 + slotW + 6;
        int contentTop = y + 22;
        int optionY = contentTop;
        int searchY = optionY + 16;
        int listTop = searchY + 18;
        int bottomY = y + layout.height - 18;
        int rows = Math.max(1, (bottomY - listTop - 2) / ROW_HEIGHT);
        int slotBottom = y + layout.height - 24;
        int slotVisibleRows = Math.max(1, (slotBottom - contentTop - 2) / SLOT_ROW_STEP);
        return new CenterMetrics(x, y, w, layout.height, contentTop, slotW, itemX, itemW,
            optionY, searchY, listTop, bottomY, rows, slotVisibleRows, slotBottom);
    }

    private static int actionButtonY(Layout layout) {
        return layout.y + layout.height - 18;
    }

    private static int actionButtonWidth(CenterMetrics cm) {
        return Math.max(28, Math.min(56, (cm.slotW - 8) / 2));
    }

    private static boolean inRect(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    // ------------------------------------------------------------------
    // Item / enchant data
    // ------------------------------------------------------------------

    private List<ItemStack> items(Category cat) {
        return this.itemCache.computeIfAbsent(cat, current -> {
            List<ItemStack> result = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (RomanAntiquityHiddenItems.isHidden(item)) {
                    continue;
                }
                ItemStack stack = new ItemStack(item);
                if (!stack.isDamageableItem() || !EnchanterItemCategories.categoriesOf(stack).contains(current)) {
                    continue;
                }
                if (this.applicableCache.computeIfAbsent(item, ignored -> this.hasApplicableEnchantment(stack))) {
                    result.add(stack);
                }
            }
            result.sort(Comparator.comparing(s -> s.getHoverName().getString()));
            return List.copyOf(result);
        });
    }

    private boolean hasApplicableEnchantment(ItemStack stack) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return false;
        }
        var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (Enchantment enchantment : registry) {
            if (enchantment.canEnchant(stack)) {
                return true;
            }
        }
        return false;
    }

    private List<ItemStack> filteredItems() {
        String query = this.searchQuery().trim().toLowerCase(Locale.ROOT);
        String key = this.category.name() + "|" + query;
        if (key.equals(this.filteredKey)) {
            return this.filteredItems;
        }
        this.filteredKey = key;
        if (query.isEmpty()) {
            this.filteredItems = this.items(this.category);
            return this.filteredItems;
        }
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : this.items(this.category)) {
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().toLowerCase(Locale.ROOT);
            String name = stack.getHoverName().getString();
            if (PinyinSearch.matches(name, id, query)) {
                result.add(stack);
            }
        }
        this.filteredItems = result;
        return result;
    }

    private String searchQuery() {
        return this.searchBox == null ? "" : this.searchBox.getValue();
    }

    private void selectCategory(Category newCategory) {
        if (newCategory == this.category) {
            return;
        }
        this.category = newCategory;
        this.selectedItem = ItemStack.EMPTY;
        this.selected.clear();
        this.available = List.of();
        this.page = 0;
        this.enchantScroll = 0;
        this.filteredKey = "";
        this.filteredItems = List.of();
        if (this.searchBox != null) {
            this.searchBox.setValue("");
        }
    }

    private void selectItem(ItemStack stack) {
        if (!this.selectedItem.isEmpty() && this.selectedItem.getItem() == stack.getItem()) {
            return;
        }
        this.selectedItem = stack.copyWithCount(1);
        this.selected.clear();
        this.enchantScroll = 0;
        this.available = this.buildEnchantRows(stack);
    }

    private List<EnchantRow> buildEnchantRows(ItemStack stack) {
        List<EnchantRow> rows = new ArrayList<>();
        if (this.minecraft == null || this.minecraft.level == null || stack.isEmpty()) {
            return rows;
        }
        var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (var entry : registry.entrySet()) {
            Holder<Enchantment> holder = registry.getHolderOrThrow(entry.getKey());
            Enchantment enchantment = entry.getValue();
            if (!enchantment.canEnchant(stack)) {
                continue;
            }
            for (int level = 1; level <= enchantment.getMaxLevel(); level++) {
                rows.add(new EnchantRow(entry.getKey().location(), holder, level,
                    Enchantment.getFullname(holder, level).getString()));
            }
        }
        rows.sort(Comparator.comparing((EnchantRow row) -> row.id().toString()).thenComparingInt(EnchantRow::level));
        return rows;
    }

    private List<String> conflictsWith(EnchantRow row) {
        List<String> conflicts = new ArrayList<>();
        if (this.selected.isEmpty() || this.minecraft == null || this.minecraft.level == null) {
            return conflicts;
        }
        var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (Map.Entry<ResourceLocation, Integer> entry : this.selected.entrySet()) {
            if (entry.getKey().equals(row.id()) && entry.getValue() == row.level()) {
                continue;
            }
            Optional<Holder.Reference<Enchantment>> other = registry.getHolder(
                ResourceKey.create(Registries.ENCHANTMENT, entry.getKey()));
            if (other.isEmpty()) {
                continue;
            }
            if (entry.getKey().equals(row.id())
                || !Enchantment.areCompatible(other.get(), row.holder())) {
                conflicts.add(Enchantment.getFullname(other.get(), entry.getValue()).getString());
            }
        }
        return conflicts;
    }

    private void clickEnchant(EnchantRow row) {
        Integer current = this.selected.get(row.id());
        if (current != null && current == row.level()) {
            this.selected.remove(row.id());
            return;
        }
        // Scheme A: clicking a conflicting (greyed) entry replaces the conflicting selection(s).
        for (EnchantRow other : this.available) {
            Integer selectedLevel = this.selected.get(other.id());
            if (selectedLevel == null) {
                continue;
            }
            boolean sameEnchant = other.id().equals(row.id());
            boolean incompatible = !sameEnchant && !Enchantment.areCompatible(other.holder(), row.holder());
            if (sameEnchant || incompatible) {
                this.selected.remove(other.id());
            }
        }
        this.selected.put(row.id(), row.level());
    }

    private boolean canConfirm() {
        return !this.selectedItem.isEmpty() && !this.selected.isEmpty();
    }

    private void confirm() {
        if (!this.canConfirm() || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemStack target = new ItemStack(this.selectedItem.getItem());
        EnchantmentHelper.updateEnchantments(target, mutable -> {
            for (Map.Entry<ResourceLocation, Integer> entry : this.selected.entrySet()) {
                registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, entry.getKey()))
                    .ifPresent(holder -> mutable.set(holder, entry.getValue()));
            }
        });
        if (this.postBoxView != null) {
            new EnchantItemRequestMessage(this.postBoxView, target).sendToServer();
        }
        this.onClose();
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x70000000);
        Layout layout = this.layout();
        CenterMetrics cm = this.centerMetrics(layout);
        Font font = this.font;
        drawPanel(graphics, layout.centerX, layout.y, layout.centerW, layout.height);
        drawPanel(graphics, layout.rightX, layout.y, layout.rightW, layout.height);

        // Centre title (same position/style as the logistics panel title).
        graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.enchant.pick_item").getString(), layout.centerW - 16),
            layout.centerX + 8, layout.y + 6, TEXT, false);

        // Category column: replaces the logistics equipment-slot column, same rows and geometry.
        int maxCategoryScroll = Math.max(0, this.categories.size() - cm.slotVisibleRows);
        this.slotScroll = Math.max(0, Math.min(this.slotScroll, maxCategoryScroll));
        for (int row = 0; row < cm.slotVisibleRows; row++) {
            int index = this.slotScroll + row;
            if (index >= this.categories.size()) {
                break;
            }
            Category cat = this.categories.get(index);
            int rowY = cm.contentTop + row * SLOT_ROW_STEP;
            boolean selectedCategory = cat == this.category;
            boolean hovered = inRect(mouseX, mouseY, layout.centerX + 6, rowY, cm.slotW, SLOT_ROW_HEIGHT);
            graphics.fill(layout.centerX + 6, rowY, layout.centerX + 6 + cm.slotW, rowY + SLOT_ROW_HEIGHT,
                selectedCategory ? 0xFF243B5E : hovered ? HOVER : ROW);
            if (selectedCategory) {
                graphics.fill(layout.centerX + 6, rowY, layout.centerX + 8, rowY + SLOT_ROW_HEIGHT, ACCENT);
            }
            graphics.drawString(font, font.plainSubstrByWidth(
                    Component.translatable(cat.translationKey()).getString(), cm.slotW - 12),
                layout.centerX + 10, rowY + 3, TEXT, false);
            String secondLine;
            int secondColor;
            if (selectedCategory) {
                if (this.selectedItem.isEmpty()) {
                    secondLine = Component.translatable("coloniestrivia.enchant.none_selected").getString();
                    secondColor = HINT;
                } else {
                    secondLine = this.selectedItem.getHoverName().getString();
                    secondColor = EXACT;
                }
            } else {
                secondLine = Component.translatable("coloniestrivia.enchant.category_count",
                    this.items(cat).size()).getString();
                secondColor = HINT;
            }
            graphics.drawString(font, font.plainSubstrByWidth(secondLine, cm.slotW - 12),
                layout.centerX + 10, rowY + 12, secondColor, false);
        }
        if (this.categories.size() > cm.slotVisibleRows) {
            int trackX = layout.centerX + 6 + cm.slotW - 4;
            int trackHeight = cm.slotBottom - cm.contentTop;
            int thumbHeight = Math.max(8, trackHeight * cm.slotVisibleRows / this.categories.size());
            int thumbY = cm.contentTop + (trackHeight - thumbHeight) * this.slotScroll
                / Math.max(1, maxCategoryScroll);
            graphics.fill(trackX, cm.contentTop, trackX + 3, cm.slotBottom, 0xFF303044);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFB2B2D0);
        }

        // Item picker column. The logistics "Auto" and "Empty" buttons are intentionally omitted;
        // the search box, item list, pager and confirm/cancel buttons keep their exact positions.
        EditBox box = this.searchBox;
        if (box != null) {
            box.setPosition(cm.itemX, cm.searchY);
            box.setWidth(Math.max(20, cm.itemW));
            box.setHeight(14);
            box.setFocused(true);
            box.render(graphics, mouseX, mouseY, partialTick);
        }
        List<ItemStack> items = this.filteredItems();
        int pageCount = Math.max(1, (items.size() + cm.rows - 1) / cm.rows);
        if (this.page >= pageCount) {
            this.page = pageCount - 1;
        }
        if (this.page < 0) {
            this.page = 0;
        }
        if (items.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(
                    Component.translatable("coloniestrivia.logistics.no_items").getString(), cm.itemW - 6),
                cm.itemX + 3, cm.listTop + 4, HINT, false);
        }
        int start = this.page * cm.rows;
        for (int row = 0; row < cm.rows; row++) {
            int index = start + row;
            if (index >= items.size()) {
                break;
            }
            ItemStack stack = items.get(index);
            int rowY = cm.listTop + row * ROW_HEIGHT;
            boolean hovered = inRect(mouseX, mouseY, cm.itemX, rowY, cm.itemW, ROW_HEIGHT);
            boolean exact = !this.selectedItem.isEmpty()
                && this.selectedItem.getItem() == stack.getItem();
            if (exact) {
                graphics.fill(cm.itemX, rowY, cm.itemX + cm.itemW, rowY + ROW_HEIGHT, SELECTED_ITEM_BG);
            } else if (hovered) {
                graphics.fill(cm.itemX, rowY, cm.itemX + cm.itemW, rowY + ROW_HEIGHT, HOVER);
            }
            graphics.renderItem(stack, cm.itemX + 3, rowY + 1);
            graphics.drawString(font, font.plainSubstrByWidth(stack.getHoverName().getString(), cm.itemW - 26),
                cm.itemX + 22, rowY + 5, exact ? 0xFFFFF4D0 : TEXT, false);
            if (exact) {
                drawBorder(graphics, cm.itemX, rowY, cm.itemW, ROW_HEIGHT, ACCENT);
            }
        }
        if (pageCount > 1) {
            drawPager(graphics, font, cm, pageCount, mouseX, mouseY);
        }
        drawActionButtons(graphics, font, layout, cm, mouseX, mouseY);

        // Right panel: same title/subtitle/content-box layout as the logistics right panel.
        graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.enchant.pick_enchant").getString(), layout.rightW - 12),
            layout.rightX + 6, layout.y + 4, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.enchant.hint").getString(), layout.rightW - 12),
            layout.rightX + 6, layout.y + 13, HINT, false);
        int boxX = layout.rightX + 6;
        int boxY = layout.y + 34;
        int boxW = layout.rightW - 12;
        int boxH = Math.max(20, layout.height - 44);
        graphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, RIGHT_BOX);
        drawBorder(graphics, boxX, boxY, boxW, boxH, BORDER);
        int listX = boxX + 4;
        int listW = boxW - 8;
        int listY = boxY + 4;
        int listBottom = boxY + boxH - 4;
        int visibleRows = Math.max(1, (listBottom - listY) / ENCHANT_ROW_H);
        int maxEnchantScroll = Math.max(0, this.available.size() - visibleRows);
        this.enchantScroll = Math.max(0, Math.min(this.enchantScroll, maxEnchantScroll));
        String tooltip = null;
        int textWidth = Math.max(20, listW - (this.available.size() > visibleRows ? 10 : 6));
        for (int row = 0; row < visibleRows; row++) {
            int index = this.enchantScroll + row;
            if (index >= this.available.size()) {
                break;
            }
            EnchantRow enchantRow = this.available.get(index);
            int rowY = listY + row * ENCHANT_ROW_H;
            boolean isSelected = Integer.valueOf(enchantRow.level()).equals(this.selected.get(enchantRow.id()));
            List<String> conflicts = this.conflictsWith(enchantRow);
            boolean conflict = !conflicts.isEmpty();
            boolean hovered = inRect(mouseX, mouseY, listX, rowY, listW, ENCHANT_ROW_H);
            if (isSelected) {
                graphics.fill(listX, rowY, listX + listW, rowY + ENCHANT_ROW_H - 1, SELECTED_ITEM_BG);
                drawBorder(graphics, listX, rowY, listW, ENCHANT_ROW_H - 1, ACCENT);
            } else if (hovered) {
                graphics.fill(listX, rowY, listX + listW, rowY + ENCHANT_ROW_H - 1, HOVER);
            }
            int color = conflict && !isSelected ? DISABLED_TEXT : TEXT;
            graphics.drawString(font, font.plainSubstrByWidth(enchantRow.name(), textWidth),
                listX + 4, rowY + 5, color, false);
            if (hovered && conflict && !isSelected) {
                tooltip = Component.translatable("coloniestrivia.enchant.conflict_tooltip",
                    String.join(Component.translatable("coloniestrivia.enchant.name_separator").getString(), conflicts)).getString();
            }
        }
        if (this.available.size() > visibleRows) {
            int trackX = boxX + boxW - 4;
            int trackHeight = listBottom - listY;
            int thumbHeight = Math.max(8, trackHeight * visibleRows / this.available.size());
            int thumbY = listY + (trackHeight - thumbHeight) * this.enchantScroll
                / Math.max(1, maxEnchantScroll);
            graphics.fill(trackX, listY, trackX + 3, listBottom, 0xFF303044);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFB2B2D0);
        }
        if (tooltip != null) {
            graphics.renderTooltip(font, Component.literal(tooltip), mouseX, mouseY);
        }
    }

    private void drawActionButtons(
        GuiGraphics graphics, Font font, Layout layout, CenterMetrics cm, int mouseX, int mouseY
    ) {
        int buttonY = actionButtonY(layout);
        int width = actionButtonWidth(cm);
        int confirmX = layout.centerX + 6;
        int cancelX = confirmX + width + 4;
        boolean enabled = this.canConfirm();
        boolean confirmHovered = inRect(mouseX, mouseY, confirmX, buttonY, width, 14);
        boolean cancelHovered = inRect(mouseX, mouseY, cancelX, buttonY, width, 14);
        graphics.fill(confirmX, buttonY, confirmX + width, buttonY + 14,
            enabled ? SELECTED : confirmHovered ? HOVER : ROW);
        graphics.fill(cancelX, buttonY, cancelX + width, buttonY + 14,
            cancelHovered ? HOVER : ROW);
        drawBorder(graphics, confirmX, buttonY, width, 14, enabled ? ACCENT : BORDER);
        drawBorder(graphics, cancelX, buttonY, width, 14, BORDER);
        String confirm = font.plainSubstrByWidth(Component.translatable(
            "coloniestrivia.logistics.confirm").getString(), width - 4);
        String cancel = font.plainSubstrByWidth(Component.translatable(
            "coloniestrivia.logistics.cancel").getString(), width - 4);
        graphics.drawString(font, confirm,
            confirmX + (width - font.width(confirm)) / 2, buttonY + 3,
            enabled ? TEXT : HINT, false);
        graphics.drawString(font, cancel,
            cancelX + (width - font.width(cancel)) / 2, buttonY + 3, TEXT, false);
    }

    private void drawPager(
        GuiGraphics graphics, Font font, CenterMetrics cm, int pageCount, int mouseX, int mouseY
    ) {
        int y = cm.bottomY;
        boolean prevHovered = inRect(mouseX, mouseY, cm.itemX + 2, y, 18, 14);
        boolean nextHovered = inRect(mouseX, mouseY, cm.itemX + cm.itemW - 20, y, 18, 14);
        graphics.fill(cm.itemX + 2, y, cm.itemX + 20, y + 14, prevHovered ? HOVER : ROW);
        graphics.fill(cm.itemX + cm.itemW - 20, y, cm.itemX + cm.itemW - 2, y + 14,
            nextHovered ? HOVER : ROW);
        drawBorder(graphics, cm.itemX + 2, y, 18, 14, BORDER);
        drawBorder(graphics, cm.itemX + cm.itemW - 20, y, 18, 14, BORDER);
        String prev = "<";
        String next = ">";
        graphics.drawString(font, prev, cm.itemX + 11 - font.width(prev) / 2, y + 3, TEXT, false);
        graphics.drawString(font, next, cm.itemX + cm.itemW - 11 - font.width(next) / 2,
            y + 3, TEXT, false);
        String indicator = (this.page + 1) + "/" + pageCount;
        graphics.drawString(font, indicator,
            cm.itemX + (cm.itemW - font.width(indicator)) / 2, y + 3, HINT, false);
    }

    private static void drawPanel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, BG);
        drawBorder(graphics, x, y, w, h, BORDER);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Layout layout = this.layout();
        CenterMetrics cm = this.centerMetrics(layout);
        if (button == 0) {
            // Confirm / cancel at the same coordinates as the logistics panel.
            int buttonWidth = actionButtonWidth(cm);
            int buttonY = actionButtonY(layout);
            if (inRect(mouseX, mouseY, layout.centerX + 6, buttonY, buttonWidth, 14)) {
                this.confirm();
                return true;
            }
            if (inRect(mouseX, mouseY, layout.centerX + 6 + buttonWidth + 4, buttonY, buttonWidth, 14)) {
                this.onClose();
                return true;
            }
            // Category column.
            if (inRect(mouseX, mouseY, layout.centerX + 6, cm.contentTop, cm.slotW,
                Math.max(0, cm.slotBottom - cm.contentTop))) {
                int row = (int) ((mouseY - cm.contentTop) / SLOT_ROW_STEP);
                int index = this.slotScroll + row;
                if (row >= 0 && row < cm.slotVisibleRows && index >= 0 && index < this.categories.size()) {
                    this.selectCategory(this.categories.get(index));
                }
                return true;
            }
            if (layout.centerX <= mouseX && mouseX < layout.centerX + layout.centerW
                && layout.y <= mouseY && mouseY < layout.y + layout.height) {
                if (this.searchBox != null && inRect(mouseX, mouseY, cm.itemX, cm.searchY, cm.itemW, 14)) {
                    this.searchBox.mouseClicked(mouseX, mouseY, button);
                    this.searchBox.setFocused(true);
                    return true;
                }
                List<ItemStack> items = this.filteredItems();
                int pageCount = Math.max(1, (items.size() + cm.rows - 1) / cm.rows);
                if (pageCount > 1 && mouseY >= cm.bottomY && mouseY < cm.bottomY + 14) {
                    if (inRect(mouseX, mouseY, cm.itemX + 2, cm.bottomY, 18, 14)) {
                        this.page = Math.max(0, this.page - 1);
                        return true;
                    }
                    if (inRect(mouseX, mouseY, cm.itemX + cm.itemW - 20, cm.bottomY, 18, 14)) {
                        this.page = Math.min(pageCount - 1, this.page + 1);
                        return true;
                    }
                }
                if (mouseY >= cm.listTop && mouseY < cm.bottomY
                    && mouseX >= cm.itemX && mouseX < cm.itemX + cm.itemW) {
                    int row = (int) ((mouseY - cm.listTop) / ROW_HEIGHT);
                    int index = this.page * cm.rows + row;
                    if (row >= 0 && row < cm.rows && index >= 0 && index < items.size()) {
                        this.selectItem(items.get(index));
                    }
                }
                return true;
            }
            if (layout.rightX <= mouseX && mouseX < layout.rightX + layout.rightW
                && layout.y <= mouseY && mouseY < layout.y + layout.height) {
                int boxX = layout.rightX + 6;
                int boxY = layout.y + 34;
                int boxW = layout.rightW - 12;
                int boxH = Math.max(20, layout.height - 44);
                int listX = boxX + 4;
                int listW = boxW - 8;
                int listY = boxY + 4;
                int listBottom = boxY + boxH - 4;
                if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listBottom) {
                    int row = (int) ((mouseY - listY) / ENCHANT_ROW_H);
                    int index = this.enchantScroll + row;
                    if (row >= 0 && index >= 0 && index < this.available.size()) {
                        this.clickEnchant(this.available.get(index));
                    }
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        Layout layout = this.layout();
        CenterMetrics cm = this.centerMetrics(layout);
        int direction = scrollY > 0.0D ? -1 : 1;
        if (mouseX >= layout.centerX + 6 && mouseX < layout.centerX + 6 + cm.slotW
            && mouseY >= cm.contentTop && mouseY < cm.slotBottom) {
            int maxScroll = Math.max(0, this.categories.size() - cm.slotVisibleRows);
            this.slotScroll = Math.max(0, Math.min(maxScroll, this.slotScroll + direction));
            return true;
        }
        if (mouseX >= cm.itemX && mouseX < cm.itemX + cm.itemW
            && mouseY >= cm.searchY && mouseY < cm.bottomY) {
            List<ItemStack> items = this.filteredItems();
            int pageCount = Math.max(1, (items.size() + cm.rows - 1) / cm.rows);
            this.page = Math.max(0, Math.min(pageCount - 1, this.page + direction));
            return true;
        }
        if (mouseX >= layout.rightX && mouseX < layout.rightX + layout.rightW
            && mouseY >= layout.y && mouseY < layout.y + layout.height) {
            int boxY = layout.y + 34;
            int boxH = Math.max(20, layout.height - 44);
            int listY = boxY + 4;
            int listBottom = boxY + boxH - 4;
            if (mouseY >= listY && mouseY < listBottom) {
                int visibleRows = Math.max(1, (listBottom - listY) / ENCHANT_ROW_H);
                int maxScroll = Math.max(0, this.available.size() - visibleRows);
                this.enchantScroll = Math.max(0, Math.min(maxScroll, this.enchantScroll + direction));
                return true;
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox != null && !Character.isISOControl(codePoint)) {
            this.searchBox.charTyped(codePoint, modifiers);
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (this.searchBox != null) {
            this.searchBox.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == 257) { // Enter confirms when possible.
            this.confirm();
        }
        // Keep keyboard letters for the search field so inventory/hotkeys cannot close the screen.
        return true;
    }

    @Override
    public void onClose() {
        if (this.parent != null && MapLayers.contains(this.parent)) {
            MapLayers.revealAndReinitialize(this.parent);
        } else if (this.postBoxView != null) {
            this.postBoxView.getWindow().open();
        } else {
            Minecraft.getInstance().setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
