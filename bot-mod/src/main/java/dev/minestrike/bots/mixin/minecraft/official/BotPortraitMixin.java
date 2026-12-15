package dev.minestrike.bots.mixin.minecraft.official;

import com.phasetranscrystal.fpsmatch.core.map.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="net.minecraft.client.multiplayer.PlayerInfo",remap=false)
public abstract class BotPortraitMixin {
    @Inject(method="m_105337_",at=@At("HEAD"),cancellable=true)
    private void agent(CallbackInfoReturnable<ResourceLocation> ci){
        var profile=((net.minecraft.client.multiplayer.PlayerInfo)(Object)this).m_105312_();
        String id=dev.minestrike.skins.SkinClient.botAgent(profile.getId());
        if(id!=null)ci.setReturnValue(dev.minestrike.skins.AgentSkins.texture(id));
    }
}
