package dev.minestrike.bots.mixin.csgrenades.audio;

import club.pisquad.minecraft.csgrenades.entity.DecoyGrenadeEntity;
import dev.minestrike.bots.BotEvents;
import net.minecraft.network.syncher.EntityDataAccessor;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DecoyGrenadeEntity.class,remap=false)
public abstract class DecoySoundMixin {
    @Shadow @Final private static EntityDataAccessor<String> GUN_ID_TO_PLAY_ACCESSOR;
    @Inject(method="findAndSetTaczGunId",at=@At("TAIL"))
    private void bots$voice(CallbackInfo ci){
        var decoy=(DecoyGrenadeEntity)(Object)this;
        String id=BotEvents.decoyVoice(decoy.m_19749_());
        if(id!=null)decoy.m_20088_().m_135381_(GUN_ID_TO_PLAY_ACCESSOR,id);
    }
    @Inject(method="m_8119_",at=@At(value="INVOKE",target="Lnet/minecraft/network/syncher/SynchedEntityData;m_135381_(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V",shift=At.Shift.AFTER))
    private void bots$echo(CallbackInfo ci){
        BotEvents.grenade((DecoyGrenadeEntity)(Object)this,true);
    }
}
