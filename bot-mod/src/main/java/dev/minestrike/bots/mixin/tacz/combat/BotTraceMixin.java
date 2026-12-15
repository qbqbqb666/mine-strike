package dev.minestrike.bots.mixin.tacz.combat;

import dev.minestrike.bots.*;
import dev.minestrike.skins.DamageRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="com.tacz.guns.util.EntityUtil",remap=false)
public abstract class BotTraceMixin {
    @Inject(method="getHitResult",at=@At("HEAD"),cancellable=true)
    private static void testHit(Projectile bullet,Entity target,Vec3 start,Vec3 end,
        CallbackInfoReturnable<com.tacz.guns.entity.EntityKineticBullet.EntityResult> c) {
        if(!(target instanceof TestBot bot))return;
        var hit=BotHits.clip(bot,start,end);
        if(hit==null) { c.setReturnValue(null);return; }
        var result=new com.tacz.guns.entity.EntityKineticBullet.EntityResult(target,hit.point(),hit.head());
        ((DamageRegion)(Object)result).minestrike$region(hit.region());c.setReturnValue(result);
    }
}
