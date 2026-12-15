package dev.minestrike.bots;

import club.pisquad.minecraft.csgrenades.config.ModConfig;
import club.pisquad.minecraft.csgrenades.item.CounterStrikeGrenadeItem;
import club.pisquad.minecraft.csgrenades.registery.ModEntities;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.fpsmatch.common.entity.drop.*;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import com.phasetranscrystal.fpsmatch.util.FPSMUtil;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import dev.minestrike.skins.MatchMovement;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import me.xjqsh.lrtactical.capability.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

final class BotActions {
    private final TestBot bot;
    private final BotPlayer p;
    private final MatchMovement.State motion=new MatchMovement.State();
    boolean aim,single;
    LivingEntity tracked;
    private Vec3 step,destination,plantOrigin,throwPoint;
    enum RouteState { MOVING, ARRIVED, BLOCKED, UNREACHABLE, CANCELLED }
    record RouteReceipt(long request,RouteState state){}
    RouteReceipt routeReceipt=new RouteReceipt(0,RouteState.CANCELLED);
    private ItemStack prepared=ItemStack.f_41583_;
    private int braking,steps,arriveBy,plantTicks,knifeDelay;
    private MeleeAction knifeAction;
    private ItemStack knifeStack;
    private LivingEntity knifeTarget;
    private boolean defusing,combatStep;
    String last="就绪";
    BotActions(TestBot body,BotPlayer actor) {bot=body;p=actor;}
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    private static int integer(String text,int min,int max) {
        int n=Integer.parseInt(text);
        require(n>=min&&n<=max,"数值范围 "+min+"～"+max);return n;
    }
    private static double number(String text) {
        double n=Double.parseDouble(text);require(Double.isFinite(n),"坐标无效");return n;
    }
    private static void args(String[] v,int n){require(v.length==n,"参数数量错误，见 /csbot actions");}
    private int balance(){return p.shop.getPlayerShopData(p).getMoney();}
    String status(){
        var held=p.m_21205_();
        String gunStatus="";
        if(held.m_41720_() instanceof IGun gun){
            var operator=IGunOperator.fromLivingEntity(bot);
            gunStatus=" 弹匣 "+gun.getCurrentAmmoCount(held)+" 膛内 "+(gun.hasBulletInBarrel(held)?1:0)
                +" 备弹 "+gun.getDummyAmmoAmount(held)+" "+operator.getSynReloadState().getStateType()
                +(operator.getSynIsBolting()?" 拉栓中":"");
        }
        return last+" | ID "+bot.m_19879_()+" 槽 "+p.m_150109_().f_35977_+" 余额 "+balance()
            +" | "+held.m_41786_().getString()+gunStatus+(plantTicks>0?" 安装剩余 "+plantTicks+" tick":"")
            +(defusing?" 拆除中":"");
    }
    String execute(ServerPlayer host,String line) {
        String[] v=line.trim().split("\\s+");p.syncPose();
        String out=switch(v[0]) {
            case "face" -> {
                args(v,3);tracked=null;rotate((float)(number(v[1])%360),(float)Math.max(-90,Math.min(90,number(v[2]))));yield "已转向";
            }
            case "look","track" -> {
                args(v,2);LivingEntity target=target(host,v[1]);
                face(target.m_146892_());tracked=v[0].equals("track")?target:null;yield "可见目标 "+target.m_19879_()+" 阵营 "+TestSessions.team(target);
            }
            case "untrack" -> {args(v,1);tracked=null;yield "已停止追踪";}
            case "walk" -> {
                args(v,4);int side=integer(v[1],-1,1),forward=integer(v[2],-1,1),duration=integer(v[3],1,200);
                stopMove();step=new Vec3(side,0,forward);steps=duration;yield "移动中";
            }
            case "goto" -> {
                args(v,2);var node=RouteGraph.POINTS.stream().filter(n->n.name().equalsIgnoreCase(v[1])).findFirst().orElseThrow(()->new IllegalArgumentException("未知测试点"));
                navigate(new Vec3(node.x(),node.y(),node.z()));yield "前往 "+node.name();
            }
            case "stop" -> {args(v,1);stopMove();yield "停步";}
            case "crouch","stand" -> {args(v,1);bot.crouch(v[0].equals("crouch"));yield "姿态已更新";}
            case "jump" -> {args(v,1);bot.jumpNow();yield "起跳";}
            case "slot" -> {args(v,2);select(hotbar(v[1]));yield "已切换";}
            case "equip" -> {args(v,2);equip(integer(v[1],0,35));yield "已穿戴";}
            case "aim","unaim","reload","bolt" -> {
                args(v,1);require(p.m_21205_().m_41720_() instanceof IGun,"需要手持枪械");
                var gun=IGunOperator.fromLivingEntity(bot);
                switch(v[0]) {case "reload"->gun.reload();case "bolt"->gun.bolt();default->{aim=v[0].equals("aim");gun.aim(aim);}}
                yield "已发起 "+v[0];
            }
            case "fire" -> {
                args(v,2);require(Set.of("once","on","off").contains(v[1]),"fire once/on/off");
                if(!v[1].equals("off"))require(p.m_21205_().m_41720_() instanceof IGun,"需要枪械");
                single=v[1].equals("once") || (v[1].equals("on") && ((IGun)p.m_21205_().m_41720_()).getFireMode(p.m_21205_())!=com.tacz.guns.api.item.gun.FireMode.AUTO);
                bot.shooting=!v[1].equals("off");yield bot.shooting?"等待可见敌方":"已停火";
            }
            case "knife" -> {args(v,3);var action=MeleeAction.valueOf(v[1].toUpperCase(Locale.ROOT));yield knife(action,target(host,v[2]));}
            case "prime" -> {
                args(v,4);prime(new Vec3(number(v[1]),number(v[2]),number(v[3])));yield "投掷就绪";
            }
            case "throw" -> {args(v,2);toss(v[1]);yield "已掷出";}
            case "drop" -> {args(v,1);drop();yield "物品已掉落";}
            case "pickup","replace" -> {args(v,2);pickup(integer(v[1],0,Integer.MAX_VALUE),v[0].equals("replace"));yield "已拾取";}
            case "budget" -> {args(v,2);p.shop.getPlayerShopData(p).setMoney(integer(v[1],0,1000000));yield "余额 "+balance();}
            case "buy","refund" -> {
                args(v,3);yield p.transaction(ItemType.valueOf(v[1].toUpperCase(Locale.ROOT)),integer(v[2],0,10000),
                    v[0].equals("buy")?ShopAction.BUY:ShopAction.RETURN);
            }
            case "stock" -> {
                args(v,2);var type=ItemType.valueOf(v[1].toUpperCase(Locale.ROOT));var slots=p.shop.getPlayerShopData(p).getShopSlotsByType(type);
                var items=new StringJoiner("，");for(int i=0;i<slots.size();i++) {var s=slots.get(i);if(!s.process().m_41619_())items.add(i+" "+s.process().m_41786_().getString()+" $"+s.getCost());}yield items.toString();
            }
            case "bag" -> {
                args(v,1);var items=new StringJoiner("，");
                for(int i=0;i<p.m_150109_().m_6643_();i++){var s=p.m_150109_().m_8020_(i);if(!s.m_41619_())items.add(i+" "+s.m_41786_().getString()+"×"+s.m_41613_());}
                yield items.toString();
            }
            case "near" -> {
                args(v,1);var list=new StringJoiner("，");
                for(var e:bot.m_9236_().m_6249_(bot,bot.m_20191_().m_82400_(20),e->bot.m_142582_(e))) {
                    if(e instanceof MatchDropEntity d && TestSessions.canPickup(e,p))list.add(e.m_19879_()+" "+d.getItem().m_41786_().getString());
                    else if(e instanceof ItemEntity d && TestSessions.canPickup(e,p))list.add(e.m_19879_()+" "+d.m_32055_().m_41786_().getString());
                    else if(e instanceof LivingEntity l&&!TestSessions.team(l).isEmpty())list.add(e.m_19879_()+" "+TestSessions.team(l));
                }
                yield list.length()>0?list.toString():"附近没有可用目标";
            }
            case "c4" -> {args(v,2);yield bomb(v[1]);}
            case "cancel" -> {args(v,1);cancelUse();yield "已中断交互";}
            default -> throw new IllegalArgumentException("未知动作，见 /csbot actions");
        };
        return last=out;
    }
    private LivingEntity target(ServerPlayer host,String id) {
        Entity e=id.equals("me")?host:bot.m_9236_().m_6815_(integer(id,0,Integer.MAX_VALUE));
        require(e instanceof LivingEntity l&&visible(l),"目标无效、超距或被遮挡");
        return (LivingEntity)e;
    }
    private boolean visible(LivingEntity l) {
        return l!=bot&&l.m_6084_()&&l.m_9236_()==bot.m_9236_()&&bot.m_20280_(l)<=1600
            &&!TestSessions.team(l).isEmpty()&&bot.m_142582_(l)&&!bot.brain.vision.blocked(l);
    }
    private void rotate(float yaw,float pitch) {
        bot.m_146922_(yaw);bot.m_146926_(pitch);bot.f_20885_=yaw;bot.f_20883_=yaw;p.syncPose();
    }
    void face(Vec3 point) {
        Vec3 d=point.m_82546_(bot.m_146892_());
        rotate((float)Math.toDegrees(Math.atan2(d.f_82481_,d.f_82479_))-90,(float)-Math.toDegrees(Math.atan2(d.f_82480_,Math.hypot(d.f_82479_,d.f_82481_))));
    }
    boolean looking;
    void turn(Vec3 point,float limit) {
        looking=true;
        Vec3 d=point.m_82546_(bot.m_146892_());
        double horizontal=Math.hypot(d.f_82479_,d.f_82481_);
        if(horizontal<.1)return;
        float yaw=bot.m_146908_(),pitch=bot.m_146909_();
        double delta=Math.IEEEremainder(Math.toDegrees(Math.atan2(d.f_82481_,d.f_82479_))-90-yaw,360);
        double tilt=-Math.toDegrees(Math.atan2(d.f_82480_,horizontal))-pitch;
        rotate(yaw+(float)Math.max(-limit,Math.min(limit,delta)),pitch+(float)Math.max(-limit,Math.min(limit,tilt)));
    }
    void prime(Vec3 point) {
        require(p.m_21205_().m_41720_() instanceof CounterStrikeGrenadeItem && !p.m_36335_().m_41519_(p.m_21205_().m_41720_()),"需要可用投掷物");
        require(inside(point),"目标超出测试区域");
        tracked=null;throwPoint=point;face(point);prepared=p.m_21205_();
    }
    boolean preparing(){return !prepared.m_41619_();}
    int planting(){return plantTicks;}
    boolean defusing(){return defusing;}
    boolean knifePending(){return knifeAction!=null;}
    private boolean inside(Vec3 p){
        return bot.brain!=null&&bot.brain.dust!=null ? bot.brain.dust.map.bounds.contains(p)
            : RouteGraph.inside(p.f_82479_,p.f_82480_,p.f_82481_);
    }
    boolean nearby(Vec3 point,double limit){
        if(!inside(point)||point.m_82557_(bot.m_20182_())>limit*limit)return false;
        var path=bot.m_21573_().m_26524_(point.f_82479_,point.f_82480_,point.f_82481_,0);
        if(path==null||!path.m_77403_()||path.m_77398_()>limit+2||!bot.within(path))return false;
        stopMove();
        if(!bot.m_21573_().m_26536_(path,1))return false;
        destination=point;arriveBy=bot.f_19797_+36;
        routeReceipt=new RouteReceipt(routeReceipt.request()+1,RouteState.MOVING);
        return true;
    }
    long navigate(Vec3 point){
        stopMove();
        long request=routeReceipt.request()+1;
        routeReceipt=new RouteReceipt(request,RouteState.UNREACHABLE);
        require(inside(point),"超出测试区域");
        var path=bot.m_21573_().m_26524_(point.f_82479_,point.f_82480_,point.f_82481_,0);
        require(path!=null&&path.m_77403_()&&bot.within(path)&&bot.m_21573_().m_26536_(path,1),"测试点不可达");
        destination=point;arriveBy=bot.f_19797_+200;
        routeReceipt=new RouteReceipt(request,RouteState.MOVING);return request;
    }
    boolean combatStep(Vec3 point,boolean jump){
        if(!inside(point))return false;
        var offset=point.m_82546_(bot.m_20182_());
        var level=bot.m_9236_();
        for(int i=0;i<=6;i++){
            var body=bot.m_20191_().m_82383_(offset.m_82490_(i/6.0));
            if(!level.m_45756_(bot,body)||level.m_45756_(bot,body.m_82383_(new Vec3(0,-.12,0))))return false;
            if(jump&&!level.m_45756_(bot,body.m_82383_(new Vec3(0,1.3,0))))return false;
        }
        if(!nearby(point,3.5))return false;
        combatStep=true;
        arriveBy=bot.f_19797_+18;
        if(jump)bot.jumpNow();
        return true;
    }
    void stopCombatStep(){if(combatStep)stopMove();}
    private Vec3 localInput(double x,double z){
        double yaw=Math.toRadians(bot.m_146908_());
        return new Vec3(x*Math.cos(yaw)+z*Math.sin(yaw),0,z*Math.cos(yaw)-x*Math.sin(yaw));
    }
    void stepTo(Vec3 point){
        Vec3 here=bot.m_20182_();
        turn(new Vec3(point.f_82479_,bot.m_146892_().f_82480_,point.f_82481_),28);
        Vec3 v=bot.m_20184_();
        double lead=bot.m_20096_()?1:3;
        double x=point.f_82479_-here.f_82479_-v.f_82479_*lead;
        double z=point.f_82481_-here.f_82481_-v.f_82481_*lead;
        double power=Math.min(1.8,.68/Math.max(.01,Math.hypot(x,z)));
        step=localInput(x,z).m_82490_(power);
        steps=2;
        if(point.f_82480_-here.f_82480_>.6&&bot.m_20096_()&&here.m_82557_(point)<3)bot.jumpNow();
    }
    void stopMove(){
        if(destination!=null)routeReceipt=new RouteReceipt(routeReceipt.request(),RouteState.CANCELLED);
        if(bot.moving)bot.toggleMove();
        if(step!=null || destination!=null || bot.moving)braking=MatchMovement.RESPONSE_TICKS;
        combatStep=false;step=null;destination=null;steps=0;bot.m_21573_().m_26573_();bot.navigation="静止";
    }
    void stopMoveIfManual(){if(step!=null||destination!=null)stopMove();}
    boolean traveling(){return destination!=null;}
    boolean manualTravel(Vec3 input) {
        boolean following=bot.moving||destination!=null;
        if(step==null&&!following&&braking==0){motion.reset();return false;}
        Vec3 direction=step!=null?step:following?input.m_82541_():Vec3.f_82478_;
        if(combatStep){
            Vec3 delta=destination.m_82546_(bot.m_20182_());
            direction=localInput(delta.f_82479_,delta.f_82481_).m_82541_();
        }
        if(braking>0)braking--;
        // LivingEntity.aiStep damps the real player's movement input before travel.
        direction=direction.m_82490_(.98f*(bot.m_6144_()?.3:1));
        if(bot.m_20096_()) {
            float friction=bot.m_9236_().m_8055_(bot.floorPos()).getFriction(bot.m_9236_(),bot.floorPos(),bot);
            double speed=MatchMovement.speed(bot.m_21133_(Attributes.f_22279_)*p.m_150110_().m_35947_()/bot.m_21051_(Attributes.f_22279_).m_22115_(),0);
            Vec3 desired=MatchMovement.target(direction,bot.m_146908_(),speed,friction);
            Vec3 next=bot.m_20182_().m_82549_(desired);
            if(!inside(next)){stopMove();last="已到测试边界";bot.vanillaTravel(Vec3.f_82478_);return true;}
            bot.m_20256_(motion.move(bot.m_20184_(),desired));bot.vanillaTravel(Vec3.f_82478_);
            motion.finish(bot.m_20184_(),friction);
        } else bot.vanillaTravel(direction);
        return true;
    }
    private int hotbar(String name){
        if(name.matches("[0-8]"))return Integer.parseInt(name);
        for(int i=0;i<9;i++){
            ItemStack s=p.m_150109_().m_8020_(i);if(s.m_41619_())continue;
            boolean match=switch(name){
                case "primary"->DropType.MAIN_WEAPON.itemMatch().test(s);
                case "secondary"->DropType.SECONDARY_WEAPON.itemMatch().test(s);
                case "knife"->s.m_41720_() instanceof IMeleeWeapon;
                case "grenade"->s.m_41720_() instanceof CounterStrikeGrenadeItem;
                case "c4"->PracticeBomb.isBomb(s);
                default->false;};
            if(match)return i;
        }
        throw new IllegalArgumentException("快捷栏没有 "+name);
    }
    void select(int slot){
        require(!p.m_150109_().m_8020_(slot).m_41619_(),"空槽");
        if(slot==p.m_150109_().f_35977_)return;
        cancelUse();IGunOperator.fromLivingEntity(bot).cancelReload();p.m_150109_().f_35977_=slot;
    }
    void equip(int index){
        var inv=p.m_150109_();var stack=inv.m_8020_(index);
        require(stack.m_41720_() instanceof ArmorItem,"所选物品不是护甲");
        int hand=inv.f_35977_;ItemStack original=p.m_21205_();
        if(hand!=index){inv.m_6836_(index,original);inv.m_6836_(hand,stack);}
        try {
            var result=((ArmorItem)stack.m_41720_()).m_269277_(stack.m_41720_(),p.m_9236_(),p,InteractionHand.MAIN_HAND);
            require(result.m_19089_().m_19077_(),"护甲穿戴条件不满足");
            inv.m_6836_(hand,result.m_19095_());
        } finally {
            if(hand!=index){ItemStack rest=p.m_21205_();inv.m_6836_(hand,original);inv.m_6836_(index,rest);}
        }
    }
    void drop(){
        var held=p.m_21205_();
        require(!held.m_41619_()&&!(held.m_41720_() instanceof IMeleeWeapon),"该物品不可丢弃");
        cancelUse();
        // Use the player's toss hook: BlockOffensive converts regular drops and updates purchase history.
        int count=held.m_41613_();
        boolean tossed=p.m_182294_(false);
        require(tossed||p.m_21205_()!=held||held.m_41613_()<count,"掉落被拒绝");
    }
    void pickup(int id,boolean replace){
        Entity e=p.m_9236_().m_6815_(id);
        require(e!=null&&e.m_6084_()&&bot.m_20280_(e)<=9&&bot.m_142582_(e)&&TestSessions.canPickup(e,p),"掉落物不可拾取");
        if(e instanceof MatchDropEntity d) {
            var item=d.getItem(); require(!item.m_41619_(),"物品已被取走");
            require(!PracticeBomb.isBomb(item)||bot.team().equals("t"),"CT 不能拾取 C4");
            int before=item.m_41613_();
            if(replace) {
                require(p.m_150109_().m_36062_()>=0 || !FPSMUtil.searchInventoryForType(p.m_150109_(),d.getDropType()).isEmpty(),"背包已满");
                d.m_6096_(p,InteractionHand.MAIN_HAND);
            } else d.m_6123_(p);
            require(d.m_213877_()||item.m_41613_()<before,"拾取延迟或槽位限制");
        } else if(e instanceof ItemEntity d) {
            require(!PracticeBomb.isBomb(d.m_32055_())||bot.team().equals("t"),"CT 不能拾取 C4");
            int before=d.m_32055_().m_41613_();TestSessions.touch(d,p);
            require(d.m_213877_()||d.m_32055_().m_41613_()<before,"暂时无法拾取");
        } else throw new IllegalArgumentException("目标不是掉落物");
    }
    String knife(MeleeAction action,LivingEntity target) {
        var held=p.m_21205_();require(held.m_41720_() instanceof IMeleeWeapon,"需要手持刀");
        require(!bot.team().equals(TestSessions.team(target)),"不能攻击队友");
        var weapon=(IMeleeWeapon)held.m_41720_();tracked=null;face(target.m_146892_());
        var combat=p.getCapability(CombatPropertiesProvider.CAPABILITY).orElseThrow(()->new IllegalStateException("缺少近战能力"));
        Vec3 eye=p.m_146892_(),look=p.m_20252_(1);
        require(combat.preAttack(action,eye,look),"拔刀或攻击冷却中");
        knifeAction=action;knifeStack=held;knifeTarget=target;
        knifeDelay=weapon.getAttackDelay(p,held,action);
        bot.m_6674_(InteractionHand.MAIN_HAND);
        return knifeDelay>0?"近战动作开始":finishKnife();
    }
    private String finishKnife(){
        var combat=p.getCapability(CombatPropertiesProvider.CAPABILITY);
        List<Entity> hits=List.of();
        if(knifeStack==p.m_21205_() && visible(knifeTarget) && !bot.team().equals(TestSessions.team(knifeTarget))) {
            var weapon=(IMeleeWeapon)knifeStack.m_41720_();
            hits=weapon.collectTargets(p,knifeStack,knifeAction,p.m_146892_(),p.m_20252_(1)).stream().filter(e->e==knifeTarget).toList();
        }
        var targets=hits;combat.ifPresent(c->c.postAttack(knifeAction,targets));
        knifeAction=null;knifeTarget=null;knifeStack=null;
        return last=hits.isEmpty()?"挥空":"已完成近战攻击";
    }
    void toss(String strength) {
        require(!prepared.m_41619_()&&p.m_21205_()==prepared,"请先用 prime 准备投掷");
        face(throwPoint);
        var cfg=ModConfig.INSTANCE;
        double speed=switch(strength){case "strong"->cfg.getTHROW_SPEED_STRONG().get();case "medium"->cfg.getTHROW_SPEED_MODERATE().get();case "weak"->cfg.getTHROW_SPEED_WEAK().get();default->throw new IllegalArgumentException("strong/medium/weak");};
        var types=ModEntities.INSTANCE;
        var type=switch(((CounterStrikeGrenadeItem)prepared.m_41720_()).getGrenadeType()){
            case FLASH_BANG->types.getFLASH_BANG_ENTITY().get();case SMOKE_GRENADE->types.getSMOKE_GRENADE_ENTITY().get();
            case HEGRENADE->types.getHEGRENADE_ENTITY().get();case INCENDIARY->types.getINCENDIARY_ENTITY().get();
            case MOLOTOV->types.getMOLOTOV_ENTITY().get();case DECOY_GRENADE->types.getDECOY_GRENADE_ENTITY().get();
        };
        var entity=type.m_20615_(p.m_9236_());require(entity!=null,"投掷物创建失败");
        double weak=cfg.getTHROW_SPEED_WEAK().get(),strong=cfg.getTHROW_SPEED_STRONG().get();
        double ratio=strong==weak?0:(speed-weak)/(strong-weak);
        double factor=club.pisquad.minecraft.csgrenades.UtilsKt.linearInterpolate(
            cfg.getPLAYER_SPEED_FACTOR_WEAK().get(),cfg.getPLAYER_SPEED_FACTOR_STRONG().get(),ratio);
        speed=bot.m_20184_().m_82490_(factor).m_82549_(bot.m_20154_().m_82541_().m_82490_(speed)).m_82553_();
        if(entity instanceof club.pisquad.minecraft.csgrenades.entity.DecoyGrenadeEntity decoy && prepared.m_41783_()!=null
            &&prepared.m_41783_().m_128425_("DecoySound",8))decoy.setCustomSound(prepared.m_41783_().m_128461_("DecoySound"));
        entity.m_5602_(bot);entity.m_146884_(bot.m_146892_());entity.m_37251_(bot,bot.m_146909_(),bot.m_146908_(),0,(float)speed,0);
        TestSessions.markOwned(entity,p);require(p.m_9236_().m_7967_(entity),"投掷被拒绝");
        int ticks=cfg.getGRENADE_THROW_COOLDOWN().get()/1000*20;
        for(var item:p.m_150109_().f_35974_)if(item.m_41720_() instanceof CounterStrikeGrenadeItem)
            p.m_36335_().m_41524_(item.m_41720_(),ticks);
        prepared.m_41774_(1);prepared=ItemStack.f_41583_;
        for(int i=0;i<9;i++)if(!p.m_150109_().m_8020_(i).m_41619_()){select(i);break;}
    }
    String bomb(String action){
        var r=PracticeBomb.room(p);
        switch(action) {
            case "take" -> {r.issue(p);return "已领取房间 C4";}
            case "plant" -> {require(plantTicks==0&&r.canPlant(p),"需 T 手持测试包，在当前房间合法包区落地安装");plantOrigin=bot.m_20182_();plantTicks=p.m_21205_().m_41779_();BotEvents.sound(bot,bot.m_20182_(),BotEvents.Sound.INTERACT);return "安装中";}
            case "defuse" -> {r.defuse(p);defusing=true;BotEvents.sound(bot,bot.m_20182_(),BotEvents.Sound.INTERACT);return "拆除中";}
            case "cancel" -> {cancelUse();return "已取消";}
            default -> throw new IllegalArgumentException("take/plant/defuse/cancel");
        }
    }
    void cancelUse(){
        if(knifeAction!=null){
            p.getCapability(CombatPropertiesProvider.CAPABILITY).ifPresent(c->c.postAttack(knifeAction,List.of()));
            knifeAction=null;knifeStack=null;knifeTarget=null;
        }
        prepared=ItemStack.f_41583_;plantTicks=0;
        if(defusing){var r=PracticeBomb.current(p);var d=r==null?null:r.device;if(d!=null&&d.getDemolisher()==p)d.resetDemolisher();defusing=false;}
    }
    void tick(){
        p.getCapability(CombatPropertiesProvider.CAPABILITY).ifPresent(CombatProperties::tick);
        p.m_36335_().m_41518_();
        if(knifeAction!=null && --knifeDelay<=0)finishKnife();
        if(step!=null&&--steps<=0){stopMove();last="移动完成";}
        if(destination!=null){
            if(bot.m_20182_().m_82557_(destination)<.64){stopMove();routeReceipt=new RouteReceipt(routeReceipt.request(),RouteState.ARRIVED);last="已到测试点";}
            else if(bot.m_21573_().m_26571_()||bot.f_19797_>=arriveBy){stopMove();routeReceipt=new RouteReceipt(routeReceipt.request(),RouteState.BLOCKED);last="路径受阻";}
        }
        if(tracked!=null){
            if(visible(tracked))face(tracked.m_146892_());
            else {tracked=null;bot.shooting=false;single=false;last="目标丢失";}
        }
        if(prepared!=p.m_21205_())prepared=ItemStack.f_41583_;
        if(plantTicks>0){
            var r=PracticeBomb.room(p);
            if(!r.canPlant(p)||plantOrigin.m_82557_(bot.m_20182_())>.16){cancelUse();last="安装中断";}
            else if(--plantTicks==0){try{r.plant(p);last="安装成功";}catch(IllegalStateException e){last=e.getMessage();}}
        }
        if(defusing){
            var d=PracticeBomb.room(p).device;
            if(d!=null&&d.isDeleting()){cancelUse();last="拆除成功";}
            else if(d==null||d.getDemolisher()!=p||!d.checkDemolisher(p)){cancelUse();last="拆除中断";}
        }
    }
    void deathDrops(){
        cancelUse();p.syncPose();var gun=FPSMUtil.findWeaponToDrop(p);
        if(!gun.m_41619_()){FPSMUtil.playerDropMatchItem(p,gun);p.m_150109_().m_36057_(gun);}
        PracticeBomb.dropCarried(p);
    }
    void removed(){cancelUse();PracticeBomb.dropCarried(p);}
}
