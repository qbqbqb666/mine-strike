package dev.minestrike.skins.mixin.tacz.reload;

import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = GunItemRendererWrapper.class, remap = false)
public abstract class HandCameraMixin {
    @ModifyArg(method = "lambda$applyItemInHandCameraAnimation$3",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/util/math/MathUtil;multiplyQuaternion(Lorg/joml/Quaternionf;F)Lorg/joml/Quaternionf;"), index = 1)
    private static float minestrike$camera(float multiplier) { return multiplier * (1 - TaczReloadView.weight()); }
}
