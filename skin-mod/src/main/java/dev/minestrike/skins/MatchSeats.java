package dev.minestrike.skins;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public final class MatchSeats {
    public record Seat(int index, String name, String portrait, int bot, boolean mine, UUID id) {}
    public record Bot(UUID id, int number, int index, Map<String,String> choices, String hero) {
        public Bot(UUID id, int number, int index, Map<String,String> choices) {
            this(id, number, index, choices, null);
        }
        public String side() { return index < 5 ? "t" : "ct"; }
        public String name() {
            StarPlayers.Star star = StarPlayers.find(hero);
            return star == null ? "BOT " + number : star.name();
        }
    }
    private static final Map<UUID,Integer> humans = new LinkedHashMap<>();
    private static final Map<UUID,Map<String,String>> outfits = new HashMap<>();
    private static final Map<Integer,Bot> roster = new TreeMap<>();
    private static String difficulty = "normal";
    private static int next = 1;
    private static CSGameMap current;

    public static List<Bot> bots() { return List.copyOf(roster.values()); }
    public static String difficulty() { return difficulty; }
    public static boolean supported(CSGameMap map) {
        return map != null && map.getMapName().equalsIgnoreCase("dust2") && net.minecraftforge.fml.ModList.get().isLoaded("minestrike_bots");
    }
    static void clear() {
        humans.clear(); outfits.clear(); roster.clear(); current = null; next = 1; difficulty = "normal";
    }
    static void changed(UUID id) { outfits.remove(id); }
    static void forget(UUID id) { humans.remove(id); changed(id); }
    static void sync(CSGameMap map, Map<UUID,String> online) {
        if (map != current) { clear(); current = map; }
        if (map == null) return;
        humans.entrySet().removeIf(e -> !online.containsKey(e.getKey()) || !map.isStart &&
                !online.get(e.getKey()).equals(side(e.getValue())));
        for (var entry : online.entrySet()) {
            String team = entry.getValue();
            if (team.isEmpty() || humans.containsKey(entry.getKey())) continue;
            int index = free(team);
            if (index >= 0) humans.put(entry.getKey(), index);
        }
    }
    private static String side(int index) { return index < 5 ? "t" : "ct"; }
    private static boolean empty(int index) { return !roster.containsKey(index) && !humans.containsValue(index); }
    public static boolean reserved(com.phasetranscrystal.fpsmatch.core.map.MapTeams teams,String team) {
        return current != null && current.getMapTeams() == teams && !current.isStart
                && (team.equals("t") || team.equals("ct")) && free(team) < 0;
    }
    static int free(String team) {
        int start = team.equals("t") ? 0 : 5;
        for (int i = start; i < start + 5; i++) if (empty(i)) return i;
        return -1;
    }
    static List<Seat> snapshot(CSGameMap map, UUID viewer, Map<UUID,String> online) {
        if (map == null) return List.of();
        var result = new ArrayList<Seat>();
        for (var e : humans.entrySet()) {
            var p = map.getServerLevel().m_7654_().m_6846_().m_11259_(e.getKey());
            String team = online.getOrDefault(e.getKey(), "");
            if (p == null || team.isEmpty()) continue;
            var styles = outfits.computeIfAbsent(e.getKey(), id -> MineStrikeSkins.choices(map,id));
            int pos = e.getValue() % 5 + (team.equals("t") ? 0 : 5);
            result.add(new Seat(pos,p.m_36316_().getName(),AgentSkins.chosen(team,styles),0,e.getKey().equals(viewer),e.getKey()));
        }
        for (Bot bot : roster.values()) {
            String team = map.isStart ? map.getMapTeams().getTeamByPlayer(bot.id()).map(t -> t.name).orElse(bot.side()) : bot.side();
            int pos = bot.index()%5 + (team.equals("t") ? 0 : 5);
            result.add(new Seat(pos,bot.name(),AgentSkins.chosen(team,bot.choices()),bot.number(),false,bot.id()));
        }
        return result;
    }
    static String move(CSGameMap map, ServerPlayer player, int index) {
        if (index < 0 || !empty(index)) return "该座位已有人。";
        String side = side(index);
        var target = side.equals("t") ? map.getTTeam() : map.getCTTeam();
        UUID id = player.m_20148_();
        if (!target.hasPlayer(id)) {
            if (target.getRemainingLimit() <= 0) return "该阵营人数已满。";
            map.join(side,player);
            if (!target.hasPlayer(id)) return "加入失败。";
        }
        humans.put(id,index);
        return "";
    }
    static String action(CSGameMap map, ServerPlayer player, String action) {
        if (action.matches("seat:[0-9]")) return move(map,player,action.charAt(5)-'0');
        if (!supported(map)) return "当前地图不支持人机。";
        if (action.matches("add:(t|ct)")) {
            int index = free(action.substring(4));
            if (index < 0) return "该阵营人数已满。";
            roster.put(index,new Bot(UUID.randomUUID(),next++,index,MineStrikeSkins.randomChoices()));
        } else if (action.matches("hero:(t|ct|[0-9]):[a-z0-9_]+")) {
            String[] parts = action.split(":");
            StarPlayers.Star star = StarPlayers.find(parts[2]);
            if (star == null) return "未知的明星选手。";
            for (Bot bot : roster.values())
                if (star.id().equals(bot.hero())) return "该明星选手已在场。";
            int index = Character.isDigit(parts[1].charAt(0)) ? parts[1].charAt(0) - '0' : free(parts[1]);
            if (index < 0) return "该阵营人数已满。";
            if (!empty(index)) return "该座位已有人。";
            roster.put(index, new Bot(UUID.randomUUID(), next++, index, MineStrikeSkins.randomChoices(), star.id()));
        } else if (action.matches("del:[0-9]:[0-9]{1,9}")) {
            int index = action.charAt(4)-'0';
            Bot bot = roster.get(index);
            if (bot == null || bot.number() != Integer.parseInt(action.substring(6))) return "该座位已更新。";
            roster.remove(index);
        } else if (action.matches("level:(easy|normal|hard)")) difficulty = action.substring(6);
        else return "无效的比赛操作。";
        return "";
    }
    private MatchSeats() {}
}
