package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import static dev.minestrike.bots.DustStrategy.*;
import static dev.minestrike.bots.TeamDispatch.*;
import static dev.minestrike.bots.PersonalOrders.*;

final class PersonalPlan {
    record Job(String role,Goal goal,String node){}
    final Room room;
    final TestBot bot;
    final boolean ct;
    final Map<Job,Long> failed=new HashMap<>();
    private final PersonalAI ai;
    private final Side side;
    private final DustRound round;
    private final DustMap map;
    private final DustStrategy intel;
    private final DustWatch watch;
    private final Random random=new Random();
    private final Set<String> rejected=new HashSet<>();
    private final Set<String> occupied=new HashSet<>();
    private List<TestBot> others=List.of();
    private List<Intel> reports=List.of();
    private Job job;
    private Contact informed,responding;
    private long version=-1,nextThink,window=-1,utilityAt=-1,reviewSite,changePost,evaluateAt;
    private String home,area,site,plant,objective="";
    private boolean nearSite,sniper;
    private final double bias=random.nextDouble()*24-12;
    private final Focus focus=new Focus();
    private DustLane route,opening;
    private int stop;
    private long stopBy;
    private boolean rerouted;
    private DustLane.Intent intent;
    private long openingUntil;
    private long estimateAt=-100,lateSince=-1;
    private int approachTicks;
    private boolean localPath;

