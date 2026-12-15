package dev.minestrike.bots.mixin.fpsmatch.items;

import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseMap;
import dev.minestrike.bots.*;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FPSMCore.class,remap=false)
public abstract class PracticePickupMapMixin {
    @Inject(method="getMapByPlayer",at=@At("HEAD"),cancellable=true)
    private void bots$map(Player p,CallbackInfoReturnable<Optional<BaseMap>> ci){
        var room=TestSessions.pickupRoom(p);if(room!=null)ci.setReturnValue(Optional.of(room.map()));
    }
}
