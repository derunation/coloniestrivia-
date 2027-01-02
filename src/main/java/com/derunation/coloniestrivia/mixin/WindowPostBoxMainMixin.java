package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.EnchantSelectionScreen;
import com.ldtteam.blockui.controls.ButtonImage;
import com.minecolonies.core.client.gui.WindowPostBoxMain;
import com.minecolonies.core.colony.buildings.workerbuildings.PostBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the "附魔物品" button next to the mailbox's deliver-available controls. The button opens
 * the Colonies Trivia enchantment picker above the mailbox window.
 */
@Mixin(value = WindowPostBoxMain.class, remap = false)
public abstract class WindowPostBoxMainMixin {
    @Shadow
    @Final
    private PostBox.View postBoxView;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void coloniestrivia$addEnchantButton(CallbackInfo ci) {
        WindowPostBoxMain window = (WindowPostBoxMain) (Object) this;
        ButtonImage button = new ButtonImage();
        button.setImage(ResourceLocation.fromNamespaceAndPath(
            "minecolonies", "textures/gui/builderhut/builder_button_medium.png"));
        // Placed directly left of the vanilla "inventory" button (107,210, 86x17).
        button.setPosition(17, 210);
        button.setSize(86, 17);
        // ButtonImage() starts with a zero-sized text box; without this the label is not drawn.
        button.setTextSize(86, 17);
        button.setID("coloniestrivia_enchant_button");
        button.setText(Component.translatable("coloniestrivia.enchant.button"));
        button.setTextColor(0xFF000000);
        button.setHandler(clicked -> EnchantSelectionScreen.open(this.postBoxView));
        window.addChild(button);
    }
}