    PersonalPlan(Room room,TestBot bot){
        this.room=room;this.bot=bot;ai=bot.brain;
        ct=bot.team().equals("ct");side=room.side(bot.team());
        round=room.dust;
        map=round==null?null:round.map;
        intel=round==null?null:round.squad(bot.team()).intel;
        watch=round==null?null:new DustWatch(random);
        if(round!=null&&ai.dust==null)ai.dust=new DustRoute(bot);
    }
    String status(){
        if(ai.mail.order==null)return "pending";
        if(!active())return "manual v"+ai.mail.version;
        String zone=map==null?"":" "+map.zones.get(job.node());
        var view=ai.watch;
        String facing=view==null?"":" watch="+view.entrance()+"@"+view.look()+(view.sheltered()?" shielded":"");
        return job.role()+" "+job.node()+" v"+version+zone+facing+(route==null?"":" via="+map.zones.get(via())+" route="+route)+(intent==null?"":" intent="+intent)+" autonomous";
    }
    private boolean active(){return job!=null&&ai.mail.order!=null&&ai.mail.version==version;}
    static Job guard(String role,String node){return new Job(role,Goal.GUARD,node);}
    boolean eligible(Job next){return failed.getOrDefault(next,-1L)<=room.now();}
    void failed(){
        if(!active())return;
        failed.put(job,room.now()+120);
        if(job.goal()==Goal.PLANT){
            rejected.add(job.node());plant=null;evaluateAt=0;
            if(map==null)site=other(site);
        }
        nextThink=0;
    }
    private boolean taken(Goal goal){
        return others.stream().anyMatch(b->b.brain.mail.order!=null&&b.brain.mail.order.goal()==goal);
    }
    void tick(long now){
        if(now<nextThink)return;
        nextThink=now+5;
        failed.values().removeIf(until->until<=now);
        others=room.seats.values().stream().filter(b->b!=bot&&b.m_6084_()&&b.brain.enabled&&b.team().equals(bot.team())).toList();
        occupied.clear();
        for(var b:others)if(b.brain.mail.order!=null)occupied.add(b.brain.mail.order.node());
        if(round!=null){
            var squad=round.squad(bot.team());
            reports=intel.fresh(now);
            ai.dust.threats=intel.danger(map);
            ai.dust.allies=squad.friends.stream().filter(p->p.m_82557_(bot.m_20182_())>.01).toList();
            ai.dust.tempo=DemoRules.tempo(round.end-now,squad.alive.size(),intel.alive,!reports.isEmpty());
        }
        updates(now);
        if(ai.mail.order!=null&&!active()){ai.watch=null;return;}
        if(!room.finished&&window!=side.buyUntil&&now<=side.buyUntil)budget(now);
        if(bot.actions.planting()>0||bot.actions.defusing())return;
        Job next;
        if(room.finished)next=job!=null&&job.role().equals("hold")?job:guard("hold",room.location(bot.m_20182_()));
        else if(round==null)next=practice(now);
        else if(room.installed!=null)next=installed();
        else if(ct)next=defense(now);
        else next=attack(now);
        if(next==null)return;
        if(!eligible(next))next=guard("await",room.location(bot.m_20182_()));
        if(round!=null&&ct&&next.role().equals("save")&&next.goal()==Goal.GUARD){
            if(!next.equals(job)||ai.watch==null)ai.watch=saveWatch(next);
        }else if(round!=null&&next.goal()==Goal.GUARD&&!Set.of("hold","save","await").contains(next.role())){
            ai.watch=watch.review(this,next,others);
            if(ai.watch==null)ai.watch=watch.choose(room,this,next,area,intel);
            if(ai.watch!=null)next=ai.watch.job();
        }else ai.watch=null;
        if(!ct&&!next.role().equals("advance"))intent=null;
        if(!next.equals(job)||!active()){
            long deadline=round==null||room.finished?Long.MAX_VALUE:round.end;
            Pace pace=Pace.NORMAL;
            if(round!=null&&(Set.of("push","support","retake","defuser","recover").contains(next.role())||deadline-now<360))pace=Pace.RUSH;
            else if(round!=null&&(intent==DustLane.Intent.SLOW||intel.risk(map.zones.get(next.node()),now)>.45))pace=Pace.QUIET;
            var order=new Order(ai.mail.version+1,next.goal(),next.node(),pace,deadline);
            if(ai.personalMessage(Kind.ASSIGN,order,"",0,now,now+5)){
                job=next;version=order.version();changePost=0;
                beginRoute(now);
                BotMod.LOG.info("[bot-personal] {} {} {} {} v{} {} via={} route={} intent={}",room.epoch,now,bot.team(),bot.m_19879_(),version,job,via(),route,intent);
            }
        }
        if(round!=null&&!room.finished&&active()){
            if(job.role().equals("postplant")||ct&&job.role().equals("save")&&job.goal()==Goal.GUARD)ai.shift(now);
            if(room.installed==null)help(now);
        }
    }
    private void updates(long now){
        String known="";
        if(room.installed!=null&&(!room.finished||room.defused))known=(room.defused?"defused":"planted")+"@"+room.installed;
        else if(!ct&&room.installed==null){
            if(room.lastCarrier!=null)known="held@"+room.carrierNode;
            else if(room.dropNode!=null)known="dropped@"+room.dropNode;
        }
        if(!known.isEmpty()&&!known.equals(objective)&&ai.personalMessage(Kind.OBJECTIVE,null,known,0,now,now+59))objective=known;
        if(now-side.utilityAt<80&&utilityAt!=side.utilityAt){
            ai.personalMessage(Kind.UTILITY,null,side.utility,0,side.utilityAt,side.utilityAt+79);utilityAt=side.utilityAt;
        }
        Contact report=side.contact;
        if(round!=null){
            var i=reports.stream().filter(r->!r.observer().equals(bot.m_20148_()))
                .max(Comparator.comparingDouble(r->r.tick()-.55*bot.m_20182_().m_82554_(map.points.get(r.key()))
                    +(ai.watch!=null&&ai.watch.entrance().equals(r.zone())?24:0))).orElse(null);
            if(i!=null)report=new Contact(i.key(),i.tick(),i.observer());
        }
        if(report!=null&&now-report.tick()<60&&!report.observer().equals(bot.m_20148_())&&!report.equals(informed)){
            ai.personalMessage(Kind.INTEL,null,report.node(),0,report.tick(),report.tick()+59);informed=report;
        }
    }
    private void help(long now){
        var request=side.help;
        var sender=request==null?null:room.seats.get(request.observer());
        if(sender==null||!sender.m_6084_()||!sender.brain.enabled||now-request.tick()>=32){
            ai.mail.assistUntil=-1;return;
        }
        if(sender==bot||bot.m_20280_(sender)>256||request.equals(responding)||!ai.canHelp()
                ||job.role().equals("support")||others.stream().anyMatch(b->b.brain.helping(now)))return;
        if(ai.personalMessage(Kind.ASSIST,null,request.node(),0,request.tick(),request.tick()+32))responding=request;
    }
    private void budget(long now){
        window=side.buyUntil;
        var prices=ai.buyCosts();
        int money=bot.player.shop.getPlayerShopData(bot.player).getMoney();
        boolean full=money>=prices.full();
        String plan=full?"auto":money>=prices.minimum()?"limited":"save";
        sniper=prices.sniper()||full&&!prices.main()&&others.size()>=2&&others.stream()
            .noneMatch(b->b.brain.personal!=null&&b.brain.personal.sniper||b.brain.hasSniper());
        if(round!=null)ai.dust.sniper=sniper;
        int reserve=0;
        if(!full&&room.demo!=null&&round.number>1)
            reserve=Math.max(0,prices.nextFull()-room.demo.nextIncome(bot));
        if(sniper&&!prices.main()){
            if(money>=prices.big()||money>=prices.light()&&random.nextInt(3)==0)plan="sniper";
            else if(room.demo!=null&&prices.big()<=16000){
                reserve=Math.max(money-prices.minimum(),prices.big()-room.demo.nextIncome(bot));
                plan=reserve<money?"limited":"save";
            }
        }
        if(plan.equals("limited")&&money-reserve<prices.minimum())plan="save";
        if(plan.equals("save"))reserve=money;
        ai.personalMessage(Kind.BUDGET,null,plan,reserve,now,window);
    }
    private String other(String key){return key.equals("W")?"S":"W";}
    private String cover(String key){return key.equals("W")?"S":"E";}
    private String nearer(Vec3 p){return p.m_82557_(PersonalAI.point("W"))<p.m_82557_(PersonalAI.point("S"))?"W":"S";}
    private Job practice(long now){
        if(room.installed!=null){
            if(!ct)return guard("postplant",cover(room.installed));
            var bomb=PracticeBomb.current(room.epoch);
            var target=new Job("defuser",Goal.DEFUSE,room.installed);
            if(bomb!=null&&bomb.device!=null&&bomb.device.getDemolisher()==null&&!taken(Goal.DEFUSE)&&eligible(target))return target;
            return guard("retake-cover",cover(room.installed));
        }
        if(!ct){
            if(site==null)site=nearer(bot.m_20182_());
            if(ai.carry())return new Job("carrier",Goal.PLANT,site);
            var next=follow(site);
            return next!=null?next:guard("cover",cover(site));
        }
        if(home==null||home.equals("L1")){
            String near=nearer(bot.m_20182_());
            home=!occupied.contains(near)?near:!occupied.contains(other(near))?other(near):"L1";
        }
        if(home.equals("L1")&&side.contact!=null&&now-side.contact.tick()<60)
            return guard("support",nearer(PersonalAI.point(side.contact.node())));
        return guard(home.equals("L1")?"reserve":"anchor",home);
    }
    private Job follow(String key){
        if(room.lastCarrier==null&&room.dropNode!=null&&!taken(Goal.RECOVER)){
            var recover=new Job("recover",Goal.RECOVER,room.dropNode);
            if(eligible(recover))return recover;
        }
        if(room.lastCarrier!=null&&!room.lastCarrier.equals(bot.m_20148_())&&!taken(Goal.ESCORT)){
            var escort=new Job("escort",Goal.ESCORT,key);
            if(eligible(escort))return escort;
        }
        return null;
    }
    private Job post(String role,String zone){
        if(job!=null&&role.equals(job.role())&&zone.equals(area)&&eligible(job)){
            if(!role.equals("defend")&&!role.equals("push")||!reports.isEmpty())return job;
            if(bot.m_20182_().m_82557_(map.points.get(job.node()))>2.25)return job;
            if(changePost==0)changePost=room.now()+120+random.nextInt(65);
            if(room.now()<changePost)return job;
            occupied.add(job.node());changePost=0;
        }
        area=zone;
        return guard(role,map.pick(zone,random,occupied));
    }
    private Job defense(long now){
        if(home==null){
            var choices=new ArrayList<>(List.of("CT1","CT2","CT3","CT4","CT5"));
            for(var b:others)if(b.brain.personal!=null)choices.remove(b.brain.personal.home);
            if(choices.isEmpty())choices.addAll(List.of("CT1","CT2","CT3","CT4","CT5"));
            home=choices.get(random.nextInt(choices.size()));
            if(others.size()>=2&&random.nextDouble()<.16){
                var push=List.of("aGate","aShort","bUpper","mid");
                home=push.get(random.nextInt(push.size()));
            }
        }
        String zone=focus.support(intel,reports,now,ai.independentPost(reports));
        if(zone!=null){
            if(focus.urgent){
                String direction=lane(zone);
                if(focus.rotate)zone=direction.equals("A")?"aSite":"bSite";
                return post("support",zone);
            }
            if(!ai.busy()&&reports.stream().noneMatch(i->i.observer().equals(bot.m_20148_()))
                    &&canReinforce(zone))return post("support",zone);
        }
        return post(home.startsWith("CT")?"defend":"push",home);
    }
    private boolean supporting(){return active()&&job.role().equals("support");}
    private boolean canReinforce(String zone){
        if(supporting())return true;
        var report=reports.stream().filter(i->i.zone().equals(zone)).max(Comparator.comparingLong(Intel::tick)).orElse(null);
        if(report==null)return false;
        Vec3 at=map.points.get(report.key());
        double distance=map.distance(bot.m_20182_(),at);
        for(var peer:others){
            if(peer.brain.busy()||reports.stream().anyMatch(i->i.observer().equals(peer.m_20148_())))continue;
            var plan=peer.brain.personal;
            if(peer.brain.mail.order!=null&&(plan==null||!plan.active()))continue;
            if(plan!=null&&plan.supporting())return false;
            if(map.distance(peer.m_20182_(),at)<distance)return false;
        }
        return true;
    }
    boolean slowOpening(){
        return active()&&intent==DustLane.Intent.SLOW&&job.role().equals("advance");
    }
    private String via(){
        return route==null?null:route.stops.get(stop);
    }
    private void beginRoute(long now){
        rerouted=false;
        stop=0;stopBy=0;
        if(round==null){route=null;return;}
        if(ct)route=directDefuse()?null:rotation(now,null);
        else route=switch(job.role()){
            case "advance","carrier" -> opening;
            default -> null;
        };
    }
    private long available(long now){
        if(room.installed==null)return round.end-now-(ct?0:80);
        var bomb=PracticeBomb.current(room.epoch);
        if(bomb==null||bomb.device==null)return 0;
        return bomb.device.getFuse()-(job.goal()==Goal.DEFUSE?interactionTicks():20);
    }
    private DustLane rotation(long now,DustLane avoid){
        if(!Set.of("support","retake","defuser").contains(job.role()))return null;
        Vec3 here=bot.m_20182_(),goal=map.points.get(job.node());
        String from=map.zone(here),to=map.zones.get(job.node());
        boolean a=to.equals("aSite");
        if(!a&&!to.equals("bSite")||from.equals(to)||here.m_82557_(goal)<100)return null;
        if(a&&lane(from).equals("A")||!a&&from.equals("bUpper"))return null;
        long left=available(now);
        double direct=map.distance(here,goal);
        return DustLane.draw(a?DustLane.BACK_A:DustLane.BACK_B,random.nextDouble(),candidate->{
            if(candidate==avoid)return 0;
            String first=candidate.stops.get(0);
            if(a&&from.equals("ct")&&!first.equals("N024"))return 0;
            if(a&&Set.of("bLower","bUpper","mid","tMid").contains(from)&&first.equals("N024"))return 0;
            if(!a&&from.equals("bLower")&&candidate!=DustLane.LOWER)return 0;
            double length=candidate.distance(map,here,goal,0);
            if(length*4.5+6>=left)return 0;
            double weight=1;
            if(left<length*6+80)weight/=1+Math.max(0,length-direct)/10;
            for(var mate:others){
                var plan=mate.brain.personal;
                if(plan==null||!plan.active()||plan.route==null)continue;
                if(plan.route==candidate)weight*=.35;
                else if(plan.route.stops.get(0).equals(first))weight*=.65;
            }
            double danger=0;
            for(var key:candidate.stops){
                String zone=map.zones.get(key);
                if(!to.equals(zone))danger=Math.max(danger,intel.risk(zone,now));
            }
            return weight/(1+danger);
        });
    }
    boolean approaching(long now){
        if(route==null||!active())return false;
        if(directDefuse()){
            ai.dust.cancel();bot.actions.stopMove();route=null;
            return false;
        }
        Vec3 here=bot.m_20182_(),goal=map.points.get(job.node());
        if(stopBy==0){
            double distance=map.distance(here,map.points.get(via()));
            stopBy=now+100+(long)(distance*8);
        }
        if(now>=stopBy||available(now)<6+4.5*route.distance(map,here,goal,stop)){
            fallback(now);
            return route!=null;
        }
        var result=ai.dust.travel(map.points.get(via()),1.15,now,false);
        if(result==DustRoute.Result.FAILED){
            fallback(now);
            return route!=null;
        }
        if(result==DustRoute.Result.ARRIVED){
            stopBy=0;
            if(++stop==route.stops.size()){route=null;opening=null;}
        }
        return route!=null;
    }
    private void fallback(long now){
        ai.dust.cancel();
        bot.actions.stopMove();
        var prior=route;
        route=ct&&!rerouted&&stop==0?rotation(now,prior):null;
        if(!ct)opening=null;
        stop=0;stopBy=0;rerouted=true;
        BotMod.LOG.info("[bot-path] {} {} fallback={} next={}",bot.m_19879_(),now,prior,route);
    }
    private Vec3 center(String name){return map.reference.get(name);}
    private double cost(String name,long now){
        return map.distance(bot.m_20182_(),center(name))+intel.risk(name,now)*20;
    }
    private DustLane entrance(String destination,DustLane except,long now){
        var options=destination.equals("A")?DustLane.OPEN_A:DustLane.OPEN_B;
        return DustLane.draw(options,random.nextDouble(),candidate->{
            if(candidate==except)return 0;
            double risk=intel.risk(map.zones.get(candidate.stops.get(0)),now);
            long traffic=others.stream().filter(m->m.brain.personal!=null&&m.brain.personal.opening==candidate).count();
            return 1/(1+risk+traffic*.35);
        });
    }
    private void open(long now,PersonalPlan carrier){
        site=ai.independentSite(cost("A",now)+bias,cost("B",now));
        reviewSite=now+100;
        if(!Set.of("t","tBack").contains(map.zone(bot.m_20182_())))return;
        openingUntil=now+420+random.nextInt(181);
        if(ai.carry()||carrier==null||carrier.site==null){
            opening=entrance(site,null,now);
            return;
        }
        intent=DustLane.Intent.draw(random.nextInt(100));
        site=carrier.site;
        switch(intent){
            case GROUP -> opening=carrier.opening;
            case SPLIT -> opening=entrance(site,carrier.opening,now);
            case MIDDLE -> openingUntil=now+320+random.nextInt(161);
            case OTHER -> {site=site.equals("A")?"B":"A";opening=entrance(site,null,now);}
            case SLOW -> openingUntil=now+200+random.nextInt(121);
        }
    }
    private Job attack(long now){
        var holder=room.seats.get(room.lastCarrier);
        var carrier=holder==null?null:holder.brain.personal;
        if(site==null){
            if(!ai.carry()&&holder!=null&&holder.brain.enabled&&holder.brain.mail.order==null&&carrier==null)return null;
            open(now,carrier);
        }
        if(!ai.carry()){
            String destination=carrier!=null&&carrier.site!=null?carrier.site:site;
            var next=follow(map.plants.get(destination).get(0));
            if(next!=null){
                opening=null;intent=null;openingUntil=0;
                return next;
            }
        }
        boolean urgent=room.dropNode!=null||round.end-now<=700||reports.size()>=2||
            others.stream().anyMatch(m->m.actions.planting()>0);
        if(urgent||now>=openingUntil){
            if(intent==DustLane.Intent.MIDDLE||intent==DustLane.Intent.SLOW||intent==DustLane.Intent.OTHER&&urgent){
                opening=null;intent=null;
                if(carrier!=null&&carrier.site!=null)site=carrier.site;
                reviewSite=now;
            }
            if(now>=reviewSite&&round.end-now>360&&bot.m_20182_().m_82557_(center(site))>=225){
                double a=cost("A",now)+bias,b=cost("B",now);
                if(!ai.carry()&&carrier!=null&&carrier.site!=null){
                    double preference=urgent?60:16;
                    if(carrier.site.equals("A"))a-=preference;else b-=preference;
                }
                if(Math.abs(a-b)>18){
                    String chosen=ai.independentSite(a,b);
                    if(!chosen.equals(site)){site=chosen;plant=null;nearSite=false;evaluateAt=0;opening=null;}
                }
                reviewSite=now+100;
            }
        }
        if(round.end-now<=700&&ai.keepEquipment(round.end-now,80+travelTicks(center(site)),round.squad(bot.team()).alive.size(),intel.alive))
            return preserve();
        if(ai.carry()){
            String key=installation();
            if(key!=null)return new Job("carrier",Goal.PLANT,key);
            if(now>=reviewSite){site=site.equals("A")?"B":"A";reviewSite=now+100;nearSite=false;evaluateAt=0;opening=null;}
        }
        if(intent==DustLane.Intent.MIDDLE)return post("advance","mid");
        if(intent==DustLane.Intent.SLOW)return post("advance","tMid");
        return post("advance",site.equals("A")?"aSite":"bSite");
    }
    private Job installed(){
        var bomb=PracticeBomb.current(room.epoch);
        if(bomb==null||bomb.device==null||bomb.device.isDeleting())return null;
        var device=bomb.device;
        long left=device.getFuse();
        String zone=map.zones.get(room.installed);
        if(!ct){
            double health=bot.m_21223_();
            int margin=130+(int)Math.ceil(70*(1-health/bot.m_21233_()));
            if(job!=null&&job.goal()==Goal.WITHDRAW||left<=margin&&bomb.damage(bot)>=health*.65)return withdraw(bomb,"escape");
            return post("postplant",zone);
        }
        if(job==null&&!bot.m_20096_())return null;
        if(device.getDemolisher()!=null){
            lateSince=-1;
            int remaining=(int)Math.ceil(device.getTotalDemolitionProgress()*(1-device.getDemolitionProgress()));
            if(remaining>=left||job!=null&&job.role().equals("save"))return save(bomb);
            if(!zone.equals(map.zone(bot.m_20182_()))&&approachTime(bomb)>=remaining)return save(bomb);
            return post("retake",zone);
        }
        var task=new Job("defuser",Goal.DEFUSE,room.installed);
        int travel=approachTime(bomb),use=interactionTicks();
        boolean owner=active()&&job.equals(task);
        if(!owner||travel+use<left)lateSince=-1;
        if(owner&&eligible(task)&&left>use){
            if(travel+use<left)return task;
            if(lateSince<0)lateSince=room.now();
            if(travel+use<=left+10&&room.now()-lateSince<10)return task;
        }
        if(!eligible(task)||travel+use>=left){
            boolean canCover=travel+20<left&&others.stream().anyMatch(b->{
                var peer=b.brain.personal;
                return peer!=null&&(peer.active()||b.brain.mail.order==null||b.brain.mail.order.goal()==Goal.DEFUSE)
                    &&peer.eligible(task)&&peer.approachTime(bomb)+peer.interactionTicks()<left;
            });
            return canCover?post("retake",zone):save(bomb);
        }
        if(taken(Goal.DEFUSE))return post("retake",zone);
        return task;
    }
    boolean directDefuse(){
        return active()&&job.goal()==Goal.DEFUSE&&localPath&&!ai.dust.climbing()
            &&available(room.now())<approachTicks+80;
    }
    private int approachTime(PracticeBomb bomb){
        long now=room.now();
        if(now-estimateAt<5)return approachTicks;
        estimateAt=now;
        Vec3 here=bot.m_20182_(),goal=bomb.device.m_20182_();
        localPath=false;
        double direct=here.m_82554_(goal);
        if(direct<=1.4)return approachTicks=0;
        if(direct<=28){
            var path=bot.m_21573_().m_26524_(goal.f_82479_,goal.f_82480_,goal.f_82481_,0);
            if(path!=null&&path.m_77403_()&&bot.within(path)){
                Vec3 point=here;
                double distance=0;
                for(int i=path.m_77399_();i<path.m_77398_();i++){
                    Vec3 next=path.m_77382_(bot,i);
                    distance+=point.m_82554_(next);
                    point=next;
                }
                if(point.m_82557_(goal)<4){
                    localPath=true;
                    return approachTicks=(int)Math.ceil((distance+point.m_82554_(goal)-1)*4.5)+6;
                }
            }
        }
        return approachTicks=travelTicks(goal);
    }
    private boolean valid(Vec3 p){
        var body=bot.m_20191_().m_82383_(p.m_82546_(bot.m_20182_()));
        return bot.player.room.map().getBombAreaData().stream().anyMatch(a->a.isInArea(p))
            &&room.level.m_45756_(bot,body)&&!room.level.m_45756_(bot,body.m_82383_(new Vec3(0,-.1,0)));
    }
    private String installation(){
        Vec3 here=bot.m_20182_(),reference=center(site);
        boolean close=here.m_82557_(reference)<20*20;
        if(plant!=null&&(nearSite||!close||bot.actions.planting()>0))return plant;
        if(room.now()<evaluateAt)return plant;
        nearSite=close;
        List<Vec3> danger=ai.dust.threats;
        var candidates=new TreeMap<Double,String>();
        for(String key:map.plants.get(site)){
            if(rejected.contains(key))continue;
            Vec3 p=map.points.get(key);
            double score=p.m_82554_(here)+random.nextDouble()*3+Math.abs(p.f_82480_-reference.f_82480_)*9;
            if(!close)score+=p.m_82554_(reference);
            if(close)for(Vec3 origin:danger){
                var hit=room.level.m_45547_(new ClipContext(origin.m_82520_(0,1.4,0),p.m_82520_(0,1.2,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bot));
                if(hit.m_6662_()==HitResult.Type.MISS)score+=12;
            }
            candidates.put(score,key);
        }
        int attempts=0;
        for(String key:candidates.values()){
            Vec3 p=map.points.get(key);
            if(!valid(p))continue;
            if(close&&bot.m_20182_().m_82557_(reference)>36&&p.m_82557_(reference)>25)continue;
            if(close&&here.m_82557_(p)>.81){
                if(++attempts>8)break;
                var path=bot.m_21573_().m_26524_(p.f_82479_,p.f_82480_,p.f_82481_,0);
                if(path==null||!path.m_77403_()||!bot.within(path)){rejected.add(key);continue;}
            }
            return plant=key;
        }
        evaluateAt=room.now()+20;
        return plant=null;
    }
    private int interactionTicks(){
        return bot.player.m_150109_().m_18947_(BOItemRegister.BOMB_DISPOSAL_KIT.get())>0?100:200;
    }
    private int travelTicks(Vec3 goal){
        Vec3 here=bot.m_20182_();
        double d=here.m_82554_(goal);
        if(d<=1.4)return 0;
        if(d>6||Math.abs(here.f_82480_-goal.f_82480_)>1.5)d=map.distance(here,goal);
        return (int)Math.ceil((d-1)*4.5)+6;
    }
    private float exposure(Vec3 p,Vec3 origin){
        int visible=0;
        for(double h:new double[]{.15,.9,1.65})
            if(DustWatch.clear(bot,p.m_82520_(0,h,0),origin))visible++;
        return visible/3f;
    }
    boolean safeStep(Vec3 to){
        var bomb=PracticeBomb.current(room.epoch);
        return bomb!=null&&bomb.device!=null&&bomb.device.getFuse()>40&&safeSpot(bomb,to);
    }
    private boolean safeSpot(PracticeBomb bomb,Vec3 p){
        Vec3 origin=bomb.device.m_20182_();
        return p.m_82557_(origin)>=144&&bomb.damage(p,exposure(p,origin))<bot.m_21223_()*.65;
    }
    private Job save(PracticeBomb bomb){
        Vec3 here=bot.m_20182_(),origin=bomb.device.m_20182_();
        if(here.m_82557_(origin)<144||bomb.damage(bot)>=bot.m_21223_()*.65)
            return withdraw(bomb,"save");
        if(job!=null&&job.role().equals("save")&&job.goal()==Goal.GUARD&&eligible(job)
            &&(here.m_82557_(map.points.get(job.node()))<=1||safeSpot(bomb,map.points.get(job.node()))))return job;
        Job best=guard("save",map.cell(here));
        double score=Double.NEGATIVE_INFINITY;
        double start=random.nextDouble()*Math.PI*2;
        for(int i=0;i<32;i++){
            double angle=start+i*2.4,radius=3+i%6;
            String key=map.cell(here.m_82520_(Math.cos(angle)*radius,0,Math.sin(angle)*radius));
            Vec3 p=map.points.get(key);
            double distance=p.m_82554_(here);
            if(distance<2||distance>9||distance*5+8>=bomb.device.getFuse()||Math.abs(p.f_82480_-here.f_82480_)>1.5
                ||map.excluded.contains(p)||occupied.contains(key)||!eligible(guard("save",key))
                ||p.m_82554_(origin)<here.m_82554_(origin)-1||!safeSpot(bomb,p))continue;
            double spacing=6;
            for(var mate:others){
                spacing=Math.min(spacing,p.m_82554_(mate.m_20182_()));
                var order=mate.brain.mail.order;
                if(order!=null&&map.points.containsKey(order.node()))
                    spacing=Math.min(spacing,p.m_82554_(map.points.get(order.node())));
            }
            if(spacing<3)continue;
            Vec3 body=p.m_82520_(0,1,0);
            double cover=0;
            for(int side=0;side<4;side++){
                double a=side*Math.PI/2;
                if(!DustWatch.clear(bot,body,body.m_82520_(Math.cos(a)*1.75,0,Math.sin(a)*1.75)))cover++;
            }
            double value=Math.min(2,cover)*4+spacing-distance*.5+random.nextDouble();
            if(value<=score)continue;
            var path=bot.m_21573_().m_26524_(p.f_82479_,p.f_82480_,p.f_82481_,0);
            if(path==null||!path.m_77403_()||!bot.within(path)||path.m_77398_()>distance+4
                ||path.m_77398_()*5+5>=bomb.device.getFuse())continue;
            score=value;best=guard("save",key);
        }
        return best;
    }
    private DustWatch.Station saveWatch(Job next){
        Vec3 p=map.points.get(next.node()),eye=p.m_82520_(0,1.62,0);
        Vec3 goal=map.points.get(room.installed);
        var visible=new ArrayList<String>();
        for(String key:map.labels){
            Vec3 target=map.points.get(key);
            double d=p.m_82557_(target);
            if(d>9&&d<625&&DustWatch.clear(bot,eye,target.m_82520_(0,1.62,0)))visible.add(key);
        }
        if(visible.isEmpty())return null;
        var look=Collections.min(visible,Comparator.comparingDouble(k->map.points.get(k).m_82557_(goal)));
        visible.remove(look);
        return new DustWatch.Station(next,map.zones.get(look),look,exposure(p,goal)==0,List.copyOf(visible));
    }
    private Job withdraw(PracticeBomb bomb,String role){
        Vec3 here=bot.m_20182_(),origin=bomb.device.m_20182_();
        if(job!=null&&job.goal()==Goal.WITHDRAW&&eligible(job)){
            var destination=map.points.get(job.node());
            if(here.m_82557_(destination)>1||bomb.damage(bot)<bot.m_21223_()){
                return job;
            }
            failed.put(job,room.now()+100);
        }
        double hp=bot.m_21223_(),left=bomb.device.getFuse();
        String key=map.cell(here);
        double best=Double.POSITIVE_INFINITY;
        if(bomb.damage(bot)>=hp*.65||here.m_82554_(origin)<12){
            int nearest=map.nearest(here);
            for(int i=0;i<map.nodes.size();i++){
                Vec3 p=map.nodes.get(i);
                double distance=p.m_82554_(origin);
                if(i==nearest||distance<=here.m_82554_(origin)+1||here.m_82554_(p)>48)continue;
                String node=map.labels.get(i);
                if(!eligible(new Job(role,Goal.WITHDRAW,node)))continue;
                double path=map.distance(here,p);
                if(path>55)continue;
                Vec3 approach=p.m_82549_(here.m_82546_(p).m_82541_());
                float damage=Math.max(bomb.damage(p,exposure(p,origin)),bomb.damage(approach,exposure(approach,origin)));
                double cost=Math.max(0,damage-hp*.6)*3+Math.max(0,path*5-left+8)
                    +path*.65+Math.max(0,21-distance)+(occupied.contains(node)?4:0);
                if(cost>=best)continue;
                if(damage<hp){
                    var route=bot.m_21573_().m_26524_(p.f_82479_,p.f_82480_,p.f_82481_,0);
                    if(route==null||!route.m_77403_()||!bot.within(route))cost+=50;
                    else cost+=Math.max(0,route.m_77398_()*5-left+8);
                }
                if(cost<best){best=cost;key=node;}
            }
        }
        return new Job(role,Goal.WITHDRAW,key);
    }
    private Job preserve(){
        if(job!=null&&job.role().equals("save")&&eligible(job))return job;
        Vec3 here=bot.m_20182_(),goal=center(site);
        int best=map.nearest(here);double cost=Double.POSITIVE_INFINITY;
        for(int i=0;i<map.nodes.size();i++){
            var p=map.nodes.get(i);double d=here.m_82554_(p);
            if(d>28||Math.abs(here.f_82480_-p.f_82480_)>4||!eligible(guard("save",map.labels.get(i))))continue;
            double score=d*.35+intel.risk(map.zones.get(map.labels.get(i)),room.now())*10
                +Math.max(0,22-p.m_82554_(goal))+(occupied.contains(map.labels.get(i))?5:0);
            if(score<cost){cost=score;best=i;}
        }
        return guard("save",map.labels.get(best));
    }
}
