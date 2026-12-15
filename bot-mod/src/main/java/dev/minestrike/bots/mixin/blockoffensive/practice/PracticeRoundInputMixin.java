package dev.minestrike.bots.mixin.blockoffensive.practice;

import com.phasetranscrystal.blockoffensive.client.BOClientEvent;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=BOClientEvent.class,remap=false)
public abstract class PracticeRoundInputMixin {
    @Inject(method={"lockMove","onUse"},at=@At("HEAD"),cancellable=true)
    private static void skipFreeze(CallbackInfo ci) { if (BotClient.active) ci.cancel(); }
}
