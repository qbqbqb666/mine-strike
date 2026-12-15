package dev.minestrike.skins.mixin.minecraft.match;

import dev.minestrike.skins.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=Player.class,remap=false)
public abstract class PlayerHealthMixin {
    @Redirect(method="m_6475_",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;m_21153_(F)V"))
    private void minestrike$damage(Player player,float health,DamageSource source,float amount) {
        float before=player.m_21223_(),maximum=player.m_21233_();
        player.m_21153_(health);
        MatchDamage.record(player,source,before,maximum);
    }
}
