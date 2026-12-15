package dev.minestrike.skins;

import net.minecraft.world.Difficulty;

public final class BombDamage {
    public interface PlayerBody {}
    public static final double RANGE = 56;

    public static float amount(double distance, float maxHealth) {
        if (!Double.isFinite(distance) || distance < 0 || distance >= RANGE
                || !Float.isFinite(maxHealth) || maxHealth <= 0) return 0;
        double falloff = 1 - distance / RANGE;
        return (float) (maxHealth * 10 * falloff * falloff);
    }

    public static float playerScale(float damage, Difficulty difficulty) {
        if (difficulty == Difficulty.PEACEFUL) return 0;
        if (difficulty == Difficulty.EASY) return Math.min(damage / 2 + 1, damage);
        if (difficulty == Difficulty.HARD) return damage * 1.5f;
        return damage;
    }

    private BombDamage() {}
}
