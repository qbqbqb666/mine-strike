package dev.minestrike.skins.mixin.tacz.reload;

import com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import dev.minestrike.skins.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = AnimateGeoItemRenderer.class, remap = false)
public abstract class WorldCameraMixin {
    @ModifyArg(method = "applyLevelCameraAnimation(Lnet/minecraftforge/client/event/ViewportEvent$ComputeCameraAngles;Lnet/minecraft/world/item/ItemStack;F)V",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/util/math/MathUtil;multiplyQuaternion(Lorg/joml/Quaternionf;F)Lorg/joml/Quaternionf;"), index = 1)
    private float minestrike$camera(float multiplier) {
        return (Object)this instanceof GunItemRendererWrapper ? multiplier * (1 - TaczReloadView.weight()) : multiplier;
    }
}
