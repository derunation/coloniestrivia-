package com.derunation.coloniestrivia.enchant;

import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModule;
import com.minecolonies.api.colony.buildings.modules.ICreatesResolversModule;
import com.minecolonies.api.colony.requestsystem.location.ILocation;
import com.minecolonies.api.colony.requestsystem.resolver.IRequestResolver;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.api.util.constant.TypeConstants;
import java.util.List;
import java.util.Optional;

/**
 * Registers the Colonies Trivia enchanter request resolver for one enchanter building. The
 * resolver itself is stateless; request/work state is kept by {@link EnchanterWorkService}.
 */
public final class EnchanterEnchantModule extends AbstractBuildingModule implements ICreatesResolversModule {
    @Override
    public List<IRequestResolver<?>> createResolvers() {
        try {
            ILocation location = getBuilding().getRequester().getLocation();
            IToken<?> token = getBuilding().getColony().getRequestManager()
                .getFactoryController().getNewInstance(TypeConstants.ITOKEN);
            return List.of(new EnchanterRequestResolver(location, token));
        } catch (RuntimeException exception) {
            // Request system not ready yet; the colony tick re-registers the provider later.
            return List.of();
        }
    }
}
