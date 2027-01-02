package com.derunation.coloniestrivia.enchant;

import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.requestsystem.requestable.IDeliverable;
import com.minecolonies.api.util.ReflectionUtils;
import com.minecolonies.api.util.constant.TypeConstants;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.world.item.ItemStack;

/**
 * The main request: produce one enchanted item equal to {@link #getTarget()}. Only
 * {@link EnchanterRequestResolver} understands this requestable, so {@link #matches(ItemStack)}
 * always returns false to keep warehouse/crafting resolvers from treating it as a normal order.
 */
public final class EnchantItemRequestable implements IDeliverable {
    private static final Set<TypeToken<?>> TYPE_TOKENS = ReflectionUtils.getSuperClasses(TypeToken.of(EnchantItemRequestable.class))
        .stream()
        .filter(type -> !type.equals(TypeConstants.OBJECT))
        .collect(Collectors.toSet());

    private final ItemStack target;
    private ItemStack result = ItemStack.EMPTY;

    public EnchantItemRequestable(ItemStack target) {
        this(target, ItemStack.EMPTY);
    }

    public EnchantItemRequestable(ItemStack target, ItemStack result) {
        this.target = target.copyWithCount(1);
        this.result = result.isEmpty() ? ItemStack.EMPTY : result.copy();
    }

    public ItemStack getTarget() {
        return this.target.copy();
    }

    @Override
    public boolean matches(ItemStack stack) {
        return false;
    }

    @Override
    public int getCount() {
        return 1;
    }

    @Override
    public int getMinimumCount() {
        return 1;
    }

    @Override
    public ItemStack getResult() {
        return this.result;
    }

    @Override
    public void setResult(ItemStack result) {
        this.result = result.isEmpty() ? ItemStack.EMPTY : result.copy();
    }

    @Override
    public IDeliverable copyWithCount(int count) {
        return new EnchantItemRequestable(this.target, this.result);
    }

    @Override
    public Set<TypeToken<?>> getSuperClasses() {
        return TYPE_TOKENS;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof EnchantItemRequestable that)) {
            return false;
        }
        return ItemStack.matches(this.target, that.target);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(this.target);
    }

    @Override
    public String toString() {
        return "EnchantItemRequestable{target=" + this.target + ", result=" + this.result + '}';
    }
}
