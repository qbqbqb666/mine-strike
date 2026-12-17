package dev.minestrike.skins.mixin.blockoffensive.match;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import com.phasetranscrystal.fpsmatch.core.map.MapTeams;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import dev.minestrike.skins.*;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=CSGameMap.class,remap=false)
public abstract class MatchLifecycleMixin implements MatchDamage.State {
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
    @Inject(method="leave",at=@At("HEAD"))
    private void minestrike$leave(ServerPlayer player,CallbackInfo ci){
        MatchHistory.leave((CSGameMap)(Object)this,player);
    }
    @Inject(method="switchTeams",at=@At("TAIL"))
    private void minestrike$switched(CallbackInfo ci){
        MatchHistory.switched((CSGameMap)(Object)this);
    }
    @Inject(method="resetGame",at=@At("HEAD"))
    private void minestrike$end(CallbackInfo ci){
        MatchHistory.end((CSGameMap)(Object)this,isWaiting||isWarmTime);
        MatchDamage.end((CSGameMap)(Object)this);
    }
}
