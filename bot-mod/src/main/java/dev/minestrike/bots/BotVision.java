package dev.minestrike.bots;

import club.pisquad.minecraft.csgrenades.network.message.FlashbangEffectData;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class BotVision {
    private record Notice(long ready,long last,boolean urgent){}
    final Map<Integer,Notice> noticed=new HashMap<>();
    long blindUntil;
    private long clearAt;
    private long nextGroupScan;
    final CornerSweep corners=new CornerSweep();
    Vec3 pendingLook;
    private final TestBot bot;
    private final PersonalAI ai;

    BotVision(TestBot bot,PersonalAI ai){this.bot=bot;this.ai=ai;}
    void clear(){
        corners.reset();noticed.clear();blindUntil=clearAt=nextGroupScan=0;pendingLook=null;
        bot.flashUntil(0);
    }
    void flash(Vec3 center,long now){
        bot.player.syncPose();
        var effect=FlashbangEffectData.Companion.create(bot.m_9236_(),center,bot.player);
        if(effect.getEffectSustain()<=0)return;
        int ticks=(effect.getEffectAttack()+effect.getEffectSustain()+49)/50;
        blindUntil=Math.max(blindUntil,now+ticks);
        clearAt=Math.max(clearAt,now+ticks+(effect.getEffectDecay()+49)/50);
        bot.flashUntil(clearAt);
        corners.reset();noticed.clear();pendingLook=null;ai.dirty=true;
        ai.focusUntil=0;bot.shooting=false;bot.actions.tracked=null;
        ai.report("flashed",Integer.toString(ticks));
    }
    boolean blocked(LivingEntity e){
        long now=ai.now();
        if(now<blindUntil)return true;
        if(now<clearAt){
            double range=viewDistance()*(now-blindUntil+1)/(clearAt-blindUntil);
            if(bot.m_20280_(e)>range*range)return true;
        }
        return ai.personal!=null&&ai.personal.room.dust!=null
            &&ai.personal.room.dust.obscured(bot.m_146892_(),e.m_146892_());
    }
    double viewDistance(){
        return bot.m_9236_().m_7654_().m_6846_().m_11312_()*16.0;
    }
    boolean clearSight(LivingEntity e){
        if(e.m_9236_()!=bot.m_9236_() || bot.m_20280_(e)>Math.pow(viewDistance(),2) || blocked(e))return false;
        var eye=bot.m_146892_();
        var target=e.m_146892_();
        if(eye.m_82557_(target)>128*128){
            var step=target.m_82546_(eye).m_82541_().m_82490_(8);
            for(var p=eye; p.m_82557_(target)>64; p=p.m_82549_(step))
                if(!bot.m_9236_().m_46805_(net.minecraft.core.BlockPos.m_274446_(p)))return false;
        }
        return DustWatch.clear(bot,eye,target);
    }
    private boolean visible(LivingEntity e){
        if(!ai.participant(e))return false;
        var delta=e.m_146892_().m_82546_(bot.m_146892_()).m_82541_();
        return bot.m_20252_(1).m_82526_(delta)>=0.25&&clearSight(e);
    }
    private boolean opponent(LivingEntity e){
        if(bot.team().equals(TestSessions.team(e))||!visible(e))return false;
        corners.reset();
        if(ai.difficulty==null)return true;
        long t=ai.now();
        int id=e.m_19879_();
        boolean urgent=ai.hitDirection!=null||bot.m_20280_(e)<=36||t<ai.focusUntil&&id==ai.focusId;
        Notice n=noticed.get(id);
        long ready=n==null||t-n.last>6?t+ai.difficulty.reaction(ai.perception,ai.hero(),ai.holdingSniper(),ai.weakMatch()):n.ready;
        if(urgent&&(n==null||!n.urgent||t-n.last>6)){
            long start=ai.hitDirection==null?t:Math.max(t-6,ai.hurtAt);
            ready=Math.min(ready,start+ai.difficulty.urgent(ai.perception,ai.hero(),ai.holdingSniper(),ai.weakMatch()));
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
            var visible=bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(viewDistance()),this::opponent);
            var selected=visible.contains(previous)?previous:visible.stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null);
            for(var e:visible)if(e!=selected)ai.sighting(e);
            return selected;
        }
        if(previous!=null&&opponent(previous))return previous;
        return planning?bot.m_9236_().m_6443_(LivingEntity.class,bot.m_20191_().m_82400_(viewDistance()),this::opponent)
            .stream().min(Comparator.comparingDouble(bot::m_20280_)).orElse(null):null;
    }
}
