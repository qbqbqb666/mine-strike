package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import static dev.minestrike.bots.PersonalOrders.*;
import static dev.minestrike.bots.PersonalPlan.*;

final class SurvivalPlan {
    private final PersonalPlan p;
    SurvivalPlan(PersonalPlan p){this.p=p;}

    private float exposure(Vec3 point,Vec3 origin){
        int visible=0;
        for(double h:new double[]{.15,.9,1.65})
            if(DustWatch.clear(p.bot,point.m_82520_(0,h,0),origin))visible++;
        return visible/3f;
    }
    boolean safeStep(Vec3 to){
        var bomb=PracticeBomb.current(p.room.epoch);
        return bomb!=null&&bomb.device!=null&&bomb.device.getFuse()>40&&safeSpot(bomb,to);
    }
    private boolean safeSpot(PracticeBomb bomb,Vec3 point){
        Vec3 origin=bomb.device.m_20182_();
        return point.m_82557_(origin)>=144&&bomb.damage(point,exposure(point,origin))<p.bot.m_21223_()*.65;
    }
    Job save(PracticeBomb bomb){
        Vec3 here=p.bot.m_20182_(),origin=bomb.device.m_20182_();
        if(here.m_82557_(origin)<144||bomb.damage(p.bot)>=p.bot.m_21223_()*.65)
            return withdraw(bomb,"save");
        if(p.job!=null&&p.job.role().equals("save")&&p.job.goal()==Goal.GUARD&&p.eligible(p.job)
            &&(here.m_82557_(p.map.points.get(p.job.node()))<=1||safeSpot(bomb,p.map.points.get(p.job.node()))))return p.job;
        Job best=guard("save",p.map.cell(here));
        double score=Double.NEGATIVE_INFINITY;
        double start=p.random.nextDouble()*Math.PI*2;
        for(int i=0;i<32;i++){
            double angle=start+i*2.4,radius=3+i%6;
            String key=p.map.cell(here.m_82520_(Math.cos(angle)*radius,0,Math.sin(angle)*radius));
            Vec3 point=p.map.points.get(key);
            double distance=point.m_82554_(here);
            if(distance<2||distance>9||distance*5+8>=bomb.device.getFuse()||Math.abs(point.f_82480_-here.f_82480_)>1.5
                ||p.map.excluded.contains(point)||p.occupied.contains(key)||!p.eligible(guard("save",key))
                ||point.m_82554_(origin)<here.m_82554_(origin)-1||!safeSpot(bomb,point))continue;
            double spacing=6;
            for(var mate:p.others){
                spacing=Math.min(spacing,point.m_82554_(mate.m_20182_()));
                var order=mate.brain.mail.order;
                if(order!=null&&p.map.points.containsKey(order.node()))
                    spacing=Math.min(spacing,point.m_82554_(p.map.points.get(order.node())));
            }
            if(spacing<3)continue;
            Vec3 body=point.m_82520_(0,1,0);
            double cover=0;
            for(int side=0;side<4;side++){
                double a=side*Math.PI/2;
                if(!DustWatch.clear(p.bot,body,body.m_82520_(Math.cos(a)*1.75,0,Math.sin(a)*1.75)))cover++;
            }
            double value=Math.min(2,cover)*4+spacing-distance*.5+p.random.nextDouble();
            if(value<=score)continue;
            var path=p.bot.m_21573_().m_26524_(point.f_82479_,point.f_82480_,point.f_82481_,0);
            if(path==null||!path.m_77403_()||!p.bot.within(path)||path.m_77398_()>distance+4
                ||path.m_77398_()*5+5>=bomb.device.getFuse())continue;
            score=value;best=guard("save",key);
        }
        return best;
    }
    DustWatch.Station saveWatch(Job next){
        Vec3 point=p.map.points.get(next.node()),eye=point.m_82520_(0,1.62,0);
        Vec3 goal=p.map.points.get(p.room.installed);
        var visible=new ArrayList<String>();
        for(String key:p.map.labels){
            Vec3 target=p.map.points.get(key);
            double d=point.m_82557_(target);
            if(d>9&&d<625&&DustWatch.clear(p.bot,eye,target.m_82520_(0,1.62,0)))visible.add(key);
        }
        if(visible.isEmpty())return null;
        var look=Collections.min(visible,Comparator.comparingDouble(k->p.map.points.get(k).m_82557_(goal)));
        visible.remove(look);
        return new DustWatch.Station(next,p.map.zones.get(look),look,exposure(point,goal)==0,List.copyOf(visible));
    }
    Job withdraw(PracticeBomb bomb,String role){
        Vec3 here=p.bot.m_20182_(),origin=bomb.device.m_20182_();
        if(p.job!=null&&p.job.goal()==Goal.WITHDRAW&&p.eligible(p.job)){
            var destination=p.map.points.get(p.job.node());
            if(here.m_82557_(destination)>1||bomb.damage(p.bot)<p.bot.m_21223_()){
                return p.job;
            }
            p.failed.put(p.job,p.room.now()+100);
        }
        double hp=p.bot.m_21223_(),left=bomb.device.getFuse();
        String key=p.map.cell(here);
        double best=Double.POSITIVE_INFINITY;
        if(bomb.damage(p.bot)>=hp*.65||here.m_82554_(origin)<12){
            int nearest=p.map.nearest(here);
            for(int i=0;i<p.map.nodes.size();i++){
                Vec3 point=p.map.nodes.get(i);
                double distance=point.m_82554_(origin);
                if(i==nearest||distance<=here.m_82554_(origin)+1||here.m_82554_(point)>48)continue;
                String node=p.map.labels.get(i);
                if(!p.eligible(new Job(role,Goal.WITHDRAW,node)))continue;
                double path=p.map.distance(here,point);
                if(path>55)continue;
                Vec3 approach=point.m_82549_(here.m_82546_(point).m_82541_());
                float damage=Math.max(bomb.damage(point,exposure(point,origin)),bomb.damage(approach,exposure(approach,origin)));
                double cost=Math.max(0,damage-hp*.6)*3+Math.max(0,path*5-left+8)
                    +path*.65+Math.max(0,21-distance)+(p.occupied.contains(node)?4:0);
                if(cost>=best)continue;
                if(damage<hp){
                    var route=p.bot.m_21573_().m_26524_(point.f_82479_,point.f_82480_,point.f_82481_,0);
                    if(route==null||!route.m_77403_()||!p.bot.within(route))cost+=50;
                    else cost+=Math.max(0,route.m_77398_()*5-left+8);
                }
                if(cost<best){best=cost;key=node;}
            }
        }
        return new Job(role,Goal.WITHDRAW,key);
    }
    Job preserve(){
        if(p.job!=null&&p.job.role().equals("save")&&p.eligible(p.job))return p.job;
        Vec3 here=p.bot.m_20182_(),goal=p.center(p.site);
        int best=p.map.nearest(here);double cost=Double.POSITIVE_INFINITY;
        for(int i=0;i<p.map.nodes.size();i++){
            var point=p.map.nodes.get(i);double d=here.m_82554_(point);
            if(d>28||Math.abs(here.f_82480_-point.f_82480_)>4||!p.eligible(guard("save",p.map.labels.get(i))))continue;
            double score=d*.35+p.intel.risk(p.map.zones.get(p.map.labels.get(i)),p.room.now())*10
                +Math.max(0,22-point.m_82554_(goal))+(p.occupied.contains(p.map.labels.get(i))?5:0);
            if(score<cost){cost=score;best=i;}
        }
        return guard("save",p.map.labels.get(best));
    }
}
