package dev.minestrike.bots.mixin.skins.match;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import dev.minestrike.bots.*;
import dev.minestrike.skins.MineStrikeSkins;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=MineStrikeSkins.class,remap=false)
public abstract class MatchMapMixin {
    @Inject(method="begin",at=@At("HEAD"))
    private static void registerSeats(CSGameMap map,CallbackInfo ci){OfficialMatch.prepare(map);}
    @Inject(method="map",at=@At("HEAD"),cancellable=true)
    private static void practiceMap(ServerPlayer player, CallbackInfoReturnable<CSGameMap> ci) {
        var state = TestSessions.get(player);
        if (state != null) ci.setReturnValue(state.map());
    }
}
