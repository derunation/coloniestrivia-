package com.derunation.coloniestrivia.enchant;

import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.requestsystem.requestable.IDeliverable;
import com.minecolonies.api.util.ReflectionUtils;
import com.minecolonies.api.util.constant.TypeConstants;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One enchantment step of the main enchanted-item request. The request tree shows it with the
 * lapis-lazuli empty-slot icon and the name "1×附魔 XXX".
 */
public final class EnchantStepRequestable implements IDeliverable {
    private static final Set<TypeToken<?>> TYPE_TOKENS = ReflectionUtils.getSuperClasses(TypeToken.of(EnchantStepRequestable.class))
        .stream()
        .filter(type -> !type.equals(TypeConstants.OBJECT))
        .collect(Collectors.toSet());

    private final ResourceLocation enchantId;
    private final int level;
    private final String displayName;

    public EnchantStepRequestable(ResourceLocation enchantId, int level, String displayName) {
        this.enchantId = enchantId;
        this.level = Math.max(1, level);
        this.displayName = displayName == null ? enchantId.toString() : displayName;
    }

    public ResourceLocation getEnchantId() {
        return this.enchantId;
    }

    public int getLevel() {
        return this.level;
    }

    public String getDisplayName() {
        return this.displayName;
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
        return ItemStack.EMPTY;
    }

    @Override
    public void setResult(ItemStack result) {
        // Steps are bookkeeping only; the enchanted item belongs to the main request.
    }

    @Override
    public IDeliverable copyWithCount(int count) {
        return new EnchantStepRequestable(this.enchantId, this.level, this.displayName);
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
        if (!(other instanceof EnchantStepRequestable that)) {
            return false;
        }
        return this.level == that.level && this.enchantId.equals(that.enchantId);
    }

    @Override
    public int hashCode() {
        return 31 * this.enchantId.hashCode() + this.level;
    }

    @Override
    public String toString() {
        return "EnchantStepRequestable{" + this.enchantId + " " + this.level + '}';
    }
}
