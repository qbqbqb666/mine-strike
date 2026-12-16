package bench;
import com.google.gson.*;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import com.tacz.guns.api.item.IGun;
import dev.minestrike.bots.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

@Mod("actionroomcheck")
public class ActionRoomCheck {
    private static final Gson GSON=new Gson();
    private final Map<Integer,Integer> ranges=new HashMap<>();
    private final Set<Integer> hits=new HashSet<>();
    private final int[] shotsByRange=new int[3],aimedByRange=new int[3],hitsByRange=new int[3];
    private int heads,spawnAligned,viewAligned;
    @SubscribeEvent public void projectile(net.minecraftforge.event.entity.EntityJoinLevelEvent e)throws Exception{
        if(e.getLevel().f_46443_||!(e.getEntity() instanceof com.tacz.guns.entity.EntityKineticBullet b)
                ||!(b.m_19749_() instanceof TestBot bot))return;
        if(!(field(field(bot,"actions"),"tracked") instanceof TestBot target))return;
        int band=bot.m_20280_(target)<=64?0:bot.m_20280_(target)<=400?1:2;
        if(ranges.putIfAbsent(b.m_19879_(),band)!=null)return;
        shotsByRange[band]++;
        Vec3 eye=bot.m_146892_(),point=(Vec3)field(field(bot,"brain"),"shotAim");
        if(point!=null&&BotHits.clip(target,eye,eye.m_82549_(point.m_82546_(eye).m_82490_(2)))!=null)aimedByRange[band]++;
        if(BotHits.clip(target,eye,eye.m_82549_(bot.m_20252_(1).m_82490_(42)))!=null)viewAligned++;
        Vec3 origin=b.m_20182_();
        if(BotHits.clip(target,origin,origin.m_82549_(b.m_20184_().m_82541_().m_82490_(42)))!=null)spawnAligned++;
    }
    private void recordHit(Entity bullet,LivingEntity attacker,Entity victim,boolean head){
        if(!(attacker instanceof TestBot bot)||!(victim instanceof TestBot other)||bot.team().equals(other.team()))return;
        Integer band=ranges.get(bullet.m_19879_());
        if(band==null||!hits.add(bullet.m_19879_()))return;
        hitsByRange[band]++;
        if(head)heads++;
    }
    @SubscribeEvent public void hurt(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Post e){
        if(e.getLogicalSide().isServer())recordHit(e.getBullet(),e.getAttacker(),e.getHurtEntity(),e.isHeadShot());
    }
    @SubscribeEvent public void kill(com.tacz.guns.api.event.common.EntityKillByGunEvent e){
        if(e.getLogicalSide().isServer())recordHit(e.getBullet(),e.getAttacker(),e.getKilledEntity(),e.isHeadShot());
    }
    private club.pisquad.minecraft.csgrenades.entity.FlashBangEntity flash;
    private int warm;
    private boolean trace;
    private String reachable="";
    private final Map<String,TestBot> bots=new HashMap<>();
    private TestBot current;
    private volatile int clientWalk;
    private volatile Map<Integer,Long> clientFlash=Map.of();
    @SubscribeEvent public void flashes(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var level=net.minecraft.client.Minecraft.m_91087_().f_91073_;
        var active=new HashMap<Integer,Long>();
        if(level!=null)for(var entity:level.m_104735_())
            if(entity instanceof TestBot bot&&bot.m_6084_()&&level.m_46467_()<bot.flashEndTick())
                active.put(bot.m_19879_(),bot.flashEndTick());
        clientFlash=active;
    }
    private boolean samplingClient;
    private Vec3 clientStart,botStart;
    private int botWalk;
    private double botWalked;
    private volatile double walked;
    @SubscribeEvent public void walk(TickEvent.ClientTickEvent e){
        if(clientWalk<=0)return;
        var mc=net.minecraft.client.Minecraft.m_91087_();
        if(mc.f_91074_==null)return;
        if(e.phase==TickEvent.Phase.START){
            samplingClient=false;
            if(mc.f_91080_!=null){mc.m_91152_(null);return;}
            if(mc.m_91104_())return;
            if(clientStart==null)clientStart=mc.f_91074_.m_20182_();
            mc.f_91074_.m_146922_(90);mc.f_91066_.f_92085_.m_7249_(true);
            samplingClient=true;
        } else if(samplingClient){
            // The integrated client may spend its first unpaused frame waiting for the teleport.
            if(mc.f_91074_.m_20182_().m_82557_(clientStart)<1e-8)return;
            if(--clientWalk==0){
                mc.f_91066_.f_92085_.m_7249_(false);walked=mc.f_91074_.m_20182_().m_82554_(clientStart);clientStart=null;
            }
        }
    }
    private final Path path=Path.of("requests");
    public ActionRoomCheck(){MinecraftForge.EVENT_BUS.register(this);}
    private static int command(ServerPlayer p,String cmd){
        return p.m_20194_().m_129892_().m_230957_(p.m_20203_(),"csbot "+cmd);
    }
    private static void look(ServerPlayer p,TestBot b){
        Vec3 v=b.m_20191_().m_82399_().m_82546_(p.m_146892_());
        p.m_146922_((float)Math.toDegrees(Math.atan2(v.f_82481_,v.f_82479_))-90);
        p.f_20885_=p.m_146908_();p.f_20883_=p.m_146908_();
        p.m_146926_((float)-Math.toDegrees(Math.atan2(v.f_82480_,Math.hypot(v.f_82479_,v.f_82481_))));
    }
    private static Object field(Object obj,String name)throws Exception{
        var f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    private static void ai(TestBot b,String line)throws Exception{
        var brain=field(b,"brain");
        var cmd=brain.getClass().getDeclaredMethod("command",String.class);cmd.setAccessible(true);
        cmd.invoke(brain,"ai "+line);
    }
    private static ServerPlayer actor(TestBot b)throws Exception {
        var field=TestBot.class.getDeclaredField("player");field.setAccessible(true);return (ServerPlayer)field.get(b);
    }
    private static JsonObject stack(ItemStack s){
        var j=new JsonObject();j.addProperty("item",s.m_41720_().toString());j.addProperty("n",s.m_41613_());
        j.addProperty("tag",String.valueOf(s.m_41783_()));
        if(s.m_41720_() instanceof IGun g){j.addProperty("ammo",g.getCurrentAmmoCount(s));j.addProperty("barrel",g.hasBulletInBarrel(s));j.addProperty("reserve",g.getDummyAmmoAmount(s));}
        return j;
    }
    private JsonObject state(ServerPlayer p)throws Exception {
        var s=new JsonObject();var entities=new JsonArray();
        if(FormalCheck.active){s.add("formal",FormalCheck.state(p));return s;}
        for(var e:p.m_284548_().m_8583_()) {
            if(e instanceof MatchDropEntity||e instanceof ItemEntity||e.getClass().getName().contains("PracticeBomb")||e.getClass().getName().contains("csgrenades")) {
                JsonObject d=new JsonObject();d.addProperty("id",e.m_19879_());d.addProperty("type",e.getClass().getSimpleName());d.addProperty("x",e.m_20185_());d.addProperty("y",e.m_20186_());d.addProperty("z",e.m_20189_());
                if(e instanceof MatchDropEntity m)d.add("stack",stack(m.getItem()));else if(e instanceof ItemEntity m)d.add("stack",stack(m.m_32055_()));
                if(e instanceof com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity b){d.addProperty("bomb",b.getState().name());d.addProperty("progress",b.getDemolitionProgress());d.addProperty("required",b.getTotalDemolitionProgress());}
                if(e instanceof club.pisquad.minecraft.csgrenades.entity.FlashBangEntity f)flash=f;
                entities.add(d);
            }
        }
        s.add("entities",entities);
        if(flash!=null&&flash.m_20088_().m_135370_(club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity.Companion.isExplodedAccessor())){
            s.addProperty("flashY",flash.m_20186_());
            s.addProperty("flashX",flash.m_20185_());
            s.addProperty("flashZ",flash.m_20189_());
        }
        s.addProperty("mode",p.f_8941_.m_9290_().name());
        s.addProperty("active",TestSessions.active(p));s.addProperty("side",TestSessions.team(p));
        s.addProperty("roomTick",p.m_284548_().m_46467_());
        s.addProperty("hostHP",p.m_21223_());
        s.addProperty("hostY",p.m_20186_());
        s.addProperty("snapshot",Files.isRegularFile(TestSessions.snapshot(p)));
        var seats=new JsonArray();
        for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&b.m_6084_()){
            var a=actor(b);
            var data=new JsonObject();seats.add(data);
            data.addProperty("actor",a.m_20148_().toString());data.addProperty("side",b.team());data.addProperty("id",b.m_19879_());
            var brain=field(b,"brain");
            var aim=field(brain,"aim");
            if(aim!=null){
                data.addProperty("talent",(Double)field(aim,"talent"));
                data.addProperty("form",(Double)field(aim,"form"));
            }
            data.addProperty("difficulty",String.valueOf(field(brain,"difficulty")));
            data.addProperty("sound",(String)field(brain,"soundKind"));
            data.addProperty("heard",(Long)field(brain,"soundAt"));
            data.addProperty("until",(Long)field(brain,"soundUntil"));
            data.addProperty("contact",(Integer)field(brain,"contact"));
            data.addProperty("waiting",String.valueOf(field(field(brain,"vision"),"noticed")));
            long now=p.m_284548_().m_46467_();
            var choice=field(brain,"pending");
            if(choice!=null){
                data.addProperty("utilityKey",(String)field(choice,"key"));
                data.addProperty("utilityY",((Vec3)field(brain,"pendingAim")).f_82480_);
                data.addProperty("utilitySource",field(choice,"mark")!=null?"marked":field(choice,"report")!=null?"intel":"dynamic");
            }
            data.addProperty("blinded",now<(Long)field(field(brain,"vision"),"blindUntil"));
            data.addProperty("clearAt",(Long)field(field(brain,"vision"),"clearAt"));
            data.addProperty("clientFlash",clientFlash.getOrDefault(b.m_19879_(),0L));
            data.addProperty("glance",now<(Long)field(brain,"glanceUntil")&&field(brain,"glanceTarget")!=null);
            data.addProperty("shifting",now<(Long)field(brain,"shiftUntil"));
            data.addProperty("age",b.f_19797_);
            data.addProperty("held",a.m_150109_().f_35977_);
            data.addProperty("shots",(Integer)field(b,"shots"));
            data.addProperty("tracking",field(field(b,"actions"),"tracked")!=null);
            var mail=field(brain,"mail");
            data.addProperty("intelAt",(Long)field(mail,"intelAt"));
            data.addProperty("budget",(String)field(mail,"budget"));
            data.addProperty("reserve",(Integer)field(mail,"reserve"));
            data.addProperty("vest",!a.m_150109_().m_8020_(38).m_41619_());
            for(int i=0;i<2;i++){
                var item=a.m_150109_().m_8020_(i);
                data.addProperty(i==0?"main":"pistol",item.m_41720_() instanceof IGun gun?gun.getGunId(item).toString():"");
            }
            data.addProperty("navigation",b.navigation);
            data.addProperty("hp",b.m_21223_());data.addProperty("fire",b.fire);
            data.addProperty("reloading",com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(b).getSynReloadState().getStateType().isReloading());
            data.addProperty("eye",b.m_146892_().f_82480_);data.addProperty("pitch",b.m_146909_());
            data.addProperty("name",b.m_7755_().getString());data.addProperty("role",TeamDispatch.role(b));
            data.addProperty("yaw",b.m_146908_());data.addProperty("y",b.m_20186_());
            data.addProperty("decision",b.decisionStatus());data.addProperty("shooting",b.shooting);
            data.addProperty("x",b.m_20185_());data.addProperty("z",b.m_20189_());
            data.addProperty("bag",a.m_150109_().m_36026_(new net.minecraft.nbt.ListTag()).toString());
            data.addProperty("money",TestSessions.get(a).shop().getPlayerShopData(a).getMoney());
            data.addProperty("bombs",a.m_150109_().m_18947_(com.phasetranscrystal.blockoffensive.item.BOItemRegister.C4.get()));
        }
        s.add("actors",seats);
        s.addProperty("projectiles",ranges.size());s.addProperty("hits",hits.size());s.addProperty("heads",heads);
        s.addProperty("viewAligned",viewAligned);s.addProperty("spawnAligned",spawnAligned);
        s.add("shotsByRange",GSON.toJsonTree(shotsByRange));
        s.add("aimedByRange",GSON.toJsonTree(aimedByRange));
        s.add("hitsByRange",GSON.toJsonTree(hitsByRange));
        s.addProperty("reachable",reachable);
        var teamSeats=new JsonObject();
        for(var entry:bots.entrySet()){
            var bot=entry.getValue();
            if(bot.m_6084_())teamSeats.addProperty(entry.getKey(),TeamDispatch.role(bot));
        }
        s.add("teamSeats",teamSeats);
        var hg=new JsonArray();for(var stack:p.m_150109_().f_35974_)if(stack.m_41720_() instanceof IGun)hg.add(stack(stack));s.add("hostGuns",hg);
        s.addProperty("hostBombs",p.m_150109_().m_18947_(com.phasetranscrystal.blockoffensive.item.BOItemRegister.C4.get()));
        s.addProperty("walked",walked);s.addProperty("botWalked",botWalked);
        s.addProperty("hostX",p.m_20185_());s.addProperty("hostZ",p.m_20189_());
        if(current!=null){
            var a=actor(current);s.addProperty("id",current.m_19879_());s.addProperty("seat",a.m_20148_().toString());s.addProperty("actor",System.identityHashCode(a));s.addProperty("x",current.m_20185_());s.addProperty("y",current.m_20186_());s.addProperty("z",current.m_20189_());s.addProperty("yaw",current.m_146908_());s.addProperty("height",current.m_20206_());s.addProperty("crouching",current.m_6047_());s.addProperty("hp",current.m_21223_());
            var room=TestSessions.get(a);
            s.addProperty("reloading",com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(current).getSynReloadState().getStateType().isReloading());
            s.addProperty("decision",current.decisionStatus());s.addProperty("tick",current.m_9236_().m_46467_());s.addProperty("shooting",current.shooting);s.addProperty("money",room==null?-1:room.shop().getPlayerShopData(a).getMoney());s.addProperty("fire",current.fire);s.addProperty("held",a.m_150109_().f_35977_);var bag=new JsonObject();
            for(int i=0;i<a.m_150109_().m_6643_();i++){var item=a.m_150109_().m_8020_(i);if(!item.m_41619_())bag.add(""+i,stack(item));}s.add("bag",bag);
        }
        return s;
    }
    private static void durable(TestBot bot){
        bot.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22276_).m_22100_(1000);
        bot.m_21153_(1000);
    }
    private int run(ServerPlayer p,String line)throws Exception{
        var v=line.split(" ");
        switch(v[0]){
            case "formal" -> {FormalCheck.run(p,v);return 1;}
            case "demo","clear","add" -> {return command(p,line);}
            case "demo-standoff","demo-compare","demo-static" -> {
                if(!p.m_5833_())return 0;
                Set<TestBot> placed=new HashSet<>();
                for(int i=1;i<v.length;i+=4){
                    var b=(TestBot)p.m_9236_().m_6815_(Integer.parseInt(v[i]));
                    placed.add(b);
                    var actions=field(b,"actions");
                    var stop=actions.getClass().getDeclaredMethod("stopMove");
                    stop.setAccessible(true);stop.invoke(actions);
                    float yaw=b.team().equals("t")?180:0;
                    b.m_7678_(Double.parseDouble(v[i+1]),Double.parseDouble(v[i+2]),Double.parseDouble(v[i+3]),yaw,0);
                    b.f_20885_=yaw;b.f_20883_=yaw;
                    b.m_20256_(Vec3.f_82478_);
                    if(v[0].equals("demo-standoff"))b.m_20331_(true);
                    else durable(b);
                    if(v[0].equals("demo-static")&&b.team().equals("t"))ai(b,"off");
                }
                int slot=0;
                for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&!placed.contains(b)){
                    ai(b,"off");
                    b.m_7678_(-.5+2*(slot%4),18,32.5+2*(slot/4),0,0);
                    slot++;
                }
                return 1;
            }
            case "demo-pair" -> {
                if(!p.m_5833_())return 0;
                TestBot subject=(TestBot)p.m_9236_().m_6815_(Integer.parseInt(v[1]));
                TestBot visitor=(TestBot)p.m_9236_().m_6815_(Integer.parseInt(v[2]));
                for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&b!=subject)ai(b,"off");
                var actions=field(subject,"actions");
                var stop=actions.getClass().getDeclaredMethod("stopMove");
                stop.setAccessible(true);stop.invoke(actions);
                var brain=field(subject,"brain");
                if(v.length>4)((java.util.Random)field(brain,"movement")).setSeed(Long.parseLong(v[4]));
                var dirty=brain.getClass().getDeclaredField("dirty");
                dirty.setAccessible(true);dirty.setBoolean(brain,true);
                subject.m_7678_(105.5,18,66.5,-90,0);
                subject.f_20885_=-90;subject.f_20883_=-90;
                subject.m_20256_(Vec3.f_82478_);
                if(v[3].equals("cover"))durable(visitor);
                visitor.m_7678_(v[3].equals("rear")?100.5:109.5,18,66.5,-90,0);
                visitor.m_20256_(Vec3.f_82478_);
                if(v[3].equals("rear"))return subject.m_6469_(p.m_269291_().m_269396_(visitor),2f)?1:0;
                return 1;
            }
            case "check-view" -> {
                var bot=(TestBot)p.m_9236_().m_6815_(Integer.parseInt(v[1]));
                Vec3 target=new Vec3(Double.parseDouble(v[2]),Double.parseDouble(v[3]),Double.parseDouble(v[4]));
                var ray=new net.minecraft.world.level.ClipContext(bot.m_146892_(),target,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,bot);
                reachable=p.m_9236_().m_45547_(ray).m_6662_().name();
                return 1;
            }
            case "hit-from-host" -> {
                boolean hit=current.m_6469_(p.m_269291_().m_269075_(p),2f);
                current.m_20256_(Vec3.f_82478_);
                return hit?1:0;
            }
            case "test-report","test-sight","test-intel","test-node","test-smoke" -> {
                var rooms=TeamDispatch.class.getDeclaredField("rooms");rooms.setAccessible(true);
                var room=((Map<?,?>)rooms.get(null)).get(TestSessions.get(p).epoch());
                var dust=field(room,"dust");
                if(v[0].equals("test-smoke")){
                    var blocked=dust.getClass().getDeclaredMethod("obscured",Vec3.class,Vec3.class);
                    blocked.setAccessible(true);
                    var to=new Vec3(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]));
                    reachable=Boolean.TRUE.equals(blocked.invoke(dust,current.m_146892_(),to))?"SMOKE":"CLEAR";
                }else if(v[0].equals("test-intel")){
                    var intel=dust.getClass().getDeclaredMethod("intel",String.class,String.class,UUID.class);
                    intel.setAccessible(true);intel.invoke(dust,"ct",v[1],p.m_20148_());
                }else{
                    var report=dust.getClass().getDeclaredMethod("report",String.class,int.class,String.class,UUID.class,long.class);
                    report.setAccessible(true);
                    if(v[0].equals("test-node"))report.invoke(dust,current.team(),-1,v[1],p.m_20148_(),p.m_284548_().m_46467_());
                    else if(v[0].equals("test-sight"))report.invoke(dust,"t",bots.get(v[1]).m_19879_(),v[2],bots.get("t0").m_20148_(),p.m_284548_().m_46467_());
                    else report.invoke(dust,"ct",bots.get(v[1]).m_19879_(),v[2],bots.get("c0").m_20148_(),p.m_284548_().m_46467_());
                }
                return 1;
            }
            case "test-reassign" -> {
                ai(current,"intel E");
                ai(current,"order 2 move E");
                return 1;
            }
            case "test-help" -> {
                Object brain=field(current,"brain");
                var report=brain.getClass().getDeclaredMethod("report",String.class,String.class);
                report.setAccessible(true);report.invoke(brain,"assist-request",v[1]);
                return 1;
            }
            case "trace" -> {trace=v[1].equals("on");return 1;}
            case "test-durable" -> {
                current.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22276_).m_22100_(1000);
                current.m_21153_(1000);return 1;
            }
            case "test-sprint" -> {current.m_6858_(true);return 1;}
            case "test-skill" -> {
                var brain=field(current,"brain");
                var difficulty=brain.getClass().getDeclaredField("difficulty");
                difficulty.setAccessible(true);
                for(var level:difficulty.getType().getEnumConstants())if(level.toString().equals(v[1])){
                    difficulty.set(brain,level);return 1;
                }
                return 0;
            }
            case "test-disable" -> {ai(current,"off");return 1;}
            case "ray" -> {
                Vec3 from=new Vec3(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]));
                Vec3 to=new Vec3(Double.parseDouble(v[4]),Double.parseDouble(v[5]),Double.parseDouble(v[6]));
                var ray=new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,p);
                reachable=p.m_9236_().m_45547_(ray).m_6662_().name();
                return 1;
            }
            case "short-clock" -> {
                var rooms=TeamDispatch.class.getDeclaredField("rooms");rooms.setAccessible(true);
                var sim=((Map<?,?>)rooms.get(null)).get(TestSessions.get(p).epoch());
                var field=sim.getClass().getDeclaredField("dust");field.setAccessible(true);
                var round=field.get(sim);
                var end=round.getClass().getDeclaredField("end");end.setAccessible(true);
                end.setLong(round,p.m_284548_().m_46467_()+Long.parseLong(v[1]));
                return 1;
            }
            case "end-demo-side" -> {
                if(!p.m_5833_()||!TestSessions.active(p))return 0;
                List<TestBot> victims=new ArrayList<>();
                for(var e:p.m_284548_().m_8583_())if(e instanceof TestBot b&&b.m_6084_()){
                    var inv=actor(b).m_150109_();
                    for(int i=0;i<inv.m_6643_();i++){
                        var stack=inv.m_8020_(i);
                        if(!stack.m_41619_()&&!stack.m_150930_(com.phasetranscrystal.blockoffensive.item.BOItemRegister.C4.get()))
                            stack.m_41784_().m_128359_("BenchStamp",b.m_7755_().getString());
                    }
                    if(b.team().equals(v[1]))victims.add(b);
                }
                for(var b:victims)b.m_6074_();
                return 1;
            }
            case "team" -> {return command(p,line);}
            case "human-defuse" -> {
                for(var entity:p.m_284548_().m_8583_())if(entity instanceof com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity d){
                    if(!d.checkDemolisher(p))return 0;
                    d.setDemolisher(p);return d.getDemolisher()==p?1:0;
                }
                return 0;
            }
            case "enter" -> {if(!TestSessions.active(p))TestSessions.enter(p);return TestSessions.active(p)?1:0;}
            case "side" -> {TestSessions.switchTeam(p,v[1]);return 1;}
            case "spawn" -> {
                var room=TestSessions.get(p);var gun=room.map().getShop(room.team()).orElseThrow().getDefaultShopSlotListByType("RIFLE").get(1).process();
                p.m_8061_(EquipmentSlot.MAINHAND,gun);var before=new HashSet<>(bots.values());int result=command(p,"add");if(result!=1)return 0;
                current=p.m_9236_().m_6443_(TestBot.class,p.m_20191_().m_82400_(4),b->!before.contains(b)).get(0);bots.put(v[1],current);return 1;
            }
            case "test-movement-seed" -> {
                ((Random)field(field(current,"brain"),"movement")).setSeed(Long.parseLong(v[1]));
                return 1;
            }
            case "test-utility-seed" -> {
                ((Random)field(field(current,"brain"),"perception")).setSeed(Long.parseLong(v[1]));
                return 1;
            }
            case "test-utility-cells" -> {
                var brain=field(current,"brain");
                var clear=brain.getClass().getDeclaredMethod("utilityClear",Vec3.class,Vec3.class);
                clear.setAccessible(true);
                var dest=new Vec3(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]));
                var aimAt=brain.getClass().getDeclaredMethod("markedAim",Vec3.class,boolean.class);
                aimAt.setAccessible(true);
                Vec3 original=current.m_20182_();
                var result=new StringBuilder();
                try{
                    for(int i=5;i<v.length;i+=3){
                        current.m_7678_(Double.parseDouble(v[i]),Double.parseDouble(v[i+1]),Double.parseDouble(v[i+2]),0,0);
                        var aim=aimAt.invoke(brain,dest,v[4].equals("flash"));
                        result.append(aim!=null&&(boolean)clear.invoke(brain,dest,aim)?'1':'0');
                    }
                    reachable=result.toString();
                }finally{
                    current.m_7678_(original.f_82479_,original.f_82480_,original.f_82481_,0,0);
                }
                return 1;
            }
            case "check-links" -> {
                Vec3 start=current.m_20182_();boolean ground=current.m_20096_();
                var results=new StringBuilder();
                try{
                    current.m_7678_(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),0,0);
                    current.m_6853_(true);
                    for(int i=4;i<v.length;i+=3){
                        var route=current.m_21573_().m_26524_(Double.parseDouble(v[i]),Double.parseDouble(v[i+1]),Double.parseDouble(v[i+2]),0);
                        results.append(route!=null&&route.m_77403_()?'1':'0');
                    }
                    reachable=results.toString();
                }finally{
                    current.m_7678_(start.f_82479_,start.f_82480_,start.f_82481_,0,0);
                    current.m_6853_(ground);
                }
                return 1;
            }
            case "guard-cell" -> {
                ai(current,"on");
                ai(current,"order 1 guard "+v[1]);
                var mail=field(field(current,"brain"),"mail");
                var order=field(mail,"order");
                var ctor=order.getClass().getDeclaredConstructors()[0];
                ctor.setAccessible(true);
                var target=mail.getClass().getDeclaredField("order");
                target.setAccessible(true);
                target.set(mail,ctor.newInstance(1L,field(order,"goal"),v[2],field(order,"pace"),field(order,"deadline")));
                return 1;
            }
            case "order-node" -> {
                var field=TestBot.class.getDeclaredField("brain");field.setAccessible(true);
                var ai=field.get(current);
                var cmd=ai.getClass().getDeclaredMethod("command",String.class);cmd.setAccessible(true);
                cmd.invoke(ai,"ai on");
                cmd.invoke(ai,"ai order "+v[1]+" MOVE "+v[2]+" normal 1800");
                return 1;
            }
            case "select" -> {current=bots.get(v[1]);return current!=null?1:0;}
            case "position" -> {current.m_7678_(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),v.length>4?Float.parseFloat(v[4]):0,0);return 1;}
            case "walkclient" -> {walked=0;clientWalk=Integer.parseInt(v[1]);return 1;}
            case "focus" -> {
                for(int i=0;i<8;i++) {
                    double angle=i*Math.PI/4;
                    double x=current.m_20185_()+3*Math.cos(angle),z=current.m_20189_()+3*Math.sin(angle);
                    var feet=net.minecraft.core.BlockPos.m_274561_(x,current.m_20186_(),z);
                    if(!p.m_284548_().m_46859_(feet)||!p.m_284548_().m_46859_(feet.m_7494_()))continue;
                    p.m_8999_(p.m_284548_(),x,current.m_20186_(),z,0,0);
                    look(p,current);if(BotEvents.target(p)==current)return 1;
                }
                return 0;
            }
            case "hostgrab" -> {
                var e=p.m_284548_().m_6815_(Integer.parseInt(v[1]));
                if(!(e instanceof MatchDropEntity d)||p.m_20280_(e)>9)return 0;
                return d.m_6096_(p,net.minecraft.world.InteractionHand.MAIN_HAND).m_19077_()?1:0;
            }
            case "hostgun" -> {
                for(int i=0;i<9;i++)if(com.phasetranscrystal.fpsmatch.common.entity.drop.DropType.MAIN_WEAPON.itemMatch().test(p.m_150109_().m_8020_(i))){
                    p.m_150109_().f_35977_=i;p.m_182294_(false);return 1;
                }
                return 0;
            }
            case "hostdrop" -> {
                p.m_146922_(90);p.f_20885_=90;p.m_146926_(65);
                for(int i=0;i<9;i++)if(p.m_150109_().m_8020_(i).m_150930_(com.phasetranscrystal.blockoffensive.item.BOItemRegister.C4.get())){
                    p.m_150109_().f_35977_=i;p.m_182294_(false);return 1;
                }
                return 0;
            }
            case "ammo" -> {
                var inv=actor(current).m_150109_();
                var stack=inv.m_8020_(Integer.parseInt(v[1]));
                if(!(stack.m_41720_() instanceof IGun gun))return 0;
                gun.setCurrentAmmoCount(stack,Integer.parseInt(v[2]));gun.setBulletInBarrel(stack,false);
                gun.setDummyAmmoAmount(stack,Integer.parseInt(v[3]));return 1;
            }
            case "test-wallet" -> {
                for(var b:bots.values()){
                    var a=actor(b);
                    var inv=a.m_150109_();
                    for(int i=0;i<36;i++)if(com.phasetranscrystal.fpsmatch.common.entity.drop.DropType.MAIN_WEAPON.itemMatch().test(inv.m_8020_(i)))
                        inv.m_6836_(i,ItemStack.f_41583_);
                    TestSessions.get(a).shop().getPlayerShopData(a).setMoney(Integer.parseInt(v[1]));
                }
                return 1;
            }
            case "removeguns" -> {
                var inv=actor(current).m_150109_();
                for(int i=0;i<36;i++)if(inv.m_8020_(i).m_41720_() instanceof IGun)inv.m_6836_(i,ItemStack.f_41583_);
                return 1;
            }
            case "test-health" -> {current.m_21153_(Float.parseFloat(v[1]));return 1;}
            case "injure" -> {current.m_21153_(Math.max(1,current.m_21223_()-1));return 1;}
            case "fuse" -> {
                for(var entity:p.m_284548_().m_8583_())if(entity instanceof com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity c){
                    c.setFuse(Integer.parseInt(v[1]));return 1;
                }
                return 0;
            }
            case "wall" -> {
                var level=p.m_284548_();
                var block=v[1].equals("on")?net.minecraft.world.level.block.Blocks.f_50069_:net.minecraft.world.level.block.Blocks.f_50016_;
                int x=Integer.parseInt(v[2]),z=Integer.parseInt(v[3]);
                int width=v.length>4?Integer.parseInt(v[4]):0;
                for(int dz=-width;dz<=width;dz++)for(int y=18;y<=21;y++)level.m_46597_(new net.minecraft.core.BlockPos(x,y,z+dz),block.m_49966_());
                return 1;
            }
            case "kill" -> {current.m_6074_();return 1;}
            case "state" -> {return 1;}
            case "host" -> {p.m_8999_(p.m_284548_(),Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),0,0);return 1;}
            case "exit" -> {flash=null;TestSessions.exit(p);current=null;bots.clear();return 1;}
            default -> {
                look(p,current);
                int code=command(p,"act "+line);
                if(code==1&&v[0].equals("walk")){botStart=current.m_20182_();botWalk=Integer.parseInt(v[3]);}
                return code;
            }
        }
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event)throws Exception{
        if(event.phase!=TickEvent.Phase.END||event.getServer().m_6846_().m_11314_().isEmpty()||++warm<60)return;
        if(botWalk>0 && --botWalk==0)botWalked=current.m_20182_().m_82554_(botStart);
        if(!Files.isDirectory(path))Files.createDirectories(path);
        if(trace){
            var log=new StringBuilder();
            for(var b:bots.values())if(b.m_6084_())log.append(b.m_9236_().m_46467_()).append(" ").append(b.m_19879_())
                .append(" ").append(b.m_20185_()).append(" ").append(b.m_20186_()).append(" ").append(b.m_20189_())
                .append(" ").append(b.m_146908_()).append(" ").append(TeamDispatch.role(b)).append("\n");
            Files.writeString(path.resolve("trace"),log,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }
        if(!Files.exists(path.resolve("request")))return;
        String[] input=Files.readString(path.resolve("request")).strip().split("\n",2);
        Files.delete(path.resolve("request"));var reply=new JsonObject();
        try{var p=event.getServer().m_6846_().m_11314_().get(0);reply.addProperty("command",input[1]);reply.addProperty("result",run(p,input[1]));reply.add("state",state(p));}
        catch(Throwable t){reply.addProperty("error",t.toString());t.printStackTrace();}
        var tmp=path.resolve("reply.tmp");Files.writeString(tmp,reply.toString());Files.move(tmp,path.resolve("reply-"+Long.parseLong(input[0])),StandardCopyOption.ATOMIC_MOVE);
    }
}
