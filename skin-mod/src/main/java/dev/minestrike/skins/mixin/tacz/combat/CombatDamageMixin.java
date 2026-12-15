package dev.minestrike.skins.mixin.tacz.combat;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.util.TacHitResult;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
public abstract class CombatDamageMixin {
    @Redirect(method="onHitEntity",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/event/common/EntityHurtByGunEvent$Pre;getBaseAmount()F"))
    private float minestrike$base(EntityHurtByGunEvent.Pre event,TacHitResult hit,Vec3 from,Vec3 to) {
        CombatSettings s=event.getHurtEntity() instanceof ServerPlayer p?CombatStats.settings(p):null;
        int region=((DamageRegion)hit).minestrike$region();
        return (float)(event.getBaseAmount()*(s!=null && region>=0 && !event.isHeadShot()?s.multiplier(region):1));
    }
    @Redirect(method="onHitEntity",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/event/common/EntityHurtByGunEvent$Pre;getHeadshotMultiplier()F"))
    private float minestrike$head(EntityHurtByGunEvent.Pre event,TacHitResult hit,Vec3 from,Vec3 to) {
        CombatSettings s=event.getHurtEntity() instanceof ServerPlayer p?CombatStats.settings(p):null;
        int region=((DamageRegion)hit).minestrike$region();
        return s!=null && region>=0?(float)s.multiplier(region):event.getHeadshotMultiplier();
    }
}
