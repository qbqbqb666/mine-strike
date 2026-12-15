package dev.minestrike.skins.mixin.minecraft.player;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minestrike.skins.PlayerShape;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CustomHeadLayer.class, remap = false)
public abstract class PlayerHeadItemMixin {
    @Inject(method = "m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;m_104299_(Lcom/mojang/blaze3d/vertex/PoseStack;)V", shift = At.Shift.AFTER))
    private void minestrike$headItem(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity,
                                    float walk, float speed, float partial, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player) PlayerShape.scale(pose, PlayerShape.ARMOR_HEAD);
    }
}
