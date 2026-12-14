package dev.minestrike.skins;

import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

@Mod.EventBusSubscriber(modid = MineStrikeSkins.ID)
public final class ThrowableLimits {
    public static boolean fits(ServerPlayer player, List<ItemStack> incoming) {
        var throwable = DropType.THROW.itemMatch();
        Map<Item, Integer> added = new HashMap<>();
        int total = 0;
        for (var stack : incoming) {
            if (stack.m_41619_() || !throwable.test(stack)) continue;
            added.merge(stack.m_41720_(), stack.m_41613_(), Integer::sum);
            total += stack.m_41613_();
        }
        if (total == 0) return true;
        var inventory = player.m_150109_();
        var crafting = player.f_36095_.m_39730_();
        if (inventory.m_36022_(throwable, 0, crafting) + total > 4) return false;
        for (var entry : added.entrySet()) {
            Item item = entry.getKey();
            int limit = "csgrenades:flashbang".equals(String.valueOf(ForgeRegistries.ITEMS.getKey(item))) ? 2 : 1;
            if (inventory.m_36022_(stack -> stack.m_150930_(item), 0, crafting) + entry.getValue() > limit) return false;
        }
        return true;
    }

    @SubscribeEvent public static void pickup(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var drop = event.getItem();
        var stack = drop.m_32055_();
        if (!DropType.THROW.itemMatch().test(stack)) return;
        if (!MineStrikeSkins.locked(player) && !drop.getPersistentData().m_128441_("MineStrikeTestSession")) return;
        if (!fits(player, List.of(stack))) event.setCanceled(true);
    }

    private ThrowableLimits() {}
}
