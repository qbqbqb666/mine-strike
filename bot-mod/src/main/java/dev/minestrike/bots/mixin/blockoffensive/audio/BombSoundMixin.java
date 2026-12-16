package dev.minestrike.bots.mixin.blockoffensive.audio;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import dev.minestrike.bots.BotEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=CompositionC4Entity.class,remap=false)
public abstract class BombSoundMixin {
    @Inject(method="setDemolisher",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/blockoffensive/entity/CompositionC4Entity;playDefusingSound()V"))
    private void bots$defuse(net.minecraft.world.entity.player.Player player,CallbackInfo ci){
        BotEvents.interaction(player,((CompositionC4Entity)(Object)this).m_20182_());
    }
    @Inject(method="playBeepSound",at=@At("HEAD"))
    private void bots$beep(CallbackInfo ci){BotEvents.beep((CompositionC4Entity)(Object)this);}
}
