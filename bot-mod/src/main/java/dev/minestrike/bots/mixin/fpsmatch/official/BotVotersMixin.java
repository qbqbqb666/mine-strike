package dev.minestrike.bots.mixin.fpsmatch.official;

import com.phasetranscrystal.fpsmatch.core.map.*;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=VoteObj.class,remap=false)
public abstract class BotVotersMixin {
    @Shadow @Final private Set<UUID> eligiblePlayers;
    @Inject(method="<init>",at=@At("RETURN"))
    private void voters(CallbackInfo ci){eligiblePlayers.removeIf(id->OfficialMatch.account(id)!=null);}
}
