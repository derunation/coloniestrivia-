package com.derunation.coloniestrivia.enchant;

import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requester.IRequester;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.core.colony.requestsystem.requests.AbstractRequest;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Request-tree display for an enchantment step: the lapis-lazuli empty-slot icon on the left and
 * "1×附魔 XXX" as the short display text.
 */
public class EnchantStepRequest extends AbstractRequest<EnchantStepRequestable> {
    public static final ResourceLocation ICON =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/empty_slot_lapis_lazuli.png");

    public EnchantStepRequest(
        IRequester requester, IToken<?> token, RequestState state, EnchantStepRequestable requestable
    ) {
        super(requester, token, state, requestable);
    }

    @Override
    public MutableComponent getShortDisplayString() {
        return Component.literal("1×附魔 " + this.getRequest().getDisplayName())
            .withStyle(ChatFormatting.BLACK);
    }

    @Override
    public List<ItemStack> getDisplayStacks() {
        return List.of();
    }

    @Override
    public ResourceLocation getDisplayIcon() {
        return ICON;
    }
}
