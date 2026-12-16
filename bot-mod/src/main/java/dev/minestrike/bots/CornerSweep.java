package dev.minestrike.bots;

import net.minecraft.world.phys.Vec3;

final class CornerSweep {
    private Vec3 previous,forward,target,other;
    private long last,until,recheck;
    private int covered;
    void reset(){previous=forward=target=other=null;covered=0;last=until=recheck=0;}
    private static Vec3 side(Vec3 eye,Vec3 dir,int sign,double depth){
        return eye.m_82520_(dir.f_82479_*.9-sign*dir.f_82481_*depth,0,
                dir.f_82481_*.9+sign*dir.f_82479_*depth);
    }
    boolean look(TestBot bot,BotActions actions,long tick){
        var eye=bot.m_146892_();
        if(tick-last>4||previous!=null&&eye.m_82557_(previous)>9)reset();
        last=tick;
        if(previous==null){previous=eye;return false;}
        Vec3 step=eye.m_82546_(previous);
        if(Math.hypot(step.f_82479_,step.f_82481_)>=.28){
            Vec3 dir=new Vec3(step.f_82479_,0,step.f_82481_).m_82541_();
            if(forward!=null&&forward.m_82526_(dir)<.65)covered=0;
            int walls=0;
            for(int i=0;i<2;i++){
                int sign=i==0?-1:1;
                if(!DustWatch.clear(bot,eye,side(eye,dir,sign,3.4)))walls|=1<<i;
                else if((covered&(1<<i))!=0&&tick>=recheck){
                    Vec3 point=side(eye,dir,sign,6);
                    if(!DustWatch.clear(bot,eye,point))point=side(eye,dir,sign,3.4);
                    if(target==null){target=point;until=tick+6;}else other=point;
                }
            }
            if(target!=null&&tick>=recheck)recheck=tick+14;
            previous=eye;forward=dir;covered=walls;
        }
        if(target!=null&&(tick>=until||!DustWatch.clear(bot,eye,target))){
            target=other;other=null;until=tick+8;
        }
        if(target==null)return false;
        actions.turn(target,20);
        return true;
    }
}
