import dev.minestrike.skins.RadarPolicy;
import dev.minestrike.skins.RadarFrame.Player;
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
        var motion = new RadarPolicy.Motion();
        var same = new Player(7, 18, 44, 179);
        var stack = new HashMap<UUID,Player>();
        for (UUID id : team) stack.put(id, same);
        motion.accept(Map.copyOf(stack), 0);
        for (UUID id : team) check(motion.at(id, 0).equals(same), "No offset for coincident teammates");
        var order = RadarPolicy.drawOrder(team, self, teammate);
        check(order.size() == 5 && order.get(4).equals(self) && order.get(3).equals(teammate), "Focus and carrier above teammates");
        Collections.reverse(team);
        check(order.equals(RadarPolicy.drawOrder(team, self, teammate)), "Stable layers across roster changes");
        check(RadarPolicy.drawOrder(team, self, self).get(4).equals(self), "Focus carrying");
        System.out.println("PASS: exact five-player overlap, stable focus and carrier layers");

        stack.put(self, new Player(7, 18, 45, -179));
        motion.accept(Map.copyOf(stack), 100_000_000L);
        var halfway = motion.at(self, 150_000_000L);
        check(halfway.z() == 44.5f && halfway.yaw() == 180, "Shortest yaw arc and continuous position");
        stack.put(self, new Player(7, 18, 46, -176));
        motion.accept(Map.copyOf(stack), 150_000_000L);
        check(motion.at(self, 150_000_000L).equals(halfway), "New packet cannot skip unfinished movement");
        for (long now = 150_000_000L; now <= 250_000_000L; now += 1_000_000L) {
            check(motion.at(teammate, now).equals(same), "A neighbor cannot move a stationary player");
            float z = motion.at(self, now).z();
            check(Math.abs(z - (44.5f + (now-150_000_000L)*1.5f/100_000_000L)) < .00001f, "Continuous movement");
        }
        var far = new Player(104, 17, 10, 90);
        motion.accept(Map.of(self, far), 260_000_000L);
        check(motion.at(self, 260_000_000L).equals(far) && motion.at(teammate, 260_000_000L) == null, "Teleport and removal");
        motion.accept(Map.of(), 270_000_000L);
        check(motion.at(self, 270_000_000L) == null, "Empty round clears motion");
        motion.accept(Map.of(self, same), 280_000_000L);
        check(motion.at(self, 280_000_000L).equals(same), "Fresh spawn has no old path");
        System.out.println("PASS: stationary neighbors, early packet continuity, yaw wrap, teleport and round reset");
        check(!reconnect.visible(self, teammate), "Reconnect hides other players until fresh server state arrives");
        System.out.println("PASS: teammate-only UUID policy, enemy/unknown tracking, spectator ownership, switching, unselected, outside-match and reconnect defaults");
    }
}
