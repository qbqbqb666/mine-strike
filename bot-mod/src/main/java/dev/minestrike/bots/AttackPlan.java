package dev.minestrike.bots;

import java.util.*;
import static dev.minestrike.bots.PersonalPlan.*;
import static dev.minestrike.bots.PersonalOrders.*;

final class AttackPlan {
    private final PersonalPlan p;
    private final double bias;
    private long until,review;
    private boolean carried;
    private UUID leader;
    private DustLane selected;
    DustLane opening;
    AttackIntent intent;

    AttackPlan(PersonalPlan p){
        this.p=p;
        bias=p.random.nextDouble()*24-12;
    }
    private double cost(String site,long now){
        return p.map.distance(p.bot.m_20182_(),p.center(site))+p.intel.risk(site,now)*20;
    }
    private DustLane entrance(String site,DustLane except,long now){
        var options=site.equals("A")?DustLane.OPEN_A:DustLane.OPEN_B;
        return DustLane.draw(options,p.random.nextDouble(),candidate->{
            if(candidate==except)return 0;
            double risk=p.intel.risk(p.map.zones.get(candidate.stops.get(0)),now);
            long traffic=p.others.stream().filter(m->m.brain.personal!=null&&m.brain.personal.attack.opening==candidate).count();
            return 1/(1+risk+traffic*.35);
        });
    }
    private boolean spawn(){return Set.of("t","tBack").contains(p.map.zone(p.bot.m_20182_()));}
    private static String other(String site){return site.equals("A")?"B":"A";}
    private void destination(String next,DustLane lane){
        p.site=next;p.objective.retarget();
        selected=opening=lane;
    }
    private void followLeader(PersonalPlan carrier,long now){
        String target=intent==AttackIntent.OTHER?other(carrier.site):carrier.site;
        DustLane shared=carrier.attack.selected;
        DustLane lane=switch(intent){
            case GROUP -> shared;
            case SPLIT -> entrance(target,shared,now);
            case OTHER -> entrance(target,null,now);
            default -> null;
        };
        destination(target,lane);
    }
    private void begin(long now,PersonalPlan carrier,boolean carrying){
        carried=carrying;
        leader=p.room.lastCarrier;
        review=now+100;
        String target=p.ai.independentSite(cost("A",now)+bias,cost("B",now));
        boolean initial=spawn();
        until=initial?now+420+p.random.nextInt(181):now;
        if(carrying||carrier==null||carrier.site==null||!initial){
            if(carrying)intent=null;
            destination(target,initial?entrance(target,null,now):null);
            return;
        }
        if(intent==null)intent=AttackIntent.draw(p.random.nextInt(100));
        if(intent==AttackIntent.MIDDLE)until=now+320+p.random.nextInt(161);
        if(intent==AttackIntent.SLOW)until=now+200+p.random.nextInt(121);
        followLeader(carrier,now);
    }
    private int pressure(String site){
        return (int)p.reports.stream().filter(i->i.entity()>=0&&DustStrategy.lane(i.zone()).equals(site)).count();
    }
    private void reconsider(long now){
        if(now<review)return;
        review=now+40;
        String from=p.site,to=other(from);
        int seen=pressure(from),other=pressure(to);
        boolean committed=p.bot.actions.planting()>0||p.bot.m_20182_().m_82557_(p.center(from))<64;
        if(!AttackIntent.rotate(seen,other,cost(from,now),cost(to,now),p.round.end-now,p.travelTicks(p.center(to)),committed))return;
        destination(to,entrance(to,null,now));
        review=now+200;
        BotMod.LOG.info("[bot-turn] {} {} {} -> {} reports={}/{} via={}",p.room.epoch,now,from,to,seen,other,opening);
    }
    private boolean nearest(Job recovery){
        if(p.active()&&p.job.goal()==Goal.RECOVER)return true;
        var point=p.map.points.get(recovery.node());
        double distance=p.map.distance(p.bot.m_20182_(),point);
        for(var mate:p.others){
            var plan=mate.brain.personal;
            if(plan!=null&&(!plan.eligible(recovery)||mate.brain.mail.order!=null&&!plan.active()))continue;
            double other=p.map.distance(mate.m_20182_(),point);
            if(other<distance||other==distance&&mate.m_19879_()<p.bot.m_19879_())return false;
        }
        return true;
    }
    Job choose(long now){
        var holder=p.room.seats.get(p.room.lastCarrier);
        var carrier=holder==null?null:holder.brain.personal;
        boolean carrying=p.ai.carry();
        if(!carrying&&p.room.lastCarrier==null&&p.room.dropNode!=null){
            opening=null;
            var recovery=p.follow(p.room.dropNode);
            if(!p.room.official){
                if(recovery!=null)return recovery;
            }else{
                if(recovery!=null&&nearest(recovery))return recovery;
                return p.post("recover-cover",p.map.zones.get(p.room.dropNode));
            }
        }
        if(p.site==null||carrying!=carried){
            if(!carrying&&holder!=null&&holder.brain.enabled&&holder.brain.mail.order==null&&(carrier==null||carrier.site==null))return null;
            begin(now,carrier,carrying);
        }
        if(carrying)reconsider(now);
        else{
            String target=carrier!=null&&carrier.site!=null?carrier.site:p.site;
            var next=p.follow(p.map.plants.get(target).get(0));
            if(next!=null){p.site=target;opening=null;return next;}
            boolean urgent=p.room.dropNode!=null||p.round.end-now<=700||p.others.stream().anyMatch(m->m.actions.planting()>0);
            if(carrier!=null&&carrier.site!=null&&intent!=null){
                boolean changed=!Objects.equals(leader,p.room.lastCarrier);
                if((intent==AttackIntent.GROUP||intent==AttackIntent.SPLIT)&&(changed||!target.equals(p.site)))followLeader(carrier,now);
                leader=p.room.lastCarrier;
            }
            if((urgent||now>=until)&&(intent==AttackIntent.SLOW||intent==AttackIntent.MIDDLE||intent==AttackIntent.OTHER&&urgent)){
                intent=null;destination(target,null);
            }
        }
        if(p.round.end-now<=700&&p.ai.keepEquipment(p.round.end-now,80+p.travelTicks(p.center(p.site)),p.round.squad(p.bot.team()).alive.size(),p.intel.alive))
            return p.survival.preserve();
        if(carrying){
            String key=p.objective.installation();
            if(key!=null)return new Job("carrier",Goal.PLANT,key);
            if(p.objective.exhausted()){
                String to=other(p.site);
                destination(to,entrance(to,null,now));review=now+200;
            }
        }
        if(intent==AttackIntent.MIDDLE)return p.post("advance","mid");
        if(intent==AttackIntent.SLOW)return p.post("advance","tMid");
        return p.post("advance",p.site.equals("A")?"aSite":"bSite");
    }
}
