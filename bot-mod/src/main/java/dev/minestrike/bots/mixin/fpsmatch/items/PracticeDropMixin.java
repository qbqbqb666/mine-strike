package dev.minestrike.bots.mixin.fpsmatch.items;

import com.phasetranscrystal.fpsmatch.util.FPSMUtil;
import dev.minestrike.bots.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FPSMUtil.class,remap=false)
public abstract class PracticeDropMixin {
    @Redirect(method="playerDropMatchItem",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean markDrop(Level level, Entity entity, ServerPlayer player, ItemStack stack) {
        TestSessions.markOwned(entity,player);
        return level.m_7967_(entity);
    }
}
