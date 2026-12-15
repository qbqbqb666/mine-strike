package dev.minestrike.bots.mixin.fpsmatch.official;

import com.phasetranscrystal.fpsmatch.core.data.SpawnPointData;
import com.phasetranscrystal.fpsmatch.core.map.*;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=BaseMap.class,remap=false)
public abstract class BotTransferMixin {
    @Inject(method="clearPlayerInventory(Ljava/util/UUID;Ljava/util/function/Predicate;)V",at=@At("HEAD"),cancellable=true)
    private void clearSeat(UUID id,java.util.function.Predicate<net.minecraft.world.item.ItemStack> match,CallbackInfo ci){
        var player=OfficialMatch.account(id);
        var map=(BaseMap)(Object)this;
        if(player!=null&&map.getMapTeams().getTeamByPlayer(id).isPresent()){
            map.clearPlayerInventory(player,match);
            ci.cancel();
        }
    }
    @Inject(method="teleportToPoint",at=@At("HEAD"),cancellable=true)
    private void humanOnly(ServerPlayer player,SpawnPointData point,CallbackInfo ci){
        if(OfficialMatch.bot(player))ci.cancel();
    }
    @Inject(method="sendPacketToJoinedPlayer",at=@At("HEAD"),cancellable=true)
    private void network(ServerPlayer player,Object message,boolean skip,CallbackInfo ci){
        if(OfficialMatch.bot(player))ci.cancel();
    }
}
