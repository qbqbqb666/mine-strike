package dev.minestrike.bots;

import java.util.Random;
import com.phasetranscrystal.blockoffensive.map.CSGameMap.WinnerReason;
import dev.minestrike.bots.PersonalOrders.Pace;

final class DemoRules {
    enum Difficulty {
        EASY(9,16,24), NORMAL(5,10,11), HARD(2,6,4);
        final int minDelay,maxDelay,miss;
        Difficulty(int min,int max,int miss){minDelay=min;maxDelay=max;this.miss=miss;}
        int urgent(Random rng){return 2+(2-ordinal())*2+rng.nextInt(3);}
        int orient(Random rng){return 1+(2-ordinal())+rng.nextInt(2);}
        int glance(Random rng){return 28+(2-ordinal())*10+rng.nextInt(38);}
        int reaction(Random rng){
            return minDelay+rng.nextInt(maxDelay-minDelay+1)+(rng.nextInt(100)<miss?maxDelay:0);
        }
    }
    enum Result {
        T_CLEAR("t","CT 全员出局",WinnerReason.ACED), CT_CLEAR("ct","T 全员出局",WinnerReason.ACED),
        CT_TIME("ct","时间到",WinnerReason.TIME_OUT), CT_OBJECTIVE("ct","拆除完成",WinnerReason.DEFUSE_BOMB),
        T_OBJECTIVE("t","倒计时结束",WinnerReason.DETONATE_BOMB);
        final String winner,reason;
        final WinnerReason award;
        Result(String side,String reason,WinnerReason award){winner=side;this.reason=reason;this.award=award;}
    }
    static Result result(int t,int ct,boolean planted,boolean resolved,boolean defused,boolean expired){
        if(planted&&resolved)return defused?Result.CT_OBJECTIVE:Result.T_OBJECTIVE;
        if(ct==0)return Result.T_CLEAR;
        if(planted)return null;
        if(t==0)return Result.CT_CLEAR;
        return expired?Result.CT_TIME:null;
    }
    static boolean preserve(boolean equipped,boolean committed,long remaining,int needed,int friends,int opponents,boolean lowFunds){
        if(!equipped||committed||opponents<=0||remaining<=0)return false;
        if(remaining<needed)return true;
        return lowFunds&&opponents>=friends+2&&remaining<needed+100;
    }
    static int compensation(boolean win,int factor){
        return win?Math.max(0,factor-2):Math.min(4,factor+1);
    }
    static int nextMoney(int left,boolean win,int factor,Result result){
        int award=win?result.award.winMoney:1400+factor*500+(result==Result.CT_OBJECTIVE?600:0);
        return Math.min(16000,Math.max(0,left)+award);
    }
    static Pace tempo(long remaining,int friends,int opponents,boolean contact){
        if(remaining<360||friends>=opponents+2&&opponents>0)return Pace.RUSH;
        if(opponents>=friends+2||contact)return Pace.QUIET;
        return Pace.NORMAL;
    }
    private DemoRules(){}
}
