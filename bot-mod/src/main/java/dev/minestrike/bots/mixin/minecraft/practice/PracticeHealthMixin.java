package dev.minestrike.bots.mixin.minecraft.practice;

import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=LivingEntity.class,remap=false)
public abstract class PracticeHealthMixin {
    @Inject(method="m_21153_",at=@At("HEAD"),cancellable=true)
    private void keepLife(float value,CallbackInfo c) {
        if((Object)this instanceof ServerPlayer p&&TestSessions.active(p)&&value<p.m_21223_())c.cancel();
    }
}
