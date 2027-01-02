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
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Two-column enchantment picker opened from the mailbox "附魔物品" button.
 *
 * <p>Centre: category buttons (helmet/chestplate/leggings/boots/tool/weapon) and the filtered item
 * list, with a confirm button. Right: every applicable enchantment of the selected item, one row
 * per level. Selecting a row greys out the same enchantment's other levels and exclusive
 * enchantments; clicking a greyed row replaces the conflicting selection with the clicked row
 * (scheme A).</p>
 */
public final class EnchantSelectionScreen extends net.minecraft.client.gui.screens.Screen {
    private static final int BG = 0xE6101024;
    private static final int BORDER = 0xFF5A5A7A;
    private static final int TEXT = 0xFFE4E4F4;
    private static final int HINT = 0xFF9A9AB0;
    private static final int SELECTED = 0xFF2E4A8A;
    private static final int HOVER = 0xFF3A3A5A;
    private static final int ROW = 0xFF1C1C32;
    private static final int GREY = 0xFF6A6A7A;
    private static final int HINT_BG = 0xFF151522;
    private static final int ITEM_ROW_H = 20;
    private static final int ENCHANT_ROW_H = 18;

    private record EnchantRow(ResourceLocation id, Holder<Enchantment> holder, int level, String name) {
    }

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
        }
    }

    private final PostBox.View postBoxView;
    private final net.minecraft.client.gui.screens.Screen parent;
    private final Map<Category, List<ItemStack>> itemCache = new EnumMap<>(Category.class);
    private final Map<Item, Boolean> applicableCache = new HashMap<>();
    private final Map<ResourceLocation, Integer> selected = new LinkedHashMap<>();
    private final List<Rect> categoryRects = new ArrayList<>();
    private final List<Category> categoryOrder = new ArrayList<>();
    private List<EnchantRow> available = List.of();
    private Category category = Category.HELMET;
    private ItemStack selectedItem = ItemStack.EMPTY;
    private int itemScroll;
    private int enchantScroll;

    private int centerX;
    private int centerY;
    private int centerW;
    private int centerH;
    private int rightX;
    private int rightY;
    private int rightW;
    private int rightH;
    private int itemListY;
    private int itemListBottom;
    private int enchantListY;
    private int enchantListBottom;
    private Rect confirmRect = new Rect(0, 0, 0, 0);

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
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.setScreen(new EnchantSelectionScreen(view, minecraft.screen));
    }

    @Override
    protected void init() {
        super.init();
        this.categoryRects.clear();
        this.categoryOrder.clear();
        this.centerW = Math.min(224, Math.max(150, this.width - 34) / 2);
        this.rightW = this.centerW;
        int totalW = this.centerW + 10 + this.rightW;
        this.centerX = Math.max(8, (this.width - totalW) / 2);
        this.rightX = this.centerX + this.centerW + 10;
        this.centerY = 40;
        this.rightY = 40;
        int availableH = this.height - this.centerY - 26;
        this.centerH = Math.max(170, availableH);
        this.rightH = this.centerH;
        int innerX = this.centerX + 8;
        int innerW = this.centerW - 16;
        int catY = this.centerY + 26;
        int catW = (innerW - 6) / 2;
        for (int i = 0; i < Category.values().length; i++) {
            Category cat = Category.values()[i];
            int x = innerX + (i % 2) * (catW + 6);
            int y = catY + (i / 2) * 22;
            this.categoryOrder.add(cat);
            this.categoryRects.add(new Rect(x, y, catW, 18));
        }
        this.itemListY = catY + 3 * 22 + 4;
        this.confirmRect = new Rect(innerX + (innerW - 100) / 2, this.centerY + this.centerH - 28, 100, 20);
        this.itemListBottom = this.confirmRect.y - 8;
        this.enchantListY = this.rightY + 26;
        this.enchantListBottom = this.rightY + this.rightH - 12;
        this.itemScroll = Math.max(0, Math.min(this.itemScroll, this.maxItemScroll()));
        this.enchantScroll = Math.max(0, Math.min(this.enchantScroll, this.maxEnchantScroll()));
    }

    private int maxItemScroll() {
        int visible = Math.max(1, (this.itemListBottom - this.itemListY) / ITEM_ROW_H);
        return Math.max(0, this.items().size() - visible);
    }

    private int maxEnchantScroll() {
        int visible = Math.max(1, (this.enchantListBottom - this.enchantListY) / ENCHANT_ROW_H);
        return Math.max(0, this.available.size() - visible);
    }

    private List<ItemStack> items() {
        return this.itemCache.computeIfAbsent(this.category, cat -> {
            List<ItemStack> result = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = new ItemStack(item);
                if (!stack.isDamageableItem() || !EnchanterItemCategories.categoriesOf(stack).contains(cat)) {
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

    private void selectItem(ItemStack stack) {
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

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x90000000);
        this.drawPanel(graphics, this.centerX, this.centerY, this.centerW, this.centerH);
        this.drawPanel(graphics, this.rightX, this.rightY, this.rightW, this.rightH);
        graphics.drawCenteredString(this.font, Component.translatable("coloniestrivia.enchant.pick_item"),
            this.centerX + this.centerW / 2, this.centerY + 8, TEXT);
        graphics.drawCenteredString(this.font, Component.translatable("coloniestrivia.enchant.pick_enchant"),
            this.rightX + this.rightW / 2, this.rightY + 8, TEXT);

        // Category buttons.
        for (int i = 0; i < this.categoryRects.size(); i++) {
            Rect rect = this.categoryRects.get(i);
            Category cat = this.categoryOrder.get(i);
            boolean hovered = rect.contains(mouseX, mouseY);
            int fill = cat == this.category ? SELECTED : hovered ? HOVER : ROW;
            graphics.fill(rect.x(), rect.y(), rect.x() + rect.w(), rect.y() + rect.h(), fill);
            graphics.drawCenteredString(this.font, Component.translatable(cat.translationKey()),
                rect.x() + rect.w() / 2, rect.y() + 5, cat == this.category ? TEXT : HINT);
        }

        String tooltip = null;
        // Item list.
        List<ItemStack> items = this.items();
        int itemRows = Math.max(1, (this.itemListBottom - this.itemListY) / ITEM_ROW_H);
        int itemStart = this.centerX + 8;
        int itemWidth = this.centerW - 16;
        for (int row = 0; row < itemRows; row++) {
            int index = this.itemScroll + row;
            if (index >= items.size()) {
                break;
            }
            ItemStack stack = items.get(index);
            int y = this.itemListY + row * ITEM_ROW_H;
            boolean selectedRow = !this.selectedItem.isEmpty()
                && ItemStack.isSameItemSameComponents(stack, this.selectedItem);
            boolean hovered = mouseX >= itemStart && mouseX < itemStart + itemWidth
                && mouseY >= y && mouseY < y + ITEM_ROW_H;
            if (selectedRow || hovered) {
                graphics.fill(itemStart, y, itemStart + itemWidth, y + ITEM_ROW_H - 1,
                    selectedRow ? SELECTED : HOVER);
            }
            graphics.renderItem(stack, itemStart + 2, y + 2);
            String name = this.font.plainSubstrByWidth(stack.getHoverName().getString(), itemWidth - 26);
            graphics.drawString(this.font, name, itemStart + 22, y + 6, selectedRow ? TEXT : HINT, false);
        }

        // Selected base summary and confirm button.
        String selectedName = this.selectedItem.isEmpty()
            ? Component.translatable("coloniestrivia.enchant.none_selected").getString()
            : this.selectedItem.getHoverName().getString();
        int selectedY = this.confirmRect.y() - 20;
        graphics.drawString(this.font,
            this.font.plainSubstrByWidth(selectedName, this.centerW - 20),
            this.centerX + 10, selectedY + 4, this.selectedItem.isEmpty() ? HINT : TEXT, false);
        boolean canConfirm = !this.selectedItem.isEmpty() && !this.selected.isEmpty();
        boolean confirmHover = this.confirmRect.contains(mouseX, mouseY);
        graphics.fill(this.confirmRect.x(), this.confirmRect.y(),
            this.confirmRect.x() + this.confirmRect.w(), this.confirmRect.y() + this.confirmRect.h(),
            canConfirm ? (confirmHover ? 0xFF3E6AB8 : SELECTED) : DISABLED_BG);
        graphics.drawCenteredString(this.font, Component.translatable("coloniestrivia.enchant.confirm"),
            this.confirmRect.x() + this.confirmRect.w() / 2, this.confirmRect.y() + 6,
            canConfirm ? TEXT : GREY);

        // Enchantment list.
        int enchantStart = this.rightX + 8;
        int enchantWidth = this.rightW - 16;
        int enchantRows = Math.max(1, (this.enchantListBottom - this.enchantListY) / ENCHANT_ROW_H);
        for (int row = 0; row < enchantRows; row++) {
            int index = this.enchantScroll + row;
            if (index >= this.available.size()) {
                break;
            }
            EnchantRow enchantRow = this.available.get(index);
            int y = this.enchantListY + row * ENCHANT_ROW_H;
            boolean isSelected = Integer.valueOf(enchantRow.level()).equals(this.selected.get(enchantRow.id()));
            List<String> conflicts = this.conflictsWith(enchantRow);
            boolean conflict = !conflicts.isEmpty();
            boolean hovered = mouseX >= enchantStart && mouseX < enchantStart + enchantWidth
                && mouseY >= y && mouseY < y + ENCHANT_ROW_H;
            if (isSelected || hovered) {
                graphics.fill(enchantStart, y, enchantStart + enchantWidth, y + ENCHANT_ROW_H - 1,
                    isSelected ? SELECTED : HOVER);
            }
            int color = conflict ? GREY : (isSelected ? TEXT : HINT);
            graphics.drawString(this.font,
                this.font.plainSubstrByWidth(enchantRow.name(), enchantWidth - 10),
                enchantStart + 5, y + 5, color, false);
            if (hovered && conflict && !isSelected) {
                tooltip = Component.translatable("coloniestrivia.enchant.conflict_tooltip",
                    String.join(Component.translatable("coloniestrivia.enchant.name_separator").getString(), conflicts)).getString();
            }
        }

        // Bottom help line.
        String help = Component.translatable("coloniestrivia.enchant.help").getString();
        graphics.drawCenteredString(this.font, help, this.width / 2, this.height - 14, HINT);
        if (tooltip != null) {
            graphics.renderTooltip(this.font, Component.literal(tooltip), mouseX, mouseY);
        }
    }

    private static final int DISABLED_BG = 0xFF151520;

    private void drawPanel(net.minecraft.client.gui.GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, BG);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
    }

    private List<String> conflictsWith(EnchantRow row) {
        List<String> conflicts = new ArrayList<>();
        if (this.selected.isEmpty()) {
            return conflicts;
        }
        var registry = this.minecraft == null || this.minecraft.level == null ? null
            : this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        if (registry == null) {
            return conflicts;
        }
        for (Map.Entry<ResourceLocation, Integer> entry : this.selected.entrySet()) {
            if (entry.getKey().equals(row.id()) && entry.getValue() != row.level()) {
                Holder<Enchantment> other = registry.getHolder(
                    net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, entry.getKey())).orElse(null);
                if (other != null) {
                    conflicts.add(Enchantment.getFullname(other, entry.getValue()).getString());
                }
                continue;
            }
            if (entry.getKey().equals(row.id())) {
                continue;
            }
            Holder<Enchantment> other = registry.getHolder(
                net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, entry.getKey())).orElse(null);
            if (other != null && !Enchantment.areCompatible(other, row.holder())) {
                conflicts.add(Enchantment.getFullname(other, entry.getValue()).getString());
            }
        }
        return conflicts;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        for (int i = 0; i < this.categoryRects.size(); i++) {
            if (this.categoryRects.get(i).contains(mouseX, mouseY)) {
                Category selectedCategory = this.categoryOrder.get(i);
                if (selectedCategory != this.category) {
                    this.category = selectedCategory;
                    this.selectedItem = ItemStack.EMPTY;
                    this.selected.clear();
                    this.available = List.of();
                    this.itemScroll = 0;
                    this.enchantScroll = 0;
                }
                return true;
            }
        }
        if (this.confirmRect.contains(mouseX, mouseY)) {
            this.confirm();
            return true;
        }
        // Item rows.
        List<ItemStack> items = this.items();
        int itemStart = this.centerX + 8;
        int itemWidth = this.centerW - 16;
        if (mouseX >= itemStart && mouseX < itemStart + itemWidth
            && mouseY >= this.itemListY && mouseY < this.itemListBottom) {
            int row = (int) ((mouseY - this.itemListY) / ITEM_ROW_H);
            int index = this.itemScroll + row;
            if (index >= 0 && index < items.size()) {
                this.selectItem(items.get(index));
                return true;
            }
        }
        // Enchantment rows.
        int enchantStart = this.rightX + 8;
        int enchantWidth = this.rightW - 16;
        if (mouseX >= enchantStart && mouseX < enchantStart + enchantWidth
            && mouseY >= this.enchantListY && mouseY < this.enchantListBottom) {
            int row = (int) ((mouseY - this.enchantListY) / ENCHANT_ROW_H);
            int index = this.enchantScroll + row;
            if (index >= 0 && index < this.available.size()) {
                this.clickEnchant(this.available.get(index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void clickEnchant(EnchantRow row) {
        Integer current = this.selected.get(row.id());
        if (current != null && current == row.level()) {
            this.selected.remove(row.id());
            return;
        }
        // Scheme A: replace the same enchantment's other level and all exclusive conflicts.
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

    private void confirm() {
        if (this.selectedItem.isEmpty() || this.selected.isEmpty()) {
            return;
        }
        var registry = this.minecraft == null || this.minecraft.level == null ? null
            : this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        if (registry == null) {
            return;
        }
        ItemStack target = new ItemStack(this.selectedItem.getItem());
        EnchantmentHelper.updateEnchantments(target, mutable -> {
            for (Map.Entry<ResourceLocation, Integer> entry : this.selected.entrySet()) {
                registry.getHolder(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, entry.getKey()))
                    .ifPresent(holder -> mutable.set(holder, entry.getValue()));
            }
        });
        if (this.postBoxView != null) {
            new EnchantItemRequestMessage(this.postBoxView, target).sendToServer();
        }
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (mouseX >= this.centerX + 8 && mouseX < this.centerX + this.centerW - 8
            && mouseY >= this.itemListY && mouseY < this.itemListBottom) {
            int next = this.itemScroll - (scrollY > 0 ? 1 : -1);
            this.itemScroll = Math.max(0, Math.min(next, this.maxItemScroll()));
            return true;
        }
        if (mouseX >= this.rightX + 8 && mouseX < this.rightX + this.rightW - 8
            && mouseY >= this.enchantListY && mouseY < this.enchantListBottom) {
            int next = this.enchantScroll - (scrollY > 0 ? 1 : -1);
            this.enchantScroll = Math.max(0, Math.min(next, this.maxEnchantScroll()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (this.parent != null && MapLayers.contains(this.parent)) {
            MapLayers.revealAndReinitialize(this.parent);
        } else if (this.postBoxView != null) {
            this.postBoxView.getWindow().open();
        } else {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
