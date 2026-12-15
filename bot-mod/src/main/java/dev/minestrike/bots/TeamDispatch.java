package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class TeamDispatch {
    private static final Map<String,Room> rooms=new HashMap<>();
    record Contact(String node,long tick,UUID observer){}
    private static String nearest(Vec3 position){
        return RouteGraph.POINTS.stream().min(Comparator.comparingDouble(n->position.m_82557_(PersonalAI.point(n.name())))).orElseThrow().name();
    }
    private static String siteArg(String value){
        return switch(value.toUpperCase(Locale.ROOT)){case "A","S"->"S";case "B","W"->"W";default->throw new IllegalArgumentException("测试 A=S，B=W");};
    }
    private static boolean roomBomb(ItemStack stack,String epoch){
        if(epoch.startsWith("official:"))return PracticeBomb.isBomb(stack);
        return PracticeBomb.isBomb(stack)&&stack.m_41783_()!=null&&epoch.equals(stack.m_41783_().m_128461_("MineStrikePracticeBomb"));
    }
    private static boolean carries(ServerPlayer player,String epoch){
        var inv=player.m_150109_();
        if(inv.m_18947_(BOItemRegister.C4.get())==0)return false;
        for(int i=0;i<inv.m_6643_();i++)if(roomBomb(inv.m_8020_(i),epoch))return true;
        return false;
    }
    static Room room(TestBot bot){
        var r=rooms.get(bot.player.room.epoch());
        return r!=null&&r.seats.get(bot.m_20148_())==bot?r:null;
    }
    public static String role(TestBot bot){
        if(bot.player==null||!bot.brain.enabled||room(bot)==null)return "off";
        var personal=bot.brain.personal;
        return personal==null?"pending":personal.status();
    }
    static boolean enrolled(String epoch){return rooms.containsKey(epoch);}
    static Room demoRoom(ServerPlayer p){
        String epoch=TestSessions.get(p).epoch();
        var r=new Room(epoch,p.m_284548_());
        r.owners.add(p.m_20148_());rooms.put(epoch,r);return r;
    }
    static Room officialRoom(ServerLevel level){
        var r=new Room("official:"+UUID.randomUUID(),level);
        r.official=true;r.dust=new DustRound(r);
        rooms.put(r.epoch,r);return r;
    }
    static void stopDemo(String epoch){rooms.remove(epoch);}
    static int command(ServerPlayer player,String input){
        if(DustDemo.watching(player))return input.equals("status")?DustDemo.command(player,"status"):0;
        var state=TestSessions.get(player);
        if(state==null){TestSessions.message(player,"请先进入 Dust2 测试房间");return 0;}
        String[] v=input.trim().split("\\s+");
        try{
            Room r=rooms.get(state.epoch());
            if(v[0].equals("dust2")||v[0].equals("on")){
                boolean full=v[0].equals("dust2");
                if(v.length>1&&(!full||v.length>3||!Arrays.stream(v).skip(1).allMatch("auto"::equalsIgnoreCase)))
                    throw new IllegalArgumentException("个人决策模式不指定全队战术或目标，可用 team intel 报点");
                if(r!=null&&(r.dust!=null)!=full)throw new IllegalArgumentException("请先执行 team off");
                if(r==null){
                    var bomb=PracticeBomb.current(state.epoch());
                    if(full&&bomb!=null&&bomb.device!=null)throw new IllegalStateException("请先结束已安装的测试目标");
                    if(!full&&bomb!=null&&bomb.onMap())throw new IllegalStateException("请重新进入测试房再使用小房间");
                    r=new Room(state.epoch(),player.m_284548_());
                    if(full)r.dust=new DustRound(r);
                    rooms.put(state.epoch(),r);
                }
                r.owners.add(player.m_20148_());
                for(var bot:r.seats.values())if(player.m_20148_().equals(bot.owner)&&!bot.brain.enabled)bot.brain.command("ai on");
                r.update();
            }else if(r==null){
                if(v[0].equals("status")){TestSessions.message(player,"个人决策关闭");return 1;}
                throw new IllegalArgumentException("先执行 /csbot team on");
            }else if(v[0].equals("off")&&v.length==1){
                r.leave(player.m_20148_());if(r.owners.isEmpty())rooms.remove(state.epoch());
            }else if(v[0].equals("status")&&v.length==1){
                // Read-only; available to every player in this practice session.
            }else if(!r.owners.contains(player.m_20148_()))throw new IllegalArgumentException("请先加入测试");
            else if(v[0].equals("next")&&v.length==2&&r.dust!=null){r.dust.next(v[1]);}
            else if(v[0].equals("intel")&&v.length==2){
                if(r.dust!=null)r.dust.intel(state.team(),v[1],player.m_20148_());
                else r.side(state.team()).contact=new Contact(siteArg(v[1]),r.now(),player.m_20148_());}
            else if(v[0].equals("buy")&&v.length==1){r.side(state.team()).openBuy(r.now());}
            else throw new IllegalArgumentException("/csbot team dust2、next t/ct、on、off、status、intel A/B、buy");
            TestSessions.message(player,r.status(state.team()));return 1;
        }catch(IllegalArgumentException|IllegalStateException e){TestSessions.message(player,e.getMessage());return 0;}
    }
    static void tick(MinecraftServer server){
        if(rooms.isEmpty())return;
        rooms.values().removeIf(r->{
            if(r.official)return false;
            for(UUID owner:List.copyOf(r.owners)){
                var p=server.m_6846_().m_11259_(owner);
                var state=p==null?null:TestSessions.get(p);
                if(state==null||!state.epoch().equals(r.epoch))r.leave(owner);
            }
            if(r.owners.isEmpty())return true;
            if(r.demo!=null)return false;
            r.update();return false;
        });
    }
    static void clear(){rooms.clear();}
    static void effects(){
        for(var room:rooms.values())if(room.dust!=null&&!room.finished)room.dust.effects();
    }
    static void onReport(PersonalAI.ReportEvent event){
        var msg=event.report;Room r=rooms.get(msg.room());if(r==null)return;
        TestBot bot=r.seats.get(msg.sender());if(bot==null||!bot.team().equals(msg.side()))return;
        if(msg.kind().equals("sighted")&&event.position!=null){
            if(r.dust!=null)r.dust.report(msg.side(),event.observedId,r.location(event.position),msg.sender(),msg.tick());
            else r.side(msg.side()).contact=new Contact(nearest(event.position),msg.tick(),msg.sender());
        }
        Side side=r.side(msg.side());
        if(msg.kind().equals("assist-request"))side.help=new Contact(msg.detail(),msg.tick(),msg.sender());
        if(msg.kind().equals("lost")&&side.help!=null&&side.help.observer().equals(msg.sender()))side.help=null;
        if(msg.kind().equals("thrown")){
            side.utility=msg.detail();side.utilityAt=msg.tick();
            if(r.dust!=null){
                String[] parts=msg.detail().split("@",2);
                if(parts.length==2&&r.dust.map.zones.containsKey(parts[1])){
                    String zone=UtilityPlan.cooldown(r.dust.map,parts[1],parts[0]);
                    r.dust.squad(msg.side()).coveredUntil.merge(zone,msg.tick()+(parts[0].equals("smokegrenade")?180:80),Math::max);
                }
            }
        }
        if(msg.kind().equals("planted")||msg.kind().equals("defused"))r.device(PracticeBomb.current(r.epoch));
        if(msg.kind().equals("picked")&&msg.side().equals("t")&&carries(bot.player,r.epoch))r.held(bot);
        if(msg.kind().equals("dropped")&&msg.side().equals("t")){
            r.dropNode=r.location(event.position);
            if(r.dust!=null)r.carrierNode=r.dropNode;
        }
    }
    static final class Side {
        Contact contact,help;
        String utility="";long utilityAt=-1000;
        long buyUntil;
        void openBuy(long now){buyUntil=now+200;}
    }
    static final class Room {
        final String epoch;final ServerLevel level;
        final Set<UUID> owners=new HashSet<>();
        final Map<UUID,TestBot> seats=new LinkedHashMap<>();
        final Side t=new Side(),ct=new Side();
        String dropNode,installed,carrierNode;
        UUID lastCarrier;
        Entity droppedItem;
        boolean sawDevice,finished,defused,official;
        DustRound dust;
        DustDemo demo;
        String location(Vec3 pos){return dust==null?nearest(pos):dust.map.cell(pos);}
        Room(String epoch,ServerLevel level){
            this.epoch=epoch;this.level=level;t.openBuy(now());ct.openBuy(now());
        }
        long now(){return level.m_46467_();}
        Side side(String name){return name.equals("t")?t:ct;}
        void leave(UUID owner){
            owners.remove(owner);
            for(var bot:List.copyOf(seats.values()))if(owner.equals(bot.owner)){
                seats.remove(bot.m_20148_());bot.brain.close("team off");
            }
        }
        String status(String viewer){
            if(owners.isEmpty())return "个人决策关闭";
            var out=new StringJoiner(" | ");
            out.add(viewer.toUpperCase(Locale.ROOT)+" 个人决策 "+(dust!=null?dust.status(viewer):
                finished?"已结束":installed!=null?"已安装 "+installed:"小房间"));
            for(var bot:seats.values())if(bot.team().equals(viewer))out.add("#"+bot.m_19879_()+" "+role(bot));
            return out.toString();
        }
        void held(LivingEntity holder){
            lastCarrier=holder.m_20148_();carrierNode=location(holder.m_20182_());dropNode=null;
        }
        void device(PracticeBomb bomb){
            var device=bomb==null?null:bomb.device;
            if(device==null){if(sawDevice)finished=true;return;}
            sawDevice=true;installed=bomb.plantedNode();
            lastCarrier=null;carrierNode=dropNode=null;
            if(device.isDeleting()){finished=true;defused=device.getState().name().equals("DEFUSED");}
            else if(dust!=null)dust.end=now()+device.getFuse();
        }
        void update(){
            if(dust!=null)dust.scanStart();
            Set<UUID> alive=new HashSet<>();
            LivingEntity holder=null;
            Entity loose=null;
            for(Entity e:level.m_8583_()){
                if(!e.m_6084_())continue;
                if(e instanceof TestBot b&&b.player!=null&&epoch.equals(b.player.room.epoch())){
                    if(dust!=null)dust.participant(b,b.team());
                    if(b.team().equals("t")&&carries(b.player,epoch))holder=b;
                    if(!official&&!owners.contains(b.owner))continue;
                    UUID id=b.m_20148_();alive.add(id);
                    if(seats.put(id,b)!=b)b.brain.command("ai on");
                }else if(e instanceof ServerPlayer p){
                    if(official){
                        String team=OfficialMatch.side(p);
                        if(!team.isEmpty())dust.participant(p,team);
                        if(team.equals("t")&&carries(p,epoch))holder=p;
                        continue;
                    }
                    if(DustDemo.watching(p))continue;
                    var state=TestSessions.get(p);
                    if(dust!=null&&state!=null&&state.epoch().equals(epoch))dust.participant(p,state.team());
                    if(state!=null&&state.epoch().equals(epoch)&&state.team().equals("t")&&carries(p,epoch))holder=p;
                }else{
                    if(dust!=null)dust.observe(e);
                    var stack=e instanceof MatchDropEntity d?d.getItem():e instanceof ItemEntity d?d.m_32055_():ItemStack.f_41583_;
                    if(roomBomb(stack,epoch)&&(!official||dust.map.bounds.contains(e.m_20182_())
                            &&!e.getPersistentData().m_128441_("MineStrikeTestSession")))loose=e;
                }
            }
            if(dust!=null)for(var b:seats.values())if(!alive.contains(b.m_20148_())&&!b.m_6084_())dust.death(b);
            seats.keySet().retainAll(alive);
            if(dust!=null&&!seats.isEmpty()){
                var p=seats.values().iterator().next().player;
                PracticeBomb.room(p).useMap(p);
            }
            var bomb=PracticeBomb.current(epoch);
            device(bomb);
            if(!official&&!finished&&holder==null&&loose==null&&installed==null&&(bomb==null||!bomb.issued())){
                var attackers=seats.values().stream().filter(b->b.brain.enabled&&b.team().equals("t")).toList();
                if(!attackers.isEmpty()){
                    var initial=attackers.get(level.m_213780_().m_188503_(attackers.size()));
                    PracticeBomb.room(initial.player).issue(initial.player);holder=initial;
                }
            }
            if(holder!=null)held(holder);
            else if(lastCarrier!=null){dropNode=carrierNode;lastCarrier=null;}
            if(official){
                droppedItem=holder==null&&installed==null?loose:null;
                if(droppedItem!=null)dropNode=location(droppedItem.m_20182_());
            }else if(loose!=null){
                for(var b:seats.values())if(b.team().equals("t")&&b.m_20280_(loose)<=400&&b.m_142582_(loose)){
                    dropNode=location(loose.m_20182_());break;
                }
            }
            if(dust!=null)dust.update();
        }
    }
    private TeamDispatch(){}
}
