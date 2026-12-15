package dev.minestrike.skins.mixin.fpsmatch.music;

import dev.minestrike.skins.MvpMusicHud;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.phasetranscrystal.fpsmatch.common.client.music.FPSClientMusicManager", remap = false)
public abstract class MvpMusicPlayerMixin {
    @Redirect(method = "playMusic(Lnet/minecraft/resources/ResourceLocation;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;m_120367_(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"))
    private static void minestrike$playing(SoundManager manager,SoundInstance sound) {
        manager.m_120367_(sound);
        MvpMusicHud.played(sound);
    }
    @Inject(method = "stopMusic", at = @At("RETURN"))
    private static void minestrike$stopped(CallbackInfo ci) { MvpMusicHud.clear(); }
}
