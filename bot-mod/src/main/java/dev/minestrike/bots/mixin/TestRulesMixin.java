package dev.minestrike.bots.mixin;

import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class TestRulesMixin {
    @Mixin(value=AgentPlayers.class,remap=false)
    public static abstract class Agents {
        @Inject(method="team",at=@At("HEAD"),cancellable=true)
        private static void testTeam(ServerPlayer p,CallbackInfoReturnable<String> c) {
            if(TestSessions.active(p))c.setReturnValue(TestSessions.team(p));
        }
    }
    @Mixin(value=CombatStats.class,remap=false)
    public static abstract class Combat {
        @Inject(method="settings",at=@At("HEAD"),cancellable=true)
        private static void testStats(ServerPlayer p,CallbackInfoReturnable<CombatSettings> c) {
            if(TestSessions.active(p))c.setReturnValue(TestSessions.settings(p));
        }
    }
    @Mixin(value=MatchLobby.class,remap=false)
    public static abstract class Match {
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
    @Mixin(value=LivingEntity.class,remap=false)
    public static abstract class Health {
        @Inject(method="m_21153_",at=@At("HEAD"),cancellable=true)
        private void keepLife(float value,CallbackInfo c) {
            if((Object)this instanceof ServerPlayer p&&TestSessions.active(p)&&value<p.m_21223_())c.cancel();
        }
    }
    private TestRulesMixin() {}
}
