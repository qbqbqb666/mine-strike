package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.fpsmatch.core.shop.FPSMShop;
import dev.minestrike.skins.*;
import net.minecraft.server.level.*;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.damagesource.DamageSource;
import java.util.*;

public final class OfficialMatch {
    private static final Map<UUID,BotPlayer> players=new LinkedHashMap<>();
    private static final Set<ServerPlayer> viewers=new HashSet<>();
    private static final TicketType<UUID> TICKET=TicketType.m_9462_("minestrike_match",UUID::compareTo);
    private static final List<ChunkPos> chunks=new ArrayList<>();
    private static CSGameMap map;
    private static TeamDispatch.Room room;
    private static boolean waiting;
    private static UUID ticket;
    private static int round;

    public static ServerPlayer account(UUID id){return players.get(id);}
    public static boolean bot(ServerPlayer p){return p instanceof BotPlayer b&&b.official();}
    public static LivingEntity actor(LivingEntity e){
        return e instanceof TestBot b&&b.player!=null&&b.player.official()?b.player:e;
    }
    public static String music(String id){
        for(var p:players.values())if(p.seat.id().toString().equals(id))return p.seat.choices().get(MusicBoxes.KEY);
        return null;
    }
    static String side(ServerPlayer p){
        if(map==null||room==null||!map.isStart||p.m_5833_()||p.m_9236_()!=room.level)return "";
        var team=map.getMapTeams().getTeamByPlayer(p).orElse(null);
        return team!=null&&(team==map.getTTeam()||team==map.getCTTeam())
            &&team.getPlayerData(p.m_20148_()).map(data->data.isLiving()).orElse(false)?team.name:"";
    }
    private static void showProfiles(){
        var online=map.getServerLevel().m_7654_().m_6846_().m_11314_();
        viewers.retainAll(online);
        for(var viewer:online)if(viewers.add(viewer))
            viewer.f_8906_.m_9829_(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(Action.ADD_PLAYER,Action.UPDATE_LISTED,Action.UPDATE_GAME_MODE),new ArrayList<>(players.values())));
    }
    public static void prepare(CSGameMap game){
        if(!MatchSeats.supported(game)||MatchSeats.bots().isEmpty()||map!=null)return;
        map=game;round=0;
        var level=map.getServerLevel();
        for(var seat:MatchSeats.bots()){
            var p=new BotPlayer(level,seat);
            players.put(seat.id(),p);
            map.getMapTeams().joinTeam(seat.side(),p);
        }
        var bounds=DustMap.get().bounds;
        ticket=UUID.randomUUID();
        for(int x=(int)bounds.a().f_82479_>>4;x<=((int)bounds.b().f_82479_>>4);x++)
            for(int z=(int)bounds.a().f_82481_>>4;z<=((int)bounds.b().f_82481_>>4);z++){
                var chunk=new ChunkPos(x,z);
                level.m_7726_().m_8387_(TICKET,chunk,2,ticket);
                chunks.add(chunk);
            }
    }
    @SuppressWarnings("unchecked")
    public static void spawn(CSGameMap game){
        if(game!=map)return;
        if(!map.isStart){stop();return;}
        hide(game);
        var level=map.getServerLevel();
        room=TeamDispatch.officialRoom(level);
        room.dust.number=++round;
        waiting=true;
        var difficulty=Difficulty.valueOf(MatchSeats.difficulty().toUpperCase(Locale.ROOT));
        for(var p:players.values()){
            map.clearPlayerInventory(p,RoundItems::expired);
            var team=map.getMapTeams().getTeamByPlayer(p).orElseThrow();
            var data=team.getPlayerData(p.m_20148_()).orElseThrow();
            var pos=data.getSpawnPointsData().getPosition();
            p.shop=(FPSMShop<ItemType>)map.getShop(p).orElseThrow();
            p.room=new TestSessions.State(map,CombatStats.settings(p),null,team.name,room.epoch,Map.of());
            var b=BotMod.BOT.get().m_20615_(level);
            b.bind(p,team.name,difficulty,round);
            b.m_7678_(pos.m_123341_()+.5,pos.m_123342_(),pos.m_123343_()+.5,team.name.equals("t")?-90:90,0);
            p.syncPose();
            if(!level.m_7967_(b))throw new IllegalStateException("无法创建 "+p.seat.name());
        }
        showProfiles();
        MatchLobby.notifyAll("");
        room.update();
        BotMod.LOG.info("[official] round={} bots={} difficulty={}",round,players.size(),difficulty);
    }
    static void tick(){
        if(map==null||room==null)return;
        if(!map.isStart){stop();return;}
        showProfiles();
        if(map.canRestTime()){
            waiting=false;
            room.dust.end=room.now()+map.getClientTime();
        }
        if(waiting||map.canRestTime())room.update();
    }
    static boolean live(TestBot bot){
        if(room==null||bot.player.body!=bot||map==null||!map.isStart)return false;
        if(map.canRestTime()){waiting=false;return true;}
        if(bot.moving||bot.actions.traveling())bot.actions.stopMove();
        bot.shooting=false;
        if(waiting&&bot.brain.enabled&&map.getShopCloseTime()>0&&!map.isClosedShop())bot.brain.waiting(room);
        return false;
    }
    public static void finishRound(CSGameMap game){
        if(map!=game||room==null)return;
        waiting=false;
        for(var p:players.values())if(p.body!=null&&p.body.brain.enabled)p.body.brain.close("round end");
    }
    public static void objective(CSGameMap game,CompositionC4Entity device){
        if(map==game&&room!=null)PracticeBomb.observe(room,device);
    }
    static void damage(LivingEntity victim,Entity attacker,float amount){
        if(map==null||!(attacker instanceof LivingEntity e)||!(victim instanceof TestBot||e instanceof TestBot))return;
        if(actor(e) instanceof ServerPlayer from&&actor(victim) instanceof ServerPlayer target){
            float before=victim.m_21223_();
            map.getMapTeams().addHurtData(from,target.m_20148_(),Math.min(amount,before));
            MatchDamage.record(target,from,before,before-amount,victim.m_21233_());
        }
    }
    static void death(TestBot b,DamageSource cause){
        var p=b.player;
        if(map==null||p==null||!p.official()||p.body!=b||side(p).isEmpty())return;
        b.brain.close("death");
        p.syncPose();
        map.handlePlayerDeathMessage(p,cause);
        var source=cause.m_7639_();
        map.handlePlayerDeath(p,source instanceof LivingEntity e?actor(e):source);
    }
    public static void hide(CSGameMap game){
        if(map!=game||room==null)return;
        finishRound(game);
        TeamDispatch.stopDemo(room.epoch);
        PracticeBomb.close(room.epoch);
        room=null;
        for(var p:players.values()){
            if(p.body!=null&&!p.body.m_213877_())p.body.m_146870_();
            p.body=null;
        }
    }
    public static void reset(CSGameMap game){if(map==game)stop();}
    static void stop(){
        if(map==null)return;
        hide(map);
        for(var chunk:chunks)map.getServerLevel().m_7726_().m_8438_(TICKET,chunk,2,ticket);
        var remove=new ClientboundPlayerInfoRemovePacket(List.copyOf(players.keySet()));
        for(var viewer:map.getServerLevel().m_7654_().m_6846_().m_11314_())
            if(viewers.contains(viewer))viewer.f_8906_.m_9829_(remove);
        viewers.clear();chunks.clear();players.clear();map=null;
    }
    private OfficialMatch(){}
}
