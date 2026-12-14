package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.Vec3;

final class DustStrategy {
    record Intel(int entity,String key,String zone,UUID observer,long tick){}
    private final Map<Integer,Intel> seen=new HashMap<>();
    private final Map<String,Integer> losses=new HashMap<>();
    private record Loss(String zone,long tick,boolean contact){}
    private Loss loss;
    private long start;
    int alive;
    void begin(long now){
        seen.clear();losses.clear();loss=null;start=now;alive=0;
    }
    void sight(int entity,String key,String zone,UUID observer,long tick){
        var prev=seen.get(entity);
        if(tick<start||prev!=null&&tick<prev.tick())return;
        seen.put(entity,new Intel(entity,key,zone,observer,tick));
    }
    void update(long now,Set<Integer> opponents){
        alive=opponents.size();
        seen.values().removeIf(i->now-i.tick()>=160||i.entity()>=0&&!opponents.contains(i.entity()));
    }
    List<Intel> fresh(long now){return seen.values().stream().filter(i->i.tick()<=now&&now-i.tick()<60).toList();}
    int unknown(long now){
        return Math.max(0,alive-(int)fresh(now).stream().filter(i->i.entity()>=0).count());
    }
    List<Vec3> danger(DustMap map){return seen.values().stream().map(i->map.points.get(i.key())).toList();}
    void lost(String zone,long tick){
        losses.merge(zone,1,Integer::sum);
        String direction=lane(zone);
        boolean contact=seen.values().stream().anyMatch(i->i.entity()>=0&&lane(i.zone()).equals(direction)&&tick-i.tick()<=120);
        if(contact||loss==null||!loss.contact()||tick-loss.tick()>=500)loss=new Loss(zone,tick,contact);
    }
    static String lane(String zone){
        return switch(zone){
            case "aGate","aLong","aShort","aSite","aRamp"->"A";
            case "bSite","bDoor","bUpper","bOutside"->"B";
            default->"mid";
        };
    }
    static boolean matches(String focus,String zone){
        return focus.equals(zone)||focus.equals(lane(zone))||focus.equals("aLong")&&zone.equals("aGate");
    }
    double risk(String focus,long now){
        double value=0;
        for(var i:seen.values())if(matches(focus,i.zone()))value+=Math.max(0,1-(now-i.tick())/160.0);
        for(var e:losses.entrySet())if(matches(focus,e.getKey()))value+=e.getValue()*.35;
        return value;
    }
    static final class Focus {
        private String zone;
        private long until,latest=-1;
        boolean urgent,rotate;
        String support(DustStrategy intel,List<Intel> reports,long now,String preferred){
            var loss=intel.loss;
            if(loss!=null&&loss.tick()>latest&&intel.alive>0){
                latest=loss.tick();
                until=latest+(loss.contact()?500:180);
                urgent=true;rotate=!lane(loss.zone()).equals("mid");
                zone=loss.zone();
            }
            long newest=-1;
            String next=null;
            for(String direction:List.of("A","B","mid")){
                long last=-1;
                int count=0;
                String target=null;
                boolean site=false;
                for(var i:reports){
                    if(i.entity()<0||!lane(i.zone()).equals(direction))continue;
                    count++;
                    if(i.zone().endsWith("Site"))site=true;
                    if(i.tick()>last){last=i.tick();target=i.zone();}
                }
                if(count<2||last<=newest)continue;
                newest=last;
                if(site)next=direction.toLowerCase(Locale.ROOT)+"Site";
                else if(zone!=null&&reports.stream().anyMatch(i->i.zone().equals(zone))&&lane(zone).equals(direction))next=zone;
                else next=target;
            }
            if(next!=null&&newest>=latest){
                boolean same=urgent&&zone!=null&&lane(zone).equals(lane(next));
                latest=newest;
                until=Math.max(same?until:0,newest+240);
                urgent=true;rotate=!lane(next).equals("mid");
                return zone=next;
            }
            if(urgent&&now<until&&intel.alive>0)return zone;
            rotate=false;
            urgent=intel.alive==1&&!reports.isEmpty();
            if(reports.isEmpty())return zone=null;
            if(zone!=null&&preferred!=null&&lane(zone).equals(lane(preferred))
                    &&reports.stream().anyMatch(i->i.zone().equals(zone)))return zone;
            return zone=preferred;
        }
    }
}
