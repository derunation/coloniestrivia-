package com.derunation.coloniestrivia;

import com.derunation.coloniestrivia.item.RecallScrollItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items added by Colonies Trivia. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(ColoniesTrivia.MODID);
    public static final DeferredItem<RecallScrollItem> RECALL_SCROLL =
        ITEMS.registerItem("recall_scroll", RecallScrollItem::new, new Item.Properties());

    private ModItems() {
    }
}
