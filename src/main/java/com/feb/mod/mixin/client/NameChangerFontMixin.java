package com.feb.mod.mixin.client;

import com.feb.mod.feature.NameChanger;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Font.class)
public abstract class NameChangerFontMixin {

    @ModifyVariable(
            method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
            at = @At("HEAD"),
            argsOnly = true
    )
    private String febmod$modifyText(String text) {
        return NameChanger.modify(text);
    }

    @ModifyVariable(
            method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
            at = @At("HEAD"),
            argsOnly = true
    )
    private FormattedCharSequence febmod$modifyOrderedText(
            FormattedCharSequence text
    ) {
        return NameChanger.modifyOrderedText(text);
    }

    @ModifyVariable(
            method = "prepare8xTextOutline(Lnet/minecraft/util/FormattedCharSequence;FFI)Lnet/minecraft/client/gui/Font$PreparedText;",
            at = @At("HEAD"),
            argsOnly = true
    )
    private FormattedCharSequence febmod$modifyOutlinedText(
            FormattedCharSequence text
    ) {
        return NameChanger.modifyOrderedText(text);
    }
}