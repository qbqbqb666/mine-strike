package dev.minestrike.bots;

import java.util.*;
import dev.minestrike.skins.PlayerVolumes;
import static dev.minestrike.bots.DustStrategy.*;
import net.minecraft.world.phys.Vec3;

public final class DustTest {
    private static void tracking(Difficulty level){
        var a=level.accuracy;
        assert Math.abs(a.scale(0,10,0,0)-a.initial())<1e-9;
        assert Math.abs(a.scale(5,10,0,0)-(a.initial()+a.steady())/2)<1e-9;
        assert Math.abs(a.scale(20,10,0,0)-a.steady())<1e-9;
        assert a.scale(20,10,1,0)<a.scale(20,10,0,0)&&a.scale(20,10,0,-1)>a.steady();
        Vec3 eye=new Vec3(0,1.48,14),feet=Vec3.f_82478_,up=feet.m_82520_(0,1,0);
        var delays=new HashSet<Integer>();
        for(int seed=0;seed<100;seed++){
            var fixed=new Difficulty.Aim(0,new Random(seed));
            var moving=new Difficulty.Aim(0,new Random(seed));
            int lag=-1;
            for(int t=0;t<16;t++){
                var p=fixed.sample(level,t,1,eye,feet,1.6425f);
                var q=moving.sample(level,t,1,eye,t==0?feet:up,1.6425f);
                double rise=q.f_82480_-p.f_82480_;
                if(rise>.5&&lag<0)lag=t-1;
                assert Math.abs(rise-(lag<0?0:1))<1e-8;
            }
            delays.add(lag);
            var still=new Difficulty.Aim(0,new Random(seed));
            var running=new Difficulty.Aim(0,new Random(seed));
            var lateral=new Difficulty.Aim(0,new Random(seed));
            for(int t=0;t<=10;t++){
                Vec3 goal=feet.m_82520_(2,0,0);
                var ref=still.sample(level,t,1,eye,goal,1.6425f);
                var arrived=running.sample(level,t,1,eye.m_82520_((t-10)*.2,t<10?1:0,0),goal,1.6425f);
                var tracked=lateral.sample(level,t,1,eye,feet.m_82520_(t*.2,0,0),1.6425f);
                if(t==10){
                    assert ref.equals(arrived);
                    assert ref.m_82557_(tracked)<1e-10;
                }
            }
            fixed.clear();
            assert fixed.sample(level,16,2,eye,feet,1.6425f).equals(moving.sample(level,16,2,eye,feet,1.6425f));
            fixed.clear();
            assert fixed.sample(level,18,2,eye,up,1.6425f).equals(moving.sample(level,18,2,eye,up,1.6425f));
            var next=level==Difficulty.EASY?Difficulty.HARD:Difficulty.EASY;
            fixed.clear();
            assert fixed.sample(next,19,2,eye,feet,1.6425f).equals(moving.sample(next,19,2,eye,feet,1.6425f));
        }
        assert Collections.min(delays)==a.minLag()&&Collections.max(delays)==a.maxLag():delays;
    }
    private static void accuracy(){
        double[] jump={0,.42,.75,1,1.17,1.25,1.25,1.17,1.02,.8,.5,.15};
        var model=PlayerVolumes.model(Vec3.f_82478_,0,0,0,false,false,0,0,true);
        for(var level:Difficulty.values()){
            tracking(level);
            int[] expected=switch(level){
                case EASY -> new int[]{45,25,12,5,10};
                case NORMAL -> new int[]{65,40,22,15,22};
                case HARD -> new int[]{80,60,38,25,35};
            };
            Random random=new Random(211);
            int hits=0,heads=0,band=0;
            for(int distance:new int[]{5,14,30}){
                Vec3 eye=new Vec3(0,1.48,distance);
                int count=0,head=0;
                for(int i=0;i<1200;i++){
                    var aim=new Difficulty.Aim(random.nextDouble()*2-1,random);
                    var move=level.movement(i%100);
                    double sign=i<600?1:-1;
                    for(int tick=0;tick<16;tick++){
                        double step=sign*.26*Math.min(10,tick);
                        Vec3 feet=switch(move){
                            case STAND -> Vec3.f_82478_;
                            case STRAFE -> new Vec3(step,0,0);
                            case RUN -> new Vec3(0,0,step);
                            case JUMP -> new Vec3(step,tick<jump.length?jump[tick]:0,0);
                        };
                        Vec3 point=aim.sample(level,tick,1,eye,feet,1.6425f);
                        Vec3 from=eye.m_82546_(feet);
                        var hit=PlayerVolumes.clip(model,from,from.m_82549_(point.m_82546_(eye).m_82490_(2)));
                        if(hit==null)continue;
                        count++;
                        if(hit.head())head++;
                    }
                }
                hits+=count;heads+=head;
                double rate=count*100./(1200*16);
                assert Math.abs(rate-expected[band])<=3:level+" "+distance+" "+rate;
                band++;
                System.out.printf(Locale.ROOT,"Aim %s d=%d hits=%.2f%% head=%.2f%%%n",level,distance,rate,head*100./count);
            }
            double ratio=heads*100./hits;
            assert ratio>=expected[3]&&ratio<=expected[4]:level+" "+ratio;
            System.out.printf(Locale.ROOT,"Aim %s total heads=%.2f%%%n",level,ratio);
        }
        System.out.println("PASS aim correction, delayed tracking, shooter movement independence, loss, target and difficulty changes, hit and head proportions");
    }
    public static void main(String[] args) {
        var m=DustMap.get();
        modules(m);
        accuracy();
        int links=(m.edges.stream().mapToInt(List::size).sum()-m.climbs.size())/2;
        int cells=0;
        double far=0;
        for(var entry:m.points.entrySet()){
            Vec3 p=entry.getValue();
            assert m.bounds.contains(p);
            if(!entry.getKey().startsWith("D"))continue;
            cells++;
            far=Math.max(far,p.m_82554_(m.nodes.get(m.nearest(p))));
        }
        System.out.println("Dust2 nodes="+m.nodes.size()+" links="+links+" ground="+cells+" max="+far+" plants="+m.plants.get("A").size()+"/"+m.plants.get("B").size());
        assert m.nodes.size()==332&&links==546&&cells==8503&&far<=5.01;
        assert m.climbs.size()==3&&m.passages.size()==2;
        for(String end:List.of("N315","N124")){
            int outside=m.labels.indexOf("N105"),inside=m.labels.indexOf(end);
            long edge=RouteGraph.key(outside,inside);
            assert m.passages.containsKey(edge);
            assert m.route(outside,inside,Set.of(),p->0).equals(List.of(inside));
            assert m.route(inside,outside,Set.of(),p->0).equals(List.of(outside));
            assert m.route(outside,inside,Set.of(edge),p->0).size()>1;
        }
        for(var lanes:List.of(DustLane.BACK_A,DustLane.BACK_B,DustLane.OPEN_A,DustLane.OPEN_B)){
            int[] count=new int[lanes.size()];
            for(int roll=0;roll<10000;roll++){
                DustLane selected=DustLane.draw(lanes,(roll+.5)/10000,l->1);
                count[lanes.indexOf(selected)]++;
            }
            for(var lane:lanes){
                assert count[lanes.indexOf(lane)]==lane.weight*100;
                for(var key:lane.stops)assert m.labels.contains(key):key;
                assert DustLane.draw(lanes,.45,l->l==lane?1:0)==lane;
            }
            assert DustLane.draw(lanes,.5,l->0)==null;
            System.out.println("PASS route weights "+lanes+" "+Arrays.toString(count));
        }
        assert Arrays.equals(DustLane.BACK_A.stream().mapToDouble(l->l.weight).toArray(),new double[]{21.75,16.75,21.75,18.75,8,13});
        assert DustLane.LONG_LOOP.weight==13&&DustLane.LONG_LOOP.stops.containsAll(List.of("N058","N061"));
        assert Arrays.equals(DustLane.BACK_B.stream().mapToDouble(l->l.weight).toArray(),new double[]{55,30,15});
        int[] intents=new int[AttackIntent.values().length];
        for(int i=0;i<100;i++)intents[AttackIntent.draw(i).ordinal()]++;
        assert Arrays.equals(intents,new int[]{45,20,15,15,5});
        System.out.println("PASS T opening weights "+Arrays.toString(intents));
        for(int i=0;i<m.edges.size();i++)for(var e:m.edges.get(i)){
            long k=RouteGraph.key(i,e.to());
            if(!m.climbs.containsKey(k))continue;
            assert m.route(i,e.to(),Set.of(),p->0).equals(List.of(e.to()));
            assert m.route(i,e.to(),Set.of(k),p->0).size()>1;
        }
        for(var pair:Map.of("N331","N038","N114","N029","N230","N075").entrySet()){
            int a=m.labels.indexOf(pair.getKey()),b=m.labels.indexOf(pair.getValue());
            var first=m.route(a,b,Set.of(),p->0,.7);
            var second=m.route(a,b,Set.of(),p->0,1.55);
            long shortcut=RouteGraph.key(a,first.get(0));
            assert m.climbs.containsKey(shortcut)&&!first.get(0).equals(second.get(0));
            assert !m.climbs.containsKey(RouteGraph.key(a,second.get(0)));
            assert first.equals(m.route(a,b,Set.of(),p->0,.7));
            assert !m.route(a,b,Set.of(shortcut),p->0,.7).get(0).equals(first.get(0));
        }
        System.out.println("PASS all three starts have distinct climb and walk routes to the same goal");
        var walkable=new HashSet<String>();
        for(var cellsOfArea:m.areas.values())for(String key:cellsOfArea){
            assert !m.excluded.contains(m.points.get(key));walkable.add(key);
        }
        assert walkable.size()==8480&&m.excluded.size()==23;
        System.out.println("PASS 8480 eligible positions and 23 excluded cells");
        assert m.zone(new Vec3(91.5,11,65.5)).equals("ct");
        assert m.zone(new Vec3(91.5,18,65.5)).equals("aShort");
        for(var group:m.spawns.values())for(var p:group)for(var k:m.plants.keySet()){
            var end=m.points.get(m.plants.get(k).get(0));
            assert Double.isFinite(m.distance(p,end));
            assert !m.route(m.nearest(p),m.nearest(end),Set.of(),n->0).isEmpty();
        }
        int alternate=0;
        for(int i=0;i<m.edges.size();i++)for(var link:m.edges.get(i)){
            var path=m.route(i,link.to(),Set.of(RouteGraph.key(i,link.to())),p->0);
            if(!path.isEmpty()){assert path.size()>1;alternate++;}
        }
        assert alternate>0;
        System.out.println("PASS Dust2 spawn -> A/B and blocked edge alternatives="+alternate);
        for(int i=0;i<m.labels.size();i++){
            String zone=m.zones.get(m.labels.get(i));
            for(var link:m.edges.get(i)){
                String other=m.zones.get(m.labels.get(link.to()));
                if(!zone.equals(other)&&!m.climbs.containsKey(RouteGraph.key(i,link.to())))assert m.crossings.containsKey(RouteGraph.key(i,link.to()));
            }
        }
        for(boolean ct:new boolean[]{true,false}){
            for(String zone:new HashSet<>(m.zones.values())){
                var available=new HashSet<String>();
                for(int i=0;i<m.labels.size();i++)if(zone.equals(m.zones.get(m.labels.get(i))))
                    for(var link:m.edges.get(i))available.add(m.zones.get(m.labels.get(link.to())));
                assert available.containsAll(DustWatch.approaches(zone,ct)):zone;
            }
        }
        assert DustWatch.approaches("aLong",true).equals(Set.of("aGate"));
        System.out.println("PASS all Dust2 approach sets match map connections");
        var refresh=new DustStrategy();
        var focus=new Focus();
        refresh.begin(0);
        refresh.update(0,Set.of(421,425));
        var reporter=UUID.randomUUID();
        for(int tick=0;tick<=55;tick+=5){
            refresh.sight(421,"D7027","aLong",reporter,tick/20*20);
            if(tick>=15)refresh.sight(425,"D5991","aShort",reporter,(tick-15)/20*20+15);
            assert focus.support(refresh,refresh.fresh(tick),tick,tick%20>=15?"aShort":"aLong").equals("aLong");
        }
        refresh.sight(421,"D5991","aShort",reporter,56);
        assert focus.support(refresh,refresh.fresh(56),56,"aShort").equals("aShort");
        assert focus.support(refresh,refresh.fresh(116),116,null).equals("aShort");
        assert focus.support(refresh,refresh.fresh(320),320,null)==null;
        System.out.println("PASS alternating A reports, real change and expiry");
        strategy();
        rotation();
        demoRules();
    }
    private static void demoRules(){
        assert DemoRules.result(1,1,false,false,false,false)==null;
        assert DemoRules.result(1,0,false,false,false,false)==DemoRules.Result.T_CLEAR;
        assert DemoRules.result(0,1,false,false,false,false)==DemoRules.Result.CT_CLEAR;
        assert DemoRules.result(1,1,false,true,false,true)==DemoRules.Result.CT_TIME;
        assert DemoRules.result(0,2,true,false,false,true)==null;
        assert DemoRules.result(0,2,true,true,false,true)==DemoRules.Result.T_OBJECTIVE;
        assert DemoRules.result(0,2,true,true,true,false)==DemoRules.Result.CT_OBJECTIVE;
        assert DemoRules.nextMoney(800,true,0,DemoRules.Result.T_CLEAR)==4050;
        assert DemoRules.nextMoney(0,false,1,DemoRules.Result.T_CLEAR)==1900;
        assert DemoRules.nextMoney(500,false,4,DemoRules.Result.CT_CLEAR)==3900;
        assert DemoRules.nextMoney(15000,true,0,DemoRules.Result.T_OBJECTIVE)==16000;
        assert DemoRules.nextMoney(0,true,0,DemoRules.Result.CT_OBJECTIVE)==3500;
        assert DemoRules.nextMoney(0,false,1,DemoRules.Result.CT_OBJECTIVE)==2500;
        assert DemoRules.compensation(true,3)==1&&DemoRules.compensation(false,4)==4;
        assert DemoRules.tempo(1500,5,5,false)==PersonalOrders.Pace.NORMAL;
        assert DemoRules.tempo(1500,5,5,true)==PersonalOrders.Pace.QUIET;
        assert DemoRules.tempo(1500,2,5,false)==PersonalOrders.Pace.QUIET;
        assert DemoRules.tempo(1500,5,2,false)==PersonalOrders.Pace.RUSH;
        assert DemoRules.tempo(100,2,5,true)==PersonalOrders.Pace.RUSH;
        assert DemoRules.preserve(true,false,79,80,1,1,false);
        assert DemoRules.preserve(true,false,159,80,1,3,true);
        assert !DemoRules.preserve(true,false,159,80,1,2,true);
        assert !DemoRules.preserve(true,false,159,80,1,3,false);
        assert !DemoRules.preserve(true,false,400,80,1,4,true);
        assert !DemoRules.preserve(true,true,30,80,1,4,true);
        assert !DemoRules.preserve(false,false,30,80,1,4,true);
        assert !DemoRules.preserve(true,false,30,80,1,0,true);
        int priorTotal=Integer.MAX_VALUE,priorLate=Integer.MAX_VALUE;
        for(var d:Difficulty.values()){
            int[] weights=new int[4];
            for(int roll=0;roll<100;roll++)weights[d.movement(roll).ordinal()]++;
            int[] expected=switch(d){
                case EASY -> new int[]{35,35,20,10};
                case NORMAL -> new int[]{15,40,25,20};
                case HARD -> new int[]{5,35,30,30};
            };
            assert Arrays.equals(weights,expected);
            var motion=new Random(71);
            for(int i=0;i<1000;i++){
                int interval=d.movementTicks(motion);
                assert interval>=20&&interval<=40;
            }
            System.out.println("PASS "+d+" movement "+Arrays.toString(weights)+" interval 20..40");
            var rng=new Random(52);
            int total=0,late=0;
            for(int i=0;i<10000;i++){
                int urgent=d.urgent(rng);
                assert urgent>=2&&urgent<=8;
                int ticks=d.reaction(rng);
                assert ticks>=d.minDelay&&ticks<=2*d.maxDelay;
                total+=ticks;
                if(ticks>d.maxDelay)late++;
            }
            assert total<priorTotal&&late<priorLate&&late>0;
            priorTotal=total;priorLate=late;
            System.out.println("PASS "+d+" average ticks="+total/10000.0+" late="+late+"/10000");
        }
        System.out.println("PASS demo clock, elimination, objective precedence, savings, money and difficulty");
    }
    private static void rotation(){
        var intel=new DustStrategy();
        var focus=new Focus();
        var scout=UUID.randomUUID();
        intel.begin(0);
        intel.update(0,Set.of(265,267,269,271,273));
        intel.sight(271,"D7534","aGate",scout,0);
        intel.sight(271,"D7547","aGate",scout,47);
        assert focus.support(intel,intel.fresh(47),47,"aGate").equals("aGate")&&!focus.urgent;
        intel.sight(267,"D7534","aGate",scout,48);
        assert focus.support(intel,intel.fresh(50),50,"aGate").equals("aGate")&&focus.urgent;
        intel.sight(271,"D7525","aGate",scout,98);
        intel.update(100,Set.of(265,267,269,273));
        intel.lost("aLong",150);
        intel.update(530,Set.of(265,267,269,273));
        assert intel.fresh(530).isEmpty();
        assert lane(focus.support(intel,intel.fresh(530),530,null)).equals("A")&&focus.urgent;
        var late=new Focus();
        assert lane(late.support(intel,List.of(),530,null)).equals("A")&&late.urgent;
        intel.sight(269,"D590","bSite",scout,535);
        intel.sight(273,"D1424","bUpper",scout,536);
        assert focus.support(intel,intel.fresh(540),540,"bSite").equals("bSite");
        assert focus.support(intel,List.of(),900,null)==null;
        intel.begin(1000);intel.update(1001,Set.of(265,267,269,273));
        intel.lost("bUpper",1010);
        assert new Focus().support(intel,List.of(),1015,null).equals("bUpper");
        assert new Focus().support(intel,List.of(),1240,null)==null;
        System.out.println("PASS A gate pair, dead opponent, lost observer, late listener, B correction and expiry");
    }
    private static void strategy(){
        var ct=new DustStrategy();
        ct.begin(10);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ct.sight(42,"N030","aSite",a,18);ct.sight(42,"N031","aSite",b,19);
        ct.sight(42,"N017","bSite",a,17);
        ct.update(20,Set.of(42,43,44));
        assert ct.unknown(20)==2&&ct.fresh(20).size()==1&&ct.fresh(20).get(0).key().equals("N031");
        ct.sight(43,"N017","bSite",a,20);
        assert ct.unknown(21)==1;
        ct.update(22,Set.of(42));
        assert ct.unknown(22)==0&&ct.fresh(22).size()==1;
        ct.update(79,Set.of(42));
        assert ct.fresh(79).isEmpty()&&ct.unknown(79)==1&&ct.risk("A",79)>0;
        ct.update(179,Set.of(42));
        assert ct.risk("A",179)==0;
        System.out.println("PASS duplicate and out-of-order sightings, unlocated opponents, removal and expiry");
        var left=new Focus();
        var right=new Focus();
        ct.begin(180);
        ct.update(181,Set.of(42,43,44,45));
        ct.sight(42,"N030","aSite",a,181);
        ct.sight(43,"N017","bSite",b,181);
        assert left.support(ct,ct.fresh(181),181,"aSite").equals("aSite")&&!left.urgent;
        assert right.support(ct,ct.fresh(181),181,"bSite").equals("bSite")&&!right.urgent;
        ct.sight(44,"N031","aShort",a,182);
        assert left.support(ct,ct.fresh(182),182,"aSite").equals("aSite")&&left.urgent;
        assert right.support(ct,ct.fresh(182),182,"bSite").equals("aSite")&&right.urgent;
        ct.lost("aSite",200);
        assert right.support(ct,ct.fresh(260),260,null).equals("aSite");
        assert right.support(ct,ct.fresh(580),580,null).equals("aSite");
        assert right.support(ct,ct.fresh(720),720,null)==null;
        ct.begin(721);
        assert ct.fresh(721).isEmpty()&&ct.risk("aSite",721)==0;
        System.out.println("PASS independent focus, strong sighting, local memory, expiry and round reset");
    }
    private static void modules(DustMap m){
        var posts=DefensePlan.posts;
        int[] ringCount=posts.stream().mapToInt(p->p.circles().size()).toArray();
        assert Arrays.equals(ringCount,new int[]{6,3,4,3,5});
        var cells=new HashSet<String>();
        for(var post:posts)for(var ring:post.circles())for(var key:ring){
            assert cells.add(key)&&!m.excluded.contains(m.points.get(key));
            if(post.name().equals("SHORT"))assert m.zones.get(key).equals("aShort");
        }
        assert cells.size()==1250;
        assert m.areas.size()==17;
        Set<Integer> approaches=new HashSet<>();
        for(var key:cells)approaches.add(m.nearest(m.points.get(key)));
        for(var spawn:m.spawns.get("ct")){
            int start=m.nearest(spawn);
            for(int end:approaches)assert start==end||!m.route(start,end,Set.of(),v->0).isEmpty();
        }
        System.out.println("PASS CT spawn links to "+approaches.size()+" nearest defense nodes");
        System.out.println("PASS defense circles "+Arrays.toString(ringCount)+" unique cells="+cells.size());
        int[] splits=new int[6];
        for(int roll=0;roll<100;roll++)splits[5-DefensePlan.aCount(5,roll)]++;
        assert Arrays.equals(splits,new int[]{0,5,55,35,5,0});
        for(int size=1;size<=6;size++)for(int roll=0;roll<100;roll++){
            var slots=DefensePlan.formation(size,roll,roll,99-roll);
            assert slots.size()==size;
            for(var post:slots){
                int n=(int)slots.stream().filter(k->post.a()==k.a()).count();
                if(n==1)assert Set.of("PLATFORM","B").contains(post.name());
                else assert Math.abs(Collections.frequency(slots,post)-post.weight()*n/100.0)<1;
            }
        }
        for(var post:posts){
            int hits=0;
            var directions=new LinkedHashMap<String,Integer>();
            for(int i=0;i<100;i++){
                if(OpeningPush.draw(post,2,i,0)!=null)hits++;
                assert OpeningPush.draw(post,1,i,0)==null;
                String route=OpeningPush.draw(post,2,0,i);
                if(route!=null)directions.merge(route,1,Integer::sum);
            }
            assert hits==post.chance()&&directions.equals(post.to());
        }
        var both=DefensePlan.formation(5,10,30,30);
        assert both.stream().filter(DefensePlan.Post::a).filter(post->OpeningPush.draw(post,3,0,0)!=null).count()>=2;
        assert both.stream().filter(post->!post.a()).filter(post->OpeningPush.draw(post,2,0,0)!=null).count()==2;
        var forward=new OpeningPush(posts.get(0),2,new Random(2),0);
        assert forward.active(1,1,true)&&!forward.active(65,1,true);
        System.out.println("PASS team split "+Arrays.toString(splits)+" group weights, individual push rolls, single guard and return");
        assert AttackIntent.rotate(3,0,70,90,600,360,false);
        assert !AttackIntent.rotate(3,0,70,90,400,360,false);
        assert !AttackIntent.rotate(3,0,70,90,600,360,true);
        assert !AttackIntent.rotate(1,1,150,70,600,360,false);
        for(var lane:DustLane.BACK_A)assert lane.stops.contains(lane.rally);
        for(var lane:DustLane.BACK_B)assert lane.stops.contains(lane.rally);
        assert !DustLane.DOOR.rally.equals(DustLane.WINDOW.rally);
        var marks=UtilityPlan.triggers;
        assert marks.size()==8&&marks.stream().filter(t->t.item().equals("flashbang")).count()==4;
        assert marks.stream().mapToInt(t->t.cells().size()).sum()==1410;
        var raw=TacticData.load("utility");
        try(var bytes=DustMap.class.getResourceAsStream("/minestrike-bots-dust2.json")){
            var hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes.readAllBytes());
            assert HexFormat.of().formatHex(hash).equals(raw.get("mapHash").getAsString());
        }catch(Exception e){throw new AssertionError(e);}
        for(int i=0;i<marks.size();i++){
            var rule=marks.get(i);
            var data=raw.getAsJsonArray("rules").get(i).getAsJsonObject();
            var point=data.getAsJsonObject("target");
            var goal=m.points.get(rule.target());
            assert goal.equals(new Vec3(point.get("x").getAsDouble(),point.get("y").getAsDouble(),point.get("z").getAsDouble()));
            var pick=new UtilityPlan.Choice(rule.target(),rule.item(),rule,null);
            if(rule.item().equals("flashbang"))assert UtilityPlan.heights(true,100).stream().allMatch(h->h>2);
            assert !rule.matches("N001",true,true,"");
            for(String cell:rule.cells()){
                assert m.cell(m.points.get(cell)).equals(cell);
                assert rule.matches(cell,false,false,"")==Set.of(0,1,2,3,4).contains(i);
                assert rule.matches(cell,true,false,"")==Set.of(1,5,7).contains(i);
                assert rule.matches(cell,true,true,"")==Set.of(1,5,6,7).contains(i);
            }
            var visit=new UtilityPlan(null);
            for(int k=0;k<30;k++)assert visit.available(rule);
            visit.released(pick,100);
            assert !visit.available(rule);
            assert !visit.ready(159)&&visit.ready(160);
            visit.updateVisit("outside");
            assert visit.available(rule);
        }
        assert marks.get(1).cells().stream().noneMatch(c->m.points.get(c).m_82557_(m.points.get(marks.get(1).target()))<=256);
        for(boolean side:new boolean[]{true,false}){
            Random draw=new Random(789);
            int he=0,fire=0,combined=0;
            for(int i=0;i<20000;i++){
                var chosen=PersonalShop.extras(side,draw);
                boolean h=chosen.contains("hegrenade"),f=chosen.contains(side?"incendiary":"molotov");
                assert !chosen.contains(side?"molotov":"incendiary");
                if(h)he++;
                if(f)fire++;
                if(h&&f)combined++;
            }
            assert Math.abs(he-12000)<300&&Math.abs(fire-9000)<300&&Math.abs(combined-5400)<300;
            System.out.println("PASS: 20000 supply rolls, ct="+side+" HE="+he+" fire="+fire+" both="+combined);
        }
        assert UtilityPlan.reaction(false,0,true,Set.of("molotov","hegrenade"))==null;
        assert UtilityPlan.reaction(true,0,true,Set.of("incendiary","hegrenade"))==null;
        assert "hegrenade".equals(UtilityPlan.reaction(true,1,false,Set.of("hegrenade")));
        assert "molotov".equals(UtilityPlan.reaction(false,1,false,Set.of("molotov")));
        assert "incendiary".equals(UtilityPlan.reaction(true,1,false,Set.of("incendiary")));
        assert !UtilityPlan.area(m,"N019").equals(UtilityPlan.area(m,"N105"));
        assert !UtilityPlan.cooldown(m,"N019","flashbang").equals(UtilityPlan.cooldown(m,"N019","smokegrenade"));
        assert !UtilityPlan.cooldown(m,"N019","flashbang").equals(UtilityPlan.cooldown(m,"N105","flashbang"));
        var window=new UtilityPlan(null);
        var fire=new UtilityPlan.Choice("N181","molotov",null,null);
        var heChoice=new UtilityPlan.Choice("N038","hegrenade",null,null);
        var first=Map.of("molotov",new UtilityPlan.Option(fire,6));
        var changed=Map.of("hegrenade",new UtilityPlan.Option(heChoice,8));
        assert window.choose(first,new Random(1))==fire;
        for(int n=0;n<30;n++)assert window.choose(first,new Random(n))==null;
        assert window.choose(changed,new Random(1))==heChoice;
        var wait=new UtilityPlan(null);
        assert wait.choose(first,new Random(4096))==null;
        assert wait.choose(first,new Random(1))==null;
        System.out.println("PASS: fixed marks independent, release-only consumption, single draw including wait, type-specific cooldown and 3s recovery");
        assert UtilityPlan.reaction(true,2,true,Set.of("hegrenade","incendiary")).equals("hegrenade");
        assert UtilityPlan.reaction(false,1,true,Set.of("molotov")).equals("molotov");
        assert UtilityPlan.reaction(true,1,true,Set.of("incendiary")).equals("incendiary");
        assert UtilityPlan.reaction(false,1,false,Set.of("decoy"))==null;
        System.out.println("PASS utility triggers, reactions and distinct entry coverage");
        var sync=new RetakeSync();
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        for(int i=0;i<=142;i++){
            sync.report(b,new RetakeSync.Arrival("WINDOW",i,60,400,i>=60,false,false));
            sync.report(c,new RetakeSync.Arrival("LOWER",i,142,400,i>=142,false,false));
            sync.report(a,new RetakeSync.Arrival("DOOR",i,i,300,true,false,true));
            assert sync.waiting(a,i);
            if(i<142)assert sync.release()<0;
        }
        assert sync.release()==146&&sync.waiting(a,145)&&!sync.waiting(b,146);
        sync.report(c,new RetakeSync.Arrival("DOOR",143,174,400,false,false,false));
        assert sync.release()<0;
        sync.clearAbsent(Set.of(a,b),144);
        sync.report(a,new RetakeSync.Arrival("DOOR",144,144,300,true,false,true));
        assert sync.release()==148;
        sync.reset();
        sync.report(b,new RetakeSync.Arrival("WINDOW",0,150,200,false,false,false));
        sync.report(a,new RetakeSync.Arrival("DOOR",0,0,80,true,false,true));
        sync.report(a,new RetakeSync.Arrival("DOOR",6,6,80,true,false,true));
        assert sync.release()==10&&sync.reason().equals("late");
        sync.reset();
        sync.report(a,new RetakeSync.Arrival("DOOR",50,50,50,true,false,true));
        assert sync.released(50)&&sync.reason().equals("deadline");
        sync.reset();
        sync.report(b,new RetakeSync.Arrival("WINDOW",0,20,100,false,true,false));
        sync.report(a,new RetakeSync.Arrival("DOOR",0,0,80,true,false,true));
        sync.report(a,new RetakeSync.Arrival("DOOR",7,7,80,true,false,true));
        assert sync.release()==11&&sync.reason().equals("blocked");
        sync.releaseNow(8,"contact");
        assert sync.released(8)&&sync.reason().equals("contact");
        System.out.println("PASS delayed arrival, changed route, death, deadline, stalled peer and contact");
    }
}
