package dev.minestrike.skins;

import com.google.gson.Gson;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import com.phasetranscrystal.fpsmatch.core.map.BaseTeam;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class MatchHistory {
    public record Player(String name, String team, int kills, int deaths, int assists,
                         double damage, double rating, UUID id, String portrait) {}
    public record Entry(String id, long startedAt, String time, String map, int tScore, int ctScore,
                        List<Player> players) {}

    public record Page(List<Entry> entries, String next) {}
    private static final int PAGE_SIZE = 12;
    private static final Gson JSON = new Gson();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Map<CSGameMap, MatchHistory> active = new IdentityHashMap<>();
    private final long startedAt = System.currentTimeMillis();
    private final String time = LocalDateTime.now().format(TIME);
    private final Map<UUID, Stats> participants = new LinkedHashMap<>();
    private final Set<UUID> bots = new HashSet<>();

    private static Path folder(Path world, UUID viewer) {
        return world.resolve("mine-strike-data/match-history").resolve(viewer.toString());
    }

    static Set<UUID> write(Path world, Entry entry, Set<UUID> bots) {
        String filename = entry.startedAt() + "-" + entry.id() + ".json";
        String json = JSON.toJson(entry);
        Set<UUID> saved = new HashSet<>();
        for (Player p : entry.players()) {
            UUID id = p.id();
            if (id == null || bots.contains(id) || saved.contains(id)) continue;
            try {
                Path dir = Files.createDirectories(folder(world, id));
                Path temp = dir.resolve(filename + ".tmp");
                Files.writeString(temp, json, StandardCharsets.UTF_8);
                Files.move(temp, dir.resolve(filename), StandardCopyOption.ATOMIC_MOVE);
                saved.add(id);
            } catch (IOException e) {
                MineStrikeSkins.LOG.warn("Cannot save match {} for {}", entry.id(), id, e);
            }
        }
        return saved;
    }

    static Page read(Path world, UUID viewer, String before) throws IOException {
        Path dir = folder(world, viewer);
        if (Files.notExists(dir)) return new Page(List.of(), "");
        List<Path> files;
        try (var paths = Files.list(dir)) {
            files = paths.filter(f -> f.getFileName().toString().endsWith(".json"))
                    .filter(f -> before.isEmpty() || f.getFileName().toString().compareTo(before) < 0)
                    .sorted(Comparator.reverseOrder()).toList();
        }
        List<Entry> page = new ArrayList<>();
        String last = "";
        for (Path f : files) {
            if (page.size() == PAGE_SIZE) return new Page(page, last);
            try {
                Entry entry = JSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Entry.class);
                if (entry == null || entry.id() == null || entry.map() == null || entry.time() == null
                        || entry.players() == null || entry.players().stream().anyMatch(p -> p == null || p.name() == null)
                        || entry.players().stream().noneMatch(p -> viewer.equals(p.id()))) continue;
                page.add(entry);
                last = f.getFileName().toString();
            } catch (IOException | com.google.gson.JsonParseException e) {
                MineStrikeSkins.LOG.warn("Cannot read match {}", f, e);
            }
        }
        return new Page(page, "");
    }

    static void request(ServerPlayer player, long request, String before) {
        var server = player.m_20194_();
        UUID viewer = player.m_20148_();
        Path world = server.m_129843_(LevelResource.f_78182_);
        CompletableFuture.supplyAsync(() -> {
            try {
                return JSON.toJson(read(world, viewer, before));
            } catch (IOException | RuntimeException e) {
                MineStrikeSkins.LOG.warn("Cannot load match history for {}", viewer, e);
                return "";
            }
        }).thenAccept(json -> server.execute(() -> {
            if (server.m_6846_().m_11259_(viewer) == player)
                SkinNetwork.sendHistory(player, request, json);
        }));
    }

    public static void begin(CSGameMap map) {
        MatchHistory game = active.computeIfAbsent(map, key -> new MatchHistory());
        for (var bot : MatchSeats.bots()) game.bots.add(bot.id());
    }

    static void clear() { active.clear(); }

    private record Stats(String name, String side, int kills, int deaths, int assists, double damage) {
        Stats switched() {
            return new Stats(name, side.equals("T") ? "CT" : "T", kills, deaths, assists, damage);
        }

        Stats plus(Stats later) {
            return new Stats(later.name, later.side, kills + later.kills, deaths + later.deaths,
                    assists + later.assists, damage + later.damage);
        }
    }

    public static void leave(CSGameMap map, ServerPlayer player) {
        MatchHistory game = active.get(map);
        if (game == null) return;
        game.collect(map.getTTeam(), "T", player.m_20148_());
        game.collect(map.getCTTeam(), "CT", player.m_20148_());
    }

    public static void switched(CSGameMap map) {
        MatchHistory game = active.get(map);
        if (game != null) game.participants.replaceAll((id, stats) -> stats.switched());
    }

    private void collect(BaseTeam team, String side, UUID leaving) {
        for (PlayerData data : team.getPlayersData()) {
            UUID id = data.getOwner();
            if (leaving != null && !leaving.equals(id)) continue;
            var player = data.getPlayer();
            if (player.orElse(null) instanceof FakePlayer) bots.add(id);
            String name = player.map(p -> p.m_5446_().getString())
                    .orElseGet(() -> data.name() == null ? id.toString() : data.name().getString());
            participants.merge(id, new Stats(name, side, data.getKills() + data._kills(),
                    data.getDeaths() + data._deaths(), data.getAssists() + data._assists(),
                    data.getDamage() + data._damage()), Stats::plus);
        }
    }

    public static void end(CSGameMap map, boolean preparing) {
        MatchHistory game = active.remove(map);
        if (game == null) return;
        var t = map.getTTeam();
        var ct = map.getCTTeam();
        int tScore = t.getScores(), ctScore = ct.getScores();
        if (preparing && tScore == 0 && ctScore == 0) return;
        int rounds = Math.max(1, tScore + ctScore);
        Map<UUID, Double> damage = MatchDamage.snapshot(map);
        game.collect(t, "T", null);
        game.collect(ct, "CT", null);
        List<Player> players = new ArrayList<>();
        game.participants.forEach((id, stats) -> {
            double dealt = damage.getOrDefault(id, stats.damage);
            players.add(new Player(stats.name, stats.side, stats.kills, stats.deaths, stats.assists, Math.max(0, dealt),
                    rating(stats.kills, stats.deaths, stats.assists, dealt, rounds), id,
                    AgentSkins.chosen(stats.side.toLowerCase(Locale.ROOT), MineStrikeSkins.choices(map, id))));
        });
        Entry entry = new Entry(UUID.randomUUID().toString(), game.startedAt, game.time, map.getMapName(),
                tScore, ctScore, List.copyOf(players));
        var server = map.getServerLevel().m_7654_();
        for (UUID id : write(server.m_129843_(LevelResource.f_78182_), entry, game.bots)) {
            var player = server.m_6846_().m_11259_(id);
            if (player != null) SkinNetwork.sendHistory(player, 0, "");
        }
    }

    public static double rating(int kills, int deaths, int assists, double damage, int rounds) {
        int played = Math.max(1, rounds);
        double kpr = kills / (double) played;
        double dpr = deaths / (double) played;
        double apr = assists / (double) played;
        double adr = damage / played;
        double value = 0.30 + 0.55 * kpr + 0.15 * apr + 0.30 * (adr / 100.0) + 0.20 * (1.0 - dpr);
        return Math.max(0.0, Math.min(3.0, value));
    }

    private MatchHistory() {}
}
