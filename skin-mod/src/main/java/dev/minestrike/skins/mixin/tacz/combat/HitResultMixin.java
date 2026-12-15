package dev.minestrike.skins.mixin.tacz.combat;

import com.tacz.guns.util.TacHitResult;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=TacHitResult.class,remap=false)
public abstract class HitResultMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void minestrike$copy(com.tacz.guns.entity.EntityKineticBullet.EntityResult result,CallbackInfo ci) {
        ((DamageRegion)this).minestrike$region(((DamageRegion)(Object)result).minestrike$region());
    }
}
