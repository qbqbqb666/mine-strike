package dev.minestrike.bots.mixin.skins.lobby;

import dev.minestrike.bots.*;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="dev.minestrike.skins.SkinSelectionFragment",remap=false)
public abstract class TestMenuMixin {
    @Shadow private void showPage(boolean match) { throw new AssertionError(); }
    @Inject(method="onCreateView",at=@At("RETURN"))
    private void openPracticeTeams(LayoutInflater inflater,ViewGroup container,DataSet state,CallbackInfoReturnable<View> c) {
        if (BotClient.active && BotClient.openTeams) {
            BotClient.openTeams = false;
            showPage(true);
        }
    }
}
