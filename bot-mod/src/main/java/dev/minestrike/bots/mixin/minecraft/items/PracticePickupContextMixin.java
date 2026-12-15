package dev.minestrike.bots.mixin.minecraft.items;

import dev.minestrike.bots.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Player.class,remap=false)
public abstract class PracticePickupContextMixin {
    @Redirect(method="m_36277_",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;m_6123_(Lnet/minecraft/world/entity/player/Player;)V"))
    private void bots$touch(Entity entity,Player player){TestSessions.touch(entity,player);}
}
