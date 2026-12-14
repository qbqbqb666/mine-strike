package dev.minestrike.bots;

import java.util.*;
import static dev.minestrike.bots.DustStrategy.*;
import net.minecraft.world.phys.Vec3;

public final class DustTest {
    public static void main(String[] args) {
        var m=DustMap.get();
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
        int[] intents=new int[DustLane.Intent.values().length];
        for(int i=0;i<100;i++)intents[DustLane.Intent.draw(i).ordinal()]++;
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
        for(var d:DemoRules.Difficulty.values()){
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
}
