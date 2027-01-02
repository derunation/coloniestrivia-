package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.enchant.EnchanterWorkService;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.util.Utils;
import com.minecolonies.core.colony.buildings.workerbuildings.PostBox;
import com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client sends the selected clean base item plus its enchantments from the mailbox picker. */
public final class EnchantItemRequestMessage extends AbstractBuildingServerMessage<PostBox> {
    public static final PlayMessageType<?> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "enchant_item_request", EnchantItemRequestMessage::new);

    private final ItemStack itemStack;

    public EnchantItemRequestMessage(IBuildingView building, ItemStack itemStack) {
        super(TYPE, building);
        this.itemStack = itemStack == null ? ItemStack.EMPTY : itemStack.copyWithCount(1);
    }

    private EnchantItemRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.itemStack = Utils.deserializeCodecMess(buf);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        super.toBytes(buf);
        Utils.serializeCodecMess(buf, this.itemStack);
    }

    @Override
    protected void onExecute(IPayloadContext ctxIn, ServerPlayer player, IColony colony, PostBox building) {
        EnchanterWorkService.createMainRequest(player, colony, building, this.itemStack);
    }
}
