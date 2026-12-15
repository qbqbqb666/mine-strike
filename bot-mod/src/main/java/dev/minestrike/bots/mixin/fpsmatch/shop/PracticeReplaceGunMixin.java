package dev.minestrike.bots.mixin.fpsmatch.shop;

import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseMap;
import com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot;
import dev.minestrike.bots.*;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=ShopSlot.class,remap=false)
public abstract class PracticeReplaceGunMixin {
    @Redirect(method="handleMatchingItem",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
    private Optional<BaseMap> currentMap(FPSMCore core, Player player) {
        return TestSessions.itemMap(core,player);
    }
}
