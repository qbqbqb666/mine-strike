package dev.minestrike.skins;

import java.util.*;
import dev.minestrike.skins.RadarFrame.Player;
import net.minecraft.util.Mth;

public record RadarPolicy(boolean restricted, Set<UUID> teammates) {
    public static final class Colors {
        private final Map<UUID,Integer> assigned = new HashMap<>();
        private final List<Integer> palette = new ArrayList<>(List.of(
                0xff4dbaff, 0xff55e99b, 0xffcc93ff, 0xffff8846, 0xffffe15c));

        public Map<UUID,Integer> team(Collection<UUID> roster) {
            var selected = new LinkedHashMap<UUID,Integer>();
            var spare = new ArrayList<>(palette);
            for (UUID id : roster) {
                Integer color = assigned.get(id);
                if (color != null && spare.remove(color)) selected.put(id, color);
            }
            if (selected.size() < roster.size()) Collections.shuffle(spare);
            for (UUID id : roster) {
                if (selected.containsKey(id) || spare.isEmpty()) continue;
                int color = spare.remove(spare.size() - 1);
                assigned.put(id, color);
                selected.put(id, color);
            }
            return Map.copyOf(selected);
        }
    }

    public static final class Motion {
        private static final long INTERVAL = 100_000_000L;
        private Map<UUID,Player> from = Map.of(), target = Map.of();
        private long received;

        public void accept(Map<UUID,Player> players, long now) {
            var start = new HashMap<UUID,Player>();
            for (var entry : players.entrySet()) {
                UUID id = entry.getKey();
                Player next = entry.getValue(), current = at(id, now);
                if (current != null && Math.abs(current.x()-next.x()) + Math.abs(current.z()-next.z()) <= 6)
                    start.put(id, current);
            }
            from = start;
            target = players;
            received = now;
        }

        public Player at(UUID id, long now) {
            Player end = target.get(id), start = from.get(id);
            long elapsed = now - received;
            if (start == null || elapsed >= INTERVAL) return end;
            float t = Math.max(0, elapsed) / (float) INTERVAL;
            return new Player(start.x() + (end.x()-start.x())*t,
                    start.y() + (end.y()-start.y())*t, start.z() + (end.z()-start.z())*t,
                    start.yaw() + Mth.m_14177_(end.yaw()-start.yaw())*t);
        }
    }

    public static List<UUID> drawOrder(Collection<UUID> players, UUID focus, UUID carrier) {
        var ids = new ArrayList<>(players);
        ids.sort(Comparator.<UUID>comparingInt(id -> id.equals(focus) ? 2 : id.equals(carrier) ? 1 : 0)
                .thenComparing(Comparator.naturalOrder()));
        return ids;
    }

    public RadarPolicy { teammates = restricted ? Set.copyOf(teammates) : Set.of(); }
    public boolean visible(UUID self, UUID target) {
        return !restricted || target != null && (target.equals(self) || teammates.contains(target));
    }
}
