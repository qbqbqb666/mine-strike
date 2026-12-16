package dev.minestrike.bots.mixin.csgrenades.audio;

import club.pisquad.minecraft.csgrenades.compat.tacz.TaczApiHandler;
import com.tacz.guns.api.DefaultAssets;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=TaczApiHandler.class,remap=false)
public abstract class DecoyDisplayMixin {
    @ModifyArg(method="playGunSound",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/TimelessAPI;getGunDisplay(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"),index=0)
    private ResourceLocation bots$useDefaultDisplay(ResourceLocation original){
        return DefaultAssets.DEFAULT_GUN_DISPLAY_ID;
    }
}
