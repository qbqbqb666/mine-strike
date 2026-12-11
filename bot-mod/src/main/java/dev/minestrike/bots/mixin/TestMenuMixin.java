package dev.minestrike.bots.mixin;

import dev.minestrike.bots.*;
import icyllis.modernui.core.Context;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.*;
import icyllis.modernui.widget.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="dev.minestrike.skins.SkinSelectionFragment",remap=false)
public abstract class TestMenuMixin {
    @Shadow private void showPage(boolean match) { throw new AssertionError(); }
    @Inject(method="onCreateView",at=@At("RETURN"))
    private void thirdEntry(LayoutInflater inflater,ViewGroup container,DataSet state,CallbackInfoReturnable<View> c) {
        if (BotClient.active && BotClient.openTeams) {
            BotClient.openTeams = false;
            showPage(true);
        }
        try {
            FrameLayout outer=(FrameLayout)c.getReturnValue();
            LinearLayout foreground=(LinearLayout)outer.getChildAt(1);
            LinearLayout panel=(LinearLayout)foreground.getChildAt(1);
            LinearLayout nav=(LinearLayout)panel.getChildAt(0);
            var factory=dev.minestrike.skins.SkinSelectionFragment.class.getDeclaredMethod("tile",Context.class,String.class,ItemStack.class,boolean.class,ScrollView.class);
            factory.setAccessible(true);
            View button=(View)factory.invoke(null,nav.getContext(),BotClient.active?"退出人机对战（测试阶段）":"人机对战（测试阶段）",null,true,null);
            button.setOnClickListener(v->Minecraft.m_91087_().execute(()->BotNetwork.action(BotClient.active?"exit":"enter")));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,nav.dp(38),1);lp.setMargins(nav.dp(3),nav.dp(3),nav.dp(3),nav.dp(3));
            nav.addView(button,lp);
        } catch(ReflectiveOperationException|ClassCastException e) {
            BotMod.LOG.error("Cannot attach test menu; /csbot enter remains available",e);
        }
    }
}
