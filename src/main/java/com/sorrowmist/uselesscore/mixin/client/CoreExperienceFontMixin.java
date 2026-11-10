package com.sorrowmist.uselesscore.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sorrowmist.uselesscore.client.font.CoreFontSettings;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class CoreExperienceFontMixin {
    @WrapOperation(method = "renderExperienceBar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"))
    private int preserveExperienceColors(GuiGraphics graphics, Font font, String text, int x, int y,
                                         int color, boolean shadow, Operation<Integer> original) {
        return CoreFontSettings.withOriginalStyle(() -> original.call(graphics, font, text, x, y, color, shadow));
    }
}
