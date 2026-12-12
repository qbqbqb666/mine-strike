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
    private int warm;
    private final Map<String,TestBot> bots=new HashMap<>();
    private TestBot current;
    private volatile int clientWalk;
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
        for(var e:p.m_284548_().m_8583_()) {
            if(e instanceof MatchDropEntity||e instanceof ItemEntity||e.getClass().getName().contains("PracticeBomb")||e.getClass().getName().contains("csgrenades")) {
                JsonObject d=new JsonObject();d.addProperty("id",e.m_19879_());d.addProperty("type",e.getClass().getSimpleName());d.addProperty("x",e.m_20185_());d.addProperty("z",e.m_20189_());
                if(e instanceof MatchDropEntity m)d.add("stack",stack(m.getItem()));else if(e instanceof ItemEntity m)d.add("stack",stack(m.m_32055_()));
                if(e instanceof com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity b){d.addProperty("bomb",b.getState().name());d.addProperty("progress",b.getDemolitionProgress());d.addProperty("required",b.getTotalDemolitionProgress());}
                entities.add(d);
            }
        }
        s.add("entities",entities);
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
            s.addProperty("decision",current.decisionStatus());s.addProperty("tick",current.m_9236_().m_46467_());s.addProperty("shooting",current.shooting);s.addProperty("money",room==null?-1:room.shop().getPlayerShopData(a).getMoney());s.addProperty("fire",current.fire);s.addProperty("held",a.m_150109_().f_35977_);var bag=new JsonObject();
            for(int i=0;i<a.m_150109_().m_6643_();i++){var item=a.m_150109_().m_8020_(i);if(!item.m_41619_())bag.add(""+i,stack(item));}s.add("bag",bag);
        }
        return s;
    }
    private int run(ServerPlayer p,String line)throws Exception{
        var v=line.split(" ");
        switch(v[0]){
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
            case "select" -> {current=bots.get(v[1]);return current!=null?1:0;}
            case "position" -> {current.m_7678_(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),0,0);return 1;}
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
            case "removeguns" -> {
                var inv=actor(current).m_150109_();
                for(int i=0;i<36;i++)if(inv.m_8020_(i).m_41720_() instanceof IGun)inv.m_6836_(i,ItemStack.f_41583_);
                return 1;
            }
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
                for(int y=18;y<=21;y++)level.m_46597_(new net.minecraft.core.BlockPos(x,y,z),block.m_49966_());
                return 1;
            }
            case "kill" -> {current.m_6074_();return 1;}
            case "state" -> {return 1;}
            case "host" -> {p.m_8999_(p.m_284548_(),Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),0,0);return 1;}
            case "exit" -> {TestSessions.exit(p);current=null;bots.clear();return 1;}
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
        if(!Files.exists(path.resolve("request")))return;
        String[] input=Files.readString(path.resolve("request")).strip().split("\n",2);
        Files.delete(path.resolve("request"));var reply=new JsonObject();
        try{var p=event.getServer().m_6846_().m_11314_().get(0);reply.addProperty("command",input[1]);reply.addProperty("result",run(p,input[1]));reply.add("state",state(p));}
        catch(Throwable t){reply.addProperty("error",t.toString());t.printStackTrace();}
        var tmp=path.resolve("reply.tmp");Files.writeString(tmp,reply.toString());Files.move(tmp,path.resolve("reply-"+Long.parseLong(input[0])),StandardCopyOption.ATOMIC_MOVE);
    }
}
