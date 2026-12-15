package dev.minestrike.bots.mixin.fpsmatch.shop;

import com.phasetranscrystal.fpsmatch.core.shop.FPSMShop;
import com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot;
import dev.minestrike.bots.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// FPSMatch slot packets contain no shop ID. While testing, only the current personal
// shop may populate this client's catalog, even when an administrator reloads a real shop.
@Mixin(value=FPSMShop.class,remap=false)
public abstract class PracticeShopSyncMixin {
    @org.spongepowered.asm.mixin.Unique
    private void bots$filter(ServerPlayer player, CallbackInfo ci) {
        var state = TestSessions.get(player);
        if (OfficialMatch.bot(player) || state != null && state.shop() != (Object)this) ci.cancel();
    }
    @Inject(method="lambda$syncShopData$2",at=@At("HEAD"),cancellable=true)
    private void all(java.util.UUID id, ServerPlayer player, CallbackInfo ci) { bots$filter(player,ci); }
    @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;)V",at=@At("HEAD"),cancellable=true)
    private void player(ServerPlayer player, CallbackInfo ci) { bots$filter(player,ci); }
    @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Lcom/phasetranscrystal/fpsmatch/core/shop/slot/ShopSlot;)V",at=@At("HEAD"),cancellable=true)
    private void slot(ServerPlayer player, String type, ShopSlot slot, CallbackInfo ci) { bots$filter(player,ci); }
    @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/Enum;I)V",at=@At("HEAD"),cancellable=true)
    private void index(ServerPlayer player, Enum<?> type, int index, CallbackInfo ci) { bots$filter(player,ci); }
}
