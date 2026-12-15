package dev.minestrike.bots.mixin.fpsmatch.official;

import com.phasetranscrystal.fpsmatch.core.map.*;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=MapTeams.class,remap=false)
public abstract class TeamCapacityMixin {
    @Inject(method="joinTeam",at=@At("HEAD"),cancellable=true)
    private void reserve(String side,ServerPlayer player,CallbackInfo ci){
        if(!OfficialMatch.bot(player)&&dev.minestrike.skins.MatchSeats.reserved((MapTeams)(Object)this,side))ci.cancel();
    }
}
