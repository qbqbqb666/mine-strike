package dev.minestrike.skins.mixin.tacz.aim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import dev.minestrike.skins.SsgScopeView;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FirstPersonRenderGunEvent.class, remap = false)
public abstract class ScopePositionMixin {
    @Inject(method = "applyFirstPersonPositioningTransform", at = @At("HEAD"))
    private static void minestrike$ssgFrame(PoseStack pose, BedrockGunModel model, ItemStack stack,
                                             float aiming, float refit, CallbackInfo ci) {
        SsgScopeView.beginFrame(aiming, refit);
    }

    @ModifyArg(method = "applyFirstPersonPositioningTransform", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/TimelessAPI;getClientAttachmentIndex(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"), index = 0)
    private static ResourceLocation minestrike$ssgPosition(ResourceLocation id) {
        return SsgScopeView.model(id);
    }
}
