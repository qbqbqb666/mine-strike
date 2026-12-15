package dev.minestrike.bots.mixin.tacz.combat;

import com.tacz.guns.util.TacHitResult;
import dev.minestrike.bots.*;
import dev.minestrike.skins.DamageRegion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
public abstract class BotHitMixin {
    @Inject(method="onHitEntity",at=@At("HEAD"))
    private void remember(TacHitResult hit,Vec3 from,Vec3 to,CallbackInfo c) {
        BotHits.CONTACT.set(new BotHits.Contact(hit.m_82443_(),((DamageRegion)hit).minestrike$region()));
    }
    @Inject(method="onHitEntity",at=@At("RETURN"))
    private void clear(TacHitResult hit,Vec3 from,Vec3 to,CallbackInfo c) { BotHits.CONTACT.remove(); }
}
