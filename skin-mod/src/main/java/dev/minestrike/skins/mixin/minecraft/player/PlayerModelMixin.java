package dev.minestrike.skins.mixin.minecraft.player;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minestrike.skins.PlayerShape;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerModel.class, remap = false)
public abstract class PlayerModelMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void minestrike$model(ModelPart root, boolean slim, CallbackInfo ci) { PlayerShape.tag(root); }

    @Inject(method = "m_6002_", at = @At("RETURN"))
    private void minestrike$hand(HumanoidArm arm, PoseStack pose, CallbackInfo ci) { PlayerShape.hand(pose); }
}
