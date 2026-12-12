package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.util.AttachmentDataUtils;
import com.tacz.guns.api.item.IGun;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;
import java.util.function.Predicate;
import static dev.minestrike.bots.PersonalOrders.*;

public final class PersonalAI {
    private final TestBot bot;
    private final BotPlayer player;
    private final BotActions actions;
    final PersonalOrders mail;
    private final PersonalShop shop;
    boolean enabled;
    private boolean dirty,autoPlantBlocked,awaitingPlant,awaitingDefuse,detouring;
    private long seenAt=-1000,hurtAt=-1000,nextReload,nextPickup,preparedAt,request,evadeUntil;
    private boolean handingOff;
    private long handoffAt;
    private long routeRequest;
    private int misses,contact=-1;
    private LivingEntity sensed;
    private Vec3 lastSeen,reportedAt,routeTarget;
    private String behavior="off",lastReceipt="",dropReport="";


    public static final class ReportEvent extends net.minecraftforge.eventbus.api.Event {
        final Report report;
        final Vec3 position;
        ReportEvent(Report report,Vec3 position){this.report=report;this.position=position;}
    }
    PersonalAI(TestBot bot,BotPlayer player,BotActions actions){
        this.bot=bot;this.player=player;this.actions=actions;
        mail=new PersonalOrders(player.room.epoch(),bot.team(),bot.m_20148_(),
            r->net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new ReportEvent(r,r.kind().equals("sighted")?lastSeen:bot.m_20182_())));
        shop=new PersonalShop(player,mail);
    }
    static Vec3 point(String name){
        var p=RouteGraph.POINTS.stream().filter(n->n.name().equalsIgnoreCase(name)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("未知测试点 "+name));
        return new Vec3(p.x(),p.y(),p.z());
    }
    static String itemId(ItemStack stack){
        var id=ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        return id==null?"":id.m_135815_();
    }
    private long now(){return bot.m_9236_().m_46467_();}
    PersonalShop.BuyCosts buyCosts(){return shop.buyCosts();}
    String status(){return (enabled?"on ":"off ")+behavior+" v"+mail.version+" "+lastReceipt;}
    private void report(String kind,String detail){
        mail.report(now(),kind,detail);lastReceipt=kind+" "+detail;
        BotMod.LOG.info("[bot-ai] {} {} {} v{} {} {}",bot.m_20148_(),now(),behavior,mail.version,kind,detail);
    }
    private void state(String value){
        if(!value.equals(behavior)){String previous=behavior;behavior=value;report("state",previous+" -> "+value);}
    }
    private void resetMotion(){
        actions.stopMove();routeTarget=null;detouring=false;bot.shooting=false;
        actions.single=false;actions.aim=false;actions.tracked=null;actions.cancelUse();
        if(bot.m_6144_()&&bot.canStand())bot.crouch(false);
    }
    void close(String reason){
        if(!enabled)return;
        settleObjective();resetMotion();mail.finish(now(),"cancelled",reason);enabled=false;
        mail.budget="";shop.expire();contact=-1;sensed=null;seenAt=hurtAt=mail.intelAt=mail.utilityAt=-1000;
        mail.objectiveAt=-1000;handingOff=false;lastSeen=reportedAt=null;awaitingPlant=awaitingDefuse=false;autoPlantBlocked=false;dropReport="";
        previousHealth=-1;evadeUntil=nextPickup=nextReload=0;state("off");
    }
    private void finish(String outcome,String reason){
        mail.finish(now(),outcome,reason);lastReceipt=outcome+" "+reason;
        resetMotion();misses=0;awaitingPlant=awaitingDefuse=false;
        if(outcome.equals("failed"))autoPlantBlocked=true;
        behavior="guard";
    }
    boolean receive(Message m){
        if(!enabled)return false;
        settleObjective();
        if(!mail.receive(m,now()))return false;
        if(m.kind()==Kind.ASSIGN||m.kind()==Kind.CANCEL){
            autoPlantBlocked=m.kind()==Kind.CANCEL;awaitingPlant=awaitingDefuse=false;
            resetMotion();misses=0;dropReport="";handingOff=false;
        }
        dirty=true;return true;
    }
    // Test-room adapter. The dispatcher can send the same typed envelope directly.
    String command(String line){
        String[] v=line.split("\\s+");
        if(v.length==1||v[1].equals("status"))return status();
        if(v[1].equals("reports")){
            var out=new StringJoiner(" | ");
            for(var r:mail.since(v.length>2?Long.parseLong(v[2]):0))
                out.add("#"+r.sequence()+" t"+r.tick()+" v"+r.version()+" "+r.kind()+" "+r.detail());
            return out.length()==0?"暂无新事件":out.toString();
        }
        if(v[1].equals("off")){close("manual");return status();}
        if(v[1].equals("on")){
            if(!enabled){resetMotion();enabled=dirty=true;state("guard");}
            return status();
        }
        if(!enabled)throw new IllegalArgumentException("先执行 ai on");
        long t=now(),version=mail.version,observed=t,expiry=t+1200;
        Kind kind;Order order=null;String value="";int amount=0;
        switch(v[1]){
            case "order" -> {
                if(v.length<5||v.length>7)throw new IllegalArgumentException("ai order 版本 任务 测试点 [normal/rush/quiet] [有效 tick]");
                kind=Kind.ASSIGN;version=Long.parseLong(v[2]);Goal goal=Goal.valueOf(v[3].toUpperCase(Locale.ROOT));
                point(v[4]);Pace pace=v.length>5?Pace.valueOf(v[5].toUpperCase(Locale.ROOT)):Pace.NORMAL;
                long deadline=v.length==7?t+positive(v[6]):Long.MAX_VALUE;
                order=new Order(version,goal,v[4].toUpperCase(Locale.ROOT),pace,deadline);
            }
            case "cancel" -> {if(v.length!=3)throw new IllegalArgumentException("ai cancel 新版本");kind=Kind.CANCEL;version=Long.parseLong(v[2]);}
            case "intel","utility" -> {
                if(v.length<3||v.length>4)throw new IllegalArgumentException("ai intel/utility 点 [情报年龄]");
                kind=v[1].equals("intel")?Kind.INTEL:Kind.UTILITY;
                if(kind==Kind.INTEL){point(v[2]);value=v[2].toUpperCase(Locale.ROOT);}
                else{
                    String[] pair=v[2].split("@",2);
                    if(pair.length!=2)throw new IllegalArgumentException("道具@测试点");
                    point(pair[1]);value=pair[0].toLowerCase(Locale.ROOT)+"@"+pair[1].toUpperCase(Locale.ROOT);
                }
                if(v.length==4)observed-=nonnegative(v[3]);
            }
            case "objective" -> {
                if(v.length!=4)throw new IllegalArgumentException("ai objective dropped/held/planted/defused 测试点");
                point(v[3]);kind=Kind.OBJECTIVE;value=v[2]+"@"+v[3].toUpperCase(Locale.ROOT);
            }
            case "ready" -> {if(v.length!=3)throw new IllegalArgumentException("ai ready 任务版本");kind=Kind.READY;version=Long.parseLong(v[2]);}
            case "budget" -> {
                if(v.length!=5||!Set.of("auto","limited","save").contains(v[2]))throw new IllegalArgumentException("ai budget auto/limited/save 保留金额 窗口tick");
                kind=Kind.BUDGET;value=v[2];amount=nonnegative(v[3]);expiry=t+positive(v[4]);
            }
            default -> throw new IllegalArgumentException("ai on/off/status/reports/order/cancel/intel/ready/utility/budget");
        }
        if(!receive(new Message(mail.room,mail.side,mail.seat,"test-"+(++request),observed,expiry,kind,version,order,value,amount)))
            throw new IllegalArgumentException("消息已过期或版本无效");
        return status();
    }
    private static int nonnegative(String text){int n=Integer.parseInt(text);if(n<0)throw new IllegalArgumentException("数值应非负");return n;}
    private static int positive(String text){int n=nonnegative(text);if(n==0)throw new IllegalArgumentException("时限必须大于零");return n;}
    private boolean participant(LivingEntity e){
        if(e==bot||!e.m_6084_())return false;
        var session=e instanceof TestBot b&&b.player!=null?b.player.room:e instanceof ServerPlayer p?TestSessions.get(p):null;
        return session!=null&&mail.room.equals(session.epoch());
    }
    private boolean visible(LivingEntity e){
        if(!participant(e)||bot.m_20280_(e)>1600||!bot.m_142582_(e))return false;
        var delta=e.m_146892_().m_82546_(bot.m_146892_()).m_82541_();
        return bot.m_20252_(1).m_82526_(delta)>=0.25;
    }
    private boolean opponent(LivingEntity e){return !bot.team().equals(TestSessions.team(e))&&visible(e);}
    private LivingEntity scan(){
        if(sensed!=null&&opponent(sensed))return sensed;
        return bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(40),this::opponent)
            .stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null);
    }
    private boolean ally(LivingEntity e){return participant(e)&&bot.team().equals(TestSessions.team(e));}
    private boolean blockedByFriend(LivingEntity enemy){
        Vec3 eye=bot.m_146892_(),end=enemy.m_20182_().m_82520_(0,enemy.m_20206_()*.65,0);
        return !bot.m_9236_().m_6443_(LivingEntity.class,new AABB(eye,end).m_82400_(.5),
            e->ally(e)&&e.m_20191_().m_82400_(.12).m_82371_(eye,end).isPresent()).isEmpty();
    }
    private int slot(Predicate<ItemStack> matches){
        for(int i=0;i<9;i++){var s=player.m_150109_().m_8020_(i);if(!s.m_41619_()&&matches.test(s))return i;}
        return -1;
    }
    private static boolean loaded(ItemStack s){return s.m_41720_() instanceof IGun g&&(g.getCurrentAmmoCount(s)>0||g.hasBulletInBarrel(s));}
    private int usable(){return loaded(player.m_21205_())?player.m_150109_().f_35977_:slot(PersonalAI::loaded);}
    private void arm(){int i=usable();if(i>=0)actions.select(i);}
    private void reload(){
        int i=slot(s->s.m_41720_() instanceof IGun g&&g.getDummyAmmoAmount(s)>0);
        if(i<0)return;
        actions.select(i);
        var op=IGunOperator.fromLivingEntity(bot);
        if(now()>=nextReload&&!op.getSynReloadState().getStateType().isReloading()){op.reload();nextReload=now()+12;}
    }
    private double drawLead(){
        int index=usable();if(index<0)return Double.POSITIVE_INFINITY;
        var stack=player.m_150109_().m_8020_(index);var gun=(IGun)stack.m_41720_();
        return TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(i->{
            double ticks=Math.ceil(i.getGunData().getDrawTime()*20)+5;
            return Math.max(4.0,ticks*Math.max(.3,bot.m_20184_().m_82553_()));
        }).orElse(Double.POSITIVE_INFINITY);
    }
    private void topUp(){
        var stack=player.m_21205_();
        if(!(stack.m_41720_() instanceof IGun gun)||gun.getDummyAmmoAmount(stack)<=0||now()<nextReload)return;
        var index=TimelessAPI.getCommonGunIndex(gun.getGunId(stack));
        var op=IGunOperator.fromLivingEntity(bot);
        if(index.isPresent()&&!op.getSynReloadState().getStateType().isReloading()&&
                gun.getCurrentAmmoCount(stack)<AttachmentDataUtils.getAmmoCountWithAttachment(stack,index.get().getGunData())){
            op.reload();nextReload=now()+16;
        }
    }
    void droppedOnDeath(){report("dropped","death "+bot.m_20182_());}
    boolean carry(){return slot(PracticeBomb::isBomb)>=0;}
    private void observe(LivingEntity enemy){
        sensed=enemy;
        if(enemy==null){
            if(contact>=0){report("lost",contact+" "+lastSeen);dirty=true;}
            contact=-1;bot.shooting=false;actions.tracked=null;return;
        }
        seenAt=now();lastSeen=enemy.m_20182_();
        if(contact!=enemy.m_19879_()||reportedAt==null||reportedAt.m_82557_(lastSeen)>9){
            report("sighted",enemy.m_19879_()+" "+lastSeen);reportedAt=lastSeen;
        }
        contact=enemy.m_19879_();
    }
    private void evade(Vec3 danger){
        if(now()<evadeUntil)return;
        actions.stopMove();routeTarget=null;detouring=false;evadeUntil=now()+20;
        if(danger==null)return;
        Vec3 eyes=danger.m_82520_(0,1.4,0);
        var nodes=RouteGraph.POINTS.stream().map(n->point(n.name()))
            .filter(p->p.m_82557_(bot.m_20182_())>1&&p.m_82557_(bot.m_20182_())<100)
            .sorted(Comparator.comparingDouble(p->p.m_82557_(bot.m_20182_()))).toList();
        for(Vec3 n:nodes){
            var hit=bot.m_9236_().m_45547_(new ClipContext(eyes,n.m_82520_(0,1.35,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bot));
            if(hit.m_6662_()==HitResult.Type.MISS)continue;
            try{actions.navigate(n);return;}catch(IllegalArgumentException ignored){}
        }
        Vec3 retreat=bot.m_20182_().m_82549_(bot.m_20182_().m_82546_(danger).m_82541_().m_82490_(2));
        try{actions.navigate(retreat);}catch(IllegalArgumentException ignored){}
    }
    private void encounter(LivingEntity enemy,boolean first){
        boolean exposed=!loaded(player.m_21205_())||actions.preparing()||actions.planting()>0||actions.defusing();
        if(first||exposed){
            if(!actions.knifePending())actions.cancelUse();
            if(first||now()>=evadeUntil){
                if(enemy==null&&lastSeen==null){actions.stopMove();routeTarget=null;}
                else evade(enemy==null?lastSeen:enemy.m_20182_());
            }
        }
        awaitingPlant=awaitingDefuse=false;
        if(bot.m_6144_()&&bot.canStand())bot.crouch(false);
        int gun=usable();
        if(gun<0){
            bot.shooting=false;actions.tracked=null;
            if(slot(s->s.m_41720_() instanceof IGun g&&g.getDummyAmmoAmount(s)>0)>=0){reload();state("reload");return;}
            if(!behavior.equals("no-ammo"))report("no-ammo","no usable gun");
            state("no-ammo");
            int knife=slot(s->s.m_41720_() instanceof IMeleeWeapon);
            if(enemy!=null&&knife>=0&&bot.m_20280_(enemy)<=9&&!actions.knifePending()){
                actions.select(knife);
                actions.face(enemy.m_146892_());
                try{actions.knife(MeleeAction.LEFT,enemy);}catch(IllegalArgumentException ignored){}
            }
            return;
        }
        actions.select(gun);actions.tracked=enemy;
        bot.shooting=enemy!=null&&!blockedByFriend(enemy);
        actions.single=bot.shooting&&((IGun)player.m_21205_().m_41720_()).getFireMode(player.m_21205_())!=com.tacz.guns.api.item.gun.FireMode.AUTO;
        state(enemy==null?"evade":bot.shooting?"engage":"hold-fire");
    }
    private boolean arrive(Vec3 target,double tolerance){
        if(bot.m_20182_().m_82557_(target)<=tolerance*tolerance){
            if(actions.traveling())actions.stopMove();routeTarget=null;detouring=false;misses=0;return true;
        }
        if(routeTarget!=null&&routeTarget.m_82557_(target)>1){actions.stopMove();routeTarget=null;detouring=false;misses=0;}
        if(actions.traveling())return false;
        if(routeTarget!=null&&routeRequest!=actions.routeReceipt.request()){routeTarget=null;detouring=false;}
        if(routeTarget!=null&&!detouring)misses++;
        routeTarget=target;
        if(misses>=2){finish("failed","route blocked "+target);return false;}
        try{
            if(misses==1&&!detouring){
                Vec3 via=RouteGraph.POINTS.stream().map(n->point(n.name()))
                    .filter(p->p.m_82557_(target)>1&&p.m_82557_(bot.m_20182_())>1)
                    .min(Comparator.comparingDouble(p->p.m_82554_(target)+p.m_82554_(bot.m_20182_()))).orElse(target);
                detouring=true;routeRequest=actions.navigate(via);
            }else{detouring=false;routeRequest=actions.navigate(target);}
        }catch(IllegalArgumentException ex){
            routeRequest=actions.routeReceipt.request();
            if(detouring)finish("failed","alternate blocked");
        }
        return false;
    }
    private void settleObjective(){
        var room=PracticeBomb.current(player);
        if(awaitingPlant&&actions.planting()==0){
            awaitingPlant=false;
            if(room!=null&&room.device!=null&&!carry()){report("planted",room.plantedNode());finish("complete","planted");arm();}
        }
        if(awaitingDefuse&&!actions.defusing()){
            awaitingDefuse=false;
            if(room!=null&&room.device!=null&&room.device.getState().name().equals("DEFUSED")){
                report("defused",room.plantedNode());finish("complete","defused");arm();
            }
        }
    }
    private boolean committed(long deadline){
        int remaining=actions.planting(),restart=player.m_21205_().m_41779_();
        var room=PracticeBomb.current(player);
        if(actions.defusing()&&room!=null&&room.device!=null){
            var d=room.device;restart=d.getTotalDemolitionProgress();remaining=(int)Math.ceil(restart*(1-d.getDemolitionProgress()));
            deadline=Math.min(deadline,now()+d.getFuse());
        }
        if(remaining<=0)return false;
        if(deadline-now()<remaining){finish("failed","deadline");return true;}
        return PersonalOrders.commit(deadline-now(),remaining,restart);
    }
    private void objective(Goal goal,long deadline,String node){
        var room=PracticeBomb.current(player);
        if(goal==Goal.PLANT){
            if(!carry()||!bot.team().equals("t")){finish("failed","not carrier");return;}
            if(!arrive(point(node.equals("W")?"W":"S"),1.1))return;
            actions.select(slot(PracticeBomb::isBomb));
            if(!bot.m_20096_())return;
            if(deadline-now()<player.m_21205_().m_41779_()){finish("failed","plant deadline");arm();return;}
            actions.bomb("plant");awaitingPlant=true;state("plant");return;
        }
        if(!bot.team().equals("ct")){finish("failed","requires CT");return;}
        if(!arrive(point(node),1.5))return;
        if(room==null||room.device==null||room.device.isDeleting()){finish("cancelled","no active device");return;}
        var device=room.device;
        if(device.getDemolisher()!=null){finish("cancelled","already assigned");return;}
        if(!device.checkDemolisher(player)){if(!arrive(device.m_20182_(),.8))return;}
        actions.bomb("defuse");awaitingDefuse=true;state("defuse");committed(deadline);
    }
    private String utility(Goal goal){
        return switch(goal){
            case ENTRY->"flashbang";case CROSS->"smokegrenade";case CLEAR->"hegrenade";
            case DENY->bot.team().equals("ct")?"incendiary":"molotov";case FEINT->"decoy";default->"";
        };
    }
    private void useUtility(Order order,Vec3 target,String item){
        boolean recent=now()-mail.intelAt<60&&mail.intelNode.equals(order.node())
            ||now()-seenAt<60&&lastSeen!=null&&lastSeen.m_82557_(target)<16;
        boolean ready=switch(order.goal()){
            case ENTRY->mail.readyVersion==order.version()&&now()-mail.readyAt<60;
            case CLEAR->recent;default->true;
        };
        boolean friendly=!bot.m_9236_().m_6443_(LivingEntity.class,new AABB(target,target).m_82400_(4),this::ally).isEmpty();
        if(mail.utilityNode.equals(item+"@"+order.node())&&now()-mail.utilityAt<80){finish("complete","already covered");arm();return;}
        Vec3 eye=bot.m_146892_(),aim=target.m_82520_(0,1.0,0);
        boolean blocked=bot.m_9236_().m_45547_(new ClipContext(eye,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bot))
            .m_6662_()!=HitResult.Type.MISS;
        boolean allyInPath=!bot.m_9236_().m_6443_(LivingEntity.class,new AABB(eye,aim).m_82400_(.4),
            e->ally(e)&&e.m_20191_().m_82400_(.25).m_82371_(eye,aim).isPresent()).isEmpty();
        if(!ready||friendly||blocked||allyInPath||eye.m_82557_(aim)<36){
            if(actions.preparing())actions.cancelUse();arm();state("hold-utility");return;
        }
        int grenade=slot(s->itemId(s).equals(item));
        if(grenade<0){finish("failed","missing "+item);arm();return;}
        if(!actions.preparing()){
            if(player.m_36335_().m_41519_(player.m_150109_().m_8020_(grenade).m_41720_())){arm();state("utility-cooldown");return;}
            actions.select(grenade);actions.prime(aim);preparedAt=now();state("prepare-"+item);return;
        }
        if(now()-preparedAt<6)return;
        actions.toss("medium");mail.utilityAt=now();mail.utilityNode=item+"@"+order.node();
        report("thrown",mail.utilityNode);finish("complete","thrown");arm();
    }
    private static ItemStack dropped(Entity entity){
        if(entity instanceof MatchDropEntity d)return d.getItem();
        if(entity instanceof ItemEntity d)return d.m_32055_();
        return ItemStack.f_41583_;
    }
    private Entity findDrop(Predicate<ItemStack> match){
        return bot.m_9236_().m_6249_(bot,bot.m_20191_().m_82400_(20),
            e->match.test(dropped(e))&&TestSessions.canPickup(e,player)&&bot.m_142582_(e))
            .stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null);
    }
    private void pickup(Entity e,boolean replace){
        if(now()<nextPickup)return;
        nextPickup=now()+10;actions.pickup(e.m_19879_(),replace);report("picked",Integer.toString(e.m_19879_()));
    }
    private LivingEntity partner(boolean carrier){
        return bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(24),e->{
            if(!ally(e)||!bot.m_142582_(e))return false;
            var actor=e instanceof TestBot b?b.player:e instanceof ServerPlayer p?p:null;
            return actor!=null&&(!carrier||actor.m_150109_().m_18947_(BOItemRegister.C4.get())>0);
        }).stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null);
    }
    private void task(Order o){
        Vec3 target=point(o.node());String item=utility(o.goal());
        if(!item.isEmpty()){useUtility(o,target,item);return;}
        switch(o.goal()){
            case PLANT,DEFUSE->{objective(o.goal(),o.deadline(),o.node());return;}
            case RECOVER->{
                if(carry()){finish("complete","carrying");return;}
                if(!bot.team().equals("t")){finish("failed","requires T");return;}
                if(partner(true)!=null||(now()-mail.objectiveAt<60&&mail.objective.equals("held"))){finish("cancelled","ally carries");return;}
                var drop=findDrop(PracticeBomb::isBomb);
                if(drop==null){if(arrive(target,1.1))finish("failed","drop missing");return;}
                if(arrive(drop.m_20182_(),2.4)){pickup(drop,false);if(carry())finish("complete","recovered");}
                return;
            }
            case HANDOFF->{
                if(handingOff){
                    if(partner(true)!=null||mail.objectiveAt>=handoffAt&&mail.objective.equals("held")){
                        handingOff=false;finish("complete","ally received");return;
                    }
                    if(now()-handoffAt>80){handingOff=false;finish("failed","handoff unconfirmed");}
                    return;
                }
                if(!carry()){finish("cancelled","not carrier");return;}
                var ally=partner(false);
                if(ally==null||mail.readyVersion!=o.version()||now()-mail.readyAt>=60){arm();state("await-partner");return;}
                if(arrive(ally.m_20182_(),2.4)){
                    actions.select(slot(PracticeBomb::isBomb));actions.face(ally.m_20182_());actions.drop();
                    handingOff=true;handoffAt=now();report("dropped","handoff");state("confirm-handoff");arm();
                }
                return;
            }
            case ESCORT->{var ally=partner(true);if(ally!=null)target=ally.m_20182_();}
            default->{}
        }
        if(o.goal()==Goal.GUARD||o.goal()==Goal.ESCORT)arm();
        double distance=bot.m_20182_().m_82554_(target);
        boolean alert=now()-Math.max(seenAt,mail.intelAt)<68;
        // The test adapter marks only the interior of an explicitly safe rush leg as knife-eligible.
        if(o.pace()==Pace.RUSH&&!alert&&distance>drawLead()){
            int knife=slot(s->s.m_41720_() instanceof IMeleeWeapon);if(knife>=0)actions.select(knife);
        }else arm();
        boolean quiet=o.pace()==Pace.QUIET&&distance>1&&o.deadline()-now()>40;
        if(quiet!=bot.m_6144_()&&(quiet||bot.canStand()))bot.crouch(quiet);
        if(distance>(o.goal()==Goal.ESCORT?2.5:.83))state(quiet?"quiet":o.pace()==Pace.RUSH?"rush":"move");
        if(arrive(target,o.goal()==Goal.ESCORT?2.5:.83)){
            arm();
            if(o.goal()==Goal.MOVE)finish("complete","arrived "+o.node());
            else state(o.goal()==Goal.ESCORT?"escort":"guard");
        }
    }
    private void equipment(){
        var inv=player.m_150109_();
        for(int i=0;i<36;i++){
            var s=inv.m_8020_(i);
            if(s.m_41720_() instanceof ArmorItem armor){
                var worn=player.m_6844_(armor.m_40402_());
                if(worn.m_41619_()||worn.m_41720_() instanceof ArmorItem old&&old.m_40404_()<armor.m_40404_()){
                    actions.equip(i);return;
                }
            }
        }
    }
    void tick(){
        try{decide();}
        catch(IllegalArgumentException|IllegalStateException ex){
            // Native game actions can reject a cooldown, delayed pickup or an invalidated target.
            String detail=ex.getMessage()==null?"rejected":ex.getMessage();
            if(!lastReceipt.equals("rejected "+detail))report("rejected",detail);
        }
    }
    private void decide(){
        settleObjective();
        long t=now();boolean planning=dirty||(bot.f_19797_+bot.m_19879_())%4==0;
        int oldContact=contact;float health=bot.m_21223_();
        if(previousHealth>=0&&health<previousHealth){hurtAt=t;planning=true;}
        previousHealth=health;
        var enemy=planning?scan():sensed!=null&&opponent(sensed)?sensed:null;
        observe(enemy);
        Order order=mail.order;
        long deadline=order==null?Long.MAX_VALUE:order.deadline();
        if(order!=null&&deadline<=t){finish("failed","expired");return;}
        if(committed(deadline))return;
        if(enemy!=null||t-hurtAt<8){
            encounter(enemy,oldContact!=contact||t==hurtAt);return;
        }
        if(actions.planting()>0||actions.defusing())return;
        if(!planning&&!dirty)return;
        dirty=false;
        if(oldContact>=0){actions.stopMove();routeTarget=null;detouring=false;}
        if(t>mail.budgetUntil&&!mail.budget.isEmpty()){mail.budget="";shop.expire();}
        equipment();
        String trade=shop.tick(t,order==null?"":utility(order.goal()));
        if(trade.startsWith("buy")||trade.equals("refund")){report("transaction",trade);return;}
        if(order!=null){task(order);return;}
        if(carry()&&!autoPlantBlocked){objective(Goal.PLANT,Long.MAX_VALUE,"S");return;}
        if(loneDefuser()){objective(Goal.DEFUSE,Long.MAX_VALUE,PracticeBomb.current(player).plantedNode());return;}
        if(usable()<0){
            var drop=findDrop(PersonalAI::loaded);
            if(drop!=null){
                state("resupply");
                if(arrive(drop.m_20182_(),2.2))pickup(drop,true);
                return;
            }
            reload();
        }else{
            arm();
            if(t-Math.max(seenAt,mail.intelAt)>=68)topUp();
        }
        if(t-mail.intelAt<60)actions.face(point(mail.intelNode).m_82520_(0,1,0));
        if(t%20<4){
            var drop=findDrop(PracticeBomb::isBomb);
            String observed=drop==null?"":drop.m_19879_()+" "+drop.m_20182_();
            if(!observed.isEmpty()&&!observed.equals(dropReport))report("drop-seen",observed);
            dropReport=observed;
        }
        state("guard");
    }
    private boolean loneDefuser(){
        if(!bot.team().equals("ct")||autoPlantBlocked)return false;
        var r=PracticeBomb.current(player);
        if(r==null||r.device==null||r.device.isDeleting()||r.device.getDemolisher()!=null
            ||bot.m_20280_(r.device)>400||!bot.m_142582_(r.device))return false;
        return bot.m_9236_().m_6443_(TestBot.class,bot.m_20191_().m_82400_(64),
            other->other!=bot&&participant(other)).isEmpty();
    }
    private float previousHealth=-1;
}
