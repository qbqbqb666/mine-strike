package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.Vec3;

final class DustRoute {
    final DustMap map=DustMap.get();
    private final Map<Long,Long> blocked=new HashMap<>();
    private final TestBot bot;
    private final BotActions actions;
    private Vec3 target,progress;
    private final double climbCost=Math.random()<.5?.7:1.55;
    private Vec3 waypoint;
    private double closest;
    private long advancedAt,closerAt;
    private boolean jumped;
    private List<Vec3> climb;
    private int step;
    boolean climbing(){return climb!=null;}
    private int bypass=-1;
    private long request=-1,lastPlan;
    private int failures;
    private long leg=-1;
    PersonalOrders.Pace tempo=PersonalOrders.Pace.NORMAL;
    boolean sniper;
    List<Vec3> threats=List.of(),allies=List.of();
    DustRoute(TestBot bot){this.bot=bot;actions=bot.actions;}
    void cancel(){climb=null;waypoint=target=progress=null;request=-1;failures=0;leg=bypass=-1;}
    boolean caution(Vec3 p){
        for(Vec3 danger:threats)if(p.m_82557_(danger)<144)return true;
        return false;
    }
    private double penalty(Vec3 point){
        double cost=0;
        for(var p:threats)cost+=Math.max(0,10-p.m_82554_(point))*1.3;
        for(var p:allies)if(point.m_82557_(p)<9)cost+=2;
        return cost;
    }
    private void reject(long now){
        if(leg!=-1)blocked.put(leg,now+180);
        BotMod.LOG.info("[bot-dust-route] {} at={} target={} blocked={} attempt={}",bot.m_19879_(),bot.m_20182_(),target,leg,++failures);
        leg=-1;request=-1;
    }
    private void navigate(Vec3 point,long now){
        request=actions.navigate(point);
        waypoint=point;closest=bot.m_20182_().m_82554_(point);closerAt=now;
    }
    enum Result { MOVING, ARRIVED, FAILED }
    private Result ascend(long now){
        Vec3 here=bot.m_20182_();
        Vec3 p=climb.get(step);
        if(now-advancedAt>40||here.m_82557_(p)>25){
            actions.stopMove();climb=null;reject(now);
            return Result.MOVING;
        }
        if(bot.m_20096_()&&here.m_82557_(p)<.045){
            advancedAt=now;
            if(++step==climb.size()){
                actions.stopMove();climb=null;leg=-1;
                return Result.MOVING;
            }
            p=climb.get(step);
        }
        if(bot.m_6144_()&&bot.canStand())bot.crouch(false);
        bot.navigation="Dust2 上箱 "+step;
        actions.stepTo(p);
        return Result.MOVING;
    }
    private List<Vec3> crossing(int from,int to){
        List<Vec3> points=new ArrayList<>();
        if(map.passages.containsKey(leg))points.addAll(map.passages.get(leg));
        else for(String key:map.crossings.get(leg))points.add(map.points.get(key));
        if(from>to)Collections.reverse(points);
        points.add(map.nodes.get(to));
        return points;
    }
    Result travel(Vec3 goal,double tolerance,long now,boolean direct){
        Vec3 here=bot.m_20182_();
        if(here.m_82557_(goal)<=tolerance*tolerance){
            if(actions.traveling())actions.stopMove();
            cancel();return Result.ARRIVED;
        }
        if(target==null||target.m_82557_(goal)>2.25){
            cancel();actions.stopMove();target=goal;
        }
        if(climbing())return ascend(now);
        if(actions.traveling()){
            if(waypoint!=null&&actions.routeReceipt.request()==request){
                double remaining=here.m_82554_(waypoint);
                if(remaining<closest-.25){closest=remaining;closerAt=now;}
                else if(now-closerAt>=36){
                    actions.stopMove();reject(now);waypoint=null;
                    return Result.MOVING;
                }
            }
            if(progress==null||progress.m_82557_(here)>.16){
                progress=here;advancedAt=now;jumped=false;
            }else if(now-advancedAt>=32){
                actions.stopMove();reject(now);
            }else if(!jumped&&now-advancedAt>=12&&bot.m_20096_()){
                bot.jumpNow();jumped=true;
            }
            if(actions.traveling())return Result.MOVING;
        }
        if(!bot.m_20096_())return Result.MOVING;
        var receipt=actions.routeReceipt;
        if(request==receipt.request()){
            if(receipt.state()==BotActions.RouteState.BLOCKED||receipt.state()==BotActions.RouteState.UNREACHABLE)reject(now);
            else if(receipt.state()==BotActions.RouteState.ARRIVED)failures=0;
        }
        request=-1;
        if(failures>=5||!map.bounds.contains(goal)){cancel();return Result.FAILED;}
        if(failures>0&&now-lastPlan<8)return Result.MOVING;
        progress=here;advancedAt=lastPlan=now;jumped=false;
        blocked.values().removeIf(t->t<=now);
        int start=map.nearest(here),end=map.nearest(goal),to=-1;
        Vec3 next=goal;leg=-1;
        long link=RouteGraph.key(start,end);
        if(start!=end&&(failures>0||map.passages.containsKey(link)||!direct&&(here.m_82557_(goal)>100||
                goal.f_82480_-here.f_82480_>1.2||map.climbs.containsKey(link)))){
            var route=map.route(start,end,blocked.keySet(),this::penalty,climbCost);
            if(!route.isEmpty()){
                to=route.get(0);
                leg=RouteGraph.key(start,to);
                var steps=map.climbs.get(leg);
                if(steps!=null||map.passages.containsKey(leg)){
                    if(steps==null)steps=crossing(start,to);
                    if(here.m_82557_(map.nodes.get(start))<2.25){
                        actions.stopMove();climb=steps;step=0;
                        return ascend(now);
                    }
                    next=map.nodes.get(start);
                }else next=to==end?goal:map.nodes.get(to);
                if(next.m_82557_(here)<1.5)next=route.size()>1?map.nodes.get(route.get(1)):goal;
            }
        }
        if(failures>0&&next.equals(goal)&&(here.m_82557_(goal)<144||leg==-1)){
            boolean distant=here.m_82557_(goal)>=144;
            double best=Double.POSITIVE_INFINITY;
            int via=-1;
            for(int i=0;i<map.nodes.size();i++){
                Vec3 p=map.nodes.get(i);
                double d=p.m_82554_(here);
                if(i==bypass||distant&&i==start||d<2||d>10||p.m_82557_(goal)<2||Math.abs(p.f_82480_-here.f_82480_)>2)continue;
                double score=d+(distant?map.distance(p,goal):p.m_82554_(goal))+penalty(p);
                if(score<best){best=score;via=i;}
            }
            if(via>=0)next=map.nodes.get(bypass=via);
        }
        try{
            navigate(next,now);
            bot.navigation="Dust2 "+map.zone(next)+" → "+map.zone(goal);
        }catch(IllegalArgumentException ex){
            var via=map.crossings.get(leg);
            if(via!=null&&!via.isEmpty()&&here.m_82557_(map.nodes.get(start))<2.25){
                climb=crossing(start,to);
                step=0;
                return ascend(now);
            }
            reject(now);
            if(!next.equals(goal)){
                try{navigate(goal,now);}catch(IllegalArgumentException unavailable){request=-1;}
            }
        }
        return Result.MOVING;
    }
}
