package dev.minestrike.skins.mixin.tacz.aim;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import dev.minestrike.skins.SsgScopeView;
import dev.minestrike.skins.mixin.tacz.reload.AnimationTracksAccess;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=ObjectAnimationRunner.class,remap=false)
public abstract class SsgAnimationMixin {
    @ModifyVariable(method="updateProgress",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private long minestrike$alignCycle(long delta) {
        var runner=(ObjectAnimationRunner)(Object)this;
        var animation=runner.getAnimation();
        if (!"bolt".equals(animation.name) || !runner.isRunning()) return delta;
        var player=Minecraft.m_91087_().f_91074_;
        if (player==null || !SsgScopeView.isSsg(player.m_21205_())) return delta;
        var display=TimelessAPI.getGunDisplay(player.m_21205_()).orElse(null);
        if (display==null || display.getAnimationStateMachine()==null) return delta;
        var tracks=(AnimationTracksAccess)display.getAnimationStateMachine().getAnimationController();
        if (!tracks.minestrike$runners().contains(runner)) return delta;
        var gun=(com.tacz.guns.api.item.IGun)player.m_21205_().m_41720_();
        var index=TimelessAPI.getCommonGunIndex(gun.getGunId(player.m_21205_())).orElse(null);
        if (index==null) return delta;
        double duration=index.getGunData().getBoltActionTime();
        return duration>0 ? Math.round(delta * Math.max(1.0, animation.getMaxEndTimeS()/duration)) : delta;
    }
}
