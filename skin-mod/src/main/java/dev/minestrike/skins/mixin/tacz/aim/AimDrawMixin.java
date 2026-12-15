package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.client.gameplay.LocalPlayerDraw;
import dev.minestrike.skins.AimActions;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LocalPlayerDraw.class, remap = false)
public abstract class AimDrawMixin {
    @Inject(method = "draw", at = @At("HEAD"))
    private void minestrike$draw(ItemStack stack, CallbackInfo ci) { AimActions.clear(); }
}
