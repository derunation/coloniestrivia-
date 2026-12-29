package com.derunation.coloniestrivia.mixin;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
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
            LoadingModList loadingModList = modListReady ? null : LoadingModList.get();
            boolean modLoaded;
            if (modListReady) {
                modLoaded = modList.isLoaded("epicfight");
            } else if (loadingModList != null) {
                modLoaded = loadingModList.getModFileById("epicfight") != null;
            } else {
                // No mod list is available yet; do not touch the target class (which would force
                // it to load before the mixin can apply). The target class is only ever loaded
                // when Epic Fight itself is present.
                modLoaded = true;
            }
            boolean apply = modLoaded;
            if (LOGGED.add(mixinClassName)) {
                LOGGER.info(
                    "CT_PROBE mixinDecision mixin={} apply={} modListReady={} "
                        + "loadingModListReady={} modLoaded={}",
                    mixinClassName, apply, modListReady, loadingModList != null, modLoaded);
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
