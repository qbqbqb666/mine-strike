package dev.minestrike.bots;

import java.util.*;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.phys.Vec3;

enum DustLane {
    RAMP(21.75,"N024","N026","N149","N027","N028","N029"),
    RAMP_BOX(16.75,"N024","N026","N149","N230","N282"),
    CT_BOX(21.75,"N024","N025","N114","N143"),
    MID_BOX(18.75,"N046","N331","N257"),
    MID_SHORT(8,"N046","N038","N257"),
    LONG_LOOP(13,"N046","N058","N061","N027","N028"),
    DOOR(55,"N019","N139"),
    WINDOW(30,"N105","N315"),
    LOWER(15,"N154","N050","N270"),
    LONG(60,"N058","N061"),
    SHORT(40,"N038","N257"),
    UPPER(65,"N008","N270"),
    MID_DOOR(20,"N046","N212","N019","N139");

    static final List<DustLane> BACK_A=List.of(RAMP,RAMP_BOX,CT_BOX,MID_BOX,MID_SHORT,LONG_LOOP);
    static final List<DustLane> BACK_B=List.of(DOOR,WINDOW,LOWER);
    static final List<DustLane> OPEN_A=List.of(LONG,SHORT);
    static final List<DustLane> OPEN_B=List.of(UPPER,MID_DOOR,LOWER);
    final double weight;
    final List<String> stops;

    DustLane(double weight,String... stops){
        this.weight=weight;
        this.stops=List.of(stops);
    }
    enum Intent {
        GROUP,SPLIT,MIDDLE,OTHER,SLOW;
        static Intent draw(int roll){
            return roll<45?GROUP:roll<65?SPLIT:roll<80?MIDDLE:roll<95?OTHER:SLOW;
        }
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
