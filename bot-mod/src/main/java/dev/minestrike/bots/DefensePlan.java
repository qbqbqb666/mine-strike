package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import static dev.minestrike.bots.PersonalPlan.*;
import static dev.minestrike.bots.DustStrategy.*;

final class DefensePlan {
    record Post(String name,int weight,int chance,Map<String,Integer> to,List<List<String>> circles){
        boolean a(){return !name.equals("MID")&&!name.equals("B");}
    }
    static final List<Post> posts;
    private static final int[] split=new int[6];
    static {
        var json=TacticData.load("defense");
        var map=DustMap.get();
        for(int i=0;i<split.length;i++)split[i]=json.getAsJsonArray("split5").get(i).getAsInt();
        var all=new ArrayList<Post>();
        Set<String> assigned=new HashSet<>();
        for(var entry:json.getAsJsonArray("posts")){
            var row=entry.getAsJsonObject();
            var targets=new LinkedHashMap<String,Integer>();
            row.getAsJsonObject("to").entrySet().forEach(e->targets.put(e.getKey(),e.getValue().getAsInt()));
            List<List<String>> circles=new ArrayList<>();
            for(var ring:row.getAsJsonArray("circles")){
                List<String> cells=new ArrayList<>();
                for(var span:ring.getAsJsonArray()){
                    var s=span.getAsJsonArray();
                    for(int z=s.get(2).getAsInt();z<=s.get(3).getAsInt();z++){
                        var pos=new Vec3(s.get(0).getAsInt()+.5,s.get(1).getAsDouble(),z+.5);
                        String key=map.cell(pos);
                        if(!pos.equals(map.points.get(key))||map.excluded.contains(pos)||!assigned.add(key))
                            throw new IllegalArgumentException("防区无效 "+pos);
                        cells.add(key);
                    }
                }
                if(cells.isEmpty())throw new IllegalArgumentException("防区为空");
                circles.add(List.copyOf(cells));
            }
            var post=new Post(row.get("name").getAsString(),row.get("weight").getAsInt(),
                row.get("chance").getAsInt(),Collections.unmodifiableMap(targets),List.copyOf(circles));
            if(!map.labels.containsAll(targets.keySet())||post.chance()<0||post.chance()>100||post.weight()<0
                ||post.chance()>0&&targets.values().stream().mapToInt(v->v).sum()!=100)throw new IllegalArgumentException(post.name());
            all.add(post);
        }
        posts=List.copyOf(all);
        if(Arrays.stream(split).sum()!=100||posts.stream().filter(Post::a).mapToInt(Post::weight).sum()!=100
            ||posts.stream().filter(p->!p.a()).mapToInt(Post::weight).sum()!=100)throw new IllegalArgumentException("分配比例");
    }
    static int aCount(int total,int roll){
        for(int i=0;i<split.length;i++)if((roll-=split[i])<0){
            int a=(total*(5-i)+2)/5;
            return total==1?(i<3?1:0):Math.max(1,Math.min(total-1,a));
        }
        throw new IllegalArgumentException();
    }
    static List<Post> formation(int total,int roll,int aRoll,int bRoll){
        int a=aCount(total,roll);
        List<Post> slots=new ArrayList<>();
        distribute(slots,true,a,aRoll);
        distribute(slots,false,total-a,bRoll);
        return List.copyOf(slots);
    }
    private static void distribute(List<Post> out,boolean a,int count,int offset){
        int end=0;
        for(var post:posts)if(post.a()==a){
            if(count==1){
                if(post.name().equals(a?"PLATFORM":"B"))out.add(post);
                continue;
            }
            end+=post.weight()*count;
            while(offset<end){out.add(post);offset+=100;}
        }
    }
    private final Focus focus=new Focus();
    private Post home;
    private int ring,previousRing=-1;
    private String previousCell;
    private long crossAfter;
    boolean contains(String cell){return home!=null&&home.circles.get(ring).contains(cell);}
    boolean alert(long now){
        Vec3 here=p.bot.m_20182_();
        return p.ai.busy()||now-p.ai.seenAt<36||p.ai.listening(now)
            ||p.reports.stream().anyMatch(i->here.m_82557_(p.map.points.get(i.key()))<225);
    }
    private OpeningPush push;
    private final PersonalPlan p;
    DefensePlan(PersonalPlan p){this.p=p;}
    private void open(long now){
        var rng=p.random;
        if(p.round.formation==null)p.round.formation=formation(p.others.size()+1,rng.nextInt(100),rng.nextInt(100),rng.nextInt(100));
        var free=new ArrayList<>(p.round.formation);
        for(var mate:p.others){
            var other=mate.brain.personal;
            if(other!=null&&other.defense.home!=null)free.remove(other.defense.home);
        }
        if(free.isEmpty())free.addAll(p.round.formation);
        home=free.get(rng.nextInt(free.size()));
        pickRing(Set.of());
        int group=(int)p.round.formation.stream().filter(v->v.a()==home.a()).count();
        push=new OpeningPush(home,group,rng,now);
    }
    private void pickRing(Set<Integer> avoid){
        var options=new ArrayList<Integer>();
        for(int i=0;i<home.circles.size();i++)if(!avoid.contains(i))options.add(i);
        var unused=new ArrayList<>(options);
        for(var mate:p.others){
            var other=mate.brain.personal;
            if(other!=null&&other.defense.home==home)unused.remove(Integer.valueOf(other.defense.ring));
        }
        if(!unused.isEmpty())options=unused;
        if(options.size()>1)options.remove(Integer.valueOf(previousRing));
        ring=options.get(p.random.nextInt(options.size()));
    }
    String status(){return home==null?"":" home="+home.name+" ring="+(ring+1);}
    Job choose(long now){
        String zone=focus.support(p.intel,p.reports,now,p.ai.independentPost(p.reports));
        if(zone!=null){
            if(focus.urgent){
                String direction=lane(zone);
                if(focus.rotate)zone=direction.equals("A")?"aSite":"bSite";
                return assignment(now,zone);
            }
            if(!p.ai.busy()&&p.reports.stream().noneMatch(i->i.observer().equals(p.bot.m_20148_()))
                    &&canReinforce(zone))return assignment(now,zone);
        }
        return assignment(now,null);
    }
    private boolean supporting(){return p.active()&&p.job.role().equals("support");}
    private boolean canReinforce(String zone){
        if(supporting())return true;
        var report=p.reports.stream().filter(i->i.zone().equals(zone)).max(Comparator.comparingLong(Intel::tick)).orElse(null);
        if(report==null)return false;
        Vec3 at=p.map.points.get(report.key());
        double distance=p.map.distance(p.bot.m_20182_(),at);
        for(var peer:p.others){
            if(peer.brain.busy()||p.reports.stream().anyMatch(i->i.observer().equals(peer.m_20148_())))continue;
            var plan=peer.brain.personal;
            if(peer.brain.mail.order!=null&&(plan==null||!plan.active()))continue;
            if(plan!=null&&plan.defense.supporting())return false;
            if(p.map.distance(peer.m_20182_(),at)<distance)return false;
        }
        return true;
    }
    private Job assignment(long now,String support){
        if(home==null)open(now);
        if(support!=null){push.finish();return p.post("support",support);}
        if(push.target!=null){
            boolean alone=p.others.stream().noneMatch(b->b.brain.personal==null||b.brain.personal.defense.home==null||
                b.brain.personal.defense.home.a()==home.a());
            var job=guard("push",push.target);
            if(push.active(now,p.bot.m_20182_().m_82557_(p.map.points.get(push.target)),!alone&&p.eligible(job)))return job;
        }
        Vec3 here=p.bot.m_20182_();
        boolean moving=p.job!=null&&p.job.role().equals("defend")&&p.eligible(p.job);
        int origin=ring;
        if(moving){
            if(alert(now)||p.ai.adjusting(now)||here.m_82557_(p.map.points.get(p.job.node()))>2.25)return p.job;
            if(p.changePost==0)p.changePost=now+64+p.random.nextInt(69);
            if(now<p.changePost)return p.job;
            if(now>=crossAfter&&home.circles.size()>1&&p.random.nextInt(100)<42)pickRing(Set.of(origin));
        }
        var skipped=new HashSet<Integer>();
        while(true){
            var cells=home.circles.get(ring);
            int offset=p.random.nextInt(cells.size());
            List<String> options=new ArrayList<>();
            for(int k=0;k<cells.size()&&options.size()<12;k++){
                String key=cells.get((k+offset)%cells.size());
                if(!p.eligible(guard("defend",key))||p.occupied.contains(key)||key.equals(previousCell))continue;
                Vec3 at=p.map.points.get(key);
                if(moving&&(at.m_82557_(here)<4||ring==origin&&at.m_82557_(here)>81))continue;
                if(p.others.stream().anyMatch(m->m.m_20182_().m_82557_(at)<6.25))continue;
                if(p.occupied.stream().anyMatch(o->p.map.points.containsKey(o)&&p.map.points.get(o).m_82557_(at)<6.25))continue;
                var body=p.bot.m_20191_().m_82383_(at.m_82546_(here));
                if(!p.room.level.m_45756_(p.bot,body)||p.room.level.m_45756_(p.bot,body.m_82383_(new Vec3(0,-.12,0))))continue;
                options.add(key);
            }
            if(!options.isEmpty()){
                String key=p.watch.defense(p,options,here);
                if(moving)previousCell=p.job.node();
                if(origin!=ring){previousRing=origin;crossAfter=now+180;}
                return guard("defend",key);
            }
            if(moving&&origin==ring){p.changePost=now+40;return p.job;}
            skipped.add(ring);
            if(skipped.size()==home.circles.size())return guard("await",p.room.location(here));
            pickRing(skipped);
        }
    }
}
