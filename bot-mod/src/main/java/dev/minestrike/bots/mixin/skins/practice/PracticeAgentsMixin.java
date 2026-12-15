package dev.minestrike.bots.mixin.skins.practice;

import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=AgentPlayers.class,remap=false)
public abstract class PracticeAgentsMixin {
    @Inject(method="team",at=@At("HEAD"),cancellable=true)
    private static void testTeam(ServerPlayer p,CallbackInfoReturnable<String> c) {
        if(TestSessions.active(p))c.setReturnValue(TestSessions.team(p));
    }
}
