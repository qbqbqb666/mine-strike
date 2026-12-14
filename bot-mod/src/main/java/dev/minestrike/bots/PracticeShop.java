package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.fpsmatch.core.shop.FPSMShop;
import com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot;
import com.phasetranscrystal.fpsmatch.common.packet.shop.ShopActionC2SPacket;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public final class PracticeShop extends FPSMShop<ItemType> {
    private PracticeShop(String name, Map<ItemType,ArrayList<ShopSlot>> catalog) {
        super(ItemType.class, name, catalog, 0);
    }

    static PracticeShop forTeam(CSGameMap map, String side) {
        return forTeam(map,side,true);
    }

    static PracticeShop forTeam(CSGameMap map,String side,boolean free) {
        var original = map.getShop(side).orElseThrow();
        Map<ItemType,ArrayList<ShopSlot>> catalog = new EnumMap<>(ItemType.class);
        for (var type : ItemType.values()) {
            var column = new ArrayList<ShopSlot>();
            for (var template : original.getDefaultShopSlotListByType(type.name())) {
                var slot = template.copy();
                if(free) { slot.setDefaultCost(0); slot.setCost(0); }
                column.add(slot);
            }
            catalog.put(type, column);
        }
        return new PracticeShop(original.getName(), catalog);
    }

    // Native money sync broadcasts to everyone. Practice slots cost zero and use no account.
    @Override public void syncShopMoneyData(ServerPlayer player) {}

    public void transact(ServerPlayer player, ShopActionC2SPacket packet) {
        if(DustDemo.watching(player))return;
        var session = TestSessions.get(player);
        if (session == null || !session.map().getMapName().equals(packet.name)) return;
        ItemType type;
        try { type = ItemType.valueOf(packet.type.name()); }
        catch (IllegalArgumentException e) { return; }
        var column = getPlayerShopData(player).getShopSlotsByType(type);
        if (packet.index < 0 || packet.index >= column.size()) return;
        var slot = column.get(packet.index);
        if (slot.process().m_41619_()) return;
        var action = ShopAction.values()[packet.action];
        if (action == ShopAction.BUY && slot.isLocked()) return;
        handleButton(player, type, packet.index, action);
        player.f_36095_.m_38946_();
    }
}
