package dev.minestrike.bots.mixin.fpsmatch.practice;

import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.phasetranscrystal.fpsmatch.common.client.data.FPSMClientGlobalData;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Background lobby updates still belong to the underlying FPSMatch client.
@Mixin(targets={"com.phasetranscrystal.fpsmatch.common.packet.FPSMatchGameTypeS2CPacket",
        "com.phasetranscrystal.fpsmatch.common.packet.GameTabStatsS2CPacket",
        "com.phasetranscrystal.fpsmatch.common.packet.shop.ShopMoneyS2CPacket"},remap=false)
public abstract class PracticeLobbyUpdatesMixin {
    @Redirect(method="lambda$handle$0",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/common/client/FPSMClient;getGlobalData()Lcom/phasetranscrystal/fpsmatch/common/client/data/FPSMClientGlobalData;"))
    private FPSMClientGlobalData destination() {
        return BotClient.active ? BotClient.lobbyGame : FPSMClient.getGlobalData();
    }
}
