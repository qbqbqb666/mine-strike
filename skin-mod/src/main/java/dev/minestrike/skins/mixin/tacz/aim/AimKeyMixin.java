package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.client.input.AimKey;
import dev.minestrike.skins.AimActions;
import net.minecraftforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = AimKey.class, remap = false)
public abstract class AimKeyMixin {
    @Redirect(method = {"onAimPress", "onAimControllerPress", "onAimHoldingPreInput"}, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/client/gameplay/IClientPlayerGunOperator;isAim()Z"))
    private static boolean minestrike$intent(IClientPlayerGunOperator operator) { return AimActions.inputView(operator.isAim()); }

    @Redirect(method = "onAimPress", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/tacz/guns/api/client/gameplay/IClientPlayerGunOperator;aim(Z)V"))
    private static void minestrike$zoomPress(IClientPlayerGunOperator operator, boolean opening,
                                             InputEvent.MouseButton.Post event) {
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && AimActions.zoomPress(operator, opening)) return;
        operator.aim(opening);
    }
}
