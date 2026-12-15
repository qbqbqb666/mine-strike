package bench;

import com.google.gson.*;
import com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameHud;
import com.phasetranscrystal.blockoffensive.data.DeathMessage;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import dev.minestrike.bots.*;
import dev.minestrike.skins.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.client.Minecraft;
import java.util.*;

final class FormalCheck {
    static boolean active;
    private static java.lang.reflect.Field member(Class<?> type,String name)throws Exception{
        var field=type.getDeclaredField(name);field.setAccessible(true);return field;
    }
    private static Object field(Object o,String key)throws Exception{return member(o.getClass(),key).get(o);}
    private static List<ServerPlayer> bots(String side) {
        var map=MatchLobby.map();
        var team=side.equals("t")?map.getTTeam():map.getCTTeam();
        return team.getPlayerList().stream().map(OfficialMatch::account).filter(Objects::nonNull).toList();
    }
    private static ServerPlayer carrier() {
        return bots("t").stream().filter(p->p.m_150109_().m_18947_(BOItemRegister.C4.get())>0).findFirst().orElseThrow();
    }
    private static void effect(ServerPlayer p,String type)throws Exception{
        var level=p.m_284548_();
        var map=MatchLobby.map();
        var target=bots("ct").get(0);
        var body=(TestBot)field(target,"body");
        var owner=(TestBot)field(bots("t").get(0),"body");
        for(var side:List.of("ct","t"))for(var actor:bots(side)){
            var brain=field(field(actor,"body"),"brain");
            var command=brain.getClass().getDeclaredMethod("command",String.class);
            command.setAccessible(true);command.invoke(brain,"ai off");
        }
        for(var player:List.of(p,target))player.m_150109_().m_6211_();
        double x=102.5,offset=type.equals("he")?3.5:1;
        body.m_7678_(x+offset,18,66.5,90,0);
        p.m_8999_(level,x-offset,18,66.5,-90,0);
        for(var actor:List.of(p,body)){
            actor.m_20256_(Vec3.f_82478_);actor.m_21153_(actor.m_21233_());
        }
        if(type.equals("c4")){
            var c4=new com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity(level,x,18,18.5,bots("t").get(0),map);
            var explode=c4.getClass().getDeclaredMethod("explode");
            explode.setAccessible(true);explode.invoke(c4);
            return;
        }
        var types=club.pisquad.minecraft.csgrenades.registery.ModEntities.INSTANCE;
        var entity=switch(type){
            case "he" -> types.getHEGRENADE_ENTITY().get().m_20615_(level);
            case "fire" -> types.getINCENDIARY_ENTITY().get().m_20615_(level);
            case "molotov" -> types.getMOLOTOV_ENTITY().get().m_20615_(level);
            default -> throw new IllegalArgumentException(type);
        };
        entity.m_5602_(owner);entity.m_146884_(new Vec3(x,18.25,66.5));
        if(!level.m_7967_(entity))throw new IllegalStateException("fixture rejected");
    }
    private static void scoreEvent(String side)throws Exception{
        var map=MatchLobby.map();
        var attackers=bots(side);
        var killer=attackers.get(0);
        var helper=attackers.get(1);
        var victim=bots(side.equals("t")?"ct":"t").get(0);
        var teams=map.getMapTeams();
        teams.addHurtData(killer,victim.m_20148_(),victim.m_21233_()*.6f);
        teams.addHurtData(helper,victim.m_20148_(),victim.m_21233_()*.4f);
        teams.addHurtData(victim,attackers.get(2).m_20148_(),victim.m_21233_()*.7f);
        var inv=killer.m_150109_();
        int selected=inv.f_35977_;
        for(int i=0;i<9;i++)if(inv.m_8020_(i).m_41720_() instanceof com.tacz.guns.api.item.IGun){inv.f_35977_=i;break;}
        CSGameMap.onPlayerKilledByGun(new EntityKillByGunEvent(null,(TestBot)field(victim,"body"),(TestBot)field(killer,"body"),
            null,null,0,null,true,1,net.minecraftforge.fml.LogicalSide.SERVER));
        inv.f_35977_=selected;
        map.handlePlayerDeath(victim,killer);
        map.syncToClient();
    }
    static void run(ServerPlayer p,String[] v)throws Exception{
        active=true;
        var map=MatchLobby.map();
        var mc=Minecraft.m_91087_();
        switch(v[1]){
            case "state" -> {}
            case "effect" -> effect(p,v[2]);
            case "stale" -> {
                for(var actor:bots("t")){
                    var stack=new ItemStack(Items.f_42411_);
                    stack.m_41784_().m_128359_(RoundItems.EPOCH,"expired-test");
                    actor.m_150109_().m_36054_(stack);
                    actor.m_150109_().m_36054_(BOItemRegister.C4.get().m_7968_());
                }
            }
            case "loose" -> {
                for(var defender:bots("ct")){
                    var brain=field(field(defender,"body"),"brain");
                    var command=brain.getClass().getDeclaredMethod("command",String.class);
                    command.setAccessible(true);
                    command.invoke(brain,"ai off");
                }
                var actor=carrier();
                var body=(TestBot)field(actor,"body");
                var inv=actor.m_150109_();
                int i=0;
                while(!inv.m_8020_(i).m_150930_(BOItemRegister.C4.get()))i++;
                var drop=new ItemEntity(p.m_284548_(),body.m_20185_(),body.m_20186_()+.2,body.m_20189_(),inv.m_8020_(i).m_41620_(1));
                drop.m_32010_(36);
                p.m_284548_().m_7967_(drop);
            }
            case "site" -> {
                var body=(TestBot)field(carrier(),"body");
                var plan=field(field(body,"brain"),"personal");
                var point=(Vec3)((Map<?,?>)field(field(plan,"map"),"points")).get(field(field(plan,"job"),"node"));
                body.m_7678_(point.f_82479_,point.f_82480_,point.f_82481_,0,0);
            }
            case "stats" -> scoreEvent(v[2]);
            case "lobby" -> MatchLobby.action(p,v[2]);
            case "open" -> mc.execute(()->net.minecraft.client.KeyMapping.m_90835_(SkinClient.OPEN.getKey()));
            case "click" -> mc.execute(()->{
                if(mc.f_91080_ instanceof icyllis.modernui.mc.MuiScreen screen){
                    var f=screen.getFragment();
                    icyllis.modernui.mc.forge.MuiForgeApi.postToUiThread(()->{
                        try{
                            Object control=field(f,v[2]);
                            if(v.length>3)control=java.lang.reflect.Array.get(control,Integer.parseInt(v[3]));
                            var button=(icyllis.modernui.view.View)control;
                            if(button.isShown()&&button.isEnabled())button.performClick();
                        }catch(Exception e){throw new RuntimeException(e);}
                    });
                }
            });
            case "done" -> active=false;
            case "shot" -> mc.execute(()->net.minecraft.client.Screenshot.m_92295_(new java.io.File("."),"lobby.png",mc.m_91385_(),c->{}));
            case "close" -> mc.execute(()->mc.m_91152_(null));
            case "kill" -> {for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&b.m_6084_()&&v[2].equals(b.team()))b.m_6074_();}
            case "score" -> {map.getTTeam().setScores(Integer.parseInt(v[2]));map.getCTTeam().setScores(Integer.parseInt(v[3]));}
            case "round" -> map.startNewRound();
            case "skip" -> member(map.getClass(),"currentPauseTime").setInt(map,10000);
            default -> throw new IllegalArgumentException(v[1]);
        }
    }
    static JsonObject state(ServerPlayer p)throws Exception{
        var result=new JsonObject();
        var map=MatchLobby.map();
        result.addProperty("start",map.isStart);
        result.addProperty("humanHp",p.m_21223_());
        result.addProperty("humanMax",p.m_21233_());
        result.addProperty("planted",field(map,"c4")!=null);
        var hud=CSGameHud.getInstance().getDeathMessageHud();
        synchronized(field(hud,"queueLock")){
            for(Object line:(List<?>)field(hud,"messageQueue")){
                DeathMessage msg=(DeathMessage)field(line,"message");
                if(msg.isHeadShot()){
                    result.addProperty("assist",msg.getAssist().getString());
                    result.addProperty("assistStyle",msg.getAssist().toString());
                }
            }
        }
        result.addProperty("busy",MapBaseline.busy(map));
        result.addProperty("baseline",MapBaseline.exists(map));
        result.addProperty("live",map.canRestTime()&&map.isStart);
        result.addProperty("wait",(boolean)field(map,"isWaiting"));
        result.addProperty("winner",(boolean)field(map,"isWaitingWinner"));
        result.addProperty("level",MatchSeats.difficulty());
        result.addProperty("human",map.getMapTeams().getTeamByPlayer(p).map(t->t.name).orElse(""));
        result.addProperty("online",p.m_20194_().m_6846_().m_11314_().size());
        result.addProperty("t",map.getTTeam().getOnlinePlayers().size());
        result.addProperty("ct",map.getCTTeam().getOnlinePlayers().size());
        result.addProperty("score",map.getTTeam().getScores()+map.getCTTeam().getScores());
        var screen=Minecraft.m_91087_().f_91080_;
        result.addProperty("screen",screen==null?"":screen.getClass().getSimpleName());
        result.addProperty("panel",screen instanceof icyllis.modernui.mc.MuiScreen ui&&ui.getFragment() instanceof SkinSelectionFragment);
        var lobby=member(SkinClient.class,"lobby").get(null);
        if(lobby!=null)result.add("ui",new Gson().toJsonTree(lobby));
        var connection=Minecraft.m_91087_().m_91403_();
        int profiles=0,faces=0;
        if(connection!=null)for(var info:connection.m_246170_()){
            var profile=info.m_105312_();
            if(profile.getName().startsWith("BOT ")){
                profiles++;
                String selection=SkinClient.botAgent(profile.getId());
                if(selection!=null&&AgentSkins.texture(selection).equals(info.m_105337_()))faces++;
            }
        }
        result.addProperty("profiles",profiles);
        result.addProperty("faces",faces);
        var scores=(Map<?,?>)member(MatchDamage.class,"totals").get(null);
        result.addProperty("damage",scores.get(map) instanceof Map<?,?> values?values.size():0);
        int bodies=0;
        for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&b.m_6084_())bodies++;
        result.addProperty("bodies",bodies);
        var bots=new JsonArray();
        for(var slot:MatchSeats.bots()){
            var b=new JsonObject();bots.add(b);
            b.addProperty("name",slot.name());b.addProperty("index",slot.index());
            b.addProperty("style",slot.choices().hashCode());b.addProperty("styles",slot.choices().size());
            b.addProperty("music",slot.choices().containsKey(MusicBoxes.KEY));
            var player=OfficialMatch.account(slot.id());
            if(player==null)continue;
            var music=com.phasetranscrystal.blockoffensive.sound.MVPMusicManager.getInstance();
            String key=slot.id().toString();
            b.addProperty("track",music.playerHasMvpMusic(key)&&music.getMvpMusic(key).toString().equals(slot.choices().get(MusicBoxes.KEY)));
            int skins=0;
            for(int i=0;i<player.m_150109_().m_6643_();i++){
                var item=player.m_150109_().m_8020_(i);
                var tag=item.m_41783_();
                if(tag==null)continue;
                String type=tag.m_128441_("GunId")?"GunId":"MeleeWeaponId";
                String id=tag.m_128461_(type);
                var group=MineStrikeSkins.catalog.groupFor(type,id);
                if(group!=null&&id.equals(slot.choices().get(group.key)))skins++;
            }
            b.addProperty("skins",skins);
            var team=map.getMapTeams().getTeamByPlayer(player).orElseThrow();
            var data=team.getPlayerData(slot.id()).orElseThrow();
            b.addProperty("team",team.name);b.addProperty("alive",data.isLiving());b.addProperty("kills",data.getKills()+data._kills());b.addProperty("deaths",data.getDeaths()+data._deaths());
            b.addProperty("carried",player.m_150109_().m_18947_(BOItemRegister.C4.get()));
            b.addProperty("expired",player.m_150109_().m_36022_(RoundItems::expired,0,player.f_36095_.m_39730_()));
            b.addProperty("assists",data.getAssists()+data._assists());
            b.addProperty("heads",data.getHeadshotKills());
            FPSMClient.getGlobalData().getPlayerTabData(slot.id()).ifPresent(row->{
                b.addProperty("tabHeads",row.getHeadshotKills());
                b.addProperty("tabKills",row.getKills()+row._kills());
                b.addProperty("tabAssists",row.getAssists()+row._assists());
            });
            b.addProperty("money",map.getShop(player).orElseThrow().getPlayerShopData(player).getMoney());
            b.addProperty("items",java.util.stream.IntStream.range(0,player.m_150109_().m_6643_()).filter(i->!player.m_150109_().m_8020_(i).m_41619_()).count());
            var body=(TestBot)field(player,"body");
            if(body!=null){
                b.addProperty("id",body.m_19879_());b.addProperty("hp",body.m_21223_());
                b.addProperty("x",body.m_20185_());b.addProperty("z",body.m_20189_());
                b.addProperty("level",field(field(body,"brain"),"difficulty").toString());
                b.addProperty("ai",body.decisionStatus());
                b.addProperty("role",TeamDispatch.role(body));
                var method=TestBot.class.getDeclaredMethod("agent");method.setAccessible(true);
                b.addProperty("agent",AgentSkins.chosen(team.name,slot.choices()).equals(method.invoke(body)));
            }
        }
        result.add("bots",bots);return result;
    }
}
