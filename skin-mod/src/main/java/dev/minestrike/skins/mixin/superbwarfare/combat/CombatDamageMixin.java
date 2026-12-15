package dev.minestrike.skins.mixin.superbwarfare.combat;

import com.atsuishio.superbwarfare.world.phys.ExtendedEntityRayTraceResult;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity",remap=false)
public abstract class CombatDamageMixin {
    @Unique private CombatSettings minestrike$settings;
    @Unique private int minestrike$region=-1;
    @Unique private Entity minestrike$target;
    @Inject(method="onHitEntity",at=@At("HEAD"))
    private void minestrike$begin(Entity entity,ExtendedEntityRayTraceResult hit,CallbackInfo ci) {
        minestrike$region=((DamageRegion)(Object)hit).minestrike$region();
        minestrike$target=entity;
        minestrike$settings=entity instanceof ServerPlayer p && minestrike$region>=0?CombatStats.settings(p):null;
    }
    @Inject(method="onHitEntity",at=@At("RETURN"))
    private void minestrike$end(Entity entity,ExtendedEntityRayTraceResult hit,CallbackInfo ci) {minestrike$settings=null;minestrike$target=null;minestrike$region=-1;}
    @Redirect(method="onHitEntity",at=@At(value="FIELD",target="Lcom/atsuishio/superbwarfare/entity/projectile/ProjectileEntity;legShot:F",opcode=org.objectweb.asm.Opcodes.GETFIELD))
    private float minestrike$leg(com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity projectile) {
        return minestrike$settings!=null?1:minestrike$originalLeg();
    }
    @Shadow private float legShot;
    @Unique private float minestrike$originalLeg(){return legShot;}
    @Shadow private float headShot;
    @Redirect(method="performDamage",at=@At(value="FIELD",target="Lcom/atsuishio/superbwarfare/entity/projectile/ProjectileEntity;headShot:F",opcode=org.objectweb.asm.Opcodes.GETFIELD))
    private float minestrike$head(com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity projectile,Entity target,float amount,boolean head) {return minestrike$settings!=null && target==minestrike$target?1:headShot;}
    @ModifyVariable(method="performDamage",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float minestrike$amount(float amount,Entity target,float original,boolean head) {
        return minestrike$settings!=null && target==minestrike$target?(float)(amount*minestrike$settings.multiplier(minestrike$region)):amount;
    }
}
