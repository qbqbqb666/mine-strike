package dev.minestrike.skins.mixin.superbwarfare.combat;

import dev.minestrike.skins.WeaponDamage;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity",remap=false)
public abstract class WeaponDamageMixin {
    @Shadow private String gunItemId;
    @ModifyVariable(method="performOnHit",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float minestrike$weaponDamage(float amount) {
        return WeaponDamage.scale(gunItemId,amount);
    }
}
