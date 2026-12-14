package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class BotVision {
    private record Notice(long ready,long last,boolean urgent){}
    final Map<Integer,Notice> noticed=new HashMap<>();
    long blindUntil;
    private long nextGroupScan;
    Vec3 pendingLook;
    private final TestBot bot;
    private final PersonalAI ai;

    BotVision(TestBot bot,PersonalAI ai){this.bot=bot;this.ai=ai;}
    void clear(){noticed.clear();blindUntil=nextGroupScan=0;pendingLook=null;}
    void flash(Vec3 center,long now){
        Vec3 eye=bot.m_146892_(),delta=center.m_82546_(eye);
        if(eye.m_82557_(center)>=256||!DustWatch.clear(bot,eye,center)||ai.personal==null
            ||ai.personal.room.dust==null||ai.personal.room.dust.obscured(eye,center))return;
        double facing=bot.m_20252_(1).m_82526_(delta.m_82541_());
        if(facing<=0)return;
        int ticks=(int)Math.ceil(32*facing*(1-delta.m_82553_()/16));
        blindUntil=Math.max(blindUntil,now+ticks);
        noticed.clear();ai.dirty=true;
        ai.report("flashed",Integer.toString(ticks));
    }
    private boolean visible(LivingEntity e){
        if(ai.now()<blindUntil)return false;
        if(!ai.participant(e)||bot.m_20280_(e)>1600||!bot.m_142582_(e))return false;
        var delta=e.m_146892_().m_82546_(bot.m_146892_()).m_82541_();
        return bot.m_20252_(1).m_82526_(delta)>=0.25
            &&(ai.personal==null||ai.personal.room.dust==null||!ai.personal.room.dust.obscured(bot.m_146892_(),e.m_146892_()));
    }
    private boolean opponent(LivingEntity e){
        if(bot.team().equals(TestSessions.team(e))||!visible(e))return false;
        if(ai.difficulty==null)return true;
        long t=ai.now();
        int id=e.m_19879_();
        boolean urgent=ai.hitDirection!=null||bot.m_20280_(e)<=36||t<ai.focusUntil&&id==ai.focusId;
        Notice n=noticed.get(id);
        long ready=n==null||t-n.last>6?t+ai.difficulty.reaction(ai.perception):n.ready;
        if(urgent&&(n==null||!n.urgent||t-n.last>6)){
            long start=ai.hitDirection==null?t:Math.max(t-6,ai.hurtAt);
            ready=Math.min(ready,start+ai.difficulty.urgent(ai.perception));
        }
        if(t<ready&&urgent&&ai.hitDirection==null&&pendingLook==null)pendingLook=e.m_146892_();
        noticed.put(id,new Notice(ready,t,urgent));
        return t>=ready;
    }
    boolean pending(long now){
        noticed.values().removeIf(n->now-n.last>6);
        return !noticed.isEmpty();
    }
    LivingEntity scan(long now,LivingEntity previous,boolean planning){
        pendingLook=null;
        if(planning&&ai.dust!=null&&now>=nextGroupScan){
            nextGroupScan=now+4;
            var visible=bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(40),this::opponent);
            var selected=visible.contains(previous)?previous:visible.stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null);
            for(var e:visible)if(e!=selected)ai.sighting(e);
            return selected;
        }
        if(previous!=null&&opponent(previous))return previous;
        return planning?bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(40),this::opponent)
            .stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null):null;
    }
}
