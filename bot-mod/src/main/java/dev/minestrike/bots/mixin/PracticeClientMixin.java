package dev.minestrike.bots.mixin;

import com.phasetranscrystal.blockoffensive.client.BOClientEvent;
import com.phasetranscrystal.blockoffensive.client.data.CSClientData;
import com.phasetranscrystal.blockoffensive.client.key.OpenShopKey;
import com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameOverlay;
import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.phasetranscrystal.fpsmatch.common.client.data.FPSMClientGlobalData;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class PracticeClientMixin {
    @Mixin(value=FPSMClient.class,remap=false)
    public static abstract class Game {
        @Inject(method="getGlobalData",at=@At("HEAD"),cancellable=true)
        private static void practiceData(CallbackInfoReturnable<FPSMClientGlobalData> ci) {
            if (BotClient.active) ci.setReturnValue(BotClient.game);
        }
    }

    // Background lobby updates still belong to the underlying FPSMatch client.
    @Mixin(targets={"com.phasetranscrystal.fpsmatch.common.packet.FPSMatchGameTypeS2CPacket",
            "com.phasetranscrystal.fpsmatch.common.packet.GameTabStatsS2CPacket",
            "com.phasetranscrystal.fpsmatch.common.packet.shop.ShopMoneyS2CPacket"},remap=false)
    public static abstract class LobbyUpdates {
        @Redirect(method="lambda$handle$0",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/common/client/FPSMClient;getGlobalData()Lcom/phasetranscrystal/fpsmatch/common/client/data/FPSMClientGlobalData;"))
        private FPSMClientGlobalData destination() {
            return BotClient.active ? BotClient.lobbyGame : FPSMClient.getGlobalData();
        }
    }
    @Mixin(value=OpenShopKey.class,remap=false)
    public static abstract class ShopKey {
        @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;isStart:Z"))
        private static boolean playing() { return BotClient.active || CSClientData.isStart; }
        @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;canOpenShop:Z"))
        private static boolean buying() { return BotClient.active?!BotClient.watching():CSClientData.canOpenShop; }
        @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;currentMapSupportShop:Z"))
        private static boolean shopMap() { return BotClient.active || CSClientData.currentMapSupportShop; }
    }

    @Mixin(value=BOClientEvent.class,remap=false)
    public static abstract class RoundInput {
        @Inject(method={"lockMove","onUse"},at=@At("HEAD"),cancellable=true)
        private static void skipFreeze(CallbackInfo ci) { if (BotClient.active) ci.cancel(); }
    }

    @Mixin(value=dev.minestrike.skins.TeamRadarClient.class,remap=false)
    public static abstract class Radar {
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

    @Mixin(value=CSGameOverlay.class,remap=false)
    public static abstract class RoundClock {
        @Inject(method="getRoundTimeString",at=@At("HEAD"),cancellable=true)
        private void practiceClock(CallbackInfoReturnable<String> ci) {
            if (BotClient.active) ci.setReturnValue("∞");
        }
        @Inject(method="renderMoneyText",at=@At("HEAD"),cancellable=true)
        private void skipRoundMoney(CallbackInfo ci) { if (BotClient.active) ci.cancel(); }
    }
}
