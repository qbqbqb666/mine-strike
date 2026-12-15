package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.entity.shooter.LivingEntityAim;
import dev.minestrike.skins.AimTiming;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = LivingEntityAim.class, remap = false)
public abstract class ServerAimTimingMixin {
    @Shadow @Final private LivingEntity shooter;
    @ModifyArg(method = "tickAimingProgress", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"), index = 1)
    private float minestrike$aim(float original) {
        return shooter instanceof net.minecraft.world.entity.player.Player
                ? AimTiming.opening(original, IGunOperator.fromLivingEntity(shooter).getSynIsAiming()) : original;
    }
}
