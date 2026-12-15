package dev.minestrike.skins.mixin.blockoffensive.bomb;

import com.phasetranscrystal.blockoffensive.item.CompositionC4;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import dev.minestrike.skins.MatchFeedback;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import static dev.minestrike.skins.BombAudio.*;

@Mixin(value = CompositionC4.class, remap = false)
public abstract class BombPlantAudioMixin {
    @Redirect(method = "m_5922_", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_6263_(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void minestrike$announce(Level level, Player except, double x, double y, double z,
                                      SoundEvent event, SoundSource category, float volume, float pitch,
                                      ItemStack stack, Level originalLevel, LivingEntity actor) {
        if (actor instanceof Player player && PLANTED.equals(event.m_11660_().toString())) {
            var map = FPSMCore.getInstance().getMapByPlayer(player);
            if (map.isPresent()) {
                MatchFeedback.announce(map.get());
                return;
            }
        }
        level.m_6263_(except, x, y, z, event, category, volume, pitch);
    }
}
