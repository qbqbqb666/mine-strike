package dev.minestrike.bots.mixin.blockoffensive.official;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.map.*;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=CSGameMap.class,priority=900,remap=false)
public abstract class OfficialRoundsMixin {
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
