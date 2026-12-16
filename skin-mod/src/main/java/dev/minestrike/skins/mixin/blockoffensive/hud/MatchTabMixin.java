package dev.minestrike.skins.mixin.blockoffensive.hud;

import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import dev.minestrike.skins.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameTabRenderer",remap=false)
public abstract class MatchTabMixin {
    @Inject(method="render",at=@At("TAIL"))
    private void minestrike$compensation(net.minecraft.client.gui.GuiGraphics g, int width,
            java.util.List<net.minecraft.client.multiplayer.PlayerInfo> rows, net.minecraft.world.scores.Scoreboard board,
            net.minecraft.world.scores.Objective objective, CallbackInfo ci) {
        var state=MatchFeedback.Client.equipment();
        if (state.ctBonus()<=0 || state.tBonus()<=0) return;
        int x=Math.min(width-8,width/2+200)-137, y=(g.m_280206_()-280)/2+140;
        minestrike$bonus(g,x,y-16,"CT",state.ctBonus(),0xff9bd7ff);
        minestrike$bonus(g,x,y+6,"T",state.tBonus(),0xffffd58c);
    }
    @Unique private static void minestrike$bonus(net.minecraft.client.gui.GuiGraphics g,int x,int y,String side,int amount,int color) {
        var font=net.minecraft.client.Minecraft.m_91087_().f_91062_;
        String money="$"+amount;
        g.m_280488_(font,side,x,y,color);
        g.m_280488_(font,"战败补偿",x+16,y,0xffdee2e5);
        int tier=Math.max(0,Math.min(4,(amount-1400)/500));
        for(int i=0;i<4;i++) {
            int left=x+62+i*10;
            g.m_280509_(left,y+3,left+8,y+6,i<tier?color:0x60878e96);
        }
        g.m_280488_(font,money,x+137-font.m_92895_(money),y,color);
    }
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
