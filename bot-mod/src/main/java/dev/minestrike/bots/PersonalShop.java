package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.function.Predicate;

final class PersonalShop {
    record Offer(ItemType type,int index,int cost,String id,String group){}
    record BuyCosts(int full,int minimum,int nextFull,int big,int light,boolean main,boolean sniper){}
    private static final int UNAVAILABLE=1_000_000;
    private final BotPlayer player;
    private final PersonalOrders orders;
    private final Random random=new Random();
    private final Set<Offer> rejected=new HashSet<>();
    private final List<Offer> purchases=new ArrayList<>();
    private final Deque<Offer> cart=new ArrayDeque<>();
    private long window=-1;
    private boolean planned,supplied;

    PersonalShop(BotPlayer player,PersonalOrders orders){this.player=player;this.orders=orders;}
    private static String id(ItemStack s){
        return s.m_41720_() instanceof IGun g?BotEquipment.base(g.getGunId(s).toString()):PersonalAI.itemId(s);
    }
    private final Map<String,Integer> values=new HashMap<>();
    int value(ItemStack stack){
        if(!(stack.m_41720_() instanceof IGun gun))return 0;
        if(gun.getCurrentAmmoCount(stack)==0&&!gun.hasBulletInBarrel(stack)&&gun.getDummyAmmoAmount(stack)==0)return 0;
        return values.computeIfAbsent(id(stack),key->{
            for(String team:List.of("ct","t")){
                var shop=player.room.map().getShop(team).orElse(null);
                if(shop==null)continue;
                for(var column:shop.getDefaultShopDataMap().values())for(var slot:column){
                    var item=slot.process();
                    if(item.m_41720_() instanceof IGun&&id(item).equals(key)){
                        int bonus=switch(group(item)){case "rifle" -> 900;case "big" -> 500;default -> 0;};
                        return Math.max(1,slot.getCost()+bonus);
                    }
                }
            }
            return 0;
        });
    }
    static String group(ItemStack s){
        if(!(s.m_41720_() instanceof IGun g))return "";
        return switch(id(s)){
            case "mcs2:cs_awp" -> "big";
            case "mcs2:cs_ak","mcs2:cs_m4a1s","mcs2:cs_m4a4" -> "rifle";
            default -> TimelessAPI.getCommonGunIndex(g.getGunId(s)).map(i->i.getType().toLowerCase(Locale.ROOT)).orElse("");
        };
    }
    private List<Offer> offers(ItemType type,Predicate<ItemStack> match){
        var slots=player.shop.getPlayerShopData(player).getShopSlotsByType(type);
        List<Offer> result=new ArrayList<>();
        for(int i=0;i<slots.size();i++){
            var slot=slots.get(i);var stack=slot.process();
            if(stack.m_41619_()||slot.isLocked()||!slot.canBuy(Integer.MAX_VALUE)||!match.test(stack))continue;
            Offer offer=new Offer(type,i,slot.getCost(),id(stack),type==ItemType.PISTOL?"pistol":group(stack));
            if(!rejected.contains(offer))result.add(offer);
        }
        return result;
    }
    private Offer cheapest(ItemType type,Predicate<ItemStack> match){
        return offers(type,match).stream().min(Comparator.comparingInt(Offer::cost)).orElse(null);
    }
    private ItemStack owned(Predicate<ItemStack> match){
        var inv=player.m_150109_();
        for(int i=0;i<inv.m_6643_();i++){
            var s=inv.m_8020_(i);
            if(!s.m_41619_()&&match.test(s))return s;
        }
        return ItemStack.f_41583_;
    }
    private boolean owns(Predicate<ItemStack> match){return !owned(match).m_41619_();}
    private static boolean vest(ItemStack s){return s.m_41720_() instanceof ArmorItem a&&a.m_40402_()==EquipmentSlot.CHEST;}
    private List<Offer> mains(){
        var guns=offers(ItemType.RIFLE,DropType.MAIN_WEAPON.itemMatch()::test);
        guns.addAll(offers(ItemType.MID_RANK,DropType.MAIN_WEAPON.itemMatch()::test));
        return guns;
    }
    private static int price(List<Offer> guns,String group){
        return guns.stream().filter(o->group.equals(o.group)).mapToInt(Offer::cost).min().orElse(UNAVAILABLE);
    }
    BuyCosts buyCosts(){
        var primary=owned(DropType.MAIN_WEAPON.itemMatch()::test);
        boolean main=!primary.m_41619_(),sniper=Set.of("big","sniper").contains(group(primary));
        var guns=mains();
        var vest=cheapest(ItemType.EQUIPMENT,PersonalShop::vest);
        int armor=vest==null?UNAVAILABLE:vest.cost;
        int missing=owns(PersonalShop::vest)?0:armor;
        var pistol=main||owns(DropType.SECONDARY_WEAPON.itemMatch()::test)?null:
            cheapest(ItemType.PISTOL,DropType.SECONDARY_WEAPON.itemMatch()::test);
        int rifle=price(guns,"rifle");
        return new BuyCosts((main?0:rifle)+missing,pistol!=null?pistol.cost:missing==0?0:missing,
            rifle+armor,price(guns,"big")+missing,price(guns,"sniper")+missing,main,sniper);
    }
    static Offer choose(List<Offer> options,boolean ct,Random rng){
        String preferred=ct?"mcs2:cs_m4a1s":"mcs2:cs_ak";
        var standard=options.stream().filter(o->o.id.equals(preferred)).findFirst().orElse(null);
        if(standard==null||options.size()==1)return options.get(rng.nextInt(options.size()));
        if(rng.nextInt(100)<70)return standard;
        var others=options.stream().filter(o->o!=standard).toList();
        return others.get(rng.nextInt(others.size()));
    }
    private Offer pick(List<Offer> options,int limit,boolean full){
        Map<String,List<Offer>> groups=new LinkedHashMap<>();
        for(var o:options)if(o.cost<=limit)groups.computeIfAbsent(o.group,k->new ArrayList<>()).add(o);
        if(orders.budget.equals("sniper")){
            var pool=groups.getOrDefault("big",groups.get("sniper"));
            if(pool!=null)return choose(pool,false,random);
        }
        boolean ct=player.body.team().equals("ct");
        if(full&&groups.containsKey("rifle")&&random.nextInt(100)<88)
            return choose(groups.get("rifle"),ct,random);
        List<String> types=new ArrayList<>();
        for(String type:List.of("smg","shotgun","pistol"))
            if(groups.containsKey(type)&&(!full||!type.equals("pistol")))types.add(type);
        if(!types.isEmpty())return choose(groups.get(types.get(random.nextInt(types.size()))),ct,random);
        return full&&groups.containsKey("rifle")?choose(groups.get("rifle"),ct,random):null;
    }
    private void plan(int available){
        planned=true;cart.clear();
        var primary=owned(DropType.MAIN_WEAPON.itemMatch()::test);
        var pistol=owned(DropType.SECONDARY_WEAPON.itemMatch()::test);
        var vest=owns(PersonalShop::vest)?null:cheapest(ItemType.EQUIPMENT,PersonalShop::vest);
        int left=available-(vest==null?0:vest.cost);
        boolean full=!orders.budget.equals("limited");
        if(primary.m_41619_()){
            var options=mains();
            full=full&&(orders.budget.equals("sniper")||left>=price(options,"rifle"));
            if(!full&&pistol.m_41619_()){
                Offer basic=cheapest(ItemType.PISTOL,DropType.SECONDARY_WEAPON.itemMatch()::test);
                if(basic!=null&&basic.cost<=available){cart.add(basic);left-=basic.cost;}
            }else{
                if(!full){
                    if(random.nextInt(100)<15)return;
                    String current=id(pistol);
                    if(current.equals("mcs2:cs_glock")||current.equals("mcs2:cs_usp"))
                        options.addAll(offers(ItemType.PISTOL,s->!id(s).equals(current)&&DropType.SECONDARY_WEAPON.itemMatch().test(s)));
                }
                var gun=pick(options,left,full);
                if(gun!=null){cart.add(gun);left-=gun.cost;}
            }
        }
        if(vest!=null&&left>=0)cart.add(vest);
        if(full&&left>0){
            Predicate<ItemStack> head=s->s.m_41720_() instanceof ArmorItem a&&a.m_40402_()==EquipmentSlot.HEAD;
            if(!owns(head)){
                var helmet=cheapest(ItemType.EQUIPMENT,head);
                if(helmet!=null&&helmet.cost<=left)cart.add(helmet);
            }
        }
    }
    static List<String> extras(boolean ct,Random rng){
        var items=new ArrayList<String>();
        if(rng.nextInt(100)<60)items.add("hegrenade");
        if(rng.nextInt(100)<45)items.add(ct?"incendiary":"molotov");
        Collections.shuffle(items,rng);
        if(rng.nextInt(100)<13)items.add("decoy");
        return items;
    }
    private Offer supply(int available,PersonalPlan plan){
        if(supplied||!owns(PersonalShop::vest))return null;
        boolean limited=orders.budget.equals("limited");
        if(!limited&&plan.ct&&!owns(s->s.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get()))&&plan.economy.needsKit()){
            var kit=cheapest(ItemType.EQUIPMENT,s->s.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get()));
            if(kit!=null&&kit.cost<=available)return kit;
        }
        supplied=true;
        if(limited&&random.nextInt(100)>=35)return null;
        var options=offers(ItemType.THROWABLE,s->{
            String key=id(s);
            return (key.equals("smokegrenade")||key.equals("flashbang"))&&!owns(it->id(it).equals(key));
        });
        options.removeIf(o->o.cost>available);
        int remaining=available;
        if(options.size()==2){
            int smoke=plan.economy.smokePreference();
            var preferred=random.nextInt(100)<smoke?"smokegrenade":"flashbang";
            if(!options.get(0).id.equals(preferred))Collections.swap(options,0,1);
        }
        int free=4-player.m_150109_().m_36022_(DropType.THROW.itemMatch(),0,player.f_36095_.m_39730_());
        for(int i=0;i<options.size()&&free>0;i++){
            var item=options.get(i);
            if(item.cost>remaining||i>0&&(limited||random.nextInt(100)>=65))break;
            cart.add(item);remaining-=item.cost;free--;
        }
        if(!limited&&free>0){
            for(String key:extras(plan.ct,random)){
                if(free<=0)break;
                if(owns(it->id(it).equals(key)))continue;
                var item=cheapest(ItemType.THROWABLE,s->id(s).equals(key));
                if(item==null||item.cost>remaining)continue;
                cart.add(item);remaining-=item.cost;free--;
            }
        }
        return cart.poll();
    }
    String tick(long now,String utility){
        if(orders.budget.isEmpty()||now>orders.budgetUntil)return "";
        if(window!=orders.budgetAt){
            window=orders.budgetAt;rejected.clear();cart.clear();planned=supplied=false;
        }
        int available=player.shop.getPlayerShopData(player).getMoney()-orders.reserve;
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
        var plan=player.body.brain.personal;
        boolean automatic=plan!=null&&plan.economy.automatic();
        if(automatic&&(plan.room.finished||plan.room.sawDevice))return "equipped";
        if(!planned)plan(available);
        Offer next=cart.poll();
        if(next==null&&automatic)next=supply(available,plan);
        else if(next==null&&!orders.budget.equals("limited")){
            if(!utility.isEmpty()&&!owns(s->PersonalAI.itemId(s).equals(utility)))
                next=cheapest(ItemType.THROWABLE,s->PersonalAI.itemId(s).equals(utility));
            if(next==null&&player.body.team().equals("ct")&&orders.order!=null&&orders.order.goal()==PersonalOrders.Goal.DEFUSE){
                Predicate<ItemStack> kit=s->s.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get());
                if(!owns(kit))next=cheapest(ItemType.EQUIPMENT,kit);
            }
        }
        if(next==null||next.cost>available)return "equipped";
        try{
            player.transaction(next.type,next.index,ShopAction.BUY);
            purchases.add(next);
            return "buy "+next.type+" "+next.index+" "+next.id+" "+orders.budget+" left="+player.shop.getPlayerShopData(player).getMoney();
        }catch(IllegalArgumentException ex){
            rejected.add(next);
            if(rejected.size()==1)planned=false;
            return "rejected "+next.index;
        }
    }
    void expire(){purchases.clear();rejected.clear();cart.clear();planned=supplied=false;}
}
