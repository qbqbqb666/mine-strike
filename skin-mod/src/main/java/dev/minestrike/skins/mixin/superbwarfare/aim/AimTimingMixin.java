package dev.minestrike.skins.mixin.superbwarfare.aim;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import dev.minestrike.skins.AimTiming;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = ClientEventHandler.class, remap = false)
public abstract class AimTimingMixin {
    @Redirect(method = "handleWeaponZoom", at = @At(value = "INVOKE", target = "Lkotlin/ranges/RangesKt;coerceIn(DDD)D", ordinal = 0))
    private double minestrike$aim(double value, double min, double max) {
        return AimTiming.advance(ClientEventHandler.zoomTime, Minecraft.m_91087_().m_91297_());
    }
}
