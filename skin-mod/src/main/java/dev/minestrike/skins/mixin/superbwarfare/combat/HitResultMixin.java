package dev.minestrike.skins.mixin.superbwarfare.combat;

import com.atsuishio.superbwarfare.world.phys.ExtendedEntityRayTraceResult;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=ExtendedEntityRayTraceResult.class,remap=false)
public abstract class HitResultMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void minestrike$copy(com.atsuishio.superbwarfare.world.phys.EntityResult result,CallbackInfo ci) {
        ((DamageRegion)this).minestrike$region(((DamageRegion)(Object)result).minestrike$region());
    }
}
