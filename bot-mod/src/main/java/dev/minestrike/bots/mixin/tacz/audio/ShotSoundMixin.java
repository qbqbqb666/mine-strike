package dev.minestrike.bots.mixin.tacz.audio;

import com.tacz.guns.sound.SoundManager;
import dev.minestrike.bots.BotEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=SoundManager.class,remap=false)
public abstract class ShotSoundMixin {
    @Inject(method="sendSoundToNearby",at=@At("HEAD"))
    private static void bots$shot(LivingEntity source,int distance,ResourceLocation gun,ResourceLocation display,
                                  String sound,float volume,float pitch,CallbackInfo ci){
        if(SoundManager.SHOOT_3P_SOUND.equals(sound)||SoundManager.SILENCE_3P_SOUND.equals(sound))
            BotEvents.shot(source,distance,volume);
    }
}
