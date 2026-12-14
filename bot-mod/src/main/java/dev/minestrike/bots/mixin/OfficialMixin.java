package dev.minestrike.bots.mixin;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.blockoffensive.sound.MVPMusicManager;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.data.SpawnPointData;
import com.phasetranscrystal.fpsmatch.core.map.*;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import dev.minestrike.bots.OfficialMatch;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.*;

public final class OfficialMixin {
    @Mixin(value=FPSMCore.class,remap=false)
    public static abstract class Roster {
        @Inject(method="getPlayerByUUID",at=@At("HEAD"),cancellable=true)
        private void seat(UUID id,CallbackInfoReturnable<Optional<ServerPlayer>> ci){
            var player=OfficialMatch.account(id);
            if(player!=null)ci.setReturnValue(Optional.of(player));
        }
    }
    @Mixin(value=BaseMap.class,remap=false)
    public static abstract class Transfer {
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
    @Mixin(value=MapTeams.class,remap=false)
    public static abstract class Capacity {
        @Inject(method="joinTeam",at=@At("HEAD"),cancellable=true)
        private void reserve(String side,ServerPlayer player,CallbackInfo ci){
            if(!OfficialMatch.bot(player)&&dev.minestrike.skins.MatchSeats.reserved((MapTeams)(Object)this,side))ci.cancel();
        }
    }
    @Mixin(targets="net.minecraft.client.multiplayer.PlayerInfo",remap=false)
    public static abstract class Portrait {
        @Inject(method="m_105337_",at=@At("HEAD"),cancellable=true)
        private void agent(CallbackInfoReturnable<ResourceLocation> ci){
            var profile=((net.minecraft.client.multiplayer.PlayerInfo)(Object)this).m_105312_();
            String id=dev.minestrike.skins.SkinClient.botAgent(profile.getId());
            if(id!=null)ci.setReturnValue(dev.minestrike.skins.AgentSkins.texture(id));
        }
    }
    @Mixin(value=VoteObj.class,remap=false)
    public static abstract class Voters {
        @Shadow @Final private Set<UUID> eligiblePlayers;
        @Inject(method="<init>",at=@At("RETURN"))
        private void voters(CallbackInfo ci){eligiblePlayers.removeIf(id->OfficialMatch.account(id)!=null);}
    }
    @Mixin(value=MVPMusicManager.class,remap=false)
    public static abstract class Music {
        @Inject(method="playerHasMvpMusic",at=@At("HEAD"),cancellable=true)
        private void selected(String uuid,CallbackInfoReturnable<Boolean> ci){
            if(OfficialMatch.music(uuid)!=null)ci.setReturnValue(true);
        }
        @Inject(method="getMvpMusic",at=@At("HEAD"),cancellable=true)
        private void track(String uuid,CallbackInfoReturnable<ResourceLocation> ci){
            String selection=OfficialMatch.music(uuid);
            if(selection!=null)ci.setReturnValue(new ResourceLocation(selection));
        }
    }
    @Mixin(value=CSGameMap.class,priority=900,remap=false)
    public static abstract class Rounds {
        @Shadow private CompositionC4Entity c4;
        @Inject(method={"startGame","startNewRound"},at=@At("TAIL"))
        private void spawn(CallbackInfo ci){OfficialMatch.spawn((CSGameMap)(Object)this);}
        @Inject(method="setBombEntity",at=@At("TAIL"))
        private void observe(CallbackInfo ci){OfficialMatch.objective((CSGameMap)(Object)this,c4);}
        @Inject(method="roundVictory",at=@At("HEAD"))
        private void freeze(CallbackInfo ci){OfficialMatch.finishRound((CSGameMap)(Object)this);}
        @Inject(method={"teleportPlayerToMatchEndPoint","resetGame"},at=@At("HEAD"))
        private void intermission(CallbackInfo ci){OfficialMatch.hide((CSGameMap)(Object)this);}
        @Inject(method="resetGame",at=@At("TAIL"))
        private void reset(CallbackInfo ci){OfficialMatch.reset((CSGameMap)(Object)this);}
        @Inject(method="setBystander",at=@At("HEAD"),cancellable=true)
        private void bystander(ServerPlayer p,CallbackInfo ci){if(OfficialMatch.bot(p))ci.cancel();}
        @Redirect(method="handlePlayerDeathMessage",at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/DamageSource;m_7639_()Lnet/minecraft/world/entity/Entity;"))
        private Entity source(net.minecraft.world.damagesource.DamageSource damage){
            Entity e=damage.m_7639_();
            return e instanceof LivingEntity actor?OfficialMatch.actor(actor):e;
        }
        @ModifyVariable(method="handlePlayerDeath",at=@At("HEAD"),argsOnly=true,ordinal=0)
        private Entity attacker(Entity e){return e instanceof LivingEntity actor?OfficialMatch.actor(actor):e;}
        @Redirect(method="onPlayerKilledByGun",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/event/common/EntityKillByGunEvent;getKilledEntity()Lnet/minecraft/world/entity/LivingEntity;"))
        private static LivingEntity victim(EntityKillByGunEvent event){return OfficialMatch.actor(event.getKilledEntity());}
        @Redirect(method="onPlayerKilledByGun",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/event/common/EntityKillByGunEvent;getAttacker()Lnet/minecraft/world/entity/LivingEntity;"))
        private static LivingEntity shooter(EntityKillByGunEvent event){return OfficialMatch.actor(event.getAttacker());}
    }
}
