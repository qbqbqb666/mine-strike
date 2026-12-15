package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.client.gameplay.LocalPlayerAim;
import dev.minestrike.skins.AimActions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = LocalPlayerAim.class, remap = false)
public abstract class AimInputMixin {
    @ModifyVariable(method = "aim", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean minestrike$input(boolean value) { return AimActions.request(value, true); }
}
