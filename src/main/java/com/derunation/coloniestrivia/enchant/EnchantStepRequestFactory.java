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
import net.minecraft.resources.ResourceLocation;

/** NBT/network serialization for {@link EnchantStepRequest}. */
public class EnchantStepRequestFactory implements IRequestFactory<EnchantStepRequestable, EnchantStepRequest> {
    private static final short SERIALIZATION_ID = 31012;
    private static final String TAG_ENCHANT = "enchant";
    private static final String TAG_LEVEL = "level";
    private static final String TAG_NAME = "name";

    @Override
    public EnchantStepRequest getNewInstance(
        EnchantStepRequestable requestable, IRequester requester, IToken<?> token, RequestState state
    ) {
        return new EnchantStepRequest(requester, token, state, requestable);
    }

    @Override
    public TypeToken<? extends EnchantStepRequest> getFactoryOutputType() {
        return TypeToken.of(EnchantStepRequest.class);
    }

    @Override
    public TypeToken<? extends EnchantStepRequestable> getFactoryInputType() {
        return TypeToken.of(EnchantStepRequestable.class);
    }

    @Override
    public short getSerializationId() {
        return SERIALIZATION_ID;
    }

    @Override
    public CompoundTag serialize(HolderLookup.Provider provider, IFactoryController controller, EnchantStepRequest request) {
        return StandardRequestFactories.serializeToNBT(provider, controller, request,
            (lookup, factory, requestable) -> {
                CompoundTag tag = new CompoundTag();
                tag.putString(TAG_ENCHANT, requestable.getEnchantId().toString());
                tag.putInt(TAG_LEVEL, requestable.getLevel());
                tag.putString(TAG_NAME, requestable.getDisplayName());
                return tag;
            });
    }

    @Override
    public EnchantStepRequest deserialize(HolderLookup.Provider provider, IFactoryController controller, CompoundTag tag) {
        return StandardRequestFactories.deserializeFromNBT(provider, controller, tag,
            (lookup, factory, nbt) -> new EnchantStepRequestable(
                ResourceLocation.parse(nbt.getString(TAG_ENCHANT)),
                nbt.getInt(TAG_LEVEL),
                nbt.getString(TAG_NAME)),
            (requestable, token, requester, state) -> new EnchantStepRequest(requester, token, state, requestable));
    }

    @Override
    public void serialize(IFactoryController controller, EnchantStepRequest request, RegistryFriendlyByteBuf buffer) {
        StandardRequestFactories.serializeToRegistryFriendlyByteBuf(controller, request, buffer,
            (factory, buf, requestable) -> {
                buf.writeUtf(requestable.getEnchantId().toString(), 256);
                buf.writeVarInt(requestable.getLevel());
                buf.writeUtf(requestable.getDisplayName(), 256);
            });
    }

    @Override
    public EnchantStepRequest deserialize(IFactoryController controller, RegistryFriendlyByteBuf buffer) {
        return StandardRequestFactories.deserializeFromRegistryFriendlyByteBuf(controller, buffer,
            (factory, buf) -> new EnchantStepRequestable(
                ResourceLocation.parse(buf.readUtf(256)),
                buf.readVarInt(),
                buf.readUtf(256)),
            (requestable, token, requester, state) -> new EnchantStepRequest(requester, token, state, requestable));
    }
}
