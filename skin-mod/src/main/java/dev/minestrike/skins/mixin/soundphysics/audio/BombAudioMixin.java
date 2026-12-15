package dev.minestrike.skins.mixin.soundphysics.audio;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static dev.minestrike.skins.BombAudio.*;

@Pseudo
@Mixin(targets = "com.sonicether.soundphysics.SoundPhysics", remap = false)
public abstract class BombAudioMixin {
    @Shadow public static void setDefaultEnvironment(int source, boolean auxOnly) { throw new AssertionError(); }
    @Inject(method = "evaluateEnvironment(IDDDLnet/minecraft/sounds/SoundSource;Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private static void minestrike$clear(int source, double x, double y, double z, SoundSource category,
                                          ResourceLocation sound, boolean auxiliary, CallbackInfoReturnable<Vec3> ci) {
        if (sound == null) return;
        String id = sound.toString();
        boolean announcement = PLANTED.equals(id) || LOUD_PLANTED.equals(id);
        if (announcement || BEEP.equals(id) || LOUD_BEEP.equals(id)) {
            setDefaultEnvironment(source, false);
            ci.setReturnValue(null);
        }
    }
}
