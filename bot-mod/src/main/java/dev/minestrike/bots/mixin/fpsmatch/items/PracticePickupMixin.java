package dev.minestrike.bots.mixin.fpsmatch.items;

import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseMap;
import dev.minestrike.bots.*;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=MatchDropEntity.class,remap=false)
public abstract class PracticePickupMixin {
    @Redirect(method="m_6123_",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
    private Optional<BaseMap> currentMap(FPSMCore core, Player player) {
        return TestSessions.itemMap(core,player);
    }
    @Inject(method="m_6123_",at=@At("HEAD"),cancellable=true)
    private void touch(Player player, CallbackInfo ci) {
        if (!TestSessions.canPickup((Entity)(Object)this,player)) ci.cancel();
    }
    @Inject(method="m_6096_",at=@At("HEAD"),cancellable=true)
    private void interact(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        if (!TestSessions.canPickup((Entity)(Object)this,player)) ci.setReturnValue(InteractionResult.FAIL);
    }
}
