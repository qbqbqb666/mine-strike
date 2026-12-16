package dev.minestrike.bots.mixin.csgrenades.audio;

import club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity;
import dev.minestrike.bots.BotEvents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=CounterStrikeGrenadeEntity.class,remap=false)
public abstract class GrenadeSoundMixin {
    @Shadow @Final private static EntityDataAccessor<Boolean> isLandedAccessor;
    @Shadow @Final private static EntityDataAccessor<Boolean> isExplodedAccessor;
    @Inject(method="m_8060_",at=@At(value="INVOKE",target="Lclub/pisquad/minecraft/csgrenades/entity/CounterStrikeGrenadeEntity;m_6034_(DDD)V",ordinal=0))
    private void bots$bounce(BlockHitResult hit,CallbackInfo ci){
        var item=(CounterStrikeGrenadeEntity)(Object)this;
        if(!item.m_9236_().f_46443_&&!item.m_20088_().m_135370_(isLandedAccessor)&&!item.m_20088_().m_135370_(isExplodedAccessor))
            BotEvents.grenade(item,false);
    }
}
