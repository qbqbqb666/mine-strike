package dev.minestrike.bots.mixin.blockoffensive.shop;

import com.phasetranscrystal.blockoffensive.client.data.CSClientData;
import com.phasetranscrystal.blockoffensive.client.key.OpenShopKey;
import dev.minestrike.bots.BotClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=OpenShopKey.class,remap=false)
public abstract class PracticeShopKeyMixin {
    @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;isStart:Z"))
    private static boolean playing() { return BotClient.active || CSClientData.isStart; }
    @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;canOpenShop:Z"))
    private static boolean buying() { return BotClient.active?!BotClient.watching():CSClientData.canOpenShop; }
    @Redirect(method="onInspectPress",at=@At(value="FIELD",target="Lcom/phasetranscrystal/blockoffensive/client/data/CSClientData;currentMapSupportShop:Z"))
    private static boolean shopMap() { return BotClient.active || CSClientData.currentMapSupportShop; }
}
