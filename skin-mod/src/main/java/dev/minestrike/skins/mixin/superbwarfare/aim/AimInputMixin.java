package dev.minestrike.skins.mixin.superbwarfare.aim;

import com.atsuishio.superbwarfare.event.ClickEventHandler;
import dev.minestrike.skins.AimActions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClickEventHandler.class, remap = false)
public abstract class AimInputMixin {
    @Inject(method = "handleWeaponZoomPress", at = @At("HEAD"), cancellable = true)
    private void minestrike$press(Player player, ItemStack stack, CallbackInfo ci) {
        if (!AimActions.request(true, false)) ci.cancel();
    }
    @Inject(method = "handleWeaponZoomRelease", at = @At("HEAD"))
    private void minestrike$release(CallbackInfo ci) { AimActions.request(false, false); }
}
