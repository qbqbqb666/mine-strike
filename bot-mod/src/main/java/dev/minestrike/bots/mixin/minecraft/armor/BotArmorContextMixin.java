package dev.minestrike.bots.mixin.minecraft.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minestrike.bots.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=HumanoidArmorLayer.class,remap=false)
public abstract class BotArmorContextMixin {
    @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"))
    private void begin(PoseStack p,MultiBufferSource b,int l,LivingEntity entity,float a,float c,float d,float e,float f,float g,CallbackInfo ci) {
        BotClient.BOT_ARMOR.set(entity instanceof TestBot);
    }
    @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("RETURN"))
    private void end(PoseStack p,MultiBufferSource b,int l,LivingEntity entity,float a,float c,float d,float e,float f,float g,CallbackInfo ci) { BotClient.BOT_ARMOR.remove(); }
}
