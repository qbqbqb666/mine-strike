package dev.minestrike.skins.mixin.tacz.reload;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.LocalPlayerReload;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import dev.minestrike.skins.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LocalPlayerReload.class, remap = false)
public abstract class ReloadActionMixin {
    @Inject(method = "doReload", at = @At("HEAD"))
    private void minestrike$reload(IGun gun, GunDisplayInstance display, GunData data, ItemStack stack, CallbackInfo ci) { TaczReloadView.start(); }
    @Inject(method = "cancelReload(Lcom/tacz/guns/client/resource/GunDisplayInstance;)V", at = @At("TAIL"))
    private void minestrike$cancel(GunDisplayInstance display, CallbackInfo ci) { TaczReloadView.cancel(); }
}
