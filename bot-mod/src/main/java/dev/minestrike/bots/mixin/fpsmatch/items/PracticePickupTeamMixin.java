package dev.minestrike.bots.mixin.fpsmatch.items;

import dev.minestrike.bots.*;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=com.phasetranscrystal.fpsmatch.core.map.MapTeams.class,remap=false)
public abstract class PracticePickupTeamMixin {
    @Inject(method="getTeamByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;",at=@At("HEAD"),cancellable=true)
    private void bots$team(Player p,CallbackInfoReturnable<Optional<com.phasetranscrystal.fpsmatch.core.map.BaseTeam>> ci){
        var room=TestSessions.pickupRoom(p);
        if(room!=null&&room.map().getMapTeams()==(Object)this)
            ci.setReturnValue(Optional.of(room.team().equals("t")?room.map().getTTeam():room.map().getCTTeam()));
    }
}
