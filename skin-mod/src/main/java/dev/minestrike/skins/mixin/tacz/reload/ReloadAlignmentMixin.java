package dev.minestrike.skins.mixin.tacz.reload;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import dev.minestrike.skins.*;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = FirstPersonRenderGunEvent.class, remap = false)
public abstract class ReloadAlignmentMixin {
    @Redirect(method = "applyFirstPersonGunTransform", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/client/event/FirstPersonRenderGunEvent;applyAnimationConstraintTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/tacz/guns/client/model/BedrockGunModel;F)V"))
    private static void minestrike$align(PoseStack pose, BedrockGunModel model, float aiming) {
        Matrix4f before = new Matrix4f(pose.m_85850_().m_252922_());
        FirstPersonRenderGunEvent.applyAnimationConstraintTransform(pose, model, aiming);
        ReloadAlignment.apply(pose, before, TaczReloadView.anchor(model), TaczReloadView.weight());
    }
}
