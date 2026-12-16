package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.minestrike.bots.PersonalPlan.*;
import dev.minestrike.bots.TeamDispatch.Room;

final class DustWatch {
    record Station(Job job,String entrance,String look,boolean sheltered,List<String> angles){}
    record Gate(String entrance,String inside,String outside,List<String> passage){}
    private final DustMap map=DustMap.get();
    private final Map<String,List<Gate>> gates=new HashMap<>();
    private final Map<String,Integer> assigned=new HashMap<>();
    private final Set<String> taken=new HashSet<>();
    private final Random random;

    DustWatch(Random random){
        this.random=random;
        for(int i=0;i<map.labels.size();i++){
            String a=map.labels.get(i),zone=map.zones.get(a);
            for(var edge:map.edges.get(i)){
                if(map.climbs.containsKey(RouteGraph.key(i,edge.to())))continue;
                String b=map.labels.get(edge.to()),next=map.zones.get(b);
                if(!zone.equals(next))gates.computeIfAbsent(zone,k->new ArrayList<>()).add(new Gate(next,a,b,map.crossings.get(RouteGraph.key(i,edge.to()))));
            }
        }
    }
    List<Gate> exits(String zone){return gates.getOrDefault(zone,List.of());}
    private String lane(String key,String entrance){return map.zones.get(key)+"/"+entrance;}
    private void reserve(Station s){
        taken.add(s.job.node());
        assigned.merge(lane(s.job.node(),s.entrance),1,Integer::sum);
    }
    Station review(PersonalPlan self,Job job,List<TestBot> others){
        taken.clear();assigned.clear();
        for(var mate:others)if(mate.brain.watch!=null)reserve(mate.brain.watch);
        var bot=self.bot;
        var s=bot.brain.watch;
        if(s==null||!s.job.equals(job))return null;
        var options=gates.getOrDefault(map.zones.get(job.node()),List.of());
        if(job.role().equals("postplant")&&assigned.containsKey(lane(job.node(),s.entrance))
                &&options.stream().anyMatch(g->!assigned.containsKey(lane(job.node(),g.entrance))))return null;
        Vec3 eye=bot.m_146892_();
        if(bot.brain.busy()||bot.m_20182_().m_82557_(map.points.get(job.node()))>=1.2||clear(bot,eye,eyes(s.look)))return s;
        for(Gate g:options){
            if(!g.entrance.equals(s.entrance))continue;
            String other=look(bot,eye,g);
            if(other!=null&&map.zones.get(other).equals(g.entrance))
                return new Station(job,s.entrance,other,sheltered(bot,eye,eyes(other)),s.angles);
        }
        self.failed.put(job,self.room.now()+80);
        return null;
    }
    static boolean clear(TestBot bot,Vec3 from,Vec3 to){
        return bot.m_9236_().m_45547_(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,bot))
            .m_6662_()==HitResult.Type.MISS;
    }
    private Vec3 eyes(String key){return map.points.get(key).m_82520_(0,1.62,0);}
    private boolean sheltered(TestBot bot,Vec3 from,Vec3 to){
        Vec3 side=to.m_82546_(from);
        double scale=1.6/Math.max(1,Math.hypot(side.f_82479_,side.f_82481_));
        double x=side.f_82481_*scale,z=-side.f_82479_*scale;
        Vec3 low=from.m_82520_(0,-.65,0);
        return !clear(bot,low,low.m_82520_(x,0,z))||!clear(bot,low,low.m_82520_(-x,0,-z))
            ||!clear(bot,low,low.m_82549_(to.m_82546_(low).m_82541_().m_82490_(1.8)));
    }
    boolean exposed(TestBot bot,String key,String from){
        Vec3 eye=eyes(key);
        String first=null;
        for(var gate:gates.getOrDefault(map.zones.get(key),List.of())){
            if(gate.entrance.equals(from)||gate.entrance.equals(first)||!visible(bot,eye,gate.outside))continue;
            if(first!=null)return true;
            first=gate.entrance;
        }
        return false;
    }
    boolean concealed(TestBot bot,String key){
        return sheltered(bot,eyes(key),bot.m_146892_());
    }
    static Set<String> approaches(String zone,boolean ct){
        if(ct)return switch(zone){
            case "aLong" -> Set.of("aGate");
            case "aRamp" -> Set.of("aLong","aSite");
            case "aSite" -> Set.of("aRamp","aShort");
            case "aShort" -> Set.of("mid");
            case "aGate" -> Set.of("aOutside","mid");
            case "bSite" -> Set.of("bUpper","bDoor");
            case "bDoor" -> Set.of("midGate","bSite");
            case "bUpper" -> Set.of("bOutside","bLower");
            case "midGate" -> Set.of("mid");
            case "mid" -> Set.of("tMid","aOutside","bLower");
            default -> Set.of();
        };
        return switch(zone){
            case "aGate" -> Set.of("aLong");
            case "aLong" -> Set.of("aRamp");
            case "aShort" -> Set.of("aSite");
            case "aOutside" -> Set.of("aGate","mid");
            case "bUpper" -> Set.of("bSite","bLower");
            case "bOutside" -> Set.of("bUpper");
            case "mid" -> Set.of("midGate","aShort");
            case "midGate" -> Set.of("ct","bDoor");
            default -> Set.of();
        };
    }
    private boolean visible(TestBot bot,Vec3 eye,String key){
        Vec3 end=eyes(key);
        double d=eye.m_82557_(end);
        return d>6&&d<Math.pow(bot.brain.vision.viewDistance(),2)&&clear(bot,eye,end);
    }
    private String look(TestBot bot,Vec3 eye,Gate g){
        if(visible(bot,eye,g.outside))return g.outside;
        String inside=null;
        for(String key:g.passage){
            if(!visible(bot,eye,key))continue;
            if(g.entrance.equals(map.zones.get(key)))return key;
            if(map.zones.get(g.inside).equals(map.zones.get(key))&&
                    (inside==null||eyes(key).m_82557_(eyes(g.outside))<eyes(inside).m_82557_(eyes(g.outside))))inside=key;
        }
        return inside!=null?inside:visible(bot,eye,g.inside)?g.inside:null;
    }
    String defense(PersonalPlan seat,List<String> cells,Vec3 here){
        String best=cells.get(0);
        double score=Double.NEGATIVE_INFINITY;
        for(String key:cells){
            var point=map.points.get(key);
            String zone=map.zones.get(key);
            var preferred=approaches(zone,true);
            double value=random.nextDouble()*6-.12*map.distance(here,point);
            double view=0;
            for(var g:gates.getOrDefault(zone,List.of())){
                if(!preferred.isEmpty()&&!preferred.contains(g.entrance))continue;
                if(clear(seat.bot,eyes(key),eyes(g.outside)))
                    view=Math.max(view,8+Math.min(2,seat.intel.risk(g.entrance,seat.room.now()))*4);
            }
            if(value+view>score){score=value+view;best=key;}
        }
        return best;
    }
    Station choose(Room room,PersonalPlan seat,Job job,String area,DustStrategy policy){
        String zone=map.zones.get(job.node());
        var options=gates.getOrDefault(zone,List.of());
        var relevant=job.role().equals("postplant")||job.role().equals("retake")
            ?Set.<String>of():approaches(zone,seat.ct);
        var preferred=options.stream().filter(g->relevant.isEmpty()||relevant.contains(g.entrance)).toList();
        if(job.role().equals("push")||job.role().equals("defend"))
            return chooseFrom(room,seat,job,List.of(job.node()),preferred,policy);
        var cells=map.areas.get(area);
        Station result=chooseFrom(room,seat,job,cells,preferred,policy);
        if(result==null&&!area.equals(zone)){
            var nearby=map.areas.get(zone).stream().filter(k->cells.stream()
                .anyMatch(c->map.points.get(k).m_82557_(map.points.get(c))<=36)).toList();
            result=chooseFrom(room,seat,job,nearby,preferred,policy);
        }
        return result;
    }
    private Station chooseFrom(Room room,PersonalPlan seat,Job job,List<String> cells,List<Gate> options,DustStrategy policy){
        if(cells.isEmpty())return null;
        var bot=seat.bot;
        int first=random.nextInt(cells.size());
        double best=Double.NEGATIVE_INFINITY;
        Station selected=null;
        Vec3 objective=room.installed==null?null:map.points.get(room.installed);
        for(int i=0,n=Math.min(64,cells.size());i<n;i++){
            String key=cells.get((first+i*cells.size()/n)%cells.size());
            if(taken.contains(key))continue;
            var candidate=guard(job.role(),key);
            if(!seat.eligible(candidate))continue;
            Vec3 p=map.points.get(key),eye=eyes(key);
            var box=bot.m_20191_().m_82383_(p.m_82546_(bot.m_20182_()));
            if(!room.level.m_45756_(bot,box)||room.level.m_45756_(bot,box.m_82383_(new Vec3(0,-.12,0))))continue;
            double base=random.nextDouble()*5;
            for(String other:taken)base-=Math.max(0,5-p.m_82554_(map.points.get(other)))*4;
            if(objective!=null){
                double distance=p.m_82554_(objective);
                base-=Math.max(0,distance-15)*1.5+Math.max(0,3-distance)*5;
            }
            for(var gate:options){
                String target=look(bot,eye,gate);
                if(target==null)continue;
                boolean direct=map.zones.get(target).equals(gate.entrance);
                boolean shelter=sheltered(bot,eye,eyes(target));
                double score=base+(direct?22:0)+(shelter?7:0)
                    -assigned.getOrDefault(lane(key,gate.entrance),0)*48
                    +Math.min(2,policy.risk(gate.entrance,room.now()))*5;
                if(score>best&&direct){
                    for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1})
                        if(!clear(bot,eye.m_82520_(dx*.42,0,dz*.42),eyes(target)))score-=4;
                }
                if(score>best){
                    best=score;selected=new Station(candidate,gate.entrance,target,shelter,List.of());
                }
            }
        }
        if(selected==null)return null;
        Vec3 eye=eyes(selected.job.node());
        var angles=new LinkedHashSet<String>();
        for(var gate:options){
            String other=look(bot,eye,gate);
            if(other!=null&&!other.equals(selected.look))angles.add(other);
            if(!gate.inside.equals(selected.look))angles.add(gate.inside);
            if(!gate.outside.equals(selected.look))angles.add(gate.outside);
        }
        return new Station(selected.job,selected.entrance,selected.look,selected.sheltered,List.copyOf(angles));
    }
}
