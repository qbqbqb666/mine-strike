package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.client.gameplay.LocalPlayerAim;
import dev.minestrike.skins.AimTiming;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = LocalPlayerAim.class, remap = false)
public abstract class ClientAimTimingMixin {
    @Shadow @Final private LocalPlayer player;
    @ModifyArg(method = "getAlphaProgress", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"), index = 1)
    private float minestrike$aim(float original) {
        return AimTiming.opening(original, IClientPlayerGunOperator.fromLocalPlayer(player).isAim());
    }
}
