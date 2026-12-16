package dev.minestrike.bots.mixin.blockoffensive.audio;

import com.phasetranscrystal.blockoffensive.item.CompositionC4;
import dev.minestrike.bots.BotEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=CompositionC4.class,remap=false)
public abstract class BombClickMixin {
    @Inject(method="playClickSound",at=@At("TAIL"))
    private void bots$hear(Level level,LivingEntity player,CallbackInfo ci){
        BotEvents.interaction(player,player.m_20182_());
    }
}
