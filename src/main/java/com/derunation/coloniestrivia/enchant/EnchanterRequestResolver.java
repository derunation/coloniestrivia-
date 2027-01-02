package com.derunation.coloniestrivia.enchant;

import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.requestsystem.location.ILocation;
import com.minecolonies.api.colony.requestsystem.manager.IRequestManager;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.requestable.IDeliverable;
import com.minecolonies.api.colony.requestsystem.requestable.deliveryman.AbstractDeliverymanRequestable;
import com.minecolonies.api.colony.requestsystem.requestable.deliveryman.Delivery;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingEnchanter;
import com.minecolonies.core.colony.requestsystem.resolvers.core.AbstractRequestResolver;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The request resolver registered for one enchanter building. It accepts only the two custom
 * requestables of this module and hands all actual orchestration to
 * {@link EnchanterWorkService}. Priority is above the native resolvers so that a request-mode
 * enchanter is selected when the request is first assigned, while still leaving Caravan's
 * fallback resolver (priority 10000) free to take over ordinary book children.
 */
public class EnchanterRequestResolver extends AbstractRequestResolver<IDeliverable> {
    private static final int PRIORITY = 9000;

    public EnchanterRequestResolver(ILocation location, IToken<?> token) {
        super(location, token);
    }

    @Override
    public TypeToken<? extends IDeliverable> getRequestType() {
        return TypeToken.of(IDeliverable.class);
    }

    private BuildingEnchanter findBuilding(IRequestManager manager) {
        try {
            if (manager == null || manager.getColony() == null) {
                return null;
            }
            return manager.getColony().getServerBuildingManager()
                .getBuilding(this.getLocation().getInDimensionLocation(), BuildingEnchanter.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Override
    public boolean canResolveRequest(IRequestManager manager, IRequest<? extends IDeliverable> request) {
        Object requestable = request.getRequest();
        if (!(requestable instanceof EnchantItemRequestable)
            && !(requestable instanceof EnchantStepRequestable)) {
            return false;
        }
        BuildingEnchanter building = this.findBuilding(manager);
        if (building == null) {
            return false;
        }
        if (EnchanterSettings.isRequestMode(building)) {
            return true;
        }
        // A step that is already part of an active custom order stays with our resolver even if
        // the player switches the building back to random production meanwhile.
        return requestable instanceof EnchantStepRequestable
            && EnchanterWorkService.isOwnedStep(building, request.getId());
    }

    @Override
    public List<IToken<?>> attemptResolveRequest(IRequestManager manager, IRequest<? extends IDeliverable> request) {
        // Accept ownership without creating children here. EnchanterWorkService creates and
        // attaches children later, which lets the OR-style book choices be managed safely.
        return this.canResolveRequest(manager, request) ? List.of() : null;
    }

    @Override
    public void resolveRequest(IRequestManager manager, IRequest<? extends IDeliverable> request) {
        BuildingEnchanter building = this.findBuilding(manager);
        if (building == null) {
            return;
        }
        if (request.getRequest() instanceof EnchantItemRequestable) {
            EnchanterWorkService.onMainReady(building, manager, request.getId());
        } else if (request.getRequest() instanceof EnchantStepRequestable) {
            EnchanterWorkService.onStepReady(building, manager, request.getId());
        }
    }

    @Override
    public List<IRequest<?>> getFollowupRequestForCompletion(IRequestManager manager, IRequest<? extends IDeliverable> completedRequest) {
        if (!(completedRequest.getRequest() instanceof EnchantItemRequestable itemRequest)) {
            return List.of();
        }
        if (itemRequest.getResult().isEmpty()) {
            return List.of();
        }
        List<IRequest<?>> deliveries = new ArrayList<>();
        Delivery delivery = new Delivery(
            this.getLocation(),
            completedRequest.getRequester().getLocation(),
            itemRequest.getResult().copyWithCount(1),
            AbstractDeliverymanRequestable.getDefaultDeliveryPriority(true)
        );
        IToken<?> token = manager.createRequest(this, delivery);
        IRequest<?> request = manager.getRequestForToken(token);
        if (request != null) {
            deliveries.add(request);
        }
        return deliveries;
    }

    @Override
    public void onAssignedRequestBeingCancelled(IRequestManager manager, IRequest<? extends IDeliverable> request) {
        EnchanterWorkService.onRequestUnassigned(this, manager, request);
    }

    @Override
    public void onAssignedRequestCancelled(IRequestManager manager, IRequest<? extends IDeliverable> request) {
        // State was already cleaned in onAssignedRequestBeingCancelled.
    }

    @Override
    public void onRequestedRequestComplete(IRequestManager manager, IRequest<?> request) {
    }

    @Override
    public void onRequestedRequestCancelled(IRequestManager manager, IRequest<?> request) {
    }

    @Override
    public boolean isValid() {
        return true;
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    @Override
    public MutableComponent getRequesterDisplayName(IRequestManager manager, IRequest<?> request) {
        return Component.translatable("coloniestrivia.enchant.resolver_name");
    }
}
