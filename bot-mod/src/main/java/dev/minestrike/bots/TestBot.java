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

public final class TestBot extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> CT=SynchedEntityData.m_135353_(TestBot.class,EntityDataSerializers.f_135035_);
    public UUID owner;
    public CombatSettings combat;
    public boolean moving,shooting;
    public String navigation="静止",fire="关闭";
    private final ArrayDeque<Integer> route=new ArrayDeque<>();
    private final Map<Long,Integer> blocked=new HashMap<>();
    private Vec3 lastProgress;
    private int stuck,retry,current=-1,target=-1,shots;
    private boolean drawn;
    public TestBot(EntityType<? extends TestBot> type,Level level) { super(type,level);m_21557_(false); }
    public static AttributeSupplier.Builder attributes() {
        return Mob.m_21552_().m_22268_(Attributes.f_22276_,20).m_22268_(Attributes.f_22279_,.25)
            .m_22268_(Attributes.f_22277_,64).m_22268_(Attributes.f_22281_,0);
    }
    @Override protected void m_8097_() { super.m_8097_();f_19804_.m_135372_(CT,true); }
    @Override protected void m_8099_() {} // No hidden wandering, retaliation, or original csmod goals.
    @Override protected float m_6431_(Pose pose,EntityDimensions dimensions) { return Math.min(1.62f,dimensions.f_20378_-.02f); }
    public String team() { return f_19804_.m_135370_(CT)?"ct":"t"; }
    public void setup(ServerPlayer p,ItemStack gun) {
        var s=TestSessions.get(p);owner=p.m_20148_();combat=s.settings();
        f_19804_.m_135381_(CT,s.team().equals("ct"));
        m_21051_(Attributes.f_22276_).m_22100_(combat.health());m_21153_((float)combat.health());
        TestSessions.armor(this,s.map(),team());m_8061_(EquipmentSlot.MAINHAND,gun);
        for(EquipmentSlot slot:EquipmentSlot.values())m_21409_(slot,0);
        m_6593_(net.minecraft.network.chat.Component.m_237113_(team().toUpperCase()+" BOT"));m_20340_(true);
        m_7678_(p.m_20185_(),p.m_20186_(),p.m_20189_(),p.m_146908_(),0);
    }
    @Override public boolean m_20086_(CompoundTag tag) { return false; }
    @Override public boolean m_6785_(double distance) { return false; }
    @Override protected void m_7625_(net.minecraft.world.damagesource.DamageSource source,boolean recentlyHit) {} // No test equipment drops.
    @Override public void m_8119_() {
        super.m_8119_();if(m_9236_().f_46443_||!m_6084_())return;
        var server=m_9236_().m_7654_();ServerPlayer p=owner==null?null:server.m_6846_().m_11259_(owner);
        if(p==null||!TestSessions.active(p)||p.m_9236_()!=m_9236_()) { m_146870_();return; }
        if(combat==null)combat=TestSessions.settings(p);
        armor();
        if(moving)moveTick();else m_21573_().m_26573_();
        shootTick();
    }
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
    private boolean within(Path path) {
        for(int i=0;i<path.m_77398_();i++) { var n=path.m_77375_(i);if(!RouteGraph.inside(n.f_77271_+.5,n.f_77272_,n.f_77273_+.5))return false; }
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
        return !side.isEmpty()&&!side.equals(team())&&m_21574_().m_148306_(entity);
    }
    private void shootTick() {
        if(!(m_21205_().m_41720_() instanceof IGun gun))return;
        IGunOperator operator=IGunOperator.fromLivingEntity(this);
        if(!drawn) { operator.initialData();operator.draw(this::m_21205_);drawn=true; }
        if(!shooting) { operator.aim(false);return; }
        if(shots>=m_21205_().m_41784_().m_128451_(ShopAmmo.TOTAL)) { fire="弹药耗尽";operator.aim(false);return; }
        LivingEntity targetEntity=null;double closest=40*40;
        for(LivingEntity e:m_9236_().m_6443_(LivingEntity.class,m_20191_().m_82400_(40),this::enemy)) {
            double d=m_20280_(e);if(d<closest) { closest=d;targetEntity=e; }
        }
        if(targetEntity==null) { fire="没有可见敌方";operator.aim(false);return; }
        Vec3 aim=targetEntity.m_20182_().m_82520_(0,targetEntity.m_20206_()*.65,0).m_82546_(m_146892_());
        float yaw=(float)(Math.toDegrees(Math.atan2(aim.f_82481_,aim.f_82479_))-90);
        float pitch=(float)-Math.toDegrees(Math.atan2(aim.f_82480_,Math.hypot(aim.f_82479_,aim.f_82481_)));
        m_146922_(yaw);m_146926_(pitch);f_20885_=yaw;f_20883_=yaw;operator.aim(true);
        if(gun.getCurrentAmmoCount(m_21205_())<=0&&!gun.hasBulletInBarrel(m_21205_())) {
            if(gun.getDummyAmmoAmount(m_21205_())<=0) { fire="弹药耗尽";return; }
            operator.reload();fire="换弹";return;
        }
        ShootResult result=operator.shoot(()->pitch,()->yaw);
        if(result==ShootResult.NEED_BOLT) { operator.bolt();fire="拉栓"; }
        else if(result==ShootResult.NOT_DRAW) { operator.draw(this::m_21205_);fire="举枪"; }
        else if(result==ShootResult.SUCCESS) { shots++;fire="射击 "+shots; }
        else fire=result.name();
    }
}
