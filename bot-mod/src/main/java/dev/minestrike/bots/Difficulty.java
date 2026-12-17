package dev.minestrike.bots;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

enum Difficulty {
    EASY(9,16,24, new Timing(6,3,48), new Hearing(6,0), new Weights(35,35,20,10),
        new Accuracy(1.8,1.5,12,18,4,6,.15,.08,.61,.05,.022)),
    NORMAL(5,10,11, new Timing(4,2,38), new Hearing(8,3), new Weights(15,40,25,20),
        new Accuracy(1,1,7,11,2,4,.10,.05,.78,.069,.023)),
    HARD(2,6,4, new Timing(2,1,28), new Hearing(10,6), new Weights(5,35,30,30),
        new Accuracy(.55,.65,3,6,1,2,.05,.03,.84,.11,.0215));

    enum Movement { STAND, STRAFE, RUN, JUMP }
    private record Timing(int urgent,int orient,int glance){}
    record Hearing(int sectors,int extraTicks){}
    private record Weights(int stand,int strafe,int run,int jump){
        Weights {
            if(stand+strafe+run+jump!=100)throw new IllegalArgumentException("移动权重之和应为 100");
        }
    }
    final int minDelay,maxDelay;
    private final int miss;
    private final Timing timing;
    final Hearing hearing;
    private final Weights weights;
    final Accuracy accuracy;

    Difficulty(int min,int max,int miss,Timing timing,Hearing hearing,Weights weights,Accuracy accuracy){
        minDelay=min;maxDelay=max;this.miss=miss;
        this.timing=timing;this.hearing=hearing;this.weights=weights;this.accuracy=accuracy;
    }
    int urgent(Random rng){return urgent(rng,null,false,false);}
    int urgent(Random rng,String hero){return urgent(rng,hero,false,false);}
    int urgent(Random rng,String hero,boolean holdingSniper,boolean weakMatch){
        return StarHero.reactionTicks(timing.urgent+rng.nextInt(3),hero,holdingSniper,weakMatch);
    }
    int orient(Random rng){return orient(rng,null,false,false);}
    int orient(Random rng,String hero){return orient(rng,hero,false,false);}
    int orient(Random rng,String hero,boolean holdingSniper,boolean weakMatch){
        return StarHero.reactionTicks(timing.orient+rng.nextInt(2),hero,holdingSniper,weakMatch);
    }
    int glance(Random rng){return timing.glance+rng.nextInt(38);}
    int reaction(Random rng){return reaction(rng,null,false,false);}
    int reaction(Random rng,String hero){return reaction(rng,hero,false,false);}
    int reaction(Random rng,String hero,boolean holdingSniper,boolean weakMatch){
        int ticks=minDelay+rng.nextInt(maxDelay-minDelay+1)+(rng.nextInt(100)<miss?maxDelay:0);
        return StarHero.reactionTicks(ticks,hero,holdingSniper,weakMatch);
    }
    Movement movement(int roll){
        if(roll<weights.stand)return Movement.STAND;
        if(roll<weights.stand+weights.strafe)return Movement.STRAFE;
        return roll<100-weights.jump?Movement.RUN:Movement.JUMP;
    }
    Movement movement(int roll,String hero){
        if(StarHero.preferMoveWhileShooting(hero)&&roll<weights.stand)
            roll=weights.stand+roll%Math.max(1,100-weights.stand);
        return movement(roll);
    }
    int movementTicks(Random rng){return 20+rng.nextInt(21);}

    record Accuracy(double initial,double steady,int minSettle,int maxSettle,int minLag,int maxLag,
                    double individual,double round,double height,double base,double perBlock){
        double scale(int elapsed,int settle,double talent,double form){
            double error=initial+(steady-initial)*Math.min(1,(double)elapsed/settle);
            return error/((1+individual*talent)*(1+round*form));
        }
    }
    static final class Aim {
        private final Random random;
        private final Vec3[] history=new Vec3[EASY.accuracy.maxLag+2];
        private final double talent,form;
        private final String hero;
        private Difficulty level;
        private long lastTick;
        private int target,age,settle,lag;
        private double x,y;
        Aim(double talent,Random random){
            this.talent=talent;this.random=random;hero=null;form=random.nextDouble()*2-1;
        }
        Aim(double talent,Random random,String hero,int round){
            this.talent=talent;this.random=random;this.hero=hero;form=StarHero.form(hero,round,random);
        }
        void clear(){level=null;}
        Vec3 sample(Difficulty difficulty,long tick,int id,Vec3 eye,Vec3 feet,double height){
            return sample(difficulty,tick,id,eye,feet,height,false,false);
        }
        Vec3 sample(Difficulty difficulty,long tick,int id,Vec3 eye,Vec3 feet,double height,
                    boolean holdingSniper,boolean weakMatch){
            var a=StarHero.accuracy(difficulty,hero,holdingSniper,weakMatch);
            if(level!=difficulty||target!=id||tick!=lastTick+1){
                level=difficulty;target=id;age=0;
                settle=random.nextInt(a.minSettle,a.maxSettle+1);
                lag=random.nextInt(a.minLag,a.maxLag+1);
                x=random.nextGaussian();y=random.nextGaussian();
            }else{
                age++;
                double keep=1-1./settle,noise=Math.sqrt(1-keep*keep);
                x=keep*x+noise*random.nextGaussian();
                y=keep*y+noise*random.nextGaussian();
            }
            lastTick=tick;
            history[age%history.length]=feet.m_82520_(0,height*a.height,0);
            int frame=Math.max(0,age-lag);
            Vec3 point=history[frame%history.length];
            if(frame>0){
                Vec3 step=point.m_82546_(history[(frame-1)%history.length]);
                point=point.m_82520_(step.f_82479_*lag,0,step.f_82481_*lag);
            }
            Vec3 delta=point.m_82546_(eye);
            double horizontal=Math.max(.001,Math.hypot(delta.f_82479_,delta.f_82481_));
            double scale=a.scale(age,settle,talent,form);
            double offset=x*scale*(a.base+a.perBlock*point.m_82554_(eye))/horizontal;
            return point.m_82520_(-delta.f_82481_*offset,y*scale*.22,delta.f_82479_*offset);
        }
    }
}
