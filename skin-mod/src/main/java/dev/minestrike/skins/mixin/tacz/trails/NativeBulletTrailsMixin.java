package dev.minestrike.skins.mixin.tacz.trails;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.minestrike.skins.BulletTrails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityBulletRenderer.class, remap = false)
public abstract class NativeBulletTrailsMixin {
    @Inject(method = "renderTracerAmmo", at = @At("HEAD"), cancellable = true)
    private void minestrike$nativeTracer(EntityKineticBullet bullet, float[] color, float partialTick,
                                          PoseStack pose, int light, CallbackInfo ci) {
        if (BulletTrails.replacesNative(bullet)) ci.cancel();
    }
}
