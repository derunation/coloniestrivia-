package com.derunation.coloniestrivia.enchant;

import com.minecolonies.api.colony.requestsystem.requester.IRequester;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.core.colony.requestsystem.requests.AbstractRequest;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** Request-tree display for the main enchanted-item request. */
public class EnchantItemRequest extends AbstractRequest<EnchantItemRequestable> {
    public EnchantItemRequest(
        IRequester requester, IToken<?> token, com.minecolonies.api.colony.requestsystem.request.RequestState state,
        EnchantItemRequestable requestable
    ) {
        super(requester, token, state, requestable);
    }

    @Override
    public MutableComponent getShortDisplayString() {
        return Component.literal("1× ").append(this.getRequest().getTarget().getHoverName())
            .withStyle(ChatFormatting.BLACK);
    }

    @Override
    public List<ItemStack> getDisplayStacks() {
        return List.of(this.getRequest().getTarget());
    }
}
