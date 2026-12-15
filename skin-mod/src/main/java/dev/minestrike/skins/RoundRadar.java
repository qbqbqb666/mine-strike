package dev.minestrike.skins;

import club.pisquad.minecraft.csgrenades.entity.CounterStrikeGrenadeEntity;
import club.pisquad.minecraft.csgrenades.entity.FlashBangEntity;
import club.pisquad.minecraft.csgrenades.entity.SmokeGrenadeEntity;
import club.pisquad.minecraft.csgrenades.network.message.FlashbangEffectData;
import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseTeam;
import com.phasetranscrystal.fpsmatch.core.map.BlastBombState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;
import static dev.minestrike.skins.RadarFrame.*;

public final class RoundRadar {
    public interface Match {
        CompositionC4Entity minestrike$planted();
        boolean minestrike$radarRound();
    }

    private static final Map<CSGameMap,RoundRadar> matches = new IdentityHashMap<>();
    private static final Map<ServerPlayer,RadarFrame> sent = new WeakHashMap<>();
    private final RadarPolicy.Colors colors = new RadarPolicy.Colors();
    private final Map<UUID,Player> last = new HashMap<>();
    private final Map<UUID,Timed> deaths = new HashMap<>(), sightings = new HashMap<>();
    private final Set<BlockPos> smoke = new HashSet<>();
    private final Set<FlashBangEntity> flashes = new HashSet<>();
    private final Map<UUID,Integer> blind = new HashMap<>();
    private UUID discovered;
    private record Timed(Mark mark, int time) {}

    public static void begin(CSGameMap map) {
        if (!map.isStart || !map.getMapName().equalsIgnoreCase("dust2")) return;
        var r = matches.computeIfAbsent(map, m -> new RoundRadar());
        r.last.clear();
        r.deaths.clear();
        r.sightings.clear();
        r.flashes.clear();
        r.blind.clear();
        r.discovered = null;
    }
    public static void end(CSGameMap map) { matches.remove(map); }
    static void stop() { matches.clear(); sent.clear(); }

