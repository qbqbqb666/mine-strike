package dev.minestrike.bots;

import java.util.*;
import club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity;
import club.pisquad.minecraft.csgrenades.entity.FlashBangEntity;
import club.pisquad.minecraft.csgrenades.entity.SmokeGrenadeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import static dev.minestrike.bots.TeamDispatch.*;

final class DustRound {
    private final Room room;
    private final Set<FlashBangEntity> flashes=new HashSet<>();
    private final Map<SmokeGrenadeEntity,Set<BlockPos>> clouds=new HashMap<>();
    final DustMap map=DustMap.get();
    static final class Squad {
        final DustStrategy intel=new DustStrategy();
        final Map<String,Long> coveredUntil=new HashMap<>();
        final Set<Integer> alive=new HashSet<>();
        final List<Vec3> friends=new ArrayList<>();
        void clear(){alive.clear();friends.clear();}
    }
    private final Squad t=new Squad(),ct=new Squad();
    List<DefensePlan.Post> formation;
    final RetakeSync regroup=new RetakeSync();
    long end;
    int number;
    DustRound(Room room){this.room=room;begin();}
    private void begin(){
        formation=null;regroup.reset();
        number++;end=room.now()+(room.demo==null?2400:room.demo.duration());
        t.intel.begin(room.now());ct.intel.begin(room.now());
        t.coveredUntil.clear();ct.coveredUntil.clear();
        flashes.clear();clouds.clear();
    }
    void next(String winner){
        if(!winner.equals("t")&&!winner.equals("ct"))throw new IllegalArgumentException("下一局需指定上局胜方 t 或 ct");
        var bomb=PracticeBomb.current(room.epoch);
        if(bomb!=null&&bomb.device!=null&&!bomb.device.isDeleting())throw new IllegalStateException("当前测试目标仍在计时");
        if(room.sawDevice)PracticeBomb.close(room.epoch);
        for(var bot:room.seats.values()){
            if(bot.brain.enabled){bot.brain.close("next");bot.brain.command("ai on");}
        }
        room.finished=room.defused=room.sawDevice=false;
        room.installed=null;
        for(Side side:List.of(room.t,room.ct)){side.openBuy(room.now());side.contact=side.help=null;side.utilityAt=-1000;}
        begin();
        room.update();
    }
    Squad squad(String side){return side.equals("t")?t:ct;}
    long clock(){return Math.max(0,(end-room.now()+19)/20);}
    String status(String side){
        var intel=squad(side).intel;
        return "Dust2 #"+number+" "+(room.finished?"结束":room.installed!=null?"已安装":"进行中")
            +" 未定位="+intel.unknown(room.now())+"/"+intel.alive+" 时间="+clock();
    }
    void report(String side,int actor,String key,UUID observer,long when){
        squad(side).intel.sight(actor,key,map.zones.get(key),observer,when);
    }
    void intel(String side,String area,UUID sender){
        String zone=switch(area){case "A"->"aSite";case "B"->"bSite";default->area;};
        if(!map.areas.containsKey(zone))throw new IllegalArgumentException("未知 Dust2 区域");
        String key=map.areas.get(zone).get(0);
        report(side,-1,key,sender,room.now());
    }
    void scanStart(){t.clear();ct.clear();}
    void participant(LivingEntity entity,String side){
        Squad team=squad(side);
        team.alive.add(entity.m_19879_());
        team.friends.add(entity.m_20182_());
    }
    void death(TestBot bot){
        squad(bot.team()).intel.lost(map.zone(bot.m_20182_()),room.now());
    }
    void observe(Entity item){
        if(!(item instanceof FlashBangEntity||item instanceof SmokeGrenadeEntity)
                ||!room.official&&!room.epoch.equals(item.getPersistentData().m_128461_("MineStrikeTestSession")))return;
        if(item instanceof FlashBangEntity flash)flashes.add(flash);
        if(item instanceof SmokeGrenadeEntity smoke)clouds.computeIfAbsent(smoke,s->new HashSet<>());
    }
    boolean obscured(Vec3 from,Vec3 to){
        if(clouds.isEmpty())return false;
        int steps=Math.max(1,(int)Math.ceil(from.m_82554_(to)*2));
        Vec3 delta=to.m_82546_(from).m_82490_(1.0/steps);
        for(int i=0;i<=steps;i++){
            Vec3 p=from.m_82549_(delta.m_82490_(i));
            BlockPos cell=BlockPos.m_274561_(p.f_82479_,p.f_82480_,p.f_82481_);
            for(var cloud:clouds.values())if(cloud.contains(cell))return true;
        }
        return false;
    }
    void effects(){
        clouds.keySet().removeIf(e->!e.m_6084_());
        clouds.forEach((e,cells)->{
            var blocks=e.getSpreadBlocks();
            if(blocks.size()!=cells.size()||!cells.containsAll(blocks)){
                cells.clear();cells.addAll(blocks);
            }
        });
        flashes.removeIf(f->{
            boolean fired=f.m_20088_().m_135370_(CounterStrikeGrenadeEntity.Companion.isExplodedAccessor());
            if(fired)for(var b:room.seats.values())if(b.brain.enabled)b.brain.flash(f.m_20182_());
            return fired||!f.m_6084_();
        });
    }
    void update(){
        long now=room.now();
        regroup.clearAbsent(room.seats.keySet(),now);
        t.intel.update(now,ct.alive);ct.intel.update(now,t.alive);
        if(room.installed==null&&now>=end)room.finished=true;
    }
}
