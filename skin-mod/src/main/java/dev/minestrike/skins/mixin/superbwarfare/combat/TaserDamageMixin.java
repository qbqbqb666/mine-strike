package dev.minestrike.skins.mixin.superbwarfare.combat;

import dev.minestrike.skins.WeaponDamage;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="com.atsuishio.superbwarfare.entity.projectile.TaserBulletEntity",remap=false)
public abstract class TaserDamageMixin {
    @Shadow private float damage;
    @Redirect(method="m_5790_",at=@At(value="FIELD",target="Lcom/atsuishio/superbwarfare/entity/projectile/TaserBulletEntity;damage:F",opcode=org.objectweb.asm.Opcodes.GETFIELD))
    private float minestrike$weaponDamage(com.atsuishio.superbwarfare.entity.projectile.TaserBulletEntity bullet) {
        return WeaponDamage.scale("superbwarfare:taser",damage);
    }
}
