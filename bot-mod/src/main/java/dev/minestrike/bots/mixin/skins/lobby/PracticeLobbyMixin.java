package dev.minestrike.bots.mixin.skins.lobby;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=MatchLobby.class,remap=false)
public abstract class PracticeLobbyMixin {
    @Inject(method="action",at=@At("HEAD"),cancellable=true)
    private static void practiceLobby(ServerPlayer player, String action, CallbackInfo ci) {
        if (!TestSessions.active(player)) return;
        if (action.equals("t") || action.equals("ct")) TestSessions.switchTeam(player,action);
        else MatchLobby.send(player,"");
        ci.cancel();
    }
    @Inject(method="allowStart",at=@At("HEAD"),cancellable=true)
    private static void testBusy(CSGameMap map,CallbackInfoReturnable<Boolean> c) {
        if(TestSessions.busy(map))c.setReturnValue(false);
    }
}
