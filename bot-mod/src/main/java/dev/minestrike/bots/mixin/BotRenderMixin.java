package dev.minestrike.bots.mixin;

import dev.minestrike.bots.*;
import dev.minestrike.skins.PlayerShape;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class BotRenderMixin {
    @Mixin(value=HumanoidArmorLayer.class,remap=false)
    public static abstract class Context {
        @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"))
        private void begin(PoseStack p,MultiBufferSource b,int l,LivingEntity entity,float a,float c,float d,float e,float f,float g,CallbackInfo ci) {
            BotClient.BOT_ARMOR.set(entity instanceof TestBot);
        }
        @Inject(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("RETURN"))
        private void end(PoseStack p,MultiBufferSource b,int l,LivingEntity entity,float a,float c,float d,float e,float f,float g,CallbackInfo ci) { BotClient.BOT_ARMOR.remove(); }
    }
    @Mixin(value=PlayerShape.class,remap=false)
    public static abstract class Armor {
        @Inject(method="armor",at=@At("HEAD"),cancellable=true)
        private static void botShape(HumanoidModel<?> model,boolean player,CallbackInfo ci) {
            if(!player&&BotClient.BOT_ARMOR.get()) { PlayerShape.armor(model,true);ci.cancel(); }
        }
    }
    private BotRenderMixin() {}
}
