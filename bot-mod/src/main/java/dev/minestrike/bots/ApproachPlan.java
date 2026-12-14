package dev.minestrike.bots;

import java.util.Set;
import net.minecraft.world.phys.Vec3;
import static dev.minestrike.bots.DustStrategy.lane;
import static dev.minestrike.bots.PersonalOrders.Goal;

final class ApproachPlan {
    private final PersonalPlan p;
    DustLane route;
    private String destination;
    private int stop;
    private long stopBy;
    private boolean rerouted;
    private String gate;
    private long progressAt,estimateAt,waitingSince=-1;
    private double best;
    private boolean ready,blocked,departed;
    private long eta,latest;
    private Vec3 look;
    private long nextLook,adjustUntil;
    private double legDistance(Vec3 from,Vec3 to){
        double line=from.m_82554_(to);
        if(line<6&&Math.abs(from.f_82480_-to.f_82480_)<1.5)return line;
        return p.map.distance(from,to);
    }
    ApproachPlan(PersonalPlan p){this.p=p;}

    String via(){
        return route==null?null:route.stops.get(stop);
    }
    void beginRoute(long now){
        if(p.round==null){route=null;return;}
        String zone=p.map.zones.get(p.job.node());
        boolean rotation=p.ct&&rotating();
        boolean attack=!p.ct&&Set.of("advance","carrier").contains(p.job.role());
        if(zone.equals(destination)&&(rotation&&(route!=null||gate!=null||departed)||attack&&route!=null&&route==p.attack.opening))return;
        gate=null;ready=blocked=departed=false;waitingSince=-1;
        destination=zone;
        rerouted=false;stop=0;stopBy=0;
        p.round.regroup.leave(p.bot.m_20148_());
        route=null;
        if(rotation&&!p.objective.directDefuse()){
            if(p.room.installed!=null)route=nearbyGate(zone);
            if(route!=null)stop=route.stops.indexOf(route.rally);
            else route=rotation(now,null);
        }else if(attack)route=p.attack.opening;
        if(rotation&&p.room.installed!=null)register(now);
        if(attack&&route!=null){
            var here=p.bot.m_20182_();
            int first=0;
            double best=Double.MAX_VALUE;
            for(int i=0;i<route.stops.size();i++){
                double d=p.map.distance(here,p.map.points.get(route.stops.get(i)));
                if(d<best){first=i;best=d;}
            }
            if(!Set.of("t","tBack").contains(p.map.zone(here)))stop=first;
        }
    }
    private DustLane nearbyGate(String zone){
        if(!zone.equals("aSite")&&!zone.equals("bSite"))return null;
        var here=p.bot.m_20182_();
        DustLane best=null;
        double closest=16;
        for(var option:zone.equals("aSite")?DustLane.BACK_A:DustLane.BACK_B){
            double d=here.m_82557_(p.map.points.get(option.rally));
            if(d>=closest||d>1.15*1.15&&zone.equals(p.map.zone(here)))continue;
            best=option;closest=d;
        }
        return best;
    }
    private boolean rotating(){return Set.of("support","retake","defuser").contains(p.job.role());}
    boolean waiting(long now){return p.round!=null&&p.round.regroup.waiting(p.bot.m_20148_(),now);}
    boolean coordinating(long now){
        return gate!=null&&!departed&&(ready||p.round.regroup.released(now));
    }
    String status(){
        if(gate==null)return "";
        return " gate="+gate+" eta="+eta+" latest="+latest+" blocked="+blocked+
            (departed?" release="+p.round.regroup.reason():waiting(p.room.now())?" waiting=entry":"");
    }
    private void register(long now){
        Vec3 here=p.bot.m_20182_();
        String zone=p.map.zone(here);
        if(destination.equals(zone)){
            route=null;departed=true;
            p.round.regroup.releaseNow(now,"inside");return;
        }
        if(route!=null&&stop>route.stops.indexOf(route.rally)){
            departed=true;p.round.regroup.releaseNow(now,"past-entry");return;
        }
        if(route!=null)gate=route.rally;
        else if(destination.equals("aSite")){
            if(zone.equals("aShort"))gate=here.f_82479_>86?"N032":"N034";
            else if(zone.equals("aLong")||zone.equals("aGate"))gate="N027";
            else gate=closest(here,"N027","N230","N114","N034");
        }else gate=zone.equals("bUpper")?"N270":closest(here,"N019","N105","N270");
        progressAt=now;best=Double.MAX_VALUE;estimateAt=nextLook=adjustUntil=0;look=null;
        ready=blocked=false;waitingSince=-1;
    }
    private String closest(Vec3 here,String... gates){
        double min=Double.MAX_VALUE;
        String chosen=null;
        for(String key:gates){
            double d=p.map.distance(here,p.map.points.get(key));
            if(d<min){min=d;chosen=key;}
        }
        return chosen;
    }
    private void trace(long now,String event){
        BotMod.LOG.info("[bot-rally] {} {} {} route={} gate={} pos={} eta={} latest={} wait={}",p.bot.m_19879_(),now,
            event,route==null?"direct":route,gate,p.bot.m_20182_(),eta,latest,waitingSince<0?0:now-waitingSince);
    }
    void update(long now){
        if(!p.ct||p.round==null||p.room.installed==null||p.room.finished||!p.active()||!rotating()||departed)return;
        var sync=p.round.regroup;
        var bomb=PracticeBomb.current(p.room.epoch);
        if(bomb==null||bomb.device==null)return;
        var here=p.bot.m_20182_();
        if(gate==null)register(now);
        if(departed)return;
        boolean direct=p.objective.directDefuse();
        if(bomb.device.getDemolisher()!=null)sync.releaseNow(now,"interaction");
        else if(p.ai.contact>=0||now-p.ai.hurtAt<8)sync.releaseNow(now,"contact");
        else if(direct)sync.releaseNow(now,"urgent");
        else if(destination.equals(p.map.zone(here)))sync.releaseNow(now,"inside");
        Vec3 entry=p.map.points.get(gate);
        boolean at=(route==null||gate.equals(via()))&&here.m_82557_(entry)<=(ready?2.25:1.15*1.15);
        boolean changed=ready!=at;
        if(estimateAt==0||!sync.released(now)&&(now>=estimateAt||changed)){
            boolean initial=estimateAt==0;
            estimateAt=now+4;
            double remaining=0;
            Vec3 from=here;
            int index=route==null?0:route.stops.indexOf(gate);
            for(int i=stop;i<index;i++){
                Vec3 point=p.map.points.get(route.stops.get(i));
                remaining+=legDistance(from,point);from=point;
            }
            remaining+=legDistance(from,entry);
            if(remaining<best-1||at){best=remaining;progressAt=now;}
            boolean stalled=now-progressAt>=80;
            Vec3 goal=bomb.device.m_20182_();
            double after=route==null?p.map.distance(entry,goal):route.distance(p.map,entry,goal,index+1);
            long projected=now+(long)Math.ceil(remaining*4);
            if(at)eta=now;
            else if(initial||changed||stalled)eta=projected;
            else eta=Math.max(now+1,Math.min(projected,eta+(now-progressAt>24?4:0)));
            latest=now+available(now)-(long)Math.ceil(after*4.5)-36;
            if(initial)trace(now,"join");
            if(stalled!=blocked)trace(now,stalled?"blocked":"moving");
            blocked=stalled;
            if(changed){
                if(at)waitingSince=now;
                trace(now,at?"arrive":"displaced");
                if(!at)waitingSince=-1;
            }
            ready=at;
            sync.report(p.bot.m_20148_(),new RetakeSync.Arrival(gate,now,eta,latest,ready,blocked,p.job.goal()==Goal.DEFUSE));
        }
        if(sync.released(now)){
            trace(now,"go-"+sync.reason());
            departed=true;p.ai.dirty=true;stopBy=0;
            if(direct||destination.equals(p.map.zone(here)))route=null;
            else if(route!=null&&at&&++stop==route.stops.size())route=null;
        }else if(ready){
            if(now>=adjustUntil){
                p.bot.actions.stopMove();p.ai.dust.cancel();stopBy=0;
                if(now-waitingSince==24&&here.m_82557_(entry)>.72&&p.bot.m_20096_()
                        &&p.ai.dust.allies.stream().noneMatch(a->a.m_82557_(entry)<2.25)
                        &&p.bot.actions.nearby(entry,1.5))adjustUntil=now+5;
            }
        }
    }
    void watchEntry(long now){
        var target=p.map.points.get(p.room.installed);
        if(now>=nextLook){
            nextLook=now+18+p.random.nextInt(24);
            look=target.m_82520_(p.random.nextDouble()*10-5,1.4,p.random.nextDouble()*10-5);
        }
        p.bot.actions.turn(look,16);
    }
    long available(long now){
        if(p.room.installed==null)return p.round.end-now-(p.ct?0:80);
        var bomb=PracticeBomb.current(p.room.epoch);
        if(bomb==null||bomb.device==null)return 0;
        return bomb.device.getFuse()-(p.job.goal()==Goal.DEFUSE?p.objective.interactionTicks():20);
    }
    private DustLane rotation(long now,DustLane avoid){
        if(!rotating())return null;
        Vec3 here=p.bot.m_20182_(),goal=p.map.points.get(p.job.node());
        String from=p.map.zone(here),to=p.map.zones.get(p.job.node());
        boolean a=to.equals("aSite");
        if(!a&&!to.equals("bSite")||from.equals(to)||here.m_82557_(goal)<100)return null;
        if(a&&lane(from).equals("A")||!a&&from.equals("bUpper"))return null;
        long left=available(now);
        double direct=p.map.distance(here,goal);
        return DustLane.draw(a?DustLane.BACK_A:DustLane.BACK_B,p.random.nextDouble(),candidate->{
            if(candidate==avoid)return 0;
            String first=candidate.stops.get(0);
            if(a&&from.equals("ct")&&!first.equals("N024"))return 0;
            if(a&&Set.of("bLower","bUpper","mid","tMid").contains(from)&&first.equals("N024"))return 0;
            if(!a&&from.equals("bLower")&&candidate!=DustLane.LOWER)return 0;
            double length=candidate.distance(p.map,here,goal,0);
            if(length*4.5+6>=left)return 0;
            double weight=1;
            if(left<length*6+80)weight/=1+Math.max(0,length-direct)/10;
            for(var mate:p.others){
                var plan=mate.brain.personal;
                if(plan==null||!plan.active()||plan.travel.route==null)continue;
                if(plan.travel.route==candidate)weight*=.35;
                else if(plan.travel.route.stops.get(0).equals(first))weight*=.65;
            }
            double danger=0;
            for(var key:candidate.stops){
                String zone=p.map.zones.get(key);
                if(!to.equals(zone))danger=Math.max(danger,p.intel.risk(zone,now));
            }
            return weight/(1+danger);
        });
    }
    boolean approaching(long now){
        if(!p.active())return false;
        if(gate!=null&&!departed){
            if(ready)return true;
            if(route==null){
                if(p.ai.dust.travel(p.map.points.get(gate),1.15,now,false)==DustRoute.Result.FAILED){
                    trace(now,"direct-failed");
                    blocked=true;
                    p.round.regroup.report(p.bot.m_20148_(),new RetakeSync.Arrival(gate,now,eta,latest,false,true,p.job.goal()==Goal.DEFUSE));
                    departed=true;
                    if(p.job.goal()==Goal.DEFUSE)p.round.regroup.releaseNow(now,"direct-defuse");
                    return false;
                }
                return true;
            }
        }
        if(route==null)return false;
        if(p.job.goal()==Goal.PLANT&&p.room.official&&destination.equals(p.map.zone(p.bot.m_20182_()))
                &&p.bot.player.room.map().checkPlayerIsInBombArea(p.bot.player)){
            route=p.attack.opening=null;
            p.ai.dust.cancel();p.bot.actions.stopMove();
            return false;
        }
        if(p.objective.directDefuse()){
            p.round.regroup.leave(p.bot.m_20148_());p.ai.dust.cancel();p.bot.actions.stopMove();route=null;
            return false;
        }
        Vec3 here=p.bot.m_20182_(),goal=p.map.points.get(p.job.node());
        if(stopBy==0){
            double distance=p.map.distance(here,p.map.points.get(via()));
            stopBy=now+100+(long)(distance*8);
        }
        if(now>=stopBy||available(now)<6+4.5*route.distance(p.map,here,goal,stop)){
            fallback(now);
            return route!=null||gate!=null&&!departed;
        }
        var result=p.ai.dust.travel(p.map.points.get(via()),1.15,now,false);
        if(result==DustRoute.Result.FAILED){
            fallback(now);
            return route!=null||gate!=null&&!departed;
        }
        if(result==DustRoute.Result.ARRIVED){
            if(!departed&&gate!=null&&gate.equals(via()))return true;
            stopBy=0;
            if(++stop==route.stops.size()){route=null;p.attack.opening=null;}
        }
        return route!=null;
    }
    private void fallback(long now){
        p.ai.dust.cancel();
        p.bot.actions.stopMove();
        p.round.regroup.leave(p.bot.m_20148_());
        var prior=route;
        route=p.ct&&!rerouted&&stop==0?rotation(now,prior):null;
        if(!p.ct)p.attack.opening=null;
        stop=0;stopBy=0;rerouted=true;
        if(p.ct&&!departed&&p.room.installed!=null){
            register(now);
            update(now);
        }
        BotMod.LOG.info("[bot-path] {} {} fallback={} next={}",p.bot.m_19879_(),now,prior,route);
    }
}
