package dev.minestrike.bots;

import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import dev.minestrike.skins.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

public final class TestBot extends PathfinderMob implements BombDamage.PlayerBody {
    private static final UUID HERO_SPEED=UUID.fromString("4f34cb29-66cb-440f-b591-c3722b84130d");
    private static final EntityDataAccessor<Boolean> CT=SynchedEntityData.m_135353_(TestBot.class,EntityDataSerializers.f_135035_);
    private static final EntityDataAccessor<String> AGENT=SynchedEntityData.m_135353_(TestBot.class,EntityDataSerializers.f_135030_);
    private static final EntityDataAccessor<Long> FLASH_UNTIL=SynchedEntityData.m_135353_(TestBot.class,EntityDataSerializers.f_244073_);
    void flashUntil(long tick){f_19804_.m_135381_(FLASH_UNTIL,tick);}
    public long flashEndTick(){return f_19804_.m_135370_(FLASH_UNTIL);}
    String agent(){return f_19804_.m_135370_(AGENT);}
    public UUID owner;
    BotPlayer player;
    BotActions actions;
    PersonalAI brain;
    public String decisionStatus(){return brain==null?"off":brain.status();}
    @Override public Iterable<ItemStack> m_6167_(){return player==null?super.m_6167_():player.m_6167_();}
    @Override public Iterable<ItemStack> m_6168_(){return player==null?super.m_6168_():player.m_6168_();}
    @Override public ItemStack m_6844_(EquipmentSlot slot) {
        return player==null?super.m_6844_(slot):player.m_6844_(slot);
    }
    @Override public void m_8061_(EquipmentSlot slot,ItemStack stack) {
        if(player==null)super.m_8061_(slot,stack);else player.m_8061_(slot,stack);
    }
    public CombatSettings combat;
    public boolean moving,shooting;
    public String navigation="静止",fire="关闭";
    private final ArrayDeque<Integer> route=new ArrayDeque<>();
    private final Map<Long,Integer> blocked=new HashMap<>();
    private Vec3 lastProgress;
    private int stuck,retry,current=-1,target=-1,shots;
    private ItemStack drawn=ItemStack.f_41583_;
    public TestBot(EntityType<? extends TestBot> type,Level level) { super(type,level);m_21557_(false); }
    public static AttributeSupplier.Builder attributes() {
        return Mob.m_21552_().m_22268_(Attributes.f_22276_,20).m_22268_(Attributes.f_22279_,.25)
            .m_22268_(Attributes.f_22277_,64).m_22268_(Attributes.f_22281_,0);
    }
    @Override protected void m_8097_() {
        super.m_8097_();f_19804_.m_135372_(CT,true);f_19804_.m_135372_(AGENT,"");
        f_19804_.m_135372_(FLASH_UNTIL,0L);
    }
    @Override protected void m_8099_() {} // No hidden wandering, retaliation, or original csmod goals.
    @Override public EntityDimensions m_6972_(Pose pose) {
        if(player!=null)return player.m_6972_(pose);
        EntityDimensions standing=super.m_6972_(pose);
        return pose==Pose.CROUCHING?standing.m_20390_(1,1.5f/1.8f):standing;
    }
    @Override protected float m_6431_(Pose pose,EntityDimensions dimensions) {
        return player!=null?player.m_20236_(pose):Math.min(pose==Pose.CROUCHING?1.27f:1.62f,dimensions.f_20378_-.02f);
    }
    boolean canStand(){return m_20175_(Pose.STANDING);}
    void crouch(boolean value) {
        Pose pose=value?Pose.CROUCHING:Pose.STANDING;
        if(!value&&!m_20175_(pose))throw new IllegalStateException("头顶受阻，无法起身");
        m_20260_(value);m_20124_(pose);player.m_20124_(pose);
    }
    public String team() { return f_19804_.m_135370_(CT)?"ct":"t"; }
    public void setup(ServerPlayer p,ItemStack gun) {setup(p,gun,TestSessions.get(p).team());}
    void setup(ServerPlayer p,ItemStack gun,String side) {
        var s=TestSessions.get(p);owner=p.m_20148_();combat=s.settings();
        f_19804_.m_135381_(CT,side.equals("ct"));
        m_21051_(Attributes.f_22276_).m_22100_(combat.health());m_21153_((float)combat.health());
        m_20084_(BotPlayer.freeSeat(p));
        player=new BotPlayer(this,p);
        actions=new BotActions(this,player);
        brain=new PersonalAI(this,player,actions);
        TestSessions.armor(this,s.map(),team());
        player.initKit(gun);
        for(EquipmentSlot slot:EquipmentSlot.values())m_21409_(slot,0);
        m_6593_(net.minecraft.network.chat.Component.m_237113_(team().toUpperCase()+" BOT"));m_20340_(true);
        m_7678_(p.m_20185_(),p.m_20186_(),p.m_20189_(),p.m_146908_(),0);
    }
    void bind(BotPlayer p,String side,Difficulty level,int round) {
        owner=p.m_20148_();m_20084_(owner);
        player=p;p.body=this;
        f_19804_.m_135381_(CT,side.equals("ct"));
        f_19804_.m_135381_(AGENT,AgentSkins.chosen(side,p.seat.choices()));
        combat=p.room.settings();
        float max=(combat==null?20:(float)combat.health())*(float)StarHero.healthMultiplier(p.hero());
        double speedBonus=StarHero.movementSpeedMultiplier(p.hero())-1;
        for(LivingEntity actor:List.of(this,p)){
            actor.m_21051_(Attributes.f_22276_).m_22100_(max);
            var speed=actor.m_21051_(Attributes.f_22279_);
            speed.m_22100_(0.25);
            speed.m_22120_(HERO_SPEED);
            if(speedBonus!=0)speed.m_22118_(new AttributeModifier(HERO_SPEED,"Star movement speed",speedBonus,AttributeModifier.Operation.MULTIPLY_TOTAL));
            actor.m_21153_(max);
        }
        for(EquipmentSlot slot:EquipmentSlot.values())m_21409_(slot,0);
        m_6593_(net.minecraft.network.chat.Component.m_237113_(p.seat.name()));m_20340_(true);
        actions=new BotActions(this,p);
        brain=new PersonalAI(this,p,actions);
        brain.difficulty=level;
        brain.aim=new Difficulty.Aim(p.talent,new Random(),p.hero(),round);
    }
    @Override public boolean m_20086_(CompoundTag tag) { return false; }
    @Override public boolean m_6785_(double distance) { return false; }
    @Override protected void m_7625_(net.minecraft.world.damagesource.DamageSource source,boolean recentlyHit) {
        if(player!=null&&player.official())return;
        boolean reportDrop=brain!=null&&brain.enabled&&brain.carry();
        if(brain!=null)brain.close("death");
        if(actions!=null)actions.deathDrops();
        if(reportDrop&&!brain.carry())brain.droppedOnDeath();
    }
    @Override public void m_8119_() {
        float yaw=m_146908_(),pitch=m_146909_();
        super.m_8119_();
        if(!m_6084_())return;
        if(m_9236_().f_46443_){
            if(m_9236_().m_46467_()<flashEndTick())BotClient.flashParticle(this);
            return;
        }
        if(actions!=null&&actions.looking){
            actions.looking=false;
            if(brain.enabled){
                m_146922_(yaw);m_146926_(pitch);f_20885_=yaw;f_20883_=yaw;
            }
        }
        if(player!=null&&player.official()){
            player.m_21153_(m_21223_());
            if(!OfficialMatch.live(this))return;
        }else{
            var server=m_9236_().m_7654_();ServerPlayer p=owner==null?null:server.m_6846_().m_11259_(owner);
            if(p==null||!TestSessions.active(p)||p.m_9236_()!=m_9236_()) { m_146870_();return; }
            if(combat==null)combat=TestSessions.settings(p);
        }
        player.syncPose();
        actions.tick();
        armor();
        if(brain.enabled)brain.tick();
        if(moving)moveTick();else if(!actions.traveling())m_21573_().m_26573_();
        shootTick();
    }
    @Override public void onRemovedFromWorld() {
        if(brain!=null)brain.close("removed");
        if(player==null||!player.official()){
            if(actions!=null)actions.removed();
            if(player!=null)player.attached=false;
        }
        super.onRemovedFromWorld();
    }
    @Override protected void m_7355_(net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        if(player!=null&&!m_9236_().f_46443_&&!m_6144_()&&!m_20067_())player.step(pos,state);
    }
    @Override public void m_7023_(Vec3 input) {
        if(actions!=null && actions.manualTravel(input))return;
        super.m_7023_(input);
    }
    void vanillaTravel(Vec3 input) { super.m_7023_(input); }
    net.minecraft.core.BlockPos floorPos(){return m_20099_();}
    void jumpNow() { if(!m_20096_())throw new IllegalStateException("尚未落地");m_6135_(); }
    private void armor() {
        if(combat==null)return;
        var a=m_21051_(Attributes.f_22284_);UUID id=UUID.fromString("90ba575b-5675-4015-8f0e-7d6f0d1c947a");
        a.m_22120_(id);
        List<Collection<AttributeModifier>> gear=new ArrayList<>();
        for(var slot:CombatStats.SLOTS) {
            var stack=m_6844_(slot);gear.add(stack.m_41619_()?null:stack.m_41638_(slot).get(Attributes.f_22284_));
        }
        double delta=CombatStats.armorTarget(a,combat,gear)-CombatStats.raw(a,null);
        double scale=CombatStats.additionScale(a,null);
        if(Math.abs(delta)>1e-7&&scale>0)a.m_22118_(new AttributeModifier(id,"Bot test armor",delta/scale,AttributeModifier.Operation.ADDITION));
    }
    public void toggleMove() {
        moving=!moving;route.clear();target=-1;stuck=0;lastProgress=null;retry=0;blocked.clear();
        m_21573_().m_26573_();navigation=moving?"选择目的点":"静止";
    }
    public void toggleShoot() { shooting=!shooting;fire=shooting?"寻找敌方":"关闭"; }
    private double distance(int index) {
        var n=RouteGraph.POINTS.get(index);return m_20182_().m_82557_(new Vec3(n.x(),n.y(),n.z()));
    }
    private void moveTick() {
        if(!RouteGraph.inside(m_20185_(),m_20186_(),m_20189_())) {
            navigation="超出测试区域，请在S点附近生成";m_21573_().m_26573_();return;
        }
        if(retry>0) { retry--;return; }
        blocked.entrySet().removeIf(e->e.getValue()<=f_19797_);
        if(target>=0&&distance(target)<.7*.7) {
            current=target;target=-1;m_21573_().m_26573_();stuck=0;lastProgress=null;
        }
        if(target<0) {
            if(route.isEmpty()) {
                current=0;for(int i=1;i<RouteGraph.POINTS.size();i++)if(distance(i)<distance(current))current=i;
                if(distance(current)>1)route.add(current);
                int end=m_217043_().m_188503_(RouteGraph.POINTS.size()-1);if(end>=current)end++;
                route.addAll(RouteGraph.route(current,end,blocked.keySet()));
            }
            if(route.isEmpty()) { navigation="无可达分支，稍后重选";retry=40;return; }
            target=route.removeFirst();var n=RouteGraph.POINTS.get(target);
            Path path=m_21573_().m_26524_(n.x(),n.y(),n.z(),0);
            if(path==null||!path.m_77403_()||!within(path)||!m_21573_().m_26536_(path,1)) { fail("路径不可达");return; }
            navigation="前往 "+n.name();lastProgress=m_20182_();stuck=0;
        }
        if(lastProgress!=null&&m_20182_().m_82557_(lastProgress)>.12*.12) { lastProgress=m_20182_();stuck=0; }
        else if(++stuck>60||m_21573_().m_26571_())fail("受阻，重新选路");
    }
    boolean within(Path path) {
        for(int i=0;i<path.m_77398_();i++) { var n=path.m_77375_(i);if(brain!=null&&brain.dust!=null){
                if(!brain.dust.map.bounds.contains(new Vec3(n.f_77271_+.5,n.f_77272_,n.f_77273_+.5)))return false;
            }else if(!RouteGraph.inside(n.f_77271_+.5,n.f_77272_,n.f_77273_+.5))return false; }
        return true;
    }
    private void fail(String reason) {
        if(current>=0&&target>=0)blocked.put(RouteGraph.key(current,target),f_19797_+200);
        BotMod.LOG.info("[bot-nav] {} reason={} edge={}->{}",m_20148_(),reason,current,target);
        navigation=reason;route.clear();target=-1;retry=20;stuck=0;m_21573_().m_26573_();
    }
    private boolean enemy(LivingEntity entity) {
        if(entity==this||!entity.m_6084_()||entity.m_9236_()!=m_9236_())return false;
        String side=TestSessions.team(entity);
        return !side.isEmpty()&&!side.equals(team())&&brain.vision.clearSight(entity);
    }
    static Vec3 aimPoint(LivingEntity target) {
        return target.m_20182_().m_82520_(0,target.m_20206_()*.65,0);
    }
    private void shootTick() {
        if(!(m_21205_().m_41720_() instanceof IGun gun)) { drawn=ItemStack.f_41583_;return; }
        IGunOperator operator=IGunOperator.fromLivingEntity(this);
        if(drawn!=m_21205_()) { operator.initialData();operator.draw(this::m_21205_);drawn=m_21205_(); }
        if(!shooting) { operator.aim(actions.aim);return; }

        LivingEntity targetEntity=actions.tracked;double closest=Double.POSITIVE_INFINITY;
        if(targetEntity!=null && !enemy(targetEntity)) { fire="目标非可见敌方";return; }
        if(targetEntity==null && !brain.enabled)for(LivingEntity e:m_9236_().m_6443_(LivingEntity.class,m_20191_().m_82400_(brain.vision.viewDistance()),this::enemy)) {
            double d=m_20280_(e);if(d<closest) { closest=d;targetEntity=e; }
        }
        if(targetEntity==null) { fire="没有可见敌方";operator.aim(false);return; }
        Vec3 aim=brain.shotPoint(targetEntity).m_82546_(m_146892_());
        float yaw=(float)(Math.toDegrees(Math.atan2(aim.f_82481_,aim.f_82479_))-90);
        float pitch=(float)-Math.toDegrees(Math.atan2(aim.f_82480_,Math.hypot(aim.f_82479_,aim.f_82481_)));
        m_146922_(yaw);m_146926_(pitch);f_20885_=yaw;f_20883_=yaw;operator.aim(true);
        if(!PersonalAI.loaded(m_21205_())) {
            if(gun.getDummyAmmoAmount(m_21205_())<=0) { shooting=false;actions.single=false;fire="弹药耗尽";operator.aim(actions.aim);return; }
            operator.reload();fire="换弹";return;
        }
        ShootResult result=operator.shoot(()->pitch,()->yaw);
        if(result==ShootResult.NEED_BOLT) { operator.bolt();fire="拉栓"; }
        else if(result==ShootResult.NOT_DRAW) { operator.draw(this::m_21205_);fire="举枪"; }
        else if(result==ShootResult.SUCCESS) { shots++;fire="射击 "+shots;if(actions.single){shooting=false;actions.single=false;} }
        else fire=result.name();
    }
}
