package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.util.FPSMUtil;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import dev.minestrike.skins.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.*;
import java.util.*;

public final class TestSessions {
    public record State(CSGameMap map,CombatSettings settings,Path snapshot,String team,String epoch,Map<String,PracticeShop> shops) {
        public PracticeShop shop() { return shops.computeIfAbsent(team, side -> PracticeShop.forTeam(map, side)); }
    }
    private static final Map<UUID,State> PLAYERS=new HashMap<>();
    public static State get(ServerPlayer p) { return p instanceof BotPlayer bot ? (bot.attached&&!bot.official()?bot.room:null) : PLAYERS.get(p.m_20148_()); }
    public static boolean active(ServerPlayer p) { return get(p)!=null; }
    static boolean otherTester(ServerPlayer p,CSGameMap map){
        return PLAYERS.entrySet().stream().anyMatch(e->e.getValue().map()==map&&!e.getKey().equals(p.m_20148_()));
    }
    public static boolean busy(CSGameMap map) { return PLAYERS.values().stream().anyMatch(s->s.map()==map); }
    public static boolean busyWorld(ServerLevel level) { return PLAYERS.values().stream().anyMatch(s->s.map().getServerLevel()==level); }
    public static CombatSettings settings(ServerPlayer p) { State s=get(p);return s==null?null:s.settings(); }
    public static String team(LivingEntity entity) {
        if(entity instanceof TestBot bot)return bot.team();
        if(entity instanceof ServerPlayer p) { if(DustDemo.watching(p))return "";State s=get(p);return s==null?OfficialMatch.side(p):s.team(); }
        return "";
    }
    public static void message(ServerPlayer p,String text) { p.m_213846_(Component.m_237113_(text)); }
    public static CSGameMap dust(ServerPlayer p) {
        if(!FPSMCore.initialized())return null;
        return FPSMCore.getInstance().getMapByClass(CSGameMap.class).stream()
            .filter(m->m.getMapName().equals("dust2")&&m.getServerLevel()==p.m_9236_()).findFirst().orElse(null);
    }
    public static Optional<com.phasetranscrystal.fpsmatch.core.map.BaseMap> itemMap(FPSMCore core, net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer p && active(p)) return Optional.of(get(p).map());
        return core.getMapByPlayer(player);
    }
    private static final ThreadLocal<ServerPlayer> objectivePickup=new ThreadLocal<>();
    public static State pickupRoom(net.minecraft.world.entity.player.Player player) {
        return objectivePickup.get()==player && player instanceof ServerPlayer server ? get(server) : null;
    }
    public static void touch(Entity entity,net.minecraft.world.entity.player.Player player) {
        if(!(entity instanceof net.minecraft.world.entity.item.ItemEntity drop) || !(player instanceof ServerPlayer server)
            || !active(server) || !canPickup(entity,player) || !(PracticeBomb.isBomb(drop.m_32055_())
                || drop.m_32055_().m_150930_(com.phasetranscrystal.blockoffensive.item.BOItemRegister.BOMB_DISPOSAL_KIT.get()))) {
            entity.m_6123_(player);return;
        }
        ServerPlayer previous=objectivePickup.get();
        objectivePickup.set(server);
        try {entity.m_6123_(player);}
        finally {if(previous==null)objectivePickup.remove();else objectivePickup.set(previous);}
    }
    public static boolean canPickup(Entity entity, net.minecraft.world.entity.player.Player player) {
        if (!(player instanceof ServerPlayer server)) return true;
        if(DustDemo.watching(server))return false;
        State state = get(server);
        String epoch = entity.getPersistentData().m_128461_("MineStrikeTestSession");
        if(state!=null && !"t".equals(state.team())) {
            ItemStack stack=entity instanceof net.minecraft.world.entity.item.ItemEntity drop ? drop.m_32055_()
                : entity instanceof com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity drop ? drop.getItem() : ItemStack.f_41583_;
            if(PracticeBomb.isBomb(stack))return false;
        }
        return sameItemRoom(epoch, state == null ? "" : state.epoch());
    }
    static boolean sameItemRoom(String itemEpoch, String playerEpoch) {
        return itemEpoch.equals(playerEpoch);
    }
    private static String roomEpoch(CSGameMap map) {
        return PLAYERS.values().stream().filter(s -> s.map() == map).map(State::epoch)
            .findFirst().orElseGet(RoundItems::beginTemporaryRound);
    }
    public static void markOwned(Entity entity, ServerPlayer player) {
        State state = get(player);
        if (state == null) return;
        entity.getPersistentData().m_128359_("MineStrikeTestOwner",(player instanceof BotPlayer b?b.body.owner:player.m_20148_()).toString());
        entity.getPersistentData().m_128359_("MineStrikeTestSession",state.epoch());
    }
    public static boolean expiredEntity(Entity entity) {
        var tag = entity.getPersistentData();
        if (!tag.m_128441_("MineStrikeTestSession")) return false;
        return PLAYERS.values().stream().noneMatch(s -> s.epoch().equals(tag.m_128461_("MineStrikeTestSession")));
    }
    public static Path snapshot(ServerPlayer p) {
        return p.m_9236_().m_7654_().m_129843_(LevelResource.f_78182_)
            .resolve("mine-strike-data/bot-test-snapshots").resolve(p.m_20148_()+".dat");
    }
    public static void enter(ServerPlayer p) { enter(p,false); }
    static void enter(ServerPlayer p,boolean spectator) {
        if(active(p)) { exit(p);return; }
        if(DustDemo.busy(p.m_284548_())){message(p,"Dust2 正在运行独立演示");return;}
        CSGameMap m=dust(p);
        if(m==null||m.isStart||MapBaseline.busy(m)) { message(p,"请在Dust2存档、正式比赛未开始且地图空闲时进入测试。");return; }
        if(Files.exists(snapshot(p))) { recover(p);message(p,"已恢复上次测试快照，请再次进入。");return; }
        if(p.m_20159_()) { message(p,"请先离开载具。");return; }
        p.m_6915_();
        try {
            CombatSettings combat=CombatSettings.load(CombatStats.file(m));
            if(combat==null)throw new IllegalStateException("Dust2玩家数值配置缺失");
            String side=m.getTTeam().hasPlayer(p.m_20148_())?"t":"ct";
            CompoundTag data=new CompoundTag();
            data.m_128365_("Inventory",p.m_150109_().m_36026_(new ListTag()));
            data.m_128405_("Selected",p.m_150109_().f_35977_);
            data.m_128359_("Dimension",p.m_9236_().m_46472_().m_135782_().toString());
            data.m_128347_("X",p.m_20185_());data.m_128347_("Y",p.m_20186_());data.m_128347_("Z",p.m_20189_());
            data.m_128350_("Yaw",p.m_146908_());data.m_128350_("Pitch",p.m_146909_());
            data.m_128350_("Health",p.m_21223_());
            data.m_128405_("GameType",p.f_8941_.m_9290_().m_46392_());
            data.m_128405_("XpLevel",p.f_36078_);data.m_128405_("XpTotal",p.f_36079_);data.m_128350_("XpProgress",p.f_36080_);
            CompoundTag food=new CompoundTag();p.m_36324_().m_38719_(food);data.m_128365_("Food",food);
            Path file=snapshot(p);Files.createDirectories(file.getParent());
            Path temp=Files.createTempFile(file.getParent(),"snapshot-",".tmp");
            try { NbtIo.m_128944_(data,temp.toFile());Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE); }
            finally { Files.deleteIfExists(temp); }
            PLAYERS.put(p.m_20148_(),new State(m,combat,file,side,roomEpoch(m),new HashMap<>()));
            if(spectator)return;
            p.m_143403_(GameType.SURVIVAL);
            // Keep the held gun available for /csbot add; test-only changes are restored from disk.
            for(int i=0;i<p.m_150109_().m_6643_();i++)
                if(PracticeBomb.isBomb(p.m_150109_().m_8020_(i)))p.m_150109_().m_6836_(i,ItemStack.f_41583_);
            armor(p,m,side);
            ItemStack held = p.m_21205_().m_41777_();
            FPSMUtil.sortPlayerInventory(p);
            for (int i = 0; !held.m_41619_() && i < 9; i++) {
                if (ItemStack.m_41728_(held, p.m_150109_().m_8020_(i))) {
                    p.m_150109_().f_35977_ = i;
                    break;
                }
            }
            p.f_8906_.m_9829_(new ClientboundSetCarriedItemPacket(p.m_150109_().f_35977_));
            p.m_8999_(m.getServerLevel(),105.5,18,66.5,0,0);
            p.f_19789_=0;p.m_20256_(net.minecraft.world.phys.Vec3.f_82478_);
            p.m_6210_();CombatStats.update(p);
            sync(p);message(p,"人机测试已开启：M换阵营，B免费补给，F6第三入口退出。手持TaCZ枪后 /csbot add。");
        } catch(Exception e) { BotMod.LOG.error("Cannot enter bot test",e);if(active(p))exit(p);message(p,"测试启动失败："+e.getMessage()); }
    }
    public static void switchTeam(ServerPlayer p,String side) {
        State s=get(p);if(s==null||!(side.equals("t")||side.equals("ct")))return;
        if(DustDemo.watching(p))return;
        if (side.equals(s.team())) { sync(p); return; }
        if("t".equals(s.team())) PracticeBomb.dropCarried(p);
        PLAYERS.put(p.m_20148_(),new State(s.map(),s.settings(),s.snapshot(),side,s.epoch(),s.shops()));
        armor(p,s.map(),side);sync(p);message(p,"已切换为 "+side.toUpperCase()+"；已有bot阵营不变。");
    }
    public static void armor(LivingEntity entity,CSGameMap map,String side) {
        for(EquipmentSlot slot:CombatStats.SLOTS)entity.m_8061_(slot,ItemStack.f_41583_);
        String key=(side.equals("t")?map.getTTeam():map.getCTTeam()).getFixedName();
        for(ItemStack template:map.getStartKits().getOrDefault(key,List.of())) {
            if(template.m_41720_() instanceof ArmorItem item)entity.m_8061_(item.m_40402_(),template.m_41777_());
        }
    }
    public static void exit(ServerPlayer p) {
        DustDemo.leave(p);
        sentRosters.remove(p.m_20148_());
        PracticeBomb.dropCarried(p);
        State s=PLAYERS.remove(p.m_20148_());
        boolean lastInRoom = s != null && !busy(s.map());
        if (lastInRoom) { PracticeBomb.close(s.epoch()); RoundItems.endTemporaryRound(s.epoch()); }
        removeOwned(p, lastInRoom ? s.epoch() : null);
        try { BotNetwork.state(p,false,""); }
        catch(RuntimeException e) { BotMod.LOG.debug("Test client already disconnected; continue recovery",e); }
        if(s==null&&!Files.exists(snapshot(p)))return;
        p.m_6915_();
        try {
            Path file=s==null?snapshot(p):s.snapshot();
            CompoundTag data=NbtIo.m_128937_(file.toFile());
            CombatStats.update(p);
            p.m_150109_().m_6211_();p.m_150109_().m_36035_(data.m_128437_("Inventory",10));
            p.m_150109_().f_35977_=data.m_128451_("Selected");
            p.f_8906_.m_9829_(new ClientboundSetCarriedItemPacket(p.m_150109_().f_35977_));
            p.f_36078_=data.m_128451_("XpLevel");p.f_36079_=data.m_128451_("XpTotal");p.f_36080_=data.m_128457_("XpProgress");
            p.m_36324_().m_38715_(data.m_128469_("Food"));
            p.m_143403_(GameType.m_46393_(data.m_128451_("GameType")));
            p.m_21153_(Math.min(data.m_128457_("Health"),p.m_21233_()));
            ServerLevel level=p.m_9236_().m_7654_().m_129880_(ResourceKey.m_135785_(Registries.f_256858_,new ResourceLocation(data.m_128461_("Dimension"))));
            if(level==null)throw new IllegalStateException("原维度不可用；保留恢复快照");
            p.m_8999_(level,data.m_128459_("X"),data.m_128459_("Y"),data.m_128459_("Z"),data.m_128457_("Yaw"),data.m_128457_("Pitch"));
            p.f_19789_=0;p.m_20256_(net.minecraft.world.phys.Vec3.f_82478_);
            p.m_6210_();p.f_36095_.m_38946_();
            // Save restored inventory before retiring recovery data.
            ((dev.minestrike.bots.mixin.minecraft.practice.PlayerSaveAccess)p.m_9236_().m_7654_().m_6846_()).bots$save(p);
            Files.delete(file);
            if (s != null && p.f_8906_.m_6198_()) {
                try {
                    s.map().getShop(p).filter(shop -> shop.playersData.containsKey(p.m_20148_()))
                        .ifPresent(shop -> shop.syncShopData(p));
                } catch (RuntimeException e) {
                    BotMod.LOG.warn("Restored player but could not refresh the lobby shop",e);
                }
            }
            message(p,"已退出人机测试，恢复进入前背包、位置与普通规则。");
        } catch(Exception e) { BotMod.LOG.error("Bot test recovery retained on disk",e);message(p,"恢复未完成，快照已保留。使用 /csbot exit 重试："+e.getMessage()); }
    }
    public static void recover(ServerPlayer p) { if(Files.exists(snapshot(p)))exit(p); }
    public static void sync(ServerPlayer p) {
        State s=get(p);
        if(s==null)return;
        sentRosters.remove(p.m_20148_());
        PracticeShop shop=s.shop();
        BotNetwork.state(p,true,s.team());
        shop.syncShopData(p);
    }
    public static void removeOwned(ServerPlayer p) { removeOwned(p, null); }
    static void removeOwned(ServerPlayer p, String closingEpoch) {
        for(ServerLevel l:p.m_9236_().m_7654_().m_129785_()) {
            List<Entity> remove=new ArrayList<>();
            for(Entity e:l.m_8583_())if((e instanceof TestBot bot&&p.m_20148_().equals(bot.owner))
                    ||(e instanceof net.minecraft.world.entity.projectile.Projectile projectile&&projectile.m_19749_() instanceof TestBot b&&p.m_20148_().equals(b.owner))
                    ||(e instanceof net.minecraft.world.entity.projectile.Projectile
                        && e.getPersistentData().m_128461_("MineStrikeTestOwner").equals(p.m_20148_().toString()))
                    ||(closingEpoch != null && closingEpoch.equals(e.getPersistentData().m_128461_("MineStrikeTestSession"))))remove.add(e);
            remove.forEach(Entity::m_146870_);
        }
    }
    private static final Map<UUID,List<BotNetwork.Member>> sentRosters = new HashMap<>();
    public static void syncRosters(net.minecraft.server.MinecraftServer server) {
        if (PLAYERS.isEmpty()) return;
        Map<ServerLevel,List<BotNetwork.Member>> rosters = new IdentityHashMap<>();
        for (ServerPlayer player : server.m_6846_().m_11314_()) {
            State state = get(player);
            if (state == null) continue;
            var roster = rosters.computeIfAbsent(state.map().getServerLevel(), level -> {
                List<BotNetwork.Member> members = new ArrayList<>();
                for (var entity : level.m_8583_()) {
                    if (!(entity instanceof LivingEntity living) || !living.m_6084_()) continue;
                    String side = team(living);
                    if (!side.isEmpty()) members.add(new BotNetwork.Member(living.m_20148_(),
                        living.m_7755_().getString(),side,living.m_21223_()/living.m_21233_()));
                }
                return List.copyOf(members);
            });
            if (!roster.equals(sentRosters.put(player.m_20148_(),roster))) BotNetwork.roster(player,roster);
        }
    }
    public static void stop(net.minecraft.server.MinecraftServer server) {
        for(ServerPlayer p:new ArrayList<>(server.m_6846_().m_11314_()))if(active(p))exit(p);
        PLAYERS.clear();
        sentRosters.clear();
    }
    private TestSessions() {}
}