    static void tick() {
        if (!FPSMCore.initialized() || matches.isEmpty() && sent.isEmpty()) return;
        var server = FPSMCore.getInstance().getServer();
        int tick = server.m_129921_();
        if ((tick & 1) != 0) return;
        var frames = new IdentityHashMap<CSGameMap,Map<String,RadarFrame>>();
        for (ServerPlayer viewer : server.m_6846_().m_11314_()) {
            var map = MineStrikeSkins.map(viewer);
            var radar = matches.get(map);
            RadarFrame frame = EMPTY;
            if (radar != null && map.isStart && !MapBaseline.busy(map) && ((Match)map).minestrike$radarRound()) {
                String side = MatchDamage.team(map, viewer.m_20148_());
                if (!side.isEmpty()) frame = frames.computeIfAbsent(map, k -> radar.capture(k, tick)).get(side);
            }
            var old = frame == EMPTY ? sent.remove(viewer) : sent.put(viewer, frame);
            if (frame.equals(old) || frame == EMPTY && old == null) continue;
            MatchFeedback.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), frame);
        }
    }

    private static Map<UUID,ServerPlayer> living(CSGameMap map, BaseTeam team) {
        var result = new LinkedHashMap<UUID,ServerPlayer>();
        for (var data : team.getPlayersData()) {
            if (!data.isLivingNoOnlineCheck()) continue;
            FPSMCore.getInstance().getPlayerByUUID(data.getOwner()).filter(p ->
                    p.m_9236_() == map.getServerLevel() && !p.m_5833_() && p.m_6084_()
                    && map.getMapArea().isInArea(p.m_20182_())).ifPresent(p -> result.put(data.getOwner(), p));
        }
        return result;
    }

    private static boolean bomb(ItemStack stack) {
        return stack.m_150930_(BOItemRegister.C4.get()) && !RoundItems.expired(stack)
                && (stack.m_41783_() == null || !stack.m_41783_().m_128441_("MineStrikePracticeBomb"));
    }
    private static UUID holder(Map<UUID,ServerPlayer> attackers) {
        for (var e : attackers.entrySet()) {
            var inv = e.getValue().m_150109_();
            for (int i = 0; i < inv.m_6643_(); i++) if (bomb(inv.m_8020_(i))) return e.getKey();
        }
        return null;
    }

    private Map<String,RadarFrame> capture(CSGameMap map, int now) {
        var t = living(map, map.getTTeam());
        var ct = living(map, map.getCTTeam());
        var planted = ((Match)map).minestrike$planted();
        boolean active = planted != null && !planted.isDeleting() && map.blastState() == BlastBombState.TICKING;
        UUID carrier = planted == null ? holder(t) : null;
        Entity target = active ? planted : null;
        smoke.clear();
        for (Entity e : map.getServerLevel().m_8583_()) {
            if (!e.m_6084_() || !map.getMapArea().isInArea(e.m_20182_())) continue;
            if (e instanceof SmokeGrenadeEntity cloud) smoke.addAll(cloud.getSpreadBlocks());
            else if (e instanceof FlashBangEntity flash) flashes.add(flash);
            else if (planted == null && carrier == null && target == null && bomb(RoundItems.dropped(e))
                    && !e.getPersistentData().m_128441_("MineStrikeTestSession")) target = e;
        }
        flashes.removeIf(f -> {
            boolean fired = f.m_20088_().m_135370_(CounterStrikeGrenadeEntity.Companion.isExplodedAccessor());
            if (fired) for (var side : List.of(t, ct)) for (var p : side.values()) {
                var effect = FlashbangEffectData.Companion.create(p.m_9236_(), f.m_20182_(), p);
                if (effect.getEffectSustain() > 0) blind.merge(p.m_20148_(), now +
                        (effect.getEffectAttack()+effect.getEffectSustain()+effect.getEffectDecay()+49)/50, Math::max);
            }
            return fired || !f.m_6084_();
        });
        if (target == null) discovered = null;
        else if (!target.m_20148_().equals(discovered) && spotted(ct.values(), target, now)) discovered = target.m_20148_();
        var objective = target == null ? null : new Mark(active ? Kind.PLANTED : Kind.DROPPED,
                (float)target.m_20185_(), (float)target.m_20189_(), 0);
        var known = target != null && target.m_20148_().equals(discovered) ? objective : null;
        return Map.of("t", frame(map.getTTeam(), t, ct, carrier, objective, now),
                      "ct", frame(map.getCTTeam(), ct, t, null, known, now));
    }

    private boolean spotted(Collection<ServerPlayer> viewers, Entity target, int now) {
        for (var p : viewers) {
            if (now < blind.getOrDefault(p.m_20148_(), 0) || p.m_20280_(target) > 1600) continue;
            Vec3 from = p.m_146892_(), delta = target.m_146892_().m_82546_(from);
            if (p.m_20252_(1).m_82526_(delta.m_82541_()) < .55 || !p.m_142582_(target)) continue;
            if (smoke.isEmpty()) return true;
            boolean clear = true;
            int steps = Math.max(1, (int)Math.ceil(delta.m_82553_()*2));
            for (int i=0; i<=steps; i++) {
                var v = from.m_82549_(delta.m_82490_(i/(double)steps));
                if (smoke.contains(BlockPos.m_274561_(v.f_82479_, v.f_82480_, v.f_82481_))) { clear = false; break; }
            }
            if (clear) return true;
        }
        return false;
    }

    private RadarFrame frame(BaseTeam team, Map<UUID,ServerPlayer> friends, Map<UUID,ServerPlayer> enemies,
                             UUID carrier, Mark objective, int now) {
        var palette = colors.team(team.getPlayerList());
        var players = new HashMap<UUID,Player>();
        var marks = new ArrayList<Mark>();
        for (var entry : palette.entrySet()) {
            UUID id = entry.getKey();
            var p = friends.get(id);
            if (p != null) {
                var point = new Player((float)p.m_20185_(), (float)p.m_20186_(), (float)p.m_20189_(), p.m_146908_());
                players.put(id, point);
                last.put(id, point);
                deaths.remove(id);
            } else {
                var point = last.remove(id);
                if (point != null) deaths.put(id, new Timed(new Mark(Kind.DEATH, point.x(), point.z(), entry.getValue()), now));
                Timed death = deaths.get(id);
                if (death != null && now - death.time < 60) marks.add(death.mark);
            }
        }
        for (var entry : enemies.entrySet()) {
            var p = entry.getValue();
            if (spotted(friends.values(), p, now)) {
                var mark = new Mark(Kind.SPOTTED, (float)p.m_20185_(), (float)p.m_20189_(), 0);
                marks.add(mark);
                sightings.put(entry.getKey(), new Timed(mark, now));
            } else {
                var old = sightings.get(entry.getKey());
                if (old != null && now - old.time < 40) marks.add(new Mark(Kind.LAST_SEEN, old.mark.x(), old.mark.z(), 0));
            }
        }
        if (objective != null) marks.add(objective);
        return new RadarFrame(palette, players, players.containsKey(carrier) ? carrier : null, marks);
    }
}
