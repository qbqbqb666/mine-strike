package dev.minestrike.skins.mixin.superbwarfare.aim;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import dev.minestrike.skins.AimActions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientEventHandler.class, remap = false)
public abstract class AimShotMixin {
    @Inject(method = "handleClientShoot", at = @At("TAIL"))
    private void minestrike$shot(CallbackInfo ci) { AimActions.superbShot(); }
}
