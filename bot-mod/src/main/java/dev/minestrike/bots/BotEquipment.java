package dev.minestrike.bots;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.util.AttachmentDataUtils;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class BotEquipment {
    public static String base(String id) {
        if(MineStrikeSkins.catalog!=null)for(var group:MineStrikeSkins.catalog.groups)
            if("GunId".equals(group.tag)&&(group.baseIds.contains(id)||group.skins.stream().anyMatch(s->s.id.equals(id))))
                return group.baseIds.get(0);
        return id;
    }
    public static ItemStack copy(ServerPlayer p) {
        ItemStack held=p.m_21205_();
        if(!(held.m_41720_() instanceof IGun gun))throw new IllegalArgumentException("请先手持一把TaCZ枪械。");
        var state=TestSessions.get(p);String id=base(gun.getGunId(held).toString());Integer total=null;
        for(String side:List.of(state.team(),state.team().equals("ct")?"t":"ct")) {
            var shop=state.map().getShop(side).orElse(null);if(shop==null)continue;
            for(var col:shop.getDefaultShopDataMap().values())for(var slot:col) {
                ItemStack template=slot.process();
                if(template.m_41720_() instanceof IGun g&&base(g.getGunId(template).toString()).equals(id)) {
                    total=ShopAmmo.total(template);break;
                }
            }
            if(total!=null)break;
        }
        if(total==null||total<=0)throw new IllegalArgumentException("Dust2商店未找到该枪的有效总弹量，未生成bot。");
        ItemStack copy=held.m_41777_();copy.m_41764_(1);
        var tag=copy.m_41784_();
        for(String key:List.of("UUID","GunUUID","GeckoLibID","csmod_reserve_ammo",RoundItems.ONLY,RoundItems.EPOCH,
                "MineStrikeBundleReceipt","MineStrikeBundlePart","MineStrikeTestOwner"))tag.m_128473_(key);
        var data=TimelessAPI.getCommonGunIndex(gun.getGunId(copy)).orElseThrow(()->new IllegalArgumentException("枪包未加载")).getGunData();
        int capacity=AttachmentDataUtils.getAmmoCountWithAttachment(copy,data);
        var load=ShopAmmo.split(total,capacity,data.getBolt()!=Bolt.OPEN_BOLT);
        gun.setCurrentAmmoCount(copy,load.magazine());gun.setBulletInBarrel(copy,load.chamber());
        gun.setDummyAmmoAmount(copy,load.reserve());gun.setMaxDummyAmmoAmount(copy,load.reserve());
        tag.m_128405_(ShopAmmo.TOTAL,total);
        return copy;
    }
    private BotEquipment() {}
}
