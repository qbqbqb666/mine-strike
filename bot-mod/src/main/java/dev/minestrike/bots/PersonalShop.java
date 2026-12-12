package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.function.Predicate;

final class PersonalShop {
    record Offer(ItemType type,int index,int cost){}
    private final BotPlayer player;
    private final PersonalOrders orders;
    private final Set<Offer> rejected=new HashSet<>();
    private final List<Offer> purchases=new ArrayList<>();
    private long window=-1;
    PersonalShop(BotPlayer player,PersonalOrders orders){this.player=player;this.orders=orders;}
    private Offer cheapest(ItemType type,Predicate<ItemStack> match){
        var slots=player.shop.getPlayerShopData(player).getShopSlotsByType(type);
        Offer best=null;
        for(int i=0;i<slots.size();i++){
            var slot=slots.get(i);var stack=slot.process();
            var offer=new Offer(type,i,slot.getCost());
            if(stack.m_41619_()||slot.isLocked()||!slot.canBuy(Integer.MAX_VALUE)||!match.test(stack)||rejected.contains(offer))continue;
            if(best==null||offer.cost<best.cost)best=offer;
        }
        return best;
    }
    private boolean owns(Predicate<ItemStack> match){
        var inv=player.m_150109_();
        for(int i=0;i<inv.m_6643_();i++)if(!inv.m_8020_(i).m_41619_()&&match.test(inv.m_8020_(i)))return true;
        return false;
    }
    private static int cost(Offer o){return o==null?0:o.cost;}
    record BuyCosts(long full,int limitedMinimum,int limitedCap){}
    BuyCosts buyCosts(){
        Predicate<ItemStack> main=DropType.MAIN_WEAPON.itemMatch()::test;
        Predicate<ItemStack> secondary=DropType.SECONDARY_WEAPON.itemMatch()::test;
        Predicate<ItemStack> chest=s->s.m_41720_() instanceof ArmorItem a&&a.m_40402_()==EquipmentSlot.CHEST;
        boolean gunMissing=!owns(main),vestMissing=!owns(chest);
        Offer gun=gunMissing?cheapest(ItemType.RIFLE,main):null;
        Offer vest=vestMissing?cheapest(ItemType.EQUIPMENT,chest):null;
        Offer pistol=gunMissing&&!owns(secondary)?cheapest(ItemType.PISTOL,secondary):null;
        long full=gunMissing&&gun==null||vestMissing&&vest==null?Long.MAX_VALUE:(long)cost(gun)+cost(vest);
        int minimum=pistol!=null?pistol.cost():vest!=null?vest.cost():Integer.MAX_VALUE;
        int cap=(int)Math.min(Integer.MAX_VALUE,(long)cost(pistol)+cost(vest));
        return new BuyCosts(full,minimum,cap);
    }
    String tick(long now,String utility){
        if(orders.budget.isEmpty()||now>orders.budgetUntil)return "";
        boolean revised=window!=orders.budgetAt;
        if(revised){window=orders.budgetAt;rejected.clear();}
        int money=player.shop.getPlayerShopData(player).getMoney();
        int available=money-orders.reserve;
        if(available<0||orders.budget.equals("save")){
            for(int i=purchases.size()-1;i>=0;i--){
                Offer old=purchases.remove(i);
                var slot=player.shop.getPlayerShopData(player).getShopSlotsByType(old.type).get(old.index);
                if(slot.canReturn(player)){
                    player.transaction(old.type,old.index,ShopAction.RETURN);
                    return "refund";
                }
            }
            return "save";
        }
        Predicate<ItemStack> rifle=DropType.MAIN_WEAPON.itemMatch()::test;
        Predicate<ItemStack> pistol=DropType.SECONDARY_WEAPON.itemMatch()::test;
        Predicate<ItemStack> armor=s->s.m_41720_() instanceof ArmorItem a&&a.m_40402_()==EquipmentSlot.CHEST;
        boolean hasRifle=owns(rifle),hasArmor=owns(armor);
        Offer gun=hasRifle?null:cheapest(ItemType.RIFLE,rifle);
        Offer vest=hasArmor?null:cheapest(ItemType.EQUIPMENT,armor);
        boolean full=(hasRifle||gun!=null)&&(hasArmor||vest!=null)&&cost(gun)+cost(vest)<=available&&!orders.budget.equals("limited");
        Offer next=null;
        if(full){
            next=gun!=null?gun:vest;
            if(next==null&&!utility.isEmpty()&&!owns(s->PersonalAI.itemId(s).equals(utility)))
                next=cheapest(ItemType.THROWABLE,s->PersonalAI.itemId(s).equals(utility));
            if(next==null&&player.body.team().equals("ct")&&orders.order!=null&&orders.order.goal()==PersonalOrders.Goal.DEFUSE){
                Predicate<ItemStack> kit=s->s.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get());
                if(!owns(kit))next=cheapest(ItemType.EQUIPMENT,kit);
            }
        }else if(!hasRifle&&!owns(pistol))next=cheapest(ItemType.PISTOL,pistol);
        else if(orders.budget.equals("limited"))next=vest;
        if(next==null||next.cost>available)return full?"equipped":"save";
        try{player.transaction(next.type,next.index,ShopAction.BUY);purchases.add(next);return "buy "+next.type+" "+next.index;}
        catch(IllegalArgumentException ex){rejected.add(next);return "rejected "+next.index;}
    }
    void expire(){purchases.clear();rejected.clear();}
}
