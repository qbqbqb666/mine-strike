package dev.minestrike.skins;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import com.phasetranscrystal.fpsmatch.core.map.BaseTeam;
import net.minecraftforge.fml.loading.FMLLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class MatchHistory {
    public record Player(String name, String team, int kills, int deaths, int assists,
                         double damage, double rating) {}
    public record Entry(String id, long startedAt, String time, String map, int tScore, int ctScore,
                        List<Player> players) {}

    private static final int MAX_ENTRIES = 30;
    private static final Gson JSON = new Gson();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final List<Entry> entries = new ArrayList<>();
    private static boolean loaded;
    private static CSGameMap activeMap;
    private static long activeStartedAt;
    private static String activeTime;

    public static List<Entry> snapshot() {
        ensureLoaded();
        return List.copyOf(entries);
    }

    private static Path file() {
        return FMLLoader.getGamePath().resolve("mine-strike-data/match-history.json");
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            Path path = file();
            if (!Files.isRegularFile(path)) return;
            List<Entry> read = JSON.fromJson(Files.readString(path, StandardCharsets.UTF_8),
                    new TypeToken<List<Entry>>() {}.getType());
            if (read != null) {
                entries.addAll(read);
                entries.removeIf(Objects::isNull);
                entries.sort(Comparator.comparingLong(Entry::startedAt).reversed());
                while (entries.size() > MAX_ENTRIES) entries.remove(entries.size() - 1);
            }
        } catch (Exception e) {
            MineStrikeSkins.LOG.warn("Cannot load match history", e);
        }
    }

    private static void save() {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, JSON.toJson(entries.subList(0, Math.min(MAX_ENTRIES, entries.size()))),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            MineStrikeSkins.LOG.warn("Cannot save match history", e);
        }
    }

    public static void begin(CSGameMap map) {
        if (activeMap == map) return;
        activeMap = map;
        activeStartedAt = System.currentTimeMillis();
        activeTime = LocalDateTime.now().format(TIME);
    }

    public static void end(CSGameMap map) {
        if (activeMap != map) return;
        CSGameMap captured = activeMap;
        long startedAt = activeStartedAt;
        String time = activeTime;
        activeMap = null;
        ensureLoaded();
        var t = captured.getTTeam();
        var ct = captured.getCTTeam();
        int tScore = t.getScores();
        int ctScore = ct.getScores();
        int rounds = Math.max(1, tScore + ctScore);
        Map<UUID, Double> damage = MatchDamage.snapshot(captured);
        List<Player> players = new ArrayList<>();
        collect(t, "T", rounds, damage, players);
        collect(ct, "CT", rounds, damage, players);
        if (players.isEmpty()) return;
        entries.add(0, new Entry(UUID.randomUUID().toString(), startedAt, time, captured.getMapName(),
                tScore, ctScore, List.copyOf(players)));
        while (entries.size() > MAX_ENTRIES) entries.remove(entries.size() - 1);
        save();
    }

    private static void collect(BaseTeam team, String side, int rounds, Map<UUID, Double> damage,
                                List<Player> players) {
        for (PlayerData data : team.getPlayersData()) {
            UUID id = data.getOwner();
            int kills = data.getKills() + data._kills();
            int deaths = data.getDeaths() + data._deaths();
            int assists = data.getAssists() + data._assists();
            double dealt = damage.containsKey(id) ? damage.get(id) : data.getDamage() + data._damage();
            String name = data.getPlayer().map(p -> p.m_5446_().getString())
                    .orElseGet(() -> data.name() == null ? id.toString() : data.name().getString());
            players.add(new Player(name, side, kills, deaths, assists, Math.max(0, dealt),
                    rating(kills, deaths, assists, dealt, rounds)));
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
