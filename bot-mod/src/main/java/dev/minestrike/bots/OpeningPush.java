package dev.minestrike.bots;

import java.util.*;

final class OpeningPush {
    final String target;
    private long until;
    private boolean arrived,finished;

    static String draw(DefensePlan.Post post,int groupSize,int roll,int direction){
        if(groupSize<=1||roll>=post.chance())return null;
        for(var e:post.to().entrySet())if((direction-=e.getValue())<0)return e.getKey();
        throw new IllegalArgumentException("前压方向权重 "+post.name());
    }
    OpeningPush(DefensePlan.Post post,int groupSize,Random rng,long now){
        target=draw(post,groupSize,rng.nextInt(100),rng.nextInt(100));
        until=now+520;
    }
    void finish(){finished=true;}
    boolean active(long now,double distanceSq,boolean valid){
        if(!valid||now>=until)finished=true;
        if(finished||target==null)return false;
        if(!arrived&&distanceSq<=4){
            arrived=true;
            until=Math.min(until,now+64);
        }
        return true;
    }
}
