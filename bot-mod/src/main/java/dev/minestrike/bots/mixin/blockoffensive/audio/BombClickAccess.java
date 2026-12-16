package dev.minestrike.bots.mixin.blockoffensive.audio;

import com.phasetranscrystal.blockoffensive.item.CompositionC4;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=CompositionC4.class,remap=false)
public interface BombClickAccess {
    @Invoker("playClickSound") void bots$click(Level level,LivingEntity player);
}
