package dev.minestrike.skins;

import java.util.List;

public final class StarPlayers {
    public record Star(String id, String name) {}
    public static final List<Star> ALL = List.of(
            new Star("donk", "Donk"),
            new Star("monesy", "moNESY"),
            new Star("zywoo", "Zywoo"),
            new Star("apex", "Apex"),
            new Star("karrigan", "Karrigan"),
            new Star("im", "IM"),
            new Star("bit", "Bit"),
            new Star("niko", "Niko"),
            new Star("heavygod", "HeavyGod")
    );

    public static Star find(String id) {
        if (id == null) return null;
        for (Star star : ALL) if (star.id().equals(id)) return star;
        return null;
    }

    private StarPlayers() {}
}
