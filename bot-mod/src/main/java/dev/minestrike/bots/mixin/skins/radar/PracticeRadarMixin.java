package dev.minestrike.bots.mixin.skins.radar;

import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=dev.minestrike.skins.TeamRadarClient.class,remap=false)
public abstract class PracticeRadarMixin {
    @Inject(method="hidden(Ljava/util/UUID;)Z",at=@At("HEAD"),cancellable=true)
    private static void practicePlayers(java.util.UUID id, CallbackInfoReturnable<Boolean> ci) {
        if (BotClient.watching())ci.setReturnValue(false);
        else if (BotClient.active) ci.setReturnValue(BotClient.game.getPlayerTeam(id).filter(BotClient.team::equals).isEmpty());
    }
    @Inject(method="hidden(Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true)
    private static void practiceBots(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<Boolean> ci) {
        if (BotClient.active && entity instanceof dev.minestrike.bots.TestBot bot)
            ci.setReturnValue(!BotClient.watching()&&!BotClient.team.equals(bot.team()));
        else if(entity instanceof dev.minestrike.bots.TestBot)
            ci.setReturnValue(dev.minestrike.skins.TeamRadarClient.hidden(entity.m_20148_()));
    }
}
