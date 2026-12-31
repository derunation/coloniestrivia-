package com.derunation.coloniestrivia.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Optional-mixin gate: Epic Fight / Epic Colonies patches only run when those mods are installed. */
public final class ColoniesTriviaMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName != null
            && mixinClassName.endsWith(".SomniaBrewingRecipeMixin")) {
            ModList modList = ModList.get();
            boolean modListReady = modList != null;
            LoadingModList loadingModList = modListReady ? null : LoadingModList.get();
            return modLoaded("somnia", modList, modListReady, loadingModList);
        }
        boolean epicFightTarget = mixinClassName != null
            && (mixinClassName.endsWith(".EpicFightGuardReachMixin")
                || mixinClassName.endsWith(".EpicFightAttackDistanceMixin")
                || mixinClassName.endsWith(".EpicFightChargeStunMixin")
                || mixinClassName.endsWith(".WhirlwindAttackAnimationMixin"));
        boolean epicColoniesTarget = mixinClassName != null
            && (mixinClassName.endsWith(".EpicColoniesCavalryMountMixin")
                || mixinClassName.endsWith(".EpicColoniesChargeCommitMixin")
                || mixinClassName.endsWith(".EpicColoniesPotionDrinkAnimationMixin"));
        if (epicFightTarget || epicColoniesTarget) {
            ModList modList = ModList.get();
            boolean modListReady = modList != null;
            LoadingModList loadingModList = modListReady ? null : LoadingModList.get();
            boolean epicFightLoaded = modLoaded(
                "epicfight", modList, modListReady, loadingModList);
            boolean epicColoniesLoaded = modLoaded(
                "epic_colonies", modList, modListReady, loadingModList);
            // Epic Colonies depends on Epic Fight, so both checks are required for its mixins.
            return epicFightLoaded && (!epicColoniesTarget || epicColoniesLoaded);
        }
        return true;
    }

    /**
     * Never inspect target classes here. Doing so would load an optional mod's target before the
     * mixin can apply (the 0.5.3 "target was loaded too early" failure). LoadingModList is the
     * early FML mod list and is safe to query before ModList exists.
     */
    private static boolean modLoaded(
        String modId, ModList modList, boolean modListReady, LoadingModList loadingModList
    ) {
        if (modListReady) {
            return modList.isLoaded(modId);
        }
        if (loadingModList != null) {
            return loadingModList.getModFileById(modId) != null;
        }
        // No mod list is available yet; leaving the optional mixin enabled is safer than
        // silently dropping it. If the optional mod is absent its target class never loads.
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(
        String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo
    ) {
    }

    @Override
    public void postApply(
        String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo
    ) {
    }
}
