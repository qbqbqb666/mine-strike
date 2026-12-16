package dev.minestrike.bots;

import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import java.util.*;

@Mod.EventBusSubscriber(modid=BotMod.ID)
public final class BotEvents {
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        var root=Commands.m_82127_("csbot");
        var demo=Commands.m_82127_("demo").executes(c->DustDemo.command(c.getSource().m_81375_(),""));
        for(String op:List.of("easy","normal","hard","status","stop"))
            demo.then(Commands.m_82127_(op).executes(c->DustDemo.command(c.getSource().m_81375_(),op)));
        root.then(demo);
        for(String action:List.of("enter","exit","add","move","shoot","clear","status"))
            root.then(Commands.m_82127_(action).executes(c->run(c.getSource().m_81375_(),action)));
        root.then(Commands.m_82127_("actions").executes(c->{
            TestSessions.message(c.getSource().m_81375_(),"对准本人 bot：/csbot act <动作>。face/track/look/untrack，walk/goto/stop/crouch/stand/jump，slot/aim/unaim/fire/reload/bolt，knife，prime/throw/cancel，bag/near/equip/drop/pickup/replace，stock/budget/buy/refund，c4 take/plant/defuse/cancel。个人决策用 ai on/off/status/reports。");return 1;
        }));
        root.then(Commands.m_82127_("act").then(Commands.m_82129_("action",com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c->{
            ServerPlayer p=c.getSource().m_81375_();
            if(DustDemo.watching(p))return 0;
            TestBot b=TestSessions.active(p)?target(p):null;
            if(b==null){TestSessions.message(p,"请在测试房间对准本人 bot");return 0;}
            try{
                String input=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"action").strip();
                if(input.equals("ai")||input.startsWith("ai "))TestSessions.message(p,b.brain.command(input));
                else {
                    if(!Set.of("bag","stock","near").contains(input.split(" ")[0]))b.brain.close("manual");
                    TestSessions.message(p,b.actions.execute(p,input));
                }
                return 1;
            }
            catch(IllegalArgumentException|IllegalStateException ex){b.actions.last="失败："+ex.getMessage();TestSessions.message(p,b.actions.last);return 0;}
        })));
        var team=Commands.m_82127_("team");
        team.executes(c->TeamDispatch.command(c.getSource().m_81375_(),"status"));
        team.then(Commands.m_82129_("operation",com.mojang.brigadier.arguments.StringArgumentType.greedyString())
            .executes(c->TeamDispatch.command(c.getSource().m_81375_(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"operation"))));
        e.getDispatcher().register(root.then(team));
    }
    private static int run(ServerPlayer p,String action) {
        if(DustDemo.watching(p)&&!action.equals("exit")&&!action.equals("status")){
            TestSessions.message(p,"演示中，使用 /csbot demo stop 退出");return 0;
        }
        if(action.equals("enter")) { TestSessions.enter(p);return 1; }
        if(action.equals("exit")) { TestSessions.exit(p);return 1; }
        if(!TestSessions.active(p)) { TestSessions.message(p,"请先通过F6第三入口进入人机测试。");return 0; }
        try {
            if(action.equals("add")) {
                long count=p.m_9236_().m_6443_(TestBot.class,p.m_20191_().m_82400_(128),b->p.m_20148_().equals(b.owner)).size();
                if(count>=16)throw new IllegalArgumentException("首版每人最多16个bot；可用 /csbot clear 清理。");
                var gun=BotEquipment.copy(p);TestBot bot=BotMod.BOT.get().m_20615_(p.m_9236_());
                if(bot==null)throw new IllegalStateException("bot实体创建失败");
                bot.setup(p,gun);
                if(!p.m_9236_().m_7967_(bot)){bot.player.attached=false;throw new IllegalStateException("bot生成被事件取消");}
                TestSessions.message(p,"已生成 "+bot.team().toUpperCase()+" bot；移动/射击关闭。对准它使用 /csbot move 或 shoot。");
            } else if(action.equals("clear")) {
                TestSessions.removeOwned(p);TestSessions.message(p,"已清理你生成的测试bot。");
            } else {
                TestBot bot=target(p);
                if(bot==null)throw new IllegalArgumentException("请对准20格内、无遮挡的本人测试bot。");
                if(action.equals("move")||action.equals("shoot"))bot.brain.close("manual");
                if(action.equals("move")){bot.actions.stopMoveIfManual();bot.toggleMove();}
                if(action.equals("shoot"))bot.toggleShoot();
                TestSessions.message(p,"bot "+bot.team().toUpperCase()+" 移动="+bot.moving+" 射击="+bot.shooting
                    +" | "+bot.navigation+" | "+bot.fire+" | "+bot.actions.status()+" | AI "+bot.decisionStatus());
            }
            return 1;
        } catch(RuntimeException ex) { TestSessions.message(p,ex.getMessage()==null?"指令执行失败":ex.getMessage());return 0; }
    }
    public static TestBot target(ServerPlayer p) {
        Vec3 start=p.m_146892_(),end=start.m_82549_(p.m_20252_(1).m_82490_(20));
        var wall=p.m_9236_().m_45547_(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        double best=start.m_82557_(wall.m_82450_());TestBot result=null;
        for(TestBot b:p.m_9236_().m_6443_(TestBot.class,p.m_20191_().m_82400_(21),b->p.m_20148_().equals(b.owner)&&b.m_6084_())) {
            Optional<Vec3> hit=b.m_20191_().m_82400_(.06).m_82371_(start,end);
            if(hit.isPresent()&&start.m_82557_(hit.get())<=best) { best=start.m_82557_(hit.get());result=b; }
        }
        return result;
    }
    @SubscribeEvent public static void teamReport(PersonalAI.ReportEvent e){TeamDispatch.onReport(e);}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if(e.getEntity() instanceof ServerPlayer p)TestSessions.recover(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { if(e.getEntity() instanceof ServerPlayer p&&TestSessions.active(p))TestSessions.exit(p); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { if(e.getEntity() instanceof ServerPlayer p&&TestSessions.active(p))TestSessions.exit(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e) { OfficialMatch.stop();TeamDispatch.clear();TestSessions.stop(e.getServer()); }
    @SubscribeEvent public static void rosters(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().m_129921_() % 5 == 0) {TestSessions.syncRosters(e.getServer());TeamDispatch.tick(e.getServer());OfficialMatch.tick();DustDemo.tickAll();}
        if(e.phase==TickEvent.Phase.END)TeamDispatch.effects();
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p&&TestSessions.active(p)) {
            if (!(p instanceof BotPlayer)) dev.minestrike.skins.ShopHotbar.refresh(p);
            p.m_36324_().m_38705_(20);
            if(p.m_9236_()!=TestSessions.get(p).map().getServerLevel())TestSessions.exit(p);
        }
    }
    @SubscribeEvent public static void joined(EntityJoinLevelEvent e) {
        if(!e.getLevel().f_46443_ && TestSessions.expiredEntity(e.getEntity())) { e.setCanceled(true);return; }
        if(!e.getLevel().f_46443_&&e.getEntity() instanceof TestBot bot&&bot.owner==null)e.setCanceled(true);
        if(!e.getLevel().f_46443_&&e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                &&projectile.m_19749_() instanceof ServerPlayer p&&TestSessions.active(p))
            TestSessions.markOwned(projectile,p);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void hurt(LivingHurtEvent e) {
        Entity attacker=e.getSource().m_7639_();String a=attacker instanceof LivingEntity l?TestSessions.team(l):"";
        String b=TestSessions.team(e.getEntity());
        if(attacker instanceof TestBot bot&&bot.player!=null&&bot.player.official()&&bot==e.getEntity()){
            var types=club.pisquad.minecraft.csgrenades.registery.ModDamageType.INSTANCE;
            if(e.getSource().m_276093_(types.getHEGRENADE_EXPLOSION())||e.getSource().m_276093_(types.getINCENDIARY_FIRE())
                    ||e.getSource().m_276093_(types.getMOLOTOV_FIRE()))return;
        }
        if((attacker instanceof TestBot||attacker instanceof BotPlayer)&&b.isEmpty())e.setCanceled(true);
        else if(!a.isEmpty()&&a.equals(b)&&(attacker instanceof TestBot||attacker instanceof BotPlayer
                ||e.getEntity() instanceof TestBot||attacker instanceof ServerPlayer p&&TestSessions.active(p)))e.setCanceled(true);
    }
    enum Sound {
        STEP(36),RUN(44),LAND(44),FIRE(66),RELOAD(32),THROW(32),IMPACT(24),DECOY(66),BEEP(12),INTERACT(40);
        final int memory;
        Sound(int memory){this.memory=memory;}
    }
    static void sound(LivingEntity source,Vec3 origin,Sound kind){
        double range=switch(kind){
            case STEP,RUN -> BotHearing.steps();
            case RELOAD -> com.tacz.guns.config.common.GunConfig.DEFAULT_GUN_OTHER_SOUND_DISTANCE.get();
            default -> 16;
        };
        double volume=switch(kind){
            case THROW -> .2;
            case STEP,RUN -> BotHearing.stepVolume(source,origin);
            default -> 1;
        };
        sound(source,origin,kind,range,volume);
    }
    private static void sound(LivingEntity source,Vec3 origin,Sound kind,double range,double volume){
        LivingEntity actor=source instanceof BotPlayer player?player.body:source;
        if(actor==null||range<=0||volume<=0||!(actor.m_9236_() instanceof net.minecraft.server.level.ServerLevel level))return;
        String side=TestSessions.team(actor);
        if(side.isEmpty())return;
        for(var listener:level.m_6443_(TestBot.class,new AABB(origin,origin).m_82400_(range),
                b->b.brain!=null&&b.brain.enabled&&!side.equals(b.team())))
            listener.brain.hear(actor,origin,kind,range,volume);
    }
    public static void shot(LivingEntity source,int range,float volume){
        sound(source,source.m_20182_(),Sound.FIRE,range,volume);
    }
    public static String decoyVoice(Entity owner){
        if(owner instanceof TestBot bot&&bot.player!=null)
            for(var stack:bot.player.m_150109_().f_35974_)
                if(stack.m_41720_() instanceof com.tacz.guns.api.item.IGun gun)return gun.getGunId(stack).toString();
        return null;
    }
    public static void grenade(club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity item,boolean decoy){
        if(item.m_19749_() instanceof LivingEntity actor)
            sound(actor,item.m_20182_(),decoy?Sound.DECOY:Sound.IMPACT,decoy?48:16,decoy?.8:.09);
    }
    public static void interaction(LivingEntity source,Vec3 position){
        sound(source,position,Sound.INTERACT,48,3);
    }
    public static void beep(com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity device){
        var actor=device.getOwner(); if(actor!=null)
            sound(actor,device.m_20182_(),Sound.BEEP,dev.minestrike.skins.BombAudio.BEEP_RANGE,1);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void step(VanillaGameEvent e){
        if(!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel)
                ||!(e.getCause() instanceof LivingEntity actor)||actor.m_20067_())return;
        var event=e.getVanillaEvent();
        if(event==net.minecraft.world.level.gameevent.GameEvent.f_157770_&&actor.f_19789_>3f)
            sound(actor,e.getEventPosition(),Sound.LAND);
        else if(event==net.minecraft.world.level.gameevent.GameEvent.f_157785_&&!actor.m_6144_())
            sound(actor,e.getEventPosition(),actor.m_20142_()?Sound.RUN:Sound.STEP);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void reload(com.tacz.guns.api.event.common.GunReloadEvent e){
        if(e.getLogicalSide().isServer())sound(e.getEntity(),e.getEntity().m_20182_(),Sound.RELOAD);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void thrown(EntityJoinLevelEvent e){
        if(!e.getLevel().f_46443_&&e.getEntity() instanceof club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity item
                &&item.m_19749_() instanceof LivingEntity owner)sound(owner,item.m_20182_(),Sound.THROW);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damaged(LivingDamageEvent e) {
        if(e.getAmount()<=0)return;
        Entity source=e.getSource().m_7639_();
        OfficialMatch.damage(e.getEntity(),source,e.getAmount());
        if(!(e.getEntity() instanceof TestBot bot)||bot.brain==null)return;
        if(source instanceof BotPlayer actor)source=actor.body;
        if(source instanceof LivingEntity other)bot.brain.hitFrom(other);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void matchDeath(LivingDeathEvent e) {
        if(e.getEntity() instanceof TestBot b)OfficialMatch.death(b,e.getSource());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent e) {
        if(e.getEntity() instanceof ServerPlayer p&&TestSessions.active(p))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void gunDamage(EntityHurtByGunEvent.Pre e) {
        if(e.getHurtEntity() instanceof TestBot bot&&bot.combat!=null) {
            int region=BotHits.region(e.getHurtEntity());
            if(e.isHeadShot())e.setHeadshotMultiplier((float)bot.combat.multiplier(1));
            else if(region>=0)e.setBaseAmount((float)(e.getBaseAmount()*bot.combat.multiplier(region)));
        }
    }
    @SubscribeEvent public static void toss(ItemTossEvent e) {
        if(e.getPlayer() instanceof ServerPlayer p&&TestSessions.active(p)) {
            TestSessions.markOwned(e.getEntity(),p);
        }
    }
    @SubscribeEvent public static void pickup(EntityItemPickupEvent e) {
        if(!TestSessions.canPickup(e.getItem(),e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e) {
        if(e.getEntity() instanceof ServerPlayer p&&TestSessions.active(p))e.setCanceled(true);
    }
    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent e) {
        if(e.getPlayer() instanceof ServerPlayer p&&TestSessions.active(p))e.setCanceled(true);
    }
    @SubscribeEvent public static void container(PlayerInteractEvent.RightClickBlock e) {
        if(e.getEntity() instanceof ServerPlayer p&&TestSessions.active(p))e.setCanceled(true);
    }
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate e) {
        if(e.getLevel() instanceof net.minecraft.server.level.ServerLevel l&&TestSessions.busyWorld(l))e.getAffectedBlocks().clear();
    }
    private BotEvents() {}
}
