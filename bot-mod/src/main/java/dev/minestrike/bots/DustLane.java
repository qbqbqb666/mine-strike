package dev.minestrike.bots;

import java.util.*;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.phys.Vec3;

enum DustLane {
    RAMP,RAMP_BOX,CT_BOX,MID_BOX,MID_SHORT,LONG_LOOP,DOOR,WINDOW,LOWER,LONG,SHORT,UPPER,MID_DOOR;

    static final List<DustLane> BACK_A=List.of(RAMP,RAMP_BOX,CT_BOX,MID_BOX,MID_SHORT,LONG_LOOP);
    static final List<DustLane> BACK_B=List.of(DOOR,WINDOW,LOWER);
    static final List<DustLane> OPEN_A=List.of(LONG,SHORT);
    static final List<DustLane> OPEN_B=List.of(UPPER,MID_DOOR,LOWER);
    final double weight;
    final List<String> stops;

    final String rally;
    private static final class Table {
        static final com.google.gson.JsonObject config=TacticData.load("lanes");
    }
    DustLane(){
        var entry=Table.config.getAsJsonObject(name());
        weight=entry.get("weight").getAsDouble();
        var keys=new ArrayList<String>();
        for(var step:entry.getAsJsonArray("stops"))keys.add(step.getAsString());
        stops=List.copyOf(keys);
        rally=entry.has("rally")?entry.get("rally").getAsString():null;
        if(weight<0||stops.isEmpty()||rally!=null&&!stops.contains(rally))throw new IllegalArgumentException(name());
    }
    static DustLane draw(List<DustLane> options,double roll,ToDoubleFunction<DustLane> factor){
        double[] sums=new double[options.size()];
        double total=0;
        for(int i=0;i<options.size();i++){
            var route=options.get(i);
            total+=route.weight*factor.applyAsDouble(route);
            sums[i]=total;
        }
        for(int i=0;i<options.size();i++)if(roll*total<sums[i])return options.get(i);
        return null;
    }
    double distance(DustMap map,Vec3 from,Vec3 goal,int index){
        double length=0;
        for(int i=index;i<stops.size();i++){
            Vec3 p=map.points.get(stops.get(i));
            length+=map.distance(from,p);
            from=p;
        }
        return length+map.distance(from,goal);
    }
}
