package dev.minestrike.skins;

import java.util.*;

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

    public record Point(int x, int y, int radius) {
        public Point separate(List<Point> occupied) {
            if (fits(occupied)) return this;
            for (int d = 4; d <= 56; d += 4) {
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    var p = new Point(x + (int)Math.round(d * Math.cos(angle)),
                            y + (int)Math.round(d * Math.sin(angle)), radius);
                    if (p.x >= 19 && p.x <= 419 && p.y >= 19 && p.y <= 419 && p.fits(occupied)) return p;
                }
            }
            return this;
        }
        private boolean fits(List<Point> occupied) {
            for (var p : occupied) {
                int dx = x - p.x, dy = y - p.y, gap = radius + p.radius;
                if (dx*dx + dy*dy < gap*gap) return false;
            }
            return true;
        }
    }

    public RadarPolicy { teammates = restricted ? Set.copyOf(teammates) : Set.of(); }
    public boolean visible(UUID self, UUID target) {
        return !restricted || target != null && (target.equals(self) || teammates.contains(target));
    }
}
