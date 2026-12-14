package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.*;
import static dev.minestrike.bots.DustStrategy.*;
import static dev.minestrike.bots.TeamDispatch.*;
import static dev.minestrike.bots.PersonalOrders.*;

final class PersonalPlan {
    record Job(String role,Goal goal,String node){}
    final Room room;
    final TestBot bot;
    final boolean ct;
    final Map<Job,Long> failed=new HashMap<>();
    final PersonalAI ai;
    final Side side;
    final DustRound round;
    final DustMap map;
    final DustStrategy intel;
    final DustWatch watch;
    final Random random=new Random();
    final Set<String> occupied=new HashSet<>();
    List<TestBot> others=List.of();
    List<Intel> reports=List.of();
    Job job;
    long version=-1,nextThink,changePost;
    String home,area,site;
    final DefensePlan defense=new DefensePlan(this);
    final AttackPlan attack;
    final PersonalSignals signals=new PersonalSignals(this);
    final PersonalEconomy economy=new PersonalEconomy(this);
    final ApproachPlan travel=new ApproachPlan(this);
    final UtilityPlan utility=new UtilityPlan(this);
    final SurvivalPlan survival=new SurvivalPlan(this);
    final ObjectivePlan objective=new ObjectivePlan(this);

    PersonalPlan(Room room,TestBot bot){
        this.room=room;this.bot=bot;ai=bot.brain;
        ct=bot.team().equals("ct");side=room.side(bot.team());
        round=room.dust;
        attack=new AttackPlan(this);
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
        return job.role()+" "+job.node()+" v"+version+zone+facing+(travel.route==null?"":" via="+map.zones.get(travel.via())+" route="+travel.route)+(!job.role().equals("advance")||attack.intent==null?"":" intent="+attack.intent)+defense.status()+(site==null?"":" site="+site)
            +travel.status()+" autonomous";
    }
    boolean active(){return job!=null&&ai.mail.order!=null&&ai.mail.version==version;}
    static Job guard(String role,String node){return new Job(role,Goal.GUARD,node);}
    boolean eligible(Job next){return failed.getOrDefault(next,-1L)<=room.now();}
    void failed(){
        if(!active())return;
        failed.put(job,room.now()+120);
        if(job.goal()==Goal.PLANT){
            objective.reject(job.node());
            if(map==null)site=other(site);
        }
        nextThink=0;
    }
    boolean taken(Goal goal){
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
        signals.updates(now);
        if(ai.mail.order!=null&&!active()){
            if(round!=null)round.regroup.leave(bot.m_20148_());
            ai.watch=null;return;
        }
        if(!room.finished&&economy.window!=side.buyUntil&&now<=side.buyUntil)economy.budget(now);
        if(bot.actions.planting()>0||bot.actions.defusing())return;
        Job next;
        if(room.finished)next=job!=null&&job.role().equals("hold")?job:guard("hold",room.location(bot.m_20182_()));
        else if(round==null)next=practice(now);
        else if(room.installed!=null)next=objective.installed();
        else if(ct)next=defense.choose(now);
        else next=attack.choose(now);
        if(next==null)return;
        if(!eligible(next))next=guard("await",room.location(bot.m_20182_()));
        if(round!=null&&ct&&next.role().equals("save")&&next.goal()==Goal.GUARD){
            if(!next.equals(job)||ai.watch==null)ai.watch=survival.saveWatch(next);
        }else if(round!=null&&next.goal()==Goal.GUARD&&!Set.of("hold","save","await").contains(next.role())){
            ai.watch=watch.review(this,next,others);
            if(ai.watch==null)ai.watch=watch.choose(room,this,next,area,intel);
            if(ai.watch!=null)next=ai.watch.job();
        }else ai.watch=null;
        if(!next.equals(job)||!active()){
            long deadline=round==null||room.finished?Long.MAX_VALUE:round.end;
            Pace pace=Pace.NORMAL;
            if(round!=null&&(Set.of("push","support","retake","defuser","recover").contains(next.role())||deadline-now<360))pace=Pace.RUSH;
            else if(round!=null&&(next.role().equals("advance")&&attack.intent==AttackIntent.SLOW||intel.risk(map.zones.get(next.node()),now)>.45))pace=Pace.QUIET;
            var order=new Order(ai.mail.version+1,next.goal(),next.node(),pace,deadline);
            if(ai.personalMessage(Kind.ASSIGN,order,"",0,now,now+5)){
                job=next;version=order.version();changePost=0;
                travel.beginRoute(now);
                BotMod.LOG.info("[bot-personal] {} {} {} {} v{} {} via={} route={} intent={}",room.epoch,now,bot.team(),bot.m_19879_(),version,job,travel.via(),travel.route,attack.intent);
            }
        }
        if(round!=null&&!room.finished&&active()){
            if(job.role().equals("postplant")||ct&&job.role().equals("save")&&job.goal()==Goal.GUARD
                    ||ct&&job.role().equals("defend")&&!defense.alert(now))ai.shift(now);
            if(room.installed==null)signals.help(now);
        }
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
    Job follow(String key){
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
    Job post(String role,String zone){
        if(job!=null&&role.equals(job.role())&&zone.equals(area)&&eligible(job))return job;
        area=zone;
        return guard(role,map.pick(zone,random,occupied));
    }
    boolean slowOpening(){
        return active()&&attack.intent==AttackIntent.SLOW&&job.role().equals("advance");
    }
    Vec3 center(String name){return map.reference.get(name);}
    int travelTicks(Vec3 goal){
        Vec3 here=bot.m_20182_();
        double d=here.m_82554_(goal);
        if(d<=1.4)return 0;
        if(d>6||Math.abs(here.f_82480_-goal.f_82480_)>1.5)d=map.distance(here,goal);
        return (int)Math.ceil((d-1)*4.5)+6;
    }
}
