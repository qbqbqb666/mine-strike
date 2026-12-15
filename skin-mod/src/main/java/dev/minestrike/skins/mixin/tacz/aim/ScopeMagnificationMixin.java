package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import dev.minestrike.skins.SsgScopeView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientAttachmentIndex.class, remap = false)
public abstract class ScopeMagnificationMixin {
    @Inject(method = "getZoom", at = @At("HEAD"), cancellable = true)
    private void minestrike$ssgZoom(CallbackInfoReturnable<float[]> ci) {
        var awp = SsgScopeView.reference((ClientAttachmentIndex) (Object) this);
        if (awp != null) ci.setReturnValue(awp.getZoom());
    }

    @Inject(method = "getViewsFov", at = @At("HEAD"), cancellable = true)
    private void minestrike$ssgFov(CallbackInfoReturnable<float[]> ci) {
        var awp = SsgScopeView.reference((ClientAttachmentIndex) (Object) this);
        if (awp != null) ci.setReturnValue(awp.getViewsFov());
    }
}
