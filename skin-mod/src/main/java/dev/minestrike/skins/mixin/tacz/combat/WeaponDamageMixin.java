package dev.minestrike.skins.mixin.tacz.combat;

import dev.minestrike.skins.WeaponDamage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
public abstract class WeaponDamageMixin {
    @Shadow private ResourceLocation gunId;
    @Inject(method="getDamage",at=@At("RETURN"),cancellable=true)
    private void minestrike$weaponDamage(Vec3 hit,CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(WeaponDamage.scale(gunId==null?null:gunId.toString(),cir.getReturnValueF()));
    }
}
