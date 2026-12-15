package dev.minestrike.skins.mixin.blockoffensive.bomb;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import static dev.minestrike.skins.BombAudio.*;

@Mixin(value = CompositionC4Entity.class, remap = false)
public abstract class BombBeepMixin {
    @ModifyArg(method = "playBeepSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_6263_(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"), index = 6)
    private float minestrike$range(float original) { return BEEP_RANGE / 16; }
}
