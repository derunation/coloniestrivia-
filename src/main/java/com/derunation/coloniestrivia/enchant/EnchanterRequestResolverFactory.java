package com.derunation.coloniestrivia.enchant;

import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.requestsystem.factory.IFactoryController;
import com.minecolonies.api.colony.requestsystem.location.ILocation;
import com.minecolonies.api.colony.requestsystem.resolver.IRequestResolverFactory;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.api.util.constant.TypeConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Persists/rebuilds {@link EnchanterRequestResolver} from its token and location. */
public class EnchanterRequestResolverFactory implements IRequestResolverFactory<EnchanterRequestResolver> {
    private static final short SERIALIZATION_ID = 31010;
    private static final String TAG_TOKEN = "Token";
    private static final String TAG_LOCATION = "Location";

    @Override
    public TypeToken<? extends EnchanterRequestResolver> getFactoryOutputType() {
        return TypeToken.of(EnchanterRequestResolver.class);
    }

    @Override
    public TypeToken<? extends ILocation> getFactoryInputType() {
        return TypeConstants.ILOCATION;
    }

    @Override
    public short getSerializationId() {
        return SERIALIZATION_ID;
    }

    @Override
    public EnchanterRequestResolver getNewInstance(IFactoryController controller, ILocation location, Object... context) {
        IToken<?> token = controller.getNewInstance(TypeConstants.ITOKEN);
        return new EnchanterRequestResolver(location, token);
    }

    @Override
    public CompoundTag serialize(HolderLookup.Provider provider, IFactoryController controller, EnchanterRequestResolver resolver) {
        CompoundTag tag = new CompoundTag();
        tag.put(TAG_TOKEN, controller.serializeTag(provider, resolver.getId()));
        tag.put(TAG_LOCATION, controller.serializeTag(provider, resolver.getLocation()));
        return tag;
    }

    @Override
    public EnchanterRequestResolver deserialize(HolderLookup.Provider provider, IFactoryController controller, CompoundTag tag) {
        IToken<?> token = (IToken<?>) controller.deserializeTag(provider, tag.getCompound(TAG_TOKEN));
        ILocation location = (ILocation) controller.deserializeTag(provider, tag.getCompound(TAG_LOCATION));
        return new EnchanterRequestResolver(location, token);
    }

    @Override
    public void serialize(IFactoryController controller, EnchanterRequestResolver resolver, RegistryFriendlyByteBuf buffer) {
        controller.serialize(buffer, resolver.getId());
        controller.serialize(buffer, resolver.getLocation());
    }

    @Override
    public EnchanterRequestResolver deserialize(IFactoryController controller, RegistryFriendlyByteBuf buffer) {
        IToken<?> token = (IToken<?>) controller.deserialize(buffer);
        ILocation location = (ILocation) controller.deserialize(buffer);
        return new EnchanterRequestResolver(location, token);
    }
}
