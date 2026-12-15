package dev.minestrike.bots.mixin.blockoffensive.shop;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseMap;
import com.phasetranscrystal.fpsmatch.core.shop.FPSMShop;
import dev.minestrike.bots.*;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=CSGameMap.class,remap=false)
public abstract class PracticePlayerShopMixin {
    @Redirect(method={"onPlayerDropItem","onPlayerPickupItem"},at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
    private static Optional<BaseMap> itemMap(FPSMCore core, Player player) {
        return TestSessions.itemMap(core,player);
    }
    @Inject(method="getShop(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;",at=@At("HEAD"),cancellable=true)
    private void practiceShop(Player player, CallbackInfoReturnable<Optional<FPSMShop<?>>> ci) {
        if (player instanceof ServerPlayer server) {
            var state = TestSessions.get(server);
            if (state != null && state.map() == (Object)this) ci.setReturnValue(Optional.of(state.shop()));
        }
    }
}
