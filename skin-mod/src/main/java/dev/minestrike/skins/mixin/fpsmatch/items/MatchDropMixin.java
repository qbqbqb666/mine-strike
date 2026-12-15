package dev.minestrike.skins.mixin.fpsmatch.items;

import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import dev.minestrike.skins.ThrowableLimits;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MatchDropEntity.class, remap = false)
public abstract class MatchDropMixin {
    @Shadow public abstract ItemStack getItem();

    @Inject(method = "m_6123_", at = @At("HEAD"), cancellable = true)
    private void minestrike$touch(Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer server)) return;
        ItemStack item = getItem();
        if (item.m_41613_() > 1) item = item.m_255036_(1);
        if (!ThrowableLimits.fits(server, List.of(item))) ci.cancel();
    }

    @Inject(method = "m_6096_", at = @At("HEAD"), cancellable = true)
    private void minestrike$interact(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        if (player instanceof ServerPlayer server && !ThrowableLimits.fits(server, List.of(getItem())))
            ci.setReturnValue(InteractionResult.FAIL);
    }
}
