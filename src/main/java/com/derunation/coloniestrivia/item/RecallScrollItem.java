package com.derunation.coloniestrivia.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A guard consumable. A guard carrying it uses it automatically below the low-health retreat
 * threshold, instantly returning to its work building instead of walking back.
 */
public class RecallScrollItem extends Item {
    public RecallScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.coloniestrivia.recall_scroll.tooltip")
            .withStyle(ChatFormatting.GRAY));
    }
}
