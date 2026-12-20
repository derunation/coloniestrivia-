package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.client.remote.RemoteInventoryReceiver;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.client.gui.WindowHutAllInventory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.TooltipFlag.Default;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * WindowHutAllInventory normally aggregates item counts by reading TileEntityRack instances from
 * the client level. Far-away chunks are not loaded on the client, so that list is incomplete.
 * Request the summary from the server (which has the colony chunks loaded) instead.
 */
@Mixin(value = WindowHutAllInventory.class, remap = false)
public abstract class WindowHutAllInventoryMixin implements RemoteInventoryReceiver {
    @Shadow
    @Final
    private IBuildingView building;

    @Shadow
    List<ItemStorage> allItems;

    @Shadow
    private String filter;

    @Shadow
    private static int sortDescriptor;

    @Shadow
    private int tick;

    @Shadow
    protected abstract void updateResourceList();

    @Inject(method = "updateResources", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$requestInventory(CallbackInfo ci) {
        int requestId = RemoteBuildingData.requestInventory(this.building);
        if (requestId < 0) {
            return; // network unavailable: keep MineColonies' local fallback
        }
        this.tick = 20; // preserve MineColonies' one-per-second refresh while the window stays open
        ci.cancel();
    }

    @Override
    public BlockPos coloniestrivia$buildingPos() {
        return this.building.getID();
    }

    @Override
    public void coloniestrivia$applyRemoteInventory(
        int requestId, boolean ok, List<ItemStack> stacks, int[] counts
    ) {
        // Responses can arrive just after the once-per-second refresh has queued the next request.
        // Accepting the latest server snapshot for the currently visible window is safe; requiring
        // it to match only the newest request id would discard every response.
        ColoniesTrivia.LOGGER.info(
            "PROBE [inventory apply] building={} request={} ok={} items={}",
            this.building.getID(), requestId, ok, stacks.size()
        );
        if (!ok) {
            return;
        }
        List<ItemStorage> stored = new ArrayList<>(stacks.size());
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i).copy();
            stack.setCount(1);
            ItemStorage storage = new ItemStorage(stack);
            storage.setAmount(counts[i]);
            stored.add(storage);
        }
        this.coloniestrivia$showInventory(stored);
    }

    @Unique
    private void coloniestrivia$showInventory(List<ItemStorage> stored) {
        String lowered = this.filter.toLowerCase(Locale.US);
        Predicate<ItemStorage> filterPredicate = stack -> this.filter.isEmpty()
            || stack.getItemStack().getDescriptionId().toLowerCase(Locale.US).contains(lowered)
            || coloniestrivia$getString(stack.getItemStack()).toLowerCase(Locale.US).contains(lowered);

        this.allItems.clear();
        if (this.filter.isEmpty()) {
            this.allItems.addAll(stored);
        } else {
            this.allItems.addAll(stored.stream().filter(filterPredicate).collect(Collectors.toList()));
        }

        this.allItems.sort(Comparator.comparingInt(
            stack -> coloniestrivia$distance(
                stack.getItemStack().getHoverName().getString(), this.filter
            )
        ));
        Comparator<ItemStorage> compareByName = Comparator.comparing(
            stack -> stack.getItemStack().getHoverName().getString()
        );
        Comparator<ItemStorage> compareByCount = Comparator.comparingInt(ItemStorage::getAmount);
        switch (sortDescriptor) {
            case 1 -> this.allItems.sort(compareByName);
            case 2 -> this.allItems.sort(compareByName.reversed());
            case 3 -> this.allItems.sort(compareByCount);
            case 4 -> this.allItems.sort(compareByCount.reversed());
            default -> {
            }
        }
        this.updateResourceList();
    }

    @Unique
    private static String coloniestrivia$getString(ItemStack stack) {
        StringBuilder output = new StringBuilder();
        for (Component component : stack.getTooltipLines(
            TooltipContext.of(Minecraft.getInstance().level),
            Minecraft.getInstance().player,
            Default.NORMAL
        )) {
            output.append(component.getString()).append(' ');
        }
        return output.toString();
    }

    @Unique
    private static int coloniestrivia$distance(String first, String second) {
        int[] previous = new int[second.length() + 1];
        int[] current = new int[second.length() + 1];
        for (int j = 0; j <= second.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= first.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= second.length(); j++) {
                int cost = first.charAt(i - 1) == second.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(
                    Math.min(current[j - 1] + 1, previous[j] + 1),
                    previous[j - 1] + cost
                );
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[second.length()];
    }
}
