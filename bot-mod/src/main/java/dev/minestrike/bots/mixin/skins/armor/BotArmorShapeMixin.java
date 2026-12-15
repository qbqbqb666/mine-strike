package dev.minestrike.bots.mixin.skins.armor;

import dev.minestrike.bots.*;
import dev.minestrike.skins.PlayerShape;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerShape.class,remap=false)
public abstract class BotArmorShapeMixin {
    @Inject(method="armor",at=@At("HEAD"),cancellable=true)
    private static void botShape(HumanoidModel<?> model,boolean player,CallbackInfo ci) {
        if(!player&&BotClient.BOT_ARMOR.get()) { PlayerShape.armor(model,true);ci.cancel(); }
    }
}
