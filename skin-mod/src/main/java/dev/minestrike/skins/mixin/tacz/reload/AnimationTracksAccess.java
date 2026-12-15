package dev.minestrike.skins.mixin.tacz.reload;

import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import dev.minestrike.skins.*;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = AnimationController.class, remap = false)
public interface AnimationTracksAccess {
    @Accessor("currentRunners") ArrayList<ObjectAnimationRunner> minestrike$runners();
}
