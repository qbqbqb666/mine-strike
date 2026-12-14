package dev.minestrike.skins.mixin;

import dev.minestrike.skins.*;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import com.phasetranscrystal.fpsmatch.common.packet.GameTabStatsS2CPacket;
import com.phasetranscrystal.fpsmatch.core.map.MapTeams;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class MatchFeedbackMixin {
    @Mixin(value=Player.class,remap=false)
    public static abstract class Health {
        @Redirect(method="m_6475_",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;m_21153_(F)V"))
        private void minestrike$damage(Player player,float health,DamageSource source,float amount) {
            float before=player.m_21223_(),maximum=player.m_21233_();
            player.m_21153_(health);
            MatchDamage.record(player,source,before,maximum);
        }
    }
    @Mixin(value=CSGameMap.class,remap=false)
    public static abstract class Lifecycle implements MatchDamage.State {
        @Shadow private boolean isWaiting,isPause,isWarmTime,isWaitingWinner;
        @Redirect(method="onPlayerKilledByGun",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/map/MapTeams;getDamageMap()Ljava/util/Map;"))
        private static Map<UUID,Map<UUID,Float>> minestrike$assists(MapTeams teams,EntityKillByGunEvent event){
            return MatchDamage.assists(teams,event.getKilledEntity(),event.getAttacker());
        }
        @Redirect(method="handlePlayerDeathMessage",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/map/MapTeams;getDamageMap()Ljava/util/Map;"))
        private Map<UUID,Map<UUID,Float>> minestrike$assists(MapTeams teams,ServerPlayer victim,DamageSource source){
            return MatchDamage.assists(teams,victim,source.m_7639_());
        }
        @Redirect(method="handlePlayerDeath",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/map/MapTeams;getDamageMap()Ljava/util/Map;"))
        private Map<UUID,Map<UUID,Float>> minestrike$assists(MapTeams teams,ServerPlayer victim,Entity killer){
            return MatchDamage.assists(teams,victim,killer);
        }
        @Redirect(method={"lambda$onPlayerKilledByGun$20","lambda$handlePlayerDeathMessage$98"},at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;name()Lnet/minecraft/network/chat/Component;"),require=2)
        private static Component minestrike$assistName(PlayerData data){
            return data.getPlayer().map(ServerPlayer::m_5446_).orElseGet(data::name);
        }
        public boolean minestrike$combatLive(){return !isWaiting&&!isPause&&!isWarmTime&&!isWaitingWinner;}
        @Inject(method="startGame",at=@At("TAIL"))
        private void minestrike$start(CallbackInfo ci){MatchDamage.start((CSGameMap)(Object)this);}
        @Inject(method="resetGame",at=@At("HEAD"))
        private void minestrike$end(CallbackInfo ci){MatchDamage.end((CSGameMap)(Object)this);}
    }
    @Mixin(value=GameTabStatsS2CPacket.class,remap=false)
    public static abstract class Stats {
        @Shadow @Final private PlayerData data;
        @Inject(method="encode",at=@At("TAIL"))
        private static void minestrike$writeHeads(GameTabStatsS2CPacket packet,FriendlyByteBuf buf,CallbackInfo ci){
            buf.writeInt(((Stats)(Object)packet).data.getHeadshotKills());
        }
        @Inject(method="<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",at=@At("RETURN"))
        private void minestrike$readHeads(FriendlyByteBuf buf,CallbackInfo ci){
            if(buf.readableBytes()>=4)data.setHeadshotKills(buf.readInt());
        }
    }
    @Mixin(targets="com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameTabRenderer",remap=false)
    public static abstract class Tab {
        @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getKills()I"),require=3)
        private int minestrike$kills(PlayerData data){return data.getKills()+data._kills();}
        @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDeaths()I"))
        private int minestrike$deaths(PlayerData data){return data.getDeaths()+data._deaths();}
        @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getAssists()I"))
        private int minestrike$liveAssists(PlayerData data){return data.getAssists()+data._assists();}
        @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDamage()F"))
        private float minestrike$damage(PlayerData data){return MatchFeedback.Client.damage(data.getOwner());}
        @Redirect(method="lambda$render$0",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDamage()F"))
        private static float minestrike$sortDamage(PlayerData data){return MatchFeedback.Client.damage(data.getOwner());}
    }
    private MatchFeedbackMixin() {}
}
