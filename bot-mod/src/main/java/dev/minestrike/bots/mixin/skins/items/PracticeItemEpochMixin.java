package dev.minestrike.bots.mixin.skins.items;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import dev.minestrike.bots.*;
import dev.minestrike.skins.RoundItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=RoundItems.class,remap=false)
public abstract class PracticeItemEpochMixin {
    @org.spongepowered.asm.mixin.Shadow private static String epoch(CSGameMap map) { throw new AssertionError(); }
    @Redirect(method="issue",at=@At(value="INVOKE",target="Ldev/minestrike/skins/RoundItems;epoch(Lcom/phasetranscrystal/blockoffensive/map/CSGameMap;)Ljava/lang/String;"))
    private static String itemEpoch(CSGameMap map, ItemStack source, ServerPlayer player) {
        var session = TestSessions.get(player);
        return session == null ? epoch(map) : session.epoch();
    }
}
