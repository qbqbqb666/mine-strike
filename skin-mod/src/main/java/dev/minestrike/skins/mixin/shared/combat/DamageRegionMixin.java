package dev.minestrike.skins.mixin.shared.combat;

import com.atsuishio.superbwarfare.world.phys.ExtendedEntityRayTraceResult;
import com.tacz.guns.util.TacHitResult;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Region belongs to the individual ray result, never the last target queried by a bullet.
@Mixin(targets={"com.tacz.guns.entity.EntityKineticBullet$EntityResult","com.tacz.guns.util.TacHitResult",
    "com.atsuishio.superbwarfare.world.phys.EntityResult","com.atsuishio.superbwarfare.world.phys.ExtendedEntityRayTraceResult"},remap=false)
public abstract class DamageRegionMixin implements DamageRegion {
    @Unique private int minestrike$bodyRegion=-1;
    public int minestrike$region(){return minestrike$bodyRegion;}
    public void minestrike$region(int region){minestrike$bodyRegion=region;}
}
