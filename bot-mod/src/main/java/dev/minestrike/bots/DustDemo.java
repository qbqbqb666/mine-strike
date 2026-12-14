package dev.minestrike.bots;

import java.util.*;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import static dev.minestrike.bots.DemoRules.*;

final class DustDemo {
    private static final Map<UUID,DustDemo> active=new HashMap<>();
    private static final TicketType<UUID> TICKET=TicketType.m_9462_("minestrike_demo",UUID::compareTo);
    private final ServerPlayer host;
    private final TestSessions.State session;
    private final ServerLevel level;
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<Slot> roster=new ArrayList<>();
    private final DustMap map=DustMap.get();
    private final Random random=new Random();
    private final int duration,initial;
    private TeamDispatch.Room room;
    private Difficulty difficulty;
    private int tScore,ctScore;
    private long nextRound;
    private Result result;
    private static final class Slot {
        final String side;
        final int index;
        final double talent=Math.random()*2-1;
        int money,factor;
        TestBot bot;
        final Map<Integer,ItemStack> kept=new HashMap<>();
        Slot(String side,int index,int money){this.side=side;this.index=index;this.money=money;}
        boolean alive(){return bot!=null&&bot.m_6084_();}
        void settle(Result result){
            boolean win=side.equals(result.winner);
            factor=compensation(win,factor);
            var player=bot.player;
            money=nextMoney(player.shop.getPlayerShopData(player).getMoney(),win,factor,result);
            kept.clear();
            if(!alive())return;
            var inv=player.m_150109_();
            for(int i=0;i<inv.m_6643_();i++){
                ItemStack item=inv.m_8020_(i);
                if(!item.m_41619_()&&!PracticeBomb.isBomb(item))kept.put(i,item.m_41777_());
            }
        }
    }
    static boolean watching(ServerPlayer p){return active.containsKey(p.m_20148_());}
    static boolean busy(ServerLevel level){return active.values().stream().anyMatch(d->d.level==level);}
    static void leave(ServerPlayer p){
        DustDemo demo=active.remove(p.m_20148_());
        if(demo==null)return;
        try{
            TeamDispatch.stopDemo(demo.session.epoch());
            demo.clearRound();
        }finally{
            for(var chunk:demo.chunks)demo.level.m_7726_().m_8438_(TICKET,chunk,2,p.m_20148_());
            BotMod.LOG.info("[bot-demo] stop score={}:{} tickets={}",demo.tScore,demo.ctScore,demo.chunks.size());
        }
    }
    static int command(ServerPlayer p,String arg){
        DustDemo existing=active.get(p.m_20148_());
        if("stop".equals(arg)){
            if(existing==null){TestSessions.message(p,"当前没有演示");return 0;}
            TestSessions.exit(p);return 1;
        }
        if("status".equals(arg)||existing!=null&&arg.isBlank()){
            TestSessions.message(p,existing==null?"当前没有演示":existing.status());return existing==null?0:1;
        }
        Difficulty level;
        try{level=arg.isBlank()?Difficulty.NORMAL:Difficulty.valueOf(arg.toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException e){TestSessions.message(p,"/csbot demo [easy|normal|hard|status|stop]");return 0;}
        if(existing!=null){
            existing.difficulty=level;
            for(var slot:existing.roster)if(slot.alive())slot.bot.brain.difficulty=level;
            TestSessions.message(p,existing.status());return 1;
        }
        boolean entering=!TestSessions.active(p);
        try{
            var map=TestSessions.dust(p);
            if(map==null||map.isStart||TestSessions.otherTester(p,map)||busy(p.m_284548_()))
                throw new IllegalStateException("请在空闲 Dust2 测试房启动演示");
            if(!entering){
                String epoch=TestSessions.get(p).epoch();
                if(PracticeBomb.current(epoch)!=null||TeamDispatch.enrolled(epoch))
                    throw new IllegalStateException("请先用 /csbot exit 结束当前测试，再启动演示");
                for(Entity e:p.m_284548_().m_8583_())if(e instanceof TestBot||epoch.equals(e.getPersistentData().m_128461_("MineStrikeTestSession")))
                    throw new IllegalStateException("测试房已有 Bot 或掉落物，请先结束原测试");
            }
            DustMap.get();
            if(entering)TestSessions.enter(p,true);
            if(!TestSessions.active(p))return 0;
            DustDemo demo=new DustDemo(p,level);
            active.put(p.m_20148_(),demo);
            demo.start();
            return 1;
        }catch(RuntimeException e){
            if(watching(p)||entering&&TestSessions.active(p))TestSessions.exit(p);
            if(!(e instanceof IllegalStateException))BotMod.LOG.error("[bot-demo] startup failed",e);
            TestSessions.message(p,"无法启动演示，"+e.getMessage());return 0;
        }
    }
    private DustDemo(ServerPlayer p,Difficulty difficulty){
        host=p;level=p.m_284548_();session=TestSessions.get(p);this.difficulty=difficulty;
        JsonObject config=session.map().configToJson().getAsJsonObject();
        duration=config.has("roundTimeLimit")?config.get("roundTimeLimit").getAsInt():2300;
        initial=config.has("startMoney")?config.get("startMoney").getAsInt():800;
        for(String side:List.of("t","ct")){
            if(map.spawns.get(side).size()<5)throw new IllegalStateException("出生点不足");
            for(int i=1;i<=5;i++)roster.add(new Slot(side,i,initial));
        }
    }
    private void start(){
        var min=map.bounds.a();var max=map.bounds.b();
        for(int x=(int)min.f_82479_>>4;x<=((int)max.f_82479_>>4);x++)
            for(int z=(int)min.f_82481_>>4;z<=((int)max.f_82481_>>4);z++){
                var chunk=new ChunkPos(x,z);
                level.m_7726_().m_8387_(TICKET,chunk,2,host.m_20148_());
                chunks.add(chunk);
            }
        host.m_150109_().m_6211_();
        host.m_143403_(GameType.SPECTATOR);
        if(!host.m_5833_())throw new IllegalStateException("服务器未允许进入旁观模式");
        host.m_8999_(level,54.5,42,43.5,0,70);
        host.m_20256_(net.minecraft.world.phys.Vec3.f_82478_);
        BotNetwork.state(host,true,"sp");
        room=TeamDispatch.demoRoom(host);
        room.demo=this;
        room.dust=new DustRound(room);
        spawn();
        room.update();
        TestSessions.message(host,"Dust2 5v5 自由观战已开始，WASD 移动，空格上升，Shift 下降，/csbot demo stop 退出");
    }
    private void spawn(){
        for(String side:List.of("t","ct")){
            var positions=new ArrayList<>(map.spawns.get(side));
            Collections.shuffle(positions,random);
            for(var slot:roster)if(slot.side.equals(side)){
                var p=positions.remove(0);
                level.m_6325_((int)Math.floor(p.f_82479_)>>4,(int)Math.floor(p.f_82481_)>>4);
                TestBot b=BotMod.BOT.get().m_20615_(level);
                if(b==null)throw new IllegalStateException("测试实体创建失败");
                b.setup(host,ItemStack.f_41583_,side);
                slot.bot=b;
                b.brain.difficulty=difficulty;
                b.brain.aim=new Difficulty.Aim(slot.talent,new Random());
                b.m_6593_(Component.m_237113_(side.toUpperCase(Locale.ROOT)+" BOT "+slot.index));
                b.m_7678_(p.f_82479_,p.f_82480_,p.f_82481_,side.equals("t")?-90:90,0);
                b.player.syncPose();
                if(!slot.kept.isEmpty()){
                    var inv=b.player.m_150109_();
                    inv.m_6211_();
                    slot.kept.forEach((i,stack)->inv.m_6836_(i,stack.m_41777_()));
                }
                b.player.shop.getPlayerShopData(b.player).setMoney(slot.money);
                if(!level.m_7967_(b))throw new IllegalStateException("测试实体未加入世界");
            }
        }
        BotMod.LOG.info("[bot-demo] spawn 5+5 kept={} duration={} difficulty={}",roster.stream().filter(s->!s.kept.isEmpty()).count(),duration,difficulty);
    }
    int nextIncome(TestBot bot){
        for(var slot:roster)if(slot.bot==bot)
            return nextMoney(0,false,compensation(false,slot.factor),Result.CT_TIME);
        throw new IllegalArgumentException("演示席位不存在");
    }
    int duration(){return duration;}
    private int count(String side){
        int alive=0;
        for(var s:roster)if(s.side.equals(side)&&s.alive())alive++;
        return alive;
    }
    private String status(){
        String stage=result==null?room.dust.clock()+"s":result.reason+"  "+Math.max(0,(nextRound-room.now()+19)/20)+"s 后换局";
        return "Dust2  #"+room.dust.number+"   T "+tScore+" : "+ctScore+" CT   存活 "+count("t")+" / "+count("ct")
            +"   "+stage+"   "+difficulty+"   个人决策";
    }
    private void clearRound(){
        if(host.f_8906_.m_6198_())host.m_9213_(host);
        for(var slot:roster)if(slot.bot!=null){
            slot.bot.brain.close("demo end");
            slot.bot.m_146870_();
        }
        PracticeBomb.close(session.epoch());
        TestSessions.removeOwned(host,session.epoch());
    }
    private void advance(){
        clearRound();
        room.seats.clear();room.lastCarrier=null;room.dropNode=room.carrierNode=null;
        spawn();
        String winner=result.winner;
        result=null;
        room.dust.next(winner);
    }
    private void tick(){
        if(result!=null){
            if(room.now()>=nextRound)advance();
        }else{
            room.update();
            var bomb=PracticeBomb.current(session.epoch());
            boolean defused=room.defused||bomb!=null&&bomb.defused;
            result=DemoRules.result(count("t"),count("ct"),room.sawDevice,room.finished,defused,room.dust.clock()==0);
            if(result!=null){
                if(result.winner.equals("t"))tScore++;else ctScore++;
                for(var slot:roster){slot.bot.brain.close("demo result");slot.settle(result);}
                nextRound=room.now()+60;
                TestSessions.message(host,result.winner.toUpperCase(Locale.ROOT)+" 胜 · "+result.reason);
                BotMod.LOG.info("[bot-demo] result={} {}",result,status());
            }
        }
        if(room.now()%20<5)host.m_5661_(Component.m_237113_(status()),true);
    }
    static void tickAll(){
        for(var d:List.copyOf(active.values())){
            try{
                if(!TestSessions.active(d.host)||d.host.m_9236_()!=d.level||d.session.map().isStart){TestSessions.exit(d.host);continue;}
                d.tick();
            }catch(RuntimeException ex){
                BotMod.LOG.error("[bot-demo] ending failed simulation",ex);
                TestSessions.exit(d.host);
                TestSessions.message(d.host,"演示异常已退出，已尝试恢复测试前状态");
            }
        }
    }
}
