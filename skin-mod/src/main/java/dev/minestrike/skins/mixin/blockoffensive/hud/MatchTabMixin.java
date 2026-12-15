package dev.minestrike.skins.mixin.blockoffensive.hud;

import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameTabRenderer",remap=false)
public abstract class MatchTabMixin {
    @Inject(method="renderPlayerRow",at=@At("TAIL"))
    private void minestrike$dot(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.multiplayer.PlayerInfo info,
            int x, int y, int width, int height, int tint, CallbackInfo ci) {
        int color = RadarHud.color(info.m_105312_().getId());
        if (color != 0) RadarHud.dot(g, x + 34, y + height / 2, 3, color);
    }
    @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getKills()I"),require=3)
    private int minestrike$kills(PlayerData data){return data.getKills()+data._kills();}
    @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDeaths()I"))
    private int minestrike$deaths(PlayerData data){return data.getDeaths()+data._deaths();}
    @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getAssists()I"))
    private int minestrike$liveAssists(PlayerData data){return data.getAssists()+data._assists();}
    @Redirect(method="renderPlayerRow",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDamage()F"))
    private float minestrike$damage(PlayerData data){return MatchFeedback.Client.damage(data.getOwner());}
    @Redirect(method="lambda$render$0",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/data/PlayerData;getDamage()F"))
    private static float minestrike$sortDamage(PlayerData data){return MatchFeedback.Client.damage(data.getOwner());}
}
