package com.derunation.coloniestrivia.enchant;

import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.requestsystem.factory.IFactoryController;
import com.minecolonies.api.colony.requestsystem.request.IRequestFactory;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requester.IRequester;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.core.colony.requestsystem.requests.StandardRequestFactories;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** NBT/network serialization for {@link EnchantItemRequest}. */
public class EnchantItemRequestFactory implements IRequestFactory<EnchantItemRequestable, EnchantItemRequest> {
    private static final short SERIALIZATION_ID = 31011;
    private static final String TAG_TARGET = "target";
    private static final String TAG_RESULT = "result";

    @Override
    public EnchantItemRequest getNewInstance(
        EnchantItemRequestable requestable, IRequester requester, IToken<?> token, RequestState state
    ) {
        return new EnchantItemRequest(requester, token, state, requestable);
    }

    @Override
    public TypeToken<? extends EnchantItemRequest> getFactoryOutputType() {
        return TypeToken.of(EnchantItemRequest.class);
    }

    @Override
    public TypeToken<? extends EnchantItemRequestable> getFactoryInputType() {
        return TypeToken.of(EnchantItemRequestable.class);
    }

    @Override
    public short getSerializationId() {
        return SERIALIZATION_ID;
    }

    @Override
    public CompoundTag serialize(HolderLookup.Provider provider, IFactoryController controller, EnchantItemRequest request) {
        return StandardRequestFactories.serializeToNBT(provider, controller, request,
            (lookup, factory, requestable) -> {
                CompoundTag tag = new CompoundTag();
                tag.put(TAG_TARGET, requestable.getTarget().saveOptional(lookup));
                tag.put(TAG_RESULT, requestable.getResult().saveOptional(lookup));
                return tag;
            });
    }

    @Override
    public EnchantItemRequest deserialize(HolderLookup.Provider provider, IFactoryController controller, CompoundTag tag) {
        return StandardRequestFactories.deserializeFromNBT(provider, controller, tag,
            (lookup, factory, nbt) -> new EnchantItemRequestable(
                ItemStack.parseOptional(lookup, nbt.getCompound(TAG_TARGET)),
                ItemStack.parseOptional(lookup, nbt.getCompound(TAG_RESULT))),
            (requestable, token, requester, state) -> new EnchantItemRequest(requester, token, state, requestable));
    }

    @Override
    public void serialize(IFactoryController controller, EnchantItemRequest request, RegistryFriendlyByteBuf buffer) {
        StandardRequestFactories.serializeToRegistryFriendlyByteBuf(controller, request, buffer,
            (factory, buf, requestable) -> {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, requestable.getTarget());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, requestable.getResult());
            });
    }

    @Override
    public EnchantItemRequest deserialize(IFactoryController controller, RegistryFriendlyByteBuf buffer) {
        return StandardRequestFactories.deserializeFromRegistryFriendlyByteBuf(controller, buffer,
            (factory, buf) -> new EnchantItemRequestable(
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)),
            (requestable, token, requester, state) -> new EnchantItemRequest(requester, token, state, requestable));
    }
}
