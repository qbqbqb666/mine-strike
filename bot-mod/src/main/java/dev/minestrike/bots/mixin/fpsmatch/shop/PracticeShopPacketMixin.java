package dev.minestrike.bots.mixin.fpsmatch.shop;

import com.phasetranscrystal.fpsmatch.common.packet.shop.ShopActionC2SPacket;
import dev.minestrike.bots.*;
import java.util.function.Supplier;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=ShopActionC2SPacket.class,remap=false)
public abstract class PracticeShopPacketMixin {
    // FPSMatch already scheduled this callback on the server thread.
    @Inject(method="lambda$handle$0",at=@At("HEAD"),cancellable=true)
    private void practiceAction(Supplier<NetworkEvent.Context> context, CallbackInfo ci) {
        var player = context.get().getSender();
        if (player == null || !TestSessions.active(player)) return;
        TestSessions.get(player).shop().transact(player,(ShopActionC2SPacket)(Object)this);
        ci.cancel();
    }
}
