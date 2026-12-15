package dev.minestrike.skins.mixin.minecraft.player;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minestrike.skins.PlayerShape;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HumanoidArmorLayer.class, remap = false)
public abstract class PlayerArmorLayerMixin {
    @Inject(method = "m_117118_", at = @At("HEAD"))
    private void minestrike$armor(PoseStack pose, MultiBufferSource buffers, LivingEntity entity,
                                 EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        PlayerShape.armor(model, entity instanceof Player);
    }
}
