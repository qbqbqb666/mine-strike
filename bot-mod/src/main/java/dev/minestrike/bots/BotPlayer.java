package dev.minestrike.bots;

import com.mojang.authlib.GameProfile;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import com.phasetranscrystal.fpsmatch.util.FPSMUtil;

import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.util.FakePlayer;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class BotPlayer extends FakePlayer {
    boolean attached=true;
    TestBot body;
    TestSessions.State room;
    com.phasetranscrystal.fpsmatch.core.shop.FPSMShop<ItemType> shop;
    final dev.minestrike.skins.MatchSeats.Bot seat;
    final double talent;
    final boolean weakMatch;

    BotPlayer(ServerLevel level,dev.minestrike.skins.MatchSeats.Bot slot) {
        super(level,new GameProfile(slot.id(),slot.name()));
        seat=slot;
        talent=StarHero.talent(slot.hero());
        weakMatch=StarHero.rollWeakMatch(slot.hero());
    }
    boolean official(){return seat!=null;}
    String hero(){return seat==null?null:seat.hero();}
    boolean weakMatch(){return weakMatch;}

    static UUID freeSeat(ServerPlayer owner) {
        ServerLevel level=owner.m_284548_();
        for(int seat=1;seat<=16;seat++) {
            UUID id=UUID.nameUUIDFromBytes(("mine-strike/test-seat/"+owner.m_20148_()+"/"+seat).getBytes(StandardCharsets.UTF_8));
            if(level.m_8791_(id)==null)return id;
        }
        throw new IllegalStateException("测试席位已满");
    }
    BotPlayer(TestBot bot,ServerPlayer owner) {
        super(owner.m_284548_(),new GameProfile(bot.m_20148_(),"Bot"+bot.m_20148_().toString().substring(0,8)));
        seat=null;body=bot;talent=Math.random()*2-1;weakMatch=false;
        var host=TestSessions.get(owner);
        shop=PracticeShop.forTeam(host.map(),bot.team(),false);
        var shops=new HashMap<String,PracticeShop>();
        shops.put(bot.team(),(PracticeShop)shop);
        room=new TestSessions.State(host.map(),host.settings(),null,bot.team(),host.epoch(),shops);
        syncPose();
    }
    void step(net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        syncPose();
        super.m_7355_(pos,state);
    }
    void syncPose() {
        m_7678_(body.m_20185_(),body.m_20186_(),body.m_20189_(),body.m_146908_(),body.m_146909_());
        f_20885_=body.m_146908_();f_20883_=f_20885_;
        f_19854_=body.f_19854_;f_19855_=body.f_19855_;f_19856_=body.f_19856_;
        m_6853_(body.m_20096_());
        m_20256_(body.m_20184_());
        m_20260_(body.m_6144_());
    }
    String transaction(ItemType type,int index,ShopAction action) {
        if(official()&&(room.map().isClosedShop()||room.map().getShopCloseTime()<=0))
            throw new IllegalStateException("购买时间已结束");
        var data=shop.getPlayerShopData(this);
        var column=data.getShopSlotsByType(type);
        if(index<0||index>=column.size())throw new IllegalArgumentException("商品编号越界");
        var slot=column.get(index);
        if(slot.process().m_41619_())throw new IllegalArgumentException("空商品");
        int before=slot.getBoughtCount();
        if(action==ShopAction.BUY && (slot.isLocked()||!slot.canBuy(data.getMoney())))
            throw new IllegalArgumentException("余额、购买次数或商品锁定条件不满足");
        if(action==ShopAction.RETURN && !slot.canReturn(this))throw new IllegalArgumentException("该商品当前无法退款");
        shop.handleButton(this,type,index,action);
        if(before==slot.getBoughtCount())throw new IllegalArgumentException("商店未执行交易");
        return slot.process().m_41786_().getString()+"，余额 "+data.getMoney();
    }
    void initKit(ItemStack gun) {
        var map=room.map();
        var team=body.team().equals("ct")?map.getCTTeam():map.getTTeam();
        for(var item:map.getStartKits().getOrDefault(team.getFixedName(),List.of()))
            if(!(item.m_41720_() instanceof ArmorItem)&&!PracticeBomb.isBomb(item)
                &&(gun.m_41619_()||com.phasetranscrystal.fpsmatch.common.entity.drop.DropType.getItemDropType(item)
                    !=com.phasetranscrystal.fpsmatch.common.entity.drop.DropType.getItemDropType(gun)))
                m_150109_().m_36054_(item.m_41777_());
        if(gun.m_41619_()){FPSMUtil.sortPlayerInventory(this);return;}
        ItemStack signature=gun.m_41777_();
        m_150109_().m_36054_(gun);
        FPSMUtil.sortPlayerInventory(this);
        for(int i=0;i<9;i++)if(ItemStack.m_41728_(signature,m_150109_().m_8020_(i)))m_150109_().f_35977_=i;
    }
}
