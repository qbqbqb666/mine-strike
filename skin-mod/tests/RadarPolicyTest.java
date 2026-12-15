import dev.minestrike.skins.RadarPolicy;
import java.util.*;

public class RadarPolicyTest {
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    public static void main(String[] args) {
        UUID self = UUID.randomUUID(), teammate = UUID.randomUUID(), enemy = UUID.randomUUID();
        Set<UUID> roster = new HashSet<>(List.of(teammate));
        RadarPolicy state = new RadarPolicy(true, roster);
        check(state.visible(self, self), "Self is visible even if not included in the roster");
        check(state.visible(self, teammate), "Teammate is visible");
        check(!state.visible(self, enemy), "Enemy is hidden regardless of friend/track categories");
        check(!state.visible(self, null), "Unknown tracked identities are hidden during matches");
        roster.add(enemy);
        check(!state.visible(self, enemy), "Received roster cannot mutate after installation");
        // The observer identity is always the local player, even when the camera follows an enemy.
        check(!state.visible(self, enemy) && state.visible(self, teammate), "Death/spectating does not change roster ownership");
        RadarPolicy switched = new RadarPolicy(true, Set.of(enemy));
        check(switched.visible(self, enemy) && !switched.visible(self, teammate), "Team switch replaces the allow-list");
        RadarPolicy unselected = new RadarPolicy(true, Set.of());
        check(unselected.visible(self, self) && !unselected.visible(self, teammate) && !unselected.visible(self, enemy), "Unselected player sees no other players");
        RadarPolicy outside = new RadarPolicy(false, Set.of());
        check(outside.visible(self, enemy) && outside.visible(self, teammate), "Outside a match preserves original radar choices");
        RadarPolicy reconnect = new RadarPolicy(true, Set.of());
        var colors = new RadarPolicy.Colors();
        var team = new ArrayList<>(List.of(self, teammate, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
        var first = colors.team(team);
        check(new HashSet<>(first.values()).size() == 5, "Five unique team colors");
        Collections.reverse(team);
        check(first.equals(colors.team(team)), "Roster and scoreboard sorting cannot change colors");
        team.remove(self);
        check(first.get(teammate).equals(colors.team(team).get(teammate)), "Disconnect preserves remaining colors");
        var other = List.of(enemy, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        check(new HashSet<>(colors.team(other).values()).size() == 5, "Each team has all five colors");
        team.add(self);
        check(first.equals(colors.team(team)), "Reconnect and halftime retain the same UUID colors");
        System.out.println("PASS: five Dust2 colors, reordered seats, two teams, reconnect and halftime");
        for (int y : new int[]{108, 416}) {
            var icons = new ArrayList<RadarPolicy.Point>();
            icons.add(new RadarPolicy.Point(197,y,17));
            for (int i=0; i<4; i++) {
                var p = new RadarPolicy.Point(197,y,13).separate(icons);
                for (var icon : icons)
                    check(Math.hypot(p.x()-icon.x(),p.y()-icon.y()) >= p.radius()+icon.radius(), "Overlapping spawn icons");
                check(p.y()<=419, "Shifted marker stays on map");
                icons.add(p);
            }
            var free = new RadarPolicy.Point(50,180,13);
            check(free.separate(icons).equals(free), "Isolated markers stay on their exact coordinates");
        }
        System.out.println("PASS: five overlapping radar markers at both spawns and isolated coordinates");
        check(!reconnect.visible(self, teammate), "Reconnect hides other players until fresh server state arrives");
        System.out.println("PASS: teammate-only UUID policy, enemy/unknown tracking, spectator ownership, switching, unselected, outside-match and reconnect defaults");
    }
}
