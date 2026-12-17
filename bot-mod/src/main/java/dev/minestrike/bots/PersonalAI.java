package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.util.AttachmentDataUtils;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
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
    DustRoute dust;
    PersonalPlan personal;
    Difficulty difficulty;
    Difficulty.Aim aim;
    private Vec3 shotAim;
    final Random perception=new Random();
    private final Random movement=new Random();
    private long nextMovement;
    final BotVision vision;
    private Vec3 soundDirection,glanceTarget,priorLook;
    private long soundAt=-1000,soundReady,nextGlance,glanceUntil,nextShift,shiftUntil,nextHelp;
    private long soundUntil,shareAt,logAt,pauseUntil,nextPause;
    private String soundKind="";
    private boolean responded;
    private boolean assisting;
    private Difficulty skill(){return difficulty==null?Difficulty.NORMAL:difficulty;}
    String hero(){return player.hero();}
    boolean weakMatch(){return player.weakMatch();}
    boolean holdingSniper(){
        var stack=player.m_21205_();
        return stack.m_41720_() instanceof IGun&&Set.of("big","sniper").contains(PersonalShop.group(stack));
    }
    private boolean inContact(){return vision.pendingLook!=null||contact>=0||hitDirection!=null||now()-hurtAt<8||now()<focusUntil;}
    boolean busy(){return inContact()||actions.planting()>0||actions.defusing();}
    boolean canHelp(){
        return enabled&&!busy()&&!assisting&&now()>=nextHelp&&mail.order!=null&&mail.order.goal()==Goal.GUARD
            &&!carry()&&!actions.preparing()&&watch!=null;
    }
    private long lastReport=-1000;
    private LivingEntity reportedEnemy;
    private Vec3 resolve(String key){
        if(dust!=null&&dust.map.points.containsKey(key))return dust.map.points.get(key);
        return point(key);
    }
    boolean dirty,autoPlantBlocked,awaitingPlant,awaitingDefuse,detouring;
    long seenAt=-1000,hurtAt=-1000,focusUntil,nextReload,nextPickup,preparedAt,request,evadeUntil;
    private boolean handingOff,refillingPrimary;
    private long coverRequest=-1,coverRetry;
    private UtilityPlan.Choice pending;
    private Vec3 pendingAim;
    private long nextUtility;
    private long handoffAt;
    private long routeRequest;
    int misses,contact=-1,focusId=-1;
    private LivingEntity sensed;
    private Vec3 lastSeen,reportedAt,routeTarget,lastAim;
    private int blockedTicks,stalledTicks;
    private long nextAngle,angleUntil,resumeUntil;
    private Vec3 angleOrigin,angleTarget;
    private float contactHealth;
    private Order resuming;
    private boolean changingAngle;
    Vec3 hitDirection;
    private long turnAt,listenUntil;
    DustWatch.Station watch;
    private String behavior="off",lastReceipt="",dropReport="";


    public static final class ReportEvent extends net.minecraftforge.eventbus.api.Event {
        final Report report;
        final Vec3 position;
        final int observedId;
        ReportEvent(Report report,Vec3 position,int observedId){this.report=report;this.position=position;this.observedId=observedId;}
    }
    PersonalAI(TestBot bot,BotPlayer player,BotActions actions){
        this.bot=bot;this.player=player;this.actions=actions;
        mail=new PersonalOrders(player.room.epoch(),bot.team(),bot.m_20148_(),
            r->net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new ReportEvent(r,reportedEnemy==null?bot.m_20182_():reportedEnemy.m_20182_(),reportedEnemy==null?-1:reportedEnemy.m_19879_())));
        shop=new PersonalShop(player,mail);
        vision=new BotVision(bot,this);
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
    long now(){return bot.m_9236_().m_46467_();}
    PersonalShop.BuyCosts buyCosts(){return shop.buyCosts();}
    boolean hasSniper(){return slot(s->Set.of("big","sniper").contains(PersonalShop.group(s)))>=0;}
    String status(){return (enabled?"on ":"off ")+behavior+" v"+mail.version+" "+lastReceipt;}
    void report(String kind,String detail){
        mail.report(now(),kind,detail);lastReceipt=kind+" "+detail;
        BotMod.LOG.info("[bot-ai] {} {} {} v{} {} {}",bot.m_20148_(),now(),behavior,mail.version,kind,detail);
    }
    private void state(String value){
        if(!value.equals(behavior)){String previous=behavior;behavior=value;report("state",previous+" -> "+value);}
    }
    private void resetMotion(){
        cancelUtility();
        if(dust!=null)dust.cancel();
        clearStall();
        coverRequest=-1;coverRetry=0;
        changingAngle=false;detour=null;actions.stopMove();routeTarget=null;detouring=false;bot.shooting=false;
        actions.single=false;actions.aim=false;actions.tracked=null;actions.cancelUse();
        if(bot.m_6144_()&&bot.canStand())bot.crouch(false);
    }
    void close(String reason){
        if(!enabled)return;
        settleObjective();resetMotion();mail.finish(now(),"cancelled",reason);enabled=false;dust=null;personal=null;
        mail.budget="";shop.expire();contact=focusId=-1;focusUntil=0;sensed=null;seenAt=hurtAt=mail.intelAt=mail.utilityAt=-1000;
        mail.objectiveAt=-1000;handingOff=false;lastSeen=reportedAt=null;awaitingPlant=awaitingDefuse=false;autoPlantBlocked=false;dropReport="";
        soundUntil=shareAt=logAt=pauseUntil=nextPause=0;soundKind="";
        soundAt=mail.assistAt=-1000;mail.assistUntil=-1;assisting=false;
        nextGlance=glanceUntil=nextShift=shiftUntil=nextHelp=0;glanceTarget=soundDirection=priorLook=null;
        vision.clear();hitDirection=null;watch=null;turnAt=listenUntil=0;
        blockedTicks=0;nextMovement=nextAngle=nextUtility=0;lastAim=shotAim=null;
        if(aim!=null)aim.clear();
        previousHealth=-1;evadeUntil=nextSearch=nextPickup=nextReload=0;state("off");
    }
    private void finish(String outcome,String reason){
        if(personal!=null&&outcome.equals("failed"))personal.failed();
        mail.finish(now(),outcome,reason);lastReceipt=outcome+" "+reason;
        resetMotion();misses=0;awaitingPlant=awaitingDefuse=false;
        if(outcome.equals("failed"))autoPlantBlocked=true;
        behavior="guard";
    }
    boolean personalMessage(Kind kind,Order order,String value,int amount,long observed,long expires){
        long version=order==null?mail.version:order.version();
        return receive(new Message(mail.room,mail.side,mail.seat,"self-"+(++request),observed,expires,kind,version,order,value,amount));
    }
    boolean receive(Message m){
        if(!enabled)return false;
        settleObjective();
        if(!mail.receive(m,now()))return false;
        if(m.kind()==Kind.ASSIGN||m.kind()==Kind.CANCEL){
            cancelUtility();priorLook=null;pauseUntil=0;
            autoPlantBlocked=m.kind()==Kind.CANCEL;awaitingPlant=awaitingDefuse=false;
            shiftUntil=nextShift=nextGlance=glanceUntil=0;assisting=false;
            if(!inContact()||m.order()!=null&&m.order().goal()==Goal.WITHDRAW)resetMotion();
            misses=0;dropReport="";handingOff=false;
        }
        dirty=true;return true;
    }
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
                if(v[4].matches("(?i)N[0-9]+")&&(goal==Goal.MOVE||goal==Goal.GUARD)){
                    if(!DustMap.get().points.containsKey(v[4].toUpperCase(Locale.ROOT)))throw new IllegalArgumentException("未知导航点");
                }else point(v[4]);
                Pace pace=v.length>5?Pace.valueOf(v[5].toUpperCase(Locale.ROOT)):Pace.NORMAL;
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
        if(order!=null&&order.node().startsWith("N")&&dust==null)dust=new DustRoute(bot);
        return status();
    }
    private static int nonnegative(String text){int n=Integer.parseInt(text);if(n<0)throw new IllegalArgumentException("数值应非负");return n;}
    private static int positive(String text){int n=nonnegative(text);if(n==0)throw new IllegalArgumentException("时限必须大于零");return n;}
    boolean participant(LivingEntity e){
        if(e==bot||!e.m_6084_()||e instanceof ServerPlayer viewer&&DustDemo.watching(viewer))return false;
        if(player.official()&&e instanceof ServerPlayer human)return !OfficialMatch.side(human).isEmpty();
        var session=e instanceof TestBot b&&b.player!=null?b.player.room:e instanceof ServerPlayer p?TestSessions.get(p):null;
        return session!=null&&mail.room.equals(session.epoch());
    }
    boolean listening(long t){return t<soundUntil;}
    boolean heardNear(Vec3 point,long t){
        if(!listening(t)||soundDirection==null)return false;
        var d=point.m_82546_(bot.m_20182_());
        return soundDirection.m_82526_(d)>.8*Math.hypot(d.f_82479_,d.f_82481_);
    }
    void hear(LivingEntity actor,Vec3 origin,BotEvents.Sound kind,double range,double volume){
        if(!participant(actor))return;
        long t=now();
        Vec3 d=origin.m_82546_(bot.m_20182_());
        double distance=d.m_82553_();
        if(Math.hypot(d.f_82479_,d.f_82481_)<.25||distance>=range)return;
        boolean shot=kind==BotEvents.Sound.FIRE||kind==BotEvents.Sound.DECOY;
        if(kind==BotEvents.Sound.BEEP&&listening(t)&&!soundKind.equals("BEEP"))return;
        double occlusion=BotHearing.obstruction(bot,origin.m_82520_(0,shot?.9:.25,0));
        boolean wall=occlusion>0;
        double gain=BotHearing.gain(kind,distance,range,volume,occlusion);
        if(gain<.01||t-soundAt<4&&!shot&&!soundKind.equals("ALLY")){
            if(t>=logAt){
                BotMod.LOG.debug("[bot-sound] {} {} {} filter={} distance={} wall={}",bot.m_19879_(),t,kind,
                    gain<.01?"quiet":"repeat",distance,wall);
                logAt=t+16;
            }
            return;
        }
        double sector=Math.PI/(wall?5:skill().hearing.sectors());
        double angle=Math.rint(Math.atan2(d.f_82481_,d.f_82479_)/sector)*sector;
        Vec3 direction=new Vec3(Math.cos(angle),0,Math.sin(angle));
        boolean fresh=!listening(t)||soundKind.equals("ALLY")||direction.m_82526_(soundDirection)<.65;
        if(fresh){
            if(!listening(t)&&!busy()&&watch==null&&behavior.equals("guard"))priorLook=bot.m_20252_(1);
            soundReady=t+skill().orient(perception,hero(),holdingSniper(),weakMatch())+(wall?2:0);
            responded=false;
            BotMod.LOG.info("[bot-sound] {} {} {} distance={} wall={} busy={}",bot.m_19879_(),t,kind,Math.round(distance),wall,busy());
        }
        soundDirection=direction;soundKind=kind.name();
        soundUntil=Math.max(soundUntil,t+kind.memory+skill().hearing.extraTicks()-(wall?5:0));
        soundAt=t;dirty=true;
        if(personal!=null&&personal.round!=null&&t>=shareAt&&distance>6
                &&(shot||kind==BotEvents.Sound.INTERACT||kind==BotEvents.Sound.RUN)){
            shareAt=t+44;
            for(var mate:personal.others)if(bot.m_20280_(mate)<36&&mate.m_6084_()&&mate.brain.enabled)
                mate.brain.hint(t,direction);
        }
    }
    private void hint(long t,Vec3 direction){
        if(listening(t)||t-seenAt<36||busy())return;
        soundDirection=direction;soundKind="ALLY";soundAt=t;soundReady=t+6;
        soundUntil=t+24;responded=false;dirty=true;
    }
    void hitFrom(LivingEntity other){
        if(!enabled||!participant(other)||bot.team().equals(TestSessions.team(other)))return;
        Vec3 d=other.m_20182_().m_82546_(bot.m_20182_());
        if(Math.hypot(d.f_82479_,d.f_82481_)<.1)return;
        double sector=Math.PI/8;
        double angle=Math.rint(Math.atan2(d.f_82481_,d.f_82479_)/sector)*sector;
        long t=now();
        if(hitDirection==null||t>=listenUntil)turnAt=t+(difficulty==null?2:skill().orient(perception,hero(),holdingSniper(),weakMatch()));
        hitDirection=new Vec3(Math.cos(angle),0,Math.sin(angle));
        listenUntil=Math.max(t,turnAt)+16;
        hurtAt=t;focusUntil=0;dirty=true;
    }
    private void lookout(long t){
        if(actions.preparing()||actions.planting()>0||actions.defusing())return;
        Vec3 eye=bot.m_146892_();
        if(listening(t)&&t>=soundReady&&!busy()&&!assisting&&soundAt>=mail.assistAt){
            if(!responded){
                responded=true;
                BotMod.LOG.info("[bot-sound] {} {} orient={} delay={} yaw={} pos={}",bot.m_19879_(),t,soundKind,t-soundAt,bot.m_146908_(),bot.m_20182_());
            }
            actions.turn(eye.m_82549_(soundDirection),22);
            return;
        }
        if(assisting){
            actions.turn(resolve(mail.assistNode).m_82520_(0,1.5,0),21);
            return;
        }
        if(lastSeen!=null&&t-seenAt<36&&seenAt>=mail.intelAt){
            actions.turn(lastSeen.m_82520_(0,1.5,0),18);
            return;
        }
        boolean moving=actions.traveling()&&shiftUntil<=t;
        if(t-mail.intelAt<60){
            Vec3 report=resolve(mail.intelNode).m_82520_(0,1.5,0);
            boolean relevant=watch==null||watch.entrance().equals(dust.map.zones.get(mail.intelNode))
                ||eye.m_82557_(report)<225||t-mail.intelAt<14;
            if(relevant&&(!moving||eye.m_82557_(report)<225&&DustWatch.clear(bot,eye,report))){
                actions.turn(report,18);
                return;
            }
        }
        if(personal!=null&&personal.travel.waiting(t)){personal.travel.watchEntry(t);return;}
        if(priorLook!=null&&t>=soundUntil){
            if(t<soundUntil+14&&watch==null&&!moving&&behavior.equals("guard")){
                actions.turn(eye.m_82549_(priorLook),18);return;
            }
            priorLook=null;
        }
        if(dust==null)return;
        boolean stationed=watch!=null&&behavior.equals("guard")&&!moving;
        if(!stationed&&!moving)return;
        if(moving&&!dust.climbing()&&!vision.pending(t)&&vision.corners.look(bot,actions,t)){
            glanceTarget=null;glanceUntil=0;return;
        }
        if(nextGlance==0)nextGlance=t+skill().glance(perception);
        if(t>=nextGlance){
            nextGlance=t+skill().glance(perception);
            glanceTarget=null;
            if(stationed&&!watch.angles().isEmpty()){
                var angles=watch.angles();
                int offset=perception.nextInt(angles.size());
                for(int i=0;i<angles.size();i++){
                    Vec3 point=resolve(angles.get((offset+i)%angles.size())).m_82520_(0,1.62,0);
                    if(DustWatch.clear(bot,eye,point)&&point.m_82546_(eye).m_82541_().m_82526_(bot.m_20252_(1))<.95){
                        glanceTarget=point;break;
                    }
                }
            }
            if(glanceTarget==null){
                Vec3 forward=stationed?resolve(watch.look()).m_82546_(bot.m_20182_()):bot.m_20184_();
                double a=Math.atan2(forward.f_82481_,forward.f_82479_)+(perception.nextBoolean()?1:-1)*(.4+perception.nextDouble()*.48);
                Vec3 point=eye.m_82520_(Math.cos(a)*5,0,Math.sin(a)*5);
                if(DustWatch.clear(bot,eye,point))glanceTarget=point;
            }
            glanceUntil=t+(moving?5:10)+perception.nextInt(7);
        }
        if(t<glanceUntil&&glanceTarget!=null)actions.turn(glanceTarget,14);
        else if(stationed)actions.turn(resolve(watch.look()).m_82520_(0,1.62,0),18);
    }
    private boolean assist(long t){
        if(t>=mail.assistUntil||mail.order==null||mail.order.goal()!=Goal.GUARD){
            if(assisting){
                assisting=false;actions.stopMove();dust.cancel();dirty=true;
            }
            return false;
        }
        if(!assisting){
            shiftUntil=glanceUntil=0;nextHelp=t+64;
            assisting=true;dust.cancel();actions.stopMove();
            Vec3 anchor=resolve(mail.assistNode);
            Vec3 here=bot.m_20182_();
            Vec3 direction=anchor.m_82546_(here).m_82541_();
            if(here.m_82557_(anchor)>16){
                for(double length:new double[]{3,2}){
                    Vec3 to=here.m_82549_(direction.m_82490_(length));
                    if(actions.nearby(to,3.5))break;
                }
            }
            state("assist");
        }
        lookout(t);return true;
    }
    boolean adjusting(long t){return t<shiftUntil||assisting||actions.preparing();}
    void shift(long t){
        boolean defending=watch!=null&&watch.job().role().equals("defend");
        if(t<nextShift||watch==null||busy()||assisting||!behavior.equals("guard")||actions.traveling()
                ||t-seenAt<36||listening(t)||!defending&&t-mail.intelAt<25)return;
        if(nextShift==0){nextShift=t+25+perception.nextInt(40);return;}
        nextShift=t+60+perception.nextInt(55);
        if(defending&&perception.nextInt(100)>=55)return;
        Vec3 origin=resolve(watch.job().node());
        if(bot.m_20182_().m_82557_(origin)>1.2)return;
        Vec3 aim=resolve(watch.look()).m_82520_(0,1.62,0);
        double start=perception.nextDouble()*Math.PI*2;
        boolean saving=watch.job().role().equals("save");
        for(int i=0;i<10;i++){
            double a=start+i*2.4,d=1.8+perception.nextDouble()*1.2;
            Vec3 offset=origin.m_82520_(Math.cos(a)*d,0,Math.sin(a)*d);
            String key=dust.map.cell(offset);
            Vec3 to=resolve(key);
            if(!dust.map.zones.get(key).equals(dust.map.zones.get(watch.job().node()))||dust.map.excluded.contains(to)
                    ||to.m_82557_(origin)<2.25||Math.abs(to.f_82480_-origin.f_82480_)>.6
                    ||defending&&!personal.defense.contains(key)||saving&&!personal.survival.safeStep(to)
                    ||dust.allies.stream().anyMatch(p->p.m_82557_(to)<(saving?9:2.25))
                    ||!DustWatch.clear(bot,to.m_82520_(0,1.62,0),aim))continue;
            if(!actions.nearby(to,3.6))continue;
            dust.cancel();shiftUntil=t+24+perception.nextInt(16);nextGlance=t+10+perception.nextInt(6);return;
        }
    }
    boolean helping(long t){return t<mail.assistUntil;}
    void flash(Vec3 center){vision.flash(center,now());}
    void sighting(LivingEntity enemy){
        reportedEnemy=enemy;
        try{report("sighted",enemy.m_19879_()+" "+enemy.m_20182_());}
        finally{reportedEnemy=null;}
    }
    private boolean ally(LivingEntity e){return participant(e)&&bot.team().equals(TestSessions.team(e));}
    private boolean clearAim(Vec3 from,Vec3 to){
        return DustWatch.clear(bot,from,to)&&freeOfAllies(from,to);
    }
    Vec3 shotPoint(LivingEntity target){
        return enabled&&aim!=null&&target==sensed?shotAim:TestBot.aimPoint(target);
    }
    private boolean freeOfAllies(Vec3 from,Vec3 to){
        return bot.m_9236_().m_6443_(LivingEntity.class,new AABB(from,to).m_82400_(.5),
            e->ally(e)&&e.m_20191_().m_82400_(.12).m_82371_(from,to).isPresent()).isEmpty();
    }
    private void changeAngle(long t,boolean stalled){
        if(t<nextAngle||lastAim==null)return;
        Vec3 here=bot.m_20182_(),delta=lastAim.m_82546_(here);
        if(changingAngle&&actions.traveling()){
            if(!stalled||angleOrigin==null||here.m_82557_(angleOrigin)>.25)return;
            actions.stopMove();changingAngle=false;
        }
        nextAngle=t+14;
        double heading=Math.atan2(delta.f_82481_,delta.f_82479_);
        double side=perception.nextBoolean()?1:-1;
        Vec3 approach=null;
        double[] turns=stalled?new double[]{0,Math.PI,.8,-.8,2.35,-2.35,1.57,-1.57}
            :new double[]{1.57,-1.57,.9,-.9,0,2.2,-2.2,Math.PI};
        for(double distance:stalled?new double[]{3,4.5,5.5,1.8}:new double[]{1.8,3,4.5,5.5}){
            for(double turn:turns){
                double angle=heading+turn*side;
                Vec3 raw=here.m_82520_(Math.cos(angle)*distance,0,Math.sin(angle)*distance);
                Vec3 p=dust==null?raw:resolve(dust.map.cell(raw));
                if(dust!=null&&(dust.map.excluded.contains(p)||Math.abs(p.f_82480_-here.f_82480_)>1.2||
                    dust.allies.stream().anyMatch(a->a.m_82557_(p)<1.44)))continue;
                if(stalled&&angleOrigin!=null&&(p.m_82557_(angleOrigin)<4||p.m_82557_(angleTarget)<2.25))continue;
                Vec3 eye=p.m_82520_(0,1.62,0);
                if(here.m_82557_(p)<1.4||!DustWatch.clear(bot,eye,lastSeen.m_82520_(0,1.62,0)))continue;
                if(!clearAim(eye,lastAim)){
                    if(contact>=0&&approach==null&&p.m_82554_(lastSeen)+1<here.m_82554_(lastSeen))approach=p;
                    continue;
                }
                if(moveAngle(p,stalled))return;
            }
        }
        if(approach!=null)moveAngle(approach,stalled);
    }
    private boolean moveAngle(Vec3 point,boolean stalled){
        if(!actions.nearby(point,6))return false;
        if(dust!=null)dust.cancel();
        angleOrigin=bot.m_20182_();angleTarget=point;
        angleUntil=stalled?now()+22:0;
        changingAngle=true;
        return true;
    }
    private int slot(Predicate<ItemStack> matches){
        for(int i=0;i<9;i++){var s=player.m_150109_().m_8020_(i);if(!s.m_41619_()&&matches.test(s))return i;}
        return -1;
    }
    static boolean loaded(ItemStack s){
        return s.m_41720_() instanceof IGun g&&(g.getCurrentAmmoCount(s)>0||g.hasBulletInBarrel(s)&&
            TimelessAPI.getCommonGunIndex(g.getGunId(s)).map(i->i.getGunData().getBolt()!=Bolt.OPEN_BOLT).orElse(false));
    }
    private int usable(){return slot(PersonalAI::loaded);}
    private void arm(){
        if(refillingPrimary)return;
        int i=usable();if(i>=0)actions.select(i);
    }
    private boolean refillEmptyPrimary(long t){
        if(actions.preparing()||actions.knifePending())return false;
        var inv=player.m_150109_();
        var primary=inv.m_8020_(0);
        if(!(primary.m_41720_() instanceof IGun gun))return false;
        var op=IGunOperator.fromLivingEntity(bot);
        if(inv.f_35977_==0&&op.getSynReloadState().getStateType().isReloading())return true;
        if(loaded(primary)||gun.getDummyAmmoAmount(primary)<=0)return false;
        if(inv.f_35977_!=0){
            actions.select(0);
            nextReload=t+1;
        }else if(t>=nextReload&&op.getSynDrawCoolDown()<=0){
            op.reload();nextReload=t+12;
        }
        return true;
    }
    private boolean reloadInContact(LivingEntity enemy,long t){
        var inv=player.m_150109_();
        var primary=inv.m_8020_(0);
        if(!(primary.m_41720_() instanceof IGun gun)||loaded(primary)||gun.getDummyAmmoAmount(primary)<=0){
            coverRequest=-1;coverRetry=0;return false;
        }
        boolean moving=coverRequest>=0&&actions.traveling()&&actions.routeReceipt.request()==coverRequest;
        if(!moving&&enemy==null){coverRequest=-1;coverRetry=0;return false;}
        if(!moving){
            if(coverRequest>=0){coverRequest=-1;coverRetry=t+16;}
            if(t>=coverRetry){
                coverRetry=t+16;
                if(reloadCover(enemy.m_146892_())){
                    if(dust!=null)dust.cancel();
                    routeTarget=null;changingAngle=false;detouring=false;
                    coverRequest=actions.routeReceipt.request();moving=true;
                }
            }
            if(!moving&&loaded(inv.m_8020_(1)))return false;
        }
        bot.shooting=actions.single=false;actions.tracked=null;
        if(actions.preparing())actions.cancelUse();
        refillEmptyPrimary(t);
        state(moving?"reload-cover":"reload");return true;
    }
    private boolean reloadCover(Vec3 threat){
        Vec3 here=bot.m_20182_();
        var level=bot.m_9236_();
        for(int r=1;r<=5;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r||x*x+z*z>25)continue;
            Vec3 spot=new Vec3(Math.floor(here.f_82479_)+x+.5,here.f_82480_,Math.floor(here.f_82481_)+z+.5);
            if(dust!=null&&dust.map.excluded.contains(spot))continue;
            var box=bot.m_20191_().m_82383_(spot.m_82546_(here));
            if(!level.m_45756_(bot,box)||level.m_45756_(bot,box.m_82383_(new Vec3(0,-.15,0))))continue;
            if(!DustWatch.clear(bot,threat,spot.m_82520_(0,1.62,0))&&!DustWatch.clear(bot,threat,spot.m_82520_(0,.9,0))
                    &&actions.nearby(spot,5.5))return true;
        }
        return false;
    }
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
    private boolean refill(Order order,long t){
        if(order!=null&&(order.goal()!=Goal.GUARD||order.deadline()-t<160||
            bot.m_20182_().m_82557_(resolve(order.node()))>2.25))return false;
        if(actions.traveling()||actions.preparing()||carry()||
            t-Math.max(Math.max(seenAt,mail.intelAt),Math.max(hurtAt,soundAt))<68||
            dust!=null&&(dust.climbing()||dust.caution(bot.m_20182_())))return false;
        var inv=player.m_150109_();
        var primary=inv.m_8020_(0);
        int i=primary.m_41720_() instanceof IGun g&&(loaded(primary)||g.getDummyAmmoAmount(primary)>0)?0:1;
        var stack=inv.m_8020_(i);
        if(!(stack.m_41720_() instanceof IGun gun))return false;
        if(inv.f_35977_!=i){actions.select(i);return true;}
        var op=IGunOperator.fromLivingEntity(bot);
        if(op.getSynReloadState().getStateType().isReloading())return true;
        if(gun.getDummyAmmoAmount(stack)<=0)return false;
        var index=TimelessAPI.getCommonGunIndex(gun.getGunId(stack));
        if(index.isEmpty())return false;
        int capacity=AttachmentDataUtils.getAmmoCountWithAttachment(stack,index.get().getGunData());
        int count=gun.getCurrentAmmoCount(stack);
        if(count>=capacity||order!=null&&count*2>capacity)return false;
        if(now()>=nextReload){op.reload();nextReload=now()+16;}
        return true;
    }
    void droppedOnDeath(){report("dropped","death "+bot.m_20182_());}
    boolean carry(){return slot(PracticeBomb::isBomb)>=0;}
    private void observe(LivingEntity enemy){
        if(enemy==null){
            if(contact>=0){
                if(hitDirection==null&&now()>=vision.blindUntil&&participant(sensed)&&!bot.team().equals(TestSessions.team(sensed))){
                    focusId=contact;focusUntil=now()+40;
                }
                actions.stopCombatStep();
                report("lost",contact+" "+lastSeen);dirty=true;
            }
            if(aim!=null)aim.clear();
            shotAim=null;sensed=null;contact=-1;bot.shooting=false;actions.tracked=null;return;
        }
        sensed=enemy;focusUntil=0;priorLook=null;
        hitDirection=null;shiftUntil=glanceUntil=0;seenAt=now();lastSeen=enemy.m_20182_();lastAim=TestBot.aimPoint(enemy);
        if(aim!=null)shotAim=aim.sample(difficulty,seenAt,enemy.m_19879_(),bot.m_146892_(),lastSeen,enemy.m_20206_(),holdingSniper(),weakMatch());
        if(contact!=enemy.m_19879_()||reportedAt==null||reportedAt.m_82557_(lastSeen)>9||dust!=null&&now()-lastReport>=20){
            lastReport=now();
            sighting(enemy);reportedAt=lastSeen;
        }
        if(dust!=null&&contact!=enemy.m_19879_()&&!assisting)
            report("assist-request",dust.map.cell(lastSeen));
        contact=enemy.m_19879_();
    }
    private void evade(Vec3 danger){
        if(now()<evadeUntil)return;
        actions.stopMove();routeTarget=null;detouring=false;evadeUntil=now()+20;
        if(danger==null)return;
        Vec3 eyes=danger.m_82520_(0,1.4,0);
        var nodes=(dust==null?RouteGraph.POINTS.stream().map(n->point(n.name())):dust.map.nodes.stream())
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
    private void clearStall(){
        stalledTicks=0;resuming=null;angleOrigin=angleTarget=null;angleUntil=0;
    }
    private boolean resumeTask(Order order,LivingEntity enemy,int oldContact,long t){
        if(dust==null)return false;
        boolean close=enemy!=null&&bot.m_20280_(enemy)<36;
        if(t==hurtAt||t-seenAt>=40||resuming!=null&&(resuming!=order||t>=resumeUntil||close))clearStall();
        if(enemy!=null){
            float health=enemy.m_21223_();
            if(oldContact==contact&&health<contactHealth)clearStall();
            contactHealth=health;
            if(resuming==null)stalledTicks=Math.min(stalledTicks+1,72);
        }
        if(resuming==null){
            if(enemy==null||order==null||stalledTicks<72||close
                    ||actions.planting()>0||actions.defusing()||actions.preparing())return false;
            switch(order.goal()){
                case GUARD -> {if(bot.m_20182_().m_82557_(resolve(order.node()))<9)return false;}
                case MOVE,ESCORT,PLANT,DEFUSE,RECOVER -> {}
                default -> {return false;}
            }
            resetMotion();
            resuming=order;resumeUntil=t+48;
            report("resume-route",order.goal()+" "+order.node());
        }
        if(actions.planting()==0&&!actions.defusing())task(order);
        return true;
    }
    private void moveInContact(long t){
        if(t<nextMovement||t<evadeUntil||!bot.m_20096_())return;
        var choice=skill().movement(movement.nextInt(100),hero());
        nextMovement=t+skill().movementTicks(movement);
        actions.stopMove();
        if(choice==Difficulty.Movement.STAND)return;
        Vec3 here=bot.m_20182_(),delta=lastSeen.m_82546_(here);
        boolean jump=choice==Difficulty.Movement.JUMP;
        double heading=Math.atan2(delta.f_82481_,delta.f_82479_);
        if(choice!=Difficulty.Movement.RUN)heading+=Math.PI/2;
        if(movement.nextBoolean())heading+=Math.PI;
        Vec3 direction=new Vec3(Math.cos(heading),0,Math.sin(heading));
        for(double length:jump?new double[]{3.2,-3.2}:new double[]{3.2,-3.2,2,-2}){
            Vec3 offset=direction.m_82490_(length),to=here.m_82549_(offset);
            if(to.m_82557_(lastSeen)<2.25||dust!=null&&(dust.map.excluded.contains(resolve(dust.map.cell(to)))
                    ||dust.allies.stream().anyMatch(a->a.m_82557_(to)<1.44)))continue;
            if(clearAim(to.m_82520_(0,1.62,0),lastAim)&&actions.combatStep(to,jump))return;
        }
    }
    private void encounter(LivingEntity enemy,boolean first){
        detour=null;
        boolean exposed=!loaded(player.m_21205_())||actions.preparing()||actions.planting()>0||actions.defusing();
        boolean blocked=enemy!=null&&!clearAim(bot.m_146892_(),lastAim);
        if(blocked&&!changingAngle&&blockedTicks==0)actions.stopMove();
        else if(blocked)actions.stopCombatStep();
        blockedTicks=blocked?Math.min(8,blockedTicks+1):Math.max(0,blockedTicks-1);
        boolean resumed=enemy!=null&&!blocked&&changingAngle;
        if(!blocked&&changingAngle&&(now()>=angleUntil||!actions.traveling())){
            actions.stopMove();changingAngle=false;
        }
        if(enemy!=null&&loaded(player.m_21205_())){
            var op=IGunOperator.fromLivingEntity(bot);
            if(op.getSynReloadState().getStateType().isReloading())op.cancelReload();
        }
        if((first&&!blocked&&!resumed)||exposed){
            if(!actions.knifePending())actions.cancelUse();
            if(first||now()>=evadeUntil){
                if(enemy!=null&&!exposed&&now()-hurtAt>=8){
                    if(dust!=null)dust.cancel();
                    actions.stopMove();routeTarget=null;detouring=false;
                }else if(enemy==null&&hitDirection!=null){
                    if(dust!=null)dust.cancel();
                    double x=hitDirection.f_82481_*1.6,z=-hitDirection.f_82479_*1.6;
                    Vec3 here=bot.m_20182_();
                    if(!actions.nearby(here.m_82520_(x,0,z),2)&&!actions.nearby(here.m_82520_(-x,0,-z),2))
                        actions.nearby(here.m_82546_(hitDirection.m_82490_(1.6)),2);
                    evadeUntil=now()+10;
                }else if(enemy!=null||lastSeen!=null)evade(enemy==null?lastSeen:enemy.m_20182_());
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
        if(enemy!=null)actions.looking=true;
        boolean stalled=stalledTicks>=32;
        if(enemy!=null&&(blocked&&blockedTicks>=8||stalled))changeAngle(now(),stalled);
        bot.shooting=enemy!=null&&!blocked&&(aim==null||freeOfAllies(bot.m_146892_(),shotAim));
        if(bot.shooting&&!exposed&&!stalled&&!resumed&&!changingAngle)moveInContact(now());
        actions.single=bot.shooting&&((IGun)player.m_21205_().m_41720_()).getFireMode(player.m_21205_())!=com.tacz.guns.api.item.gun.FireMode.AUTO;
        state(enemy==null?"evade":bot.shooting?"engage":"hold-fire");
    }
    private boolean arrive(Vec3 target,double tolerance){
        if(dust!=null){
            boolean direct=mail.order!=null&&mail.order.goal()==Goal.WITHDRAW&&bot.m_20182_().m_82557_(target)<400
                ||personal!=null&&personal.objective.directDefuse();
            var result=dust.travel(target,tolerance,now(),direct);
            if(result==DustRoute.Result.FAILED)finish("failed","route blocked "+target);
            return result==DustRoute.Result.ARRIVED;
        }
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
            if(dust==null){
                if(!arrive(point(node.equals("W")?"W":"S"),1.1))return;
            }else{
                if(!arrive(resolve(node),.9))return;
                if(room==null||!room.checkPlayerIsInBombArea(player)){finish("failed","outside area");return;}
            }
            actions.select(slot(PracticeBomb::isBomb));
            if(!bot.m_20096_())return;
            if(deadline-now()<player.m_21205_().m_41779_()){finish("failed","plant deadline");arm();return;}
            actions.bomb("plant");awaitingPlant=true;state("plant");return;
        }
        if(!bot.team().equals("ct")){finish("failed","requires CT");return;}
        if(dust==null&&!arrive(point(node),1.5))return;
        if(room==null||room.device==null||room.device.isDeleting()){finish("cancelled","no active device");return;}
        var device=room.device;
        if(dust!=null&&!arrive(device.m_20182_(),1.4))return;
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
    private Vec3 markedAim(Vec3 target,boolean flash){
        Vec3 eye=bot.m_146892_();
        for(int height:UtilityPlan.heights(flash,eye.m_82557_(target))){
            Vec3 aim=target.m_82520_(0,height,0);
            if(DustWatch.clear(bot,eye,aim)&&DustWatch.clear(bot,target.m_82520_(0,.5,0),aim))return aim;
        }
        return null;
    }
    private boolean utilityClear(Vec3 target,Vec3 aim){
        boolean friendly=!bot.m_9236_().m_6443_(LivingEntity.class,new AABB(target,target).m_82400_(4),this::ally).isEmpty();
        Vec3 eye=bot.m_146892_();
        boolean blocked=bot.m_9236_().m_45547_(new ClipContext(eye,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bot))
            .m_6662_()!=HitResult.Type.MISS;
        boolean allyInPath=!bot.m_9236_().m_6443_(LivingEntity.class,new AABB(eye,aim).m_82400_(.4),
            e->ally(e)&&e.m_20191_().m_82400_(.25).m_82371_(eye,aim).isPresent()).isEmpty();
        return !friendly&&!blocked&&!allyInPath&&eye.m_82557_(aim)>=36;
    }
    UtilityPlan.Choice pendingUtility(){return pending;}
    private void cancelUtility(){
        if(pending==null)return;
        report("utility-cancel",pending.item()+"@"+pending.key());
        pending=null;
        if(actions.preparing())actions.cancelUse();
        arm();dirty=true;nextUtility=now()+24;
    }
    private boolean prepareUtility(long t){
        if(personal==null||dust==null||t<vision.blindUntil||t<nextUtility||actions.preparing()||!bot.m_20096_()
                ||IGunOperator.fromLivingEntity(bot).getSynReloadState().getStateType().isReloading())return false;
        nextUtility=t+4;
        if(!personal.utility.allowed(t))return false;
        Map<String,Integer> bag=new HashMap<>();
        for(int i=0;i<9;i++){
            var held=player.m_150109_().m_8020_(i);
            if(held.m_41720_() instanceof club.pisquad.minecraft.csgrenades.item.CounterStrikeGrenadeItem
                    &&!held.m_41619_()&&!player.m_36335_().m_41519_(held.m_41720_()))bag.putIfAbsent(itemId(held),i);
        }
        if(bag.isEmpty())return false;
        var mark=personal.utility.marked(bag.keySet());
        if(mark!=null)return prepareChoice(t,bag,mark);
        var choice=personal.utility.decide(t,bag.keySet());
        return choice!=null&&prepareChoice(t,bag,choice);
    }
    Vec3 utilityAim(UtilityPlan.Choice choice){
        Vec3 target=resolve(choice.key());
        boolean flash=choice.item().equals("flashbang");
        Vec3 aim=choice.mark()!=null||flash?markedAim(target,flash):target.m_82520_(0,1,0);
        return aim!=null&&utilityClear(target,aim)?aim:null;
    }
    private boolean prepareChoice(long t,Map<String,Integer> bag,UtilityPlan.Choice choice){
        String key=choice.key();
        Vec3 aim=utilityAim(choice);
        if(aim==null)return false;
        int chosen=bag.get(choice.item());
        actions.stopMove();
        actions.select(chosen);actions.prime(aim);
        pending=choice;pendingAim=aim;preparedAt=t;
        report("utility-ready",choice.item()+"@"+key+(choice.mark()!=null?" marked":choice.report()!=null?" intel":" dynamic"));
        state("prepare-"+choice.item());
        return true;
    }
    private boolean continueUtility(long t){
        if(personal==null){cancelUtility();return false;}
        var target=resolve(pending.key());
        if(!actions.preparing()||t<vision.blindUntil||busy()||!vision.noticed.isEmpty()||t-soundAt<8||!personal.utility.allowed(t)
                ||personal.utility.covered(pending,t)||!utilityClear(target,pendingAim)||!personal.utility.current(pending,t)){
            cancelUtility();return false;
        }
        if(t-preparedAt<6)return true;
        boolean distantSmoke=pending.mark()!=null&&pending.item().equals("smokegrenade")&&bot.m_20182_().m_82557_(target)>256;
        actions.toss(distantSmoke?"strong":"medium");
        mail.utilityAt=t;mail.utilityNode=pending.item()+"@"+pending.key();
        personal.utility.released(pending,t);
        pending=null;
        nextUtility=t+4;dirty=true;
        report("thrown",mail.utilityNode);arm();state("resume");
        return true;
    }
    private void useUtility(Order order,Vec3 target,String item){
        boolean recent=now()-mail.intelAt<60&&mail.intelNode.equals(order.node())
            ||now()-seenAt<60&&lastSeen!=null&&lastSeen.m_82557_(target)<16;
        boolean ready=switch(order.goal()){
            case ENTRY->mail.readyVersion==order.version()&&now()-mail.readyAt<60;
            case CLEAR->recent;default->true;
        };
        if(mail.utilityNode.equals(item+"@"+order.node())&&now()-mail.utilityAt<80){finish("complete","already covered");arm();return;}
        Vec3 aim=target.m_82520_(0,1.0,0);
        if(!ready||!utilityClear(target,aim)){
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
    private long nextSearch;
    private MatchDropEntity detour;
    private boolean upgrade(long t,Order order){
        var pending=detour;detour=null;
        if(pending==null&&t<nextSearch||t<nextPickup||carry()||actions.preparing()||actions.knifePending()||
            t-Math.max(seenAt,Math.max(soundAt,mail.intelAt))<44||dust!=null&&dust.climbing())return false;
        if(order!=null&&(order.goal()!=Goal.GUARD||order.deadline()-t<180||order.pace()==Pace.RUSH&&actions.traveling()&&pending==null))return false;
        var objective=PracticeBomb.current(player);
        if(objective!=null&&objective.device!=null&&objective.device.getFuse()<260)return false;
        if(pending!=null&&actions.traveling()&&pending.m_6084_()&&bot.m_142582_(pending)&&bot.m_20280_(pending)>7){
            detour=pending;return true;
        }
        nextSearch=t+12;
        MatchDropEntity best=null;
        double gain=0;
        var inv=player.m_150109_();
        for(var drop:bot.m_9236_().m_6443_(MatchDropEntity.class,bot.m_20191_().m_82400_(6),e->e.m_6084_())){
            var stack=drop.getItem();
            var type=drop.getDropType();
            if(type!=DropType.MAIN_WEAPON&&type!=DropType.SECONDARY_WEAPON||!loaded(stack)||
                    !TestSessions.canPickup(drop,player)||!bot.m_142582_(drop))continue;
            double d=bot.m_20280_(drop);
            if(d>36||d>4&&bot.m_20252_(1).m_82526_(drop.m_20182_().m_82546_(bot.m_146892_()).m_82541_())<.25)continue;
            var current=inv.m_8020_(type==DropType.MAIN_WEAPON?0:1);
            int before=shop.value(current),after=shop.value(stack);
            if(after==0||before>0&&after<before+250)continue;
            if(Set.of("big","sniper").contains(PersonalShop.group(stack))&&dust!=null&&!dust.sniper)continue;
            double score=after-before-d*8;
            if(score>gain){best=drop;gain=score;}
        }
        if(best==null)return false;
        if(bot.m_20280_(best)>7){
            if(!actions.nearby(best.m_20182_(),6))return false;
            if(dust!=null)dust.cancel();
            detour=best;state("resupply");return true;
        }
        nextSearch=t+45;
        boolean primary=best.getDropType()==DropType.MAIN_WEAPON;
        pickup(best,true);
        if(primary&&loaded(inv.m_8020_(0)))actions.select(0);
        dirty=true;
        return true;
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
    String independentSite(double a,double b){
        if(lastSeen!=null&&now()-seenAt<60){
            String lane=DustStrategy.lane(dust.map.zone(lastSeen));
            if("A".equals(lane))a+=15;
            if("B".equals(lane))b+=15;
        }
        return a<=b?"A":"B";
    }
    String independentPost(List<DustStrategy.Intel> reports){
        if(lastSeen!=null&&now()-seenAt<60)return dust.map.zone(lastSeen);
        return reports.stream().max(Comparator.comparingDouble(i->
            i.tick()-.25*bot.m_20182_().m_82554_(dust.map.points.get(i.key()))))
            .map(DustStrategy.Intel::zone).orElse(null);
    }
    boolean keepEquipment(long remaining,int needed,int friends,int opponents){
        boolean equipped=slot(com.phasetranscrystal.fpsmatch.common.entity.drop.DropType.MAIN_WEAPON.itemMatch()::test)>=0;
        boolean committed=actions.planting()>0||actions.defusing();
        boolean low=player.shop.getPlayerShopData(player).getMoney()<2000;
        return DemoRules.preserve(equipped,committed,remaining,needed,friends,opponents,low);
    }
    private void pace(Order o,Vec3 target){
        double distance=bot.m_20182_().m_82554_(target);
        boolean alert=now()-Math.max(seenAt,mail.intelAt)<68||dust!=null&&dust.caution(bot.m_20182_());
        Pace pace=o.pace();
        boolean slow=personal!=null&&personal.slowOpening();
        if(dust!=null){
            if(!slow&&pace!=Pace.RUSH&&dust.tempo!=Pace.NORMAL)pace=dust.tempo;
            if(o.deadline()-now()<360)pace=Pace.RUSH;
        }
        if(!refillingPrimary&&pace==Pace.RUSH&&!alert&&distance>drawLead()){
            int knife=slot(s->s.m_41720_() instanceof IMeleeWeapon);if(knife>=0)actions.select(knife);
        }else arm();
        boolean quiet=pace==Pace.QUIET&&distance>1&&(slow||dust==null||distance<12)&&o.deadline()-now()>40;
        if(quiet!=bot.m_6144_()&&(quiet||bot.canStand()))bot.crouch(quiet);
        if(distance>arrivalRadius(o))state(quiet?"quiet":pace==Pace.RUSH?"rush":"move");
    }
    private double arrivalRadius(Order o){
        if(o.goal()==Goal.ESCORT)return 2.5;
        return o.goal()==Goal.GUARD&&watch!=null?.98:.83;
    }
    private void task(Order o){
        Vec3 target=resolve(o.node());String item=utility(o.goal());
        if(!item.isEmpty()){useUtility(o,target,item);return;}
        switch(o.goal()){
            case PLANT,DEFUSE->{
                if(dust!=null)pace(o,target);
                if(personal!=null&&personal.travel.approaching(now()))return;
                try{objective(o.goal(),o.deadline(),o.node());}
                catch(IllegalArgumentException|IllegalStateException ex){
                    report("rejected",ex.getMessage());
                    finish("failed","objective rejected");arm();
                }
                return;
            }
            case RECOVER->{
                if(dust!=null)pace(o,target);
                if(carry()){finish("complete","carrying");return;}
                if(!bot.team().equals("t")){finish("failed","requires T");return;}
                if(partner(true)!=null||(now()-mail.objectiveAt<60&&mail.objective.equals("held"))){finish("cancelled","ally carries");return;}
                var drop=player.official()?personal.room.droppedItem:findDrop(PracticeBomb::isBomb);
                if(drop==null||!drop.m_6084_()){if(arrive(target,1.1))finish("failed","drop missing");return;}
                if(player.official())arrive(drop.m_20182_(),bot.m_142582_(drop)?2.4:.8);
                else if(arrive(drop.m_20182_(),2.4)){pickup(drop,false);if(carry())finish("complete","recovered");}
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
        if(dust==null&&(o.goal()==Goal.GUARD||o.goal()==Goal.ESCORT))arm();
        pace(o,target);
        if(personal!=null&&personal.travel.approaching(now()))return;
        if(arrive(target,arrivalRadius(o))){
            arm();
            if(o.goal()==Goal.MOVE)finish("complete","arrived "+o.node());
            else{
                if(o.goal()==Goal.GUARD&&watch!=null&&!watch.job().role().equals("save")&&!DustWatch.clear(bot,bot.m_146892_(),resolve(watch.look()).m_82520_(0,1.62,0))){
                    state("recheck");return;
                }
                state(o.goal()==Goal.ESCORT?"escort":"guard");
                if(o.goal()==Goal.GUARD)lookout(now());
            }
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
    void waiting(TeamDispatch.Room room) {
        long t=now();
        if(personal==null)personal=new PersonalPlan(room,bot);
        if(t>personal.side.buyUntil)return;
        if(personal.economy.window!=personal.side.buyUntil)personal.tick(t);
        shop.tick(t,"");
    }
    void tick(){
        try{decide();}
        catch(IllegalArgumentException|IllegalStateException ex){
            cancelUtility();
            // Native game actions can reject a cooldown, delayed pickup or an invalidated target.
            String detail=ex.getMessage()==null?"rejected":ex.getMessage();
            if(!lastReceipt.equals("rejected "+detail))report("rejected",detail);
        }
    }
    private void decide(){
        refillingPrimary=false;
        settleObjective();
        long t=now();boolean planning=pending!=null||dirty||personal!=null&&personal.travel.coordinating(t)||dust!=null&&dust.climbing()||(bot.f_19797_+bot.m_19879_())%4==0;
        int oldContact=contact;float health=bot.m_21223_();
        if(previousHealth>=0&&health<previousHealth){hurtAt=t;planning=true;}
        previousHealth=health;
        if(vision.pending(t)&&sensed==null)planning=true;
        if(hitDirection!=null||listening(t)&&!responded||focusUntil!=0)planning=true;
        if(t>=focusUntil)focusUntil=0;
        var enemy=vision.scan(t,sensed,planning);
        if(enemy!=null||vision.pendingLook!=null){vision.corners.reset();glanceTarget=null;glanceUntil=0;}
        observe(enemy);
        var room=TeamDispatch.room(bot);
        if(room!=null){
            if(personal==null||personal.room!=room)personal=new PersonalPlan(room,bot);
            personal.tick(t);
            personal.utility.updateVisit();
            personal.travel.update(t);
        }
        Order order=mail.order;
        long deadline=order==null?Long.MAX_VALUE:order.deadline();
        if(order!=null&&deadline<=t){finish("failed","expired");return;}
        if(pending!=null&&continueUtility(t))return;
        if(committed(deadline))return;
        if(order!=null&&order.goal()==Goal.WITHDRAW){
            Vec3 to=resolve(order.node());
            if(bot.m_20182_().m_82557_(to)>1){
                actions.tracked=null;bot.shooting=actions.single=false;
                if(bot.m_6144_()&&bot.canStand())bot.crouch(false);
                if(planning||dirty){
                    dirty=false;state("withdraw");arrive(to,1);
                }
                return;
            }
            if(actions.traveling())actions.stopMove();
        }
        if(order!=null&&order.goal()==Goal.RECOVER&&player.official()&&t>=nextPickup){
            var drop=room.droppedItem;
            if(drop!=null&&drop.m_6084_()&&bot.m_20280_(drop)<=5.76&&!(drop instanceof ItemEntity item&&item.m_32063_())
                    &&bot.m_142582_(drop)&&!carry()){
                pickup(drop,false);
                if(carry()){finish("complete","recovered");return;}
            }
        }
        if(react(t,order,enemy,oldContact))return;
        if(!planning&&!dirty){
            if(actions.traveling()||order!=null&&order.goal()==Goal.GUARD&&behavior.equals("guard"))lookout(t);
            return;
        }
        execute(t,order,oldContact);
    }
    private boolean react(long t,Order order,LivingEntity enemy,int oldContact){
        if(t>=listenUntil)hitDirection=null;
        if((enemy!=null||coverRequest>=0)&&actions.planting()==0&&!actions.defusing()
                &&!actions.knifePending()&&reloadInContact(enemy,t))return true;
        if(enemy==null)coverRetry=0;
        if(resumeTask(order,enemy,oldContact,t))return true;
        if(enemy!=null||hitDirection!=null||t-hurtAt<8){
            if(dust!=null&&dust.climbing()){dust.cancel();actions.stopMove();}
            if(assisting){assisting=false;mail.assistUntil=-1;}
            shiftUntil=pauseUntil=0;
            encounter(enemy,oldContact!=contact||t==hurtAt||hitDirection!=null&&!behavior.equals("evade"));
            if(hitDirection!=null&&t>=turnAt)actions.turn(bot.m_146892_().m_82549_(hitDirection),26);
            return true;
        }
        if(actions.planting()>0||actions.defusing())return true;
        if(vision.pendingLook!=null&&!actions.preparing()){
            if(focusUntil==0&&behavior.equals("contact-watch"))state("orient");
            actions.turn(vision.pendingLook,12);
            return true;
        }
        refillingPrimary=(order==null||utility(order.goal()).isEmpty())&&refillEmptyPrimary(t);
        if(t<focusUntil){
            if(!behavior.equals("contact-watch")){
                if(dust!=null)dust.cancel();
                if(!changingAngle)actions.stopMove();
                routeTarget=null;detouring=false;
                state("contact-watch");
            }
            if(focusUntil-t<=10)changeAngle(t,false);
            actions.turn(lastSeen.m_82520_(0,1.5,0),18);
            return true;
        }
        blockedTicks=0;
        if(changingAngle&&actions.traveling()&&t-seenAt<60){
            actions.turn(lastSeen.m_82520_(0,1.5,0),18);
            state("reposition");return true;
        }
        if(changingAngle){actions.stopMove();changingAngle=false;dirty=true;}
        if(order!=null&&order.goal()==Goal.WITHDRAW){arm();state("safe");return true;}
        if(personal!=null&&personal.travel.waiting(t)){
            arm();state("rally");lookout(t);return true;
        }
        if(dust!=null&&assist(t))return true;
        if(listening(t)&&t>=soundReady&&!responded&&t>=nextPause&&!assisting&&actions.traveling()
                &&order!=null&&(order.goal()==Goal.MOVE||order.goal()==Goal.GUARD)
                &&(personal==null||personal.active()&&personal.job.role().equals("defend"))
                &&(dust==null||!dust.climbing())&&soundDirection.m_82526_(bot.m_20252_(1))<-.3){
            actions.stopMove();routeTarget=null;
            if(dust!=null)dust.cancel();
            pauseUntil=t+10;nextPause=t+80;
        }
        if(t<pauseUntil){lookout(t);return true;}
        if(pauseUntil!=0){pauseUntil=0;dirty=true;}
        if(shiftUntil>t){lookout(t);return true;}
        if(shiftUntil!=0){shiftUntil=0;dirty=true;}
        return false;
    }
    private void execute(long t,Order order,int oldContact){
        dirty=false;
        if(oldContact>=0){if(dust!=null)dust.cancel();actions.stopMove();routeTarget=null;detouring=false;}
        if(t>mail.budgetUntil&&!mail.budget.isEmpty()){mail.budget="";shop.expire();}
        equipment();
        String trade=shop.tick(t,order==null?"":utility(order.goal()));
        if(trade.startsWith("buy")||trade.equals("refund")){
            if(dust!=null)dirty=true;
            report("transaction",trade);return;
        }
        boolean priority=order!=null&&(order.goal()==Goal.RECOVER||order.goal()==Goal.DEFUSE||
            personal!=null&&personal.travel.coordinating(t));
        if(!priority&&!refillingPrimary){
            if(order!=null&&vision.noticed.isEmpty()&&t-soundAt>=8&&prepareUtility(t))return;
            if(order!=null&&refill(order,t)){lookout(t);return;}
            if(upgrade(t,order))return;
        }
        if(order!=null){
            task(order);
            if(actions.traveling())lookout(t);
            return;
        }
        if(dust==null&&carry()&&!autoPlantBlocked){objective(Goal.PLANT,Long.MAX_VALUE,"S");return;}
        if(dust==null&&loneDefuser()){objective(Goal.DEFUSE,Long.MAX_VALUE,PracticeBomb.current(player).plantedNode());return;}
        if(refillingPrimary){lookout(t);return;}
        if(usable()<0){
            var drop=findDrop(PersonalAI::loaded);
            if(drop!=null){
                state("resupply");
                if(arrive(drop.m_20182_(),2.2))pickup(drop,true);
                return;
            }
            reload();
        }else if(!refill(null,t))arm();
        lookout(t);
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
