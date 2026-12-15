package dev.minestrike.bots.mixin.fpsmatch.practice;

import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.phasetranscrystal.fpsmatch.common.client.data.FPSMClientGlobalData;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FPSMClient.class,remap=false)
public abstract class PracticeGameDataMixin {
    @Inject(method="getGlobalData",at=@At("HEAD"),cancellable=true)
    private static void practiceData(CallbackInfoReturnable<FPSMClientGlobalData> ci) {
        if (BotClient.active) ci.setReturnValue(BotClient.game);
    }
}
