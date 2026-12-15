package dev.minestrike.bots.mixin.skins.practice;

import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=CombatStats.class,remap=false)
public abstract class PracticeCombatMixin {
    @Inject(method="settings",at=@At("HEAD"),cancellable=true)
    private static void testStats(ServerPlayer p,CallbackInfoReturnable<CombatSettings> c) {
        if(TestSessions.active(p))c.setReturnValue(TestSessions.settings(p));
    }
}
