package dev.minestrike.skins.mixin.blockoffensive.music;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minestrike.skins.MvpMusicHud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.phasetranscrystal.blockoffensive.client.screen.hud.CSMvpHud", remap = false)
public abstract class MvpMusicPanelMixin {
    @Inject(method = "renderMVPInfoPanel", at = @At("RETURN"))
    private void minestrike$music(GuiGraphics graphics,PoseStack pose,float progress,float scale,int width,int height,long now,CallbackInfo ci) {
        MvpMusicHud.render(graphics,progress,scale,width,height);
    }
}
