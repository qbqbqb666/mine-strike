package dev.minestrike.bots.mixin.blockoffensive.practice;

import com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameOverlay;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=CSGameOverlay.class,remap=false)
public abstract class PracticeRoundClockMixin {
    @Inject(method="getRoundTimeString",at=@At("HEAD"),cancellable=true)
    private void practiceClock(CallbackInfoReturnable<String> ci) {
        if (BotClient.active) ci.setReturnValue("∞");
    }
    @Inject(method="renderMoneyText",at=@At("HEAD"),cancellable=true)
    private void skipRoundMoney(CallbackInfo ci) { if (BotClient.active) ci.cancel(); }
}
