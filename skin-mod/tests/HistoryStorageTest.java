package dev.minestrike.skins;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static dev.minestrike.skins.MatchHistory.*;

public class HistoryStorageTest {
    private static Entry match(long start, Player... players) {
        return new Entry(UUID.randomUUID().toString(), start, "2026-12-17 18:09", "dust2", 5, 13,
                List.of(players));
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path world = Files.createDirectories(root.resolve("one"));
        Path other = Files.createDirectories(root.resolve("two"));
        Path history = world.resolve("mine-strike-data/match-history");
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), bot = UUID.randomUUID(), spectator = UUID.randomUUID();
        Player t = new Player("Alex", "T", 2, 1, 1, 35, 1.1, a, "minestrike_skins:t1_phoenix");
        Player ct = new Player("Alex", "CT", 1, 2, 0, 22, .8, b, "minestrike_skins:ct1_sas");
        Player npc = new Player("Donk", "CT", 3, 1, 0, 59, 1.4, bot, "minestrike_skins:ct4_ksk");
        long time = 1797502140000L;
        Entry shared = match(time, t, ct, npc);
        write(world, shared, Set.of(bot));
        for (UUID viewer : List.of(a, b)) {
            check(Files.isRegularFile(history.resolve(viewer.toString()).resolve(time + "-" + shared.id() + ".json")),
                    "missing participant file");
            check(read(world, viewer, "").entries().equals(List.of(shared)), "incomplete shared scoreboard");
        }
        for (UUID viewer : List.of(bot, spectator)) {
            check(read(world, viewer, "").entries().isEmpty(), "nonparticipant history");
            check(Files.notExists(history.resolve(viewer.toString())), "unexpected viewer directory");
        }

        Entry bOnly = match(time + 2, ct, npc), elsewhere = match(time + 3, t, npc);
        write(world, bOnly, Set.of(bot));
        write(other, elsewhere, Set.of(bot));
        Set<Entry> expected = new HashSet<>(List.of(shared));
        for (int i = 0; i < 70; i++) {
            Entry game = match(time + 1, t, npc);
            write(world, game, Set.of(bot));
            expected.add(game);
        }
        Page page = read(world, a, "");
        check(!page.next().isEmpty(), "expected multiple pages");
        Entry newest = match(time + 4, t, npc);
        write(world, newest, Set.of(bot));
        long previous = Long.MAX_VALUE;
        while (true) {
            check(!page.entries().isEmpty(), "empty continuation");
            for (Entry game : page.entries()) {
                check(expected.remove(game), "duplicate, foreign or newly inserted match on continuation");
                check(game.startedAt() <= previous, "history order");
                previous = game.startedAt();
            }
            if (page.next().isEmpty()) break;
            page = read(world, a, page.next());
        }
        check(expected.isEmpty(), "missing matches after pagination");
        check(read(world, a, "").entries().get(0).equals(newest), "refresh missing newest match");
        check(read(world, b, "").entries().equals(List.of(bOnly, shared)), "same-name accounts mixed");
        check(read(other, a, "").entries().equals(List.of(elsewhere)), "worlds mixed");
        check(read(other, b, "").entries().isEmpty(), "unrelated user in second world");
        System.out.println("PASS: per-world UUID history, full rosters, bot/spectator exclusion, stable paging past 30");
    }
}
