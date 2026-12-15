package dev.minestrike.bots.mixin.fpsmatch.official;

import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.*;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FPSMCore.class,remap=false)
public abstract class BotRosterMixin {
    @Inject(method="getPlayerByUUID",at=@At("HEAD"),cancellable=true)
    private void seat(UUID id,CallbackInfoReturnable<Optional<ServerPlayer>> ci){
        var player=OfficialMatch.account(id);
        if(player!=null)ci.setReturnValue(Optional.of(player));
    }
}
