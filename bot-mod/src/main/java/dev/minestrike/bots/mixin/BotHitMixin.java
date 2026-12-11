package dev.minestrike.bots.mixin;

import dev.minestrike.bots.*;
import dev.minestrike.skins.DamageRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import com.tacz.guns.util.TacHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class BotHitMixin {
    @Mixin(targets="com.tacz.guns.util.EntityUtil",remap=false)
    public static abstract class Trace {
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
    @Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
    public static abstract class Damage {
        @Inject(method="onHitEntity",at=@At("HEAD"))
        private void remember(TacHitResult hit,Vec3 from,Vec3 to,CallbackInfo c) {
            BotHits.CONTACT.set(new BotHits.Contact(hit.m_82443_(),((DamageRegion)hit).minestrike$region()));
        }
        @Inject(method="onHitEntity",at=@At("RETURN"))
        private void clear(TacHitResult hit,Vec3 from,Vec3 to,CallbackInfo c) { BotHits.CONTACT.remove(); }
    }
    @Mixin(targets="com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity",remap=false)
    public static abstract class Superb {
        @Shadow private float headShot;
        @Shadow private float legShot;
        private int bots$region=-1;
        @Inject(method="getHitResult",at=@At("HEAD"),cancellable=true)
        private void trace(Entity entity,Vec3 from,Vec3 to,CallbackInfoReturnable<com.atsuishio.superbwarfare.world.phys.EntityResult> c) {
            if(!(entity instanceof TestBot bot))return;
            var h=BotHits.clip(bot,from,to);
            if(h==null) { c.setReturnValue(null);return; }
            var r=new com.atsuishio.superbwarfare.world.phys.EntityResult(entity,h.point(),h.head(),h.leg());
            ((DamageRegion)(Object)r).minestrike$region(h.region());c.setReturnValue(r);
        }
        @Inject(method="onHitEntity",at=@At("HEAD"))
        private void region(Entity entity,com.atsuishio.superbwarfare.world.phys.ExtendedEntityRayTraceResult hit,CallbackInfo c) {
            bots$region=((DamageRegion)(Object)hit).minestrike$region();
        }
        @ModifyVariable(method="performDamage",at=@At("HEAD"),argsOnly=true,ordinal=0)
        private float parts(float amount,Entity entity,float original,boolean head) {
            if(!(entity instanceof TestBot bot)||bot.combat==null||bots$region<0)return amount;
            float nativeFactor=head?headShot:bots$region==2?legShot:1;
            return nativeFactor>0?(float)(amount*bot.combat.multiplier(bots$region)/nativeFactor):amount;
        }
    }
    private BotHitMixin() {}
}
