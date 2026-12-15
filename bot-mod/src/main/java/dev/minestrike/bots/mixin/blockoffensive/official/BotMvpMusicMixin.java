package dev.minestrike.bots.mixin.blockoffensive.official;

import com.phasetranscrystal.blockoffensive.sound.MVPMusicManager;
import com.phasetranscrystal.fpsmatch.core.map.*;
import dev.minestrike.bots.OfficialMatch;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=MVPMusicManager.class,remap=false)
public abstract class BotMvpMusicMixin {
    @Inject(method="playerHasMvpMusic",at=@At("HEAD"),cancellable=true)
    private void selected(String uuid,CallbackInfoReturnable<Boolean> ci){
        if(OfficialMatch.music(uuid)!=null)ci.setReturnValue(true);
    }
    @Inject(method="getMvpMusic",at=@At("HEAD"),cancellable=true)
    private void track(String uuid,CallbackInfoReturnable<ResourceLocation> ci){
        String selection=OfficialMatch.music(uuid);
        if(selection!=null)ci.setReturnValue(new ResourceLocation(selection));
    }
}
