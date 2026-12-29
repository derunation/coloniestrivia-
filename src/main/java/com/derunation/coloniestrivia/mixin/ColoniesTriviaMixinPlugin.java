package com.derunation.coloniestrivia.mixin;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.ModList;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Optional-mixin gate: Epic Fight patches only run when Epic Fight is installed. */
public final class ColoniesTriviaMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("Colonies Trivia Mixin");
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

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
            && (mixinClassName.endsWith(".EpicFightGuardReachMixin")
                || mixinClassName.endsWith(".EpicFightAttackDistanceMixin"))) {
            ModList modList = ModList.get();
            boolean modListReady = modList != null;
            boolean modLoaded = modListReady && modList.isLoaded("epicfight");
            boolean classPresent = false;
            if (!modLoaded) {
                try {
                    Class.forName(
                        "yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch",
                        false, ColoniesTriviaMixinPlugin.class.getClassLoader());
                    classPresent = true;
                } catch (Throwable ignored) {
                    classPresent = false;
                }
            }
            // If ModList is not ready yet, the target class can only be present when Epic Fight
            // is installed, so applying is safe and avoids silently dropping the optional mixins.
            boolean apply = modLoaded || classPresent || !modListReady;
            if (LOGGED.add(mixinClassName)) {
                LOGGER.info(
                    "CT_PROBE mixinDecision mixin={} apply={} modListReady={} modLoaded={} "
                        + "epicFightClassPresent={}",
                    mixinClassName, apply, modListReady, modLoaded, classPresent);
            }
            return apply;
        }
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
