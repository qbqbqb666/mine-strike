package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import static dev.minestrike.bots.PersonalPlan.Job;
import static dev.minestrike.bots.PersonalOrders.Goal;

final class ObjectivePlan {
    private final PersonalPlan plan;
    private final Set<String> rejected=new HashSet<>();
    private String plant;
    private long evaluateAt,estimateAt=-100,lateSince=-1;
    private int approachTicks;
    private boolean nearSite,localPath;

    ObjectivePlan(PersonalPlan plan){this.plan=plan;}
    void retarget(){plant=null;nearSite=false;evaluateAt=0;}
    void reject(String key){rejected.add(key);retarget();}
    boolean exhausted(){return rejected.containsAll(plan.map.plants.get(plan.site));}

    Job installed(){
        var bomb=PracticeBomb.current(plan.room.epoch);
        if(bomb==null||bomb.device==null||bomb.device.isDeleting())return null;
        var device=bomb.device;
        long left=device.getFuse();
        String zone=plan.map.zones.get(plan.room.installed);
        if(!plan.ct){
            double health=plan.bot.m_21223_();
            int margin=130+(int)Math.ceil(70*(1-health/plan.bot.m_21233_()));
            if(plan.job!=null&&plan.job.goal()==Goal.WITHDRAW||left<=margin&&bomb.damage(plan.bot)>=health*.65)return plan.survival.withdraw(bomb,"escape");
            return plan.post("postplant",zone);
        }
        if(plan.job==null&&!plan.bot.m_20096_())return null;
        if(device.getDemolisher()!=null){
            lateSince=-1;
            int remaining=(int)Math.ceil(device.getTotalDemolitionProgress()*(1-device.getDemolitionProgress()));
            if(remaining>=left||plan.job!=null&&plan.job.role().equals("save"))return plan.survival.save(bomb);
            if(!zone.equals(plan.map.zone(plan.bot.m_20182_()))&&approachTime(bomb)>=remaining)return plan.survival.save(bomb);
            return plan.post("retake",zone);
        }
        var task=new Job("defuser",Goal.DEFUSE,plan.room.installed);
        int travel=approachTime(bomb),use=interactionTicks();
        boolean owner=plan.active()&&plan.job.equals(task);
        if(!owner||travel+use<left)lateSince=-1;
        if(owner&&plan.eligible(task)&&left>use){
            if(travel+use<left)return task;
            if(lateSince<0)lateSince=plan.room.now();
            if(travel+use<=left+10&&plan.room.now()-lateSince<10)return task;
        }
        if(!plan.eligible(task)||travel+use>=left){
            boolean canCover=travel+20<left&&plan.others.stream().anyMatch(b->{
                var peer=b.brain.personal;
                return peer!=null&&(peer.active()||b.brain.mail.order==null||b.brain.mail.order.goal()==Goal.DEFUSE)
                    &&peer.eligible(task)&&peer.objective.approachTime(bomb)+peer.objective.interactionTicks()<left;
            });
            return canCover?plan.post("retake",zone):plan.survival.save(bomb);
        }
        if(plan.taken(Goal.DEFUSE))return plan.post("retake",zone);
        return task;
    }
    boolean directDefuse(){
        return plan.active()&&plan.job.goal()==Goal.DEFUSE&&localPath&&!plan.ai.dust.climbing()
            &&plan.travel.available(plan.room.now())<approachTicks+80;
    }
    private int approachTime(PracticeBomb bomb){
        long now=plan.room.now();
        if(now-estimateAt<5)return approachTicks;
        estimateAt=now;
        Vec3 here=plan.bot.m_20182_(),goal=bomb.device.m_20182_();
        localPath=false;
        double direct=here.m_82554_(goal);
        if(direct<=1.4)return approachTicks=0;
        if(direct<=28){
            var path=plan.bot.m_21573_().m_26524_(goal.f_82479_,goal.f_82480_,goal.f_82481_,0);
            if(path!=null&&path.m_77403_()&&plan.bot.within(path)){
                Vec3 point=here;
                double distance=0;
                for(int i=path.m_77399_();i<path.m_77398_();i++){
                    Vec3 next=path.m_77382_(plan.bot,i);
                    distance+=point.m_82554_(next);
                    point=next;
                }
                if(point.m_82557_(goal)<4){
                    localPath=true;
                    return approachTicks=(int)Math.ceil((distance+point.m_82554_(goal)-1)*4.5)+6;
                }
            }
        }
        return approachTicks=plan.travelTicks(goal);
    }
    private boolean valid(Vec3 p){
        var body=plan.bot.m_20191_().m_82383_(p.m_82546_(plan.bot.m_20182_()));
        return plan.bot.player.room.map().getBombAreaData().stream().anyMatch(a->a.isInArea(p))
            &&plan.room.level.m_45756_(plan.bot,body)&&!plan.room.level.m_45756_(plan.bot,body.m_82383_(new Vec3(0,-.1,0)));
    }
    String installation(){
        Vec3 here=plan.bot.m_20182_(),reference=plan.center(plan.site);
        boolean close=here.m_82557_(reference)<20*20;
        if(plant!=null&&(nearSite||!close||plan.bot.actions.planting()>0))return plant;
        if(plan.room.now()<evaluateAt)return plant;
        nearSite=close;
        List<Vec3> danger=plan.ai.dust.threats;
        var candidates=new TreeMap<Double,String>();
        for(String key:plan.map.plants.get(plan.site)){
            if(rejected.contains(key))continue;
            Vec3 p=plan.map.points.get(key);
            double score=p.m_82554_(here)+plan.random.nextDouble()*3+Math.abs(p.f_82480_-reference.f_82480_)*9;
            if(!close)score+=p.m_82554_(reference);
            if(close)for(Vec3 origin:danger){
                var hit=plan.room.level.m_45547_(new ClipContext(origin.m_82520_(0,1.4,0),p.m_82520_(0,1.2,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,plan.bot));
                if(hit.m_6662_()==HitResult.Type.MISS)score+=12;
            }
            candidates.put(score,key);
        }
        int attempts=0;
        for(String key:candidates.values()){
            Vec3 p=plan.map.points.get(key);
            if(!valid(p))continue;
            if(close&&plan.bot.m_20182_().m_82557_(reference)>36&&p.m_82557_(reference)>25)continue;
            if(close&&here.m_82557_(p)>.81){
                if(++attempts>8)break;
                var path=plan.bot.m_21573_().m_26524_(p.f_82479_,p.f_82480_,p.f_82481_,0);
                if(path==null||!path.m_77403_()||!plan.bot.within(path)){rejected.add(key);continue;}
            }
            return plant=key;
        }
        evaluateAt=plan.room.now()+20;
        return plant=null;
    }
    int interactionTicks(){
        return plan.bot.player.m_150109_().m_18947_(BOItemRegister.BOMB_DISPOSAL_KIT.get())>0?100:200;
    }
}
