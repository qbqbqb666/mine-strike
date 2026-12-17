package dev.minestrike.bots;

import java.util.Random;

final class StarHero {
    static final String DONK = "donk";
    static final String MONESY = "monesy";
    static final String ZYWOO = "zywoo";
    static final String APEX = "apex";
    static final String KARRIGAN = "karrigan";
    static final String IM = "im";
    static final String BIT = "bit";
    static final String NIKO = "niko";
    static final String HEAVYGOD = "heavygod";

    static boolean isDonk(String hero) {
        return DONK.equalsIgnoreCase(hero);
    }

    static boolean isMonesy(String hero) {
        return MONESY.equalsIgnoreCase(hero);
    }

    static boolean isZywoo(String hero) {
        return ZYWOO.equalsIgnoreCase(hero);
    }

    static boolean isApex(String hero) {
        return APEX.equalsIgnoreCase(hero);
    }

    static boolean isKarrigan(String hero) {
        return KARRIGAN.equalsIgnoreCase(hero);
    }

    static boolean isIm(String hero) {
        return IM.equalsIgnoreCase(hero);
    }

    static boolean isBit(String hero) {
        return BIT.equalsIgnoreCase(hero);
    }

    static boolean isNiko(String hero) {
        return NIKO.equalsIgnoreCase(hero);
    }

    static boolean isHeavyGod(String hero) {
        return HEAVYGOD.equalsIgnoreCase(hero);
    }

    private static boolean isStar(String hero) {
        return isDonk(hero) || isMonesy(hero) || isZywoo(hero) || isApex(hero) || isKarrigan(hero)
                || isIm(hero) || isBit(hero) || isNiko(hero) || isHeavyGod(hero);
    }

    static double talent(String hero) {
        return isDonk(hero) ? 1.0 : Math.random() * 2 - 1;
    }

    static double healthMultiplier(String hero) {
        return isHeavyGod(hero) ? 1.3 : 1.0;
    }

    static boolean usesDonkAimBase(String hero) {
        return isDonk(hero) || isMonesy(hero) || isZywoo(hero);
    }

    static double initial(Difficulty difficulty, String hero, double fallback) {
        if (!usesDonkAimBase(hero)) return fallback;
        return switch (difficulty) {
            case EASY -> 1.1;
            case NORMAL -> 0.7;
            case HARD -> 0.4;
        };
    }

    static double steady(Difficulty difficulty, String hero, double fallback) {
        if (!usesDonkAimBase(hero)) return fallback;
        return switch (difficulty) {
            case EASY -> 1.0;
            case NORMAL -> 0.65;
            case HARD -> 0.3;
        };
    }

    static double form(String hero, int round, Random random) {
        if (isDonk(hero)) return Math.min(1.0, Math.max(-1.0, (round - 1) * 0.2));
        if (isNiko(hero)) return -Math.min(1.0, Math.max(0.0, (round - 1) * 0.2));
        return random.nextDouble() * 2 - 1;
    }

    /**
     * Previous hero-specific accuracy factors. These are applied to the error-defining
     * initial/steady parameters instead of multiplying the final offset.
     */
    private static double legacyAimFactor(String hero, boolean holdingSniper, boolean weakMatch) {
        if (isDonk(hero)) return 0.6;
        if (isMonesy(hero) || isZywoo(hero)) return 0.66 * (holdingSniper ? 0.5 : 1.0);
        if (isApex(hero) || isKarrigan(hero)) return 1.5;
        if (isBit(hero)) return 0.8;
        if (isNiko(hero)) return 0.9 * (weakMatch ? 1.5 : 1.0);
        if (isHeavyGod(hero)) return 0.9;
        return 1.0;
    }

    /**
     * Precision parameter buff: all star players except Apex/Karrigan get 20%,
     * moNESY gets 40%. Normal bots and excluded heroes remain unchanged.
     */
    private static double precisionBuff(String hero) {
        if (!isStar(hero) || isApex(hero) || isKarrigan(hero)) return 1.0;
        if (isMonesy(hero)) return 0.6;
        return 0.8;
    }

    static Difficulty.Accuracy accuracy(Difficulty difficulty, String hero,
                                        boolean holdingSniper, boolean weakMatch) {
        var a = difficulty.accuracy;
        double legacy = legacyAimFactor(hero, holdingSniper, weakMatch);
        double buff = precisionBuff(hero);
        double initial = initial(difficulty, hero, a.initial()) * legacy * buff;
        double steady = steady(difficulty, hero, a.steady()) * legacy * buff;
        int minSettle = Math.max(1, (int) Math.round(a.minSettle() * buff));
        int maxSettle = Math.max(minSettle, (int) Math.round(a.maxSettle() * buff));
        int minLag = Math.max(0, (int) Math.round(a.minLag() * buff));
        int maxLag = Math.max(minLag, (int) Math.round(a.maxLag() * buff));
        double height = a.height() + (1.0 - a.height()) * (1.0 - buff);
        return new Difficulty.Accuracy(initial, steady, minSettle, maxSettle, minLag, maxLag,
                a.individual(), a.round(), height, a.base() * buff, a.perBlock() * buff);
    }

    static int reactionTicks(int ticks, String hero, boolean holdingSniper, boolean weakMatch) {
        double multiplier = 1.0;
        if (isDonk(hero)) multiplier = 0.8;
        else if (isMonesy(hero) || isZywoo(hero)) multiplier = holdingSniper ? 0.5 : 1.0;
        else if (isBit(hero)) multiplier = 0.8;
        else if (isNiko(hero) && weakMatch) multiplier = 1.5;
        return Math.max(1, (int) Math.round(ticks * multiplier));
    }

    static double movementSpeedMultiplier(String hero) {
        return isIm(hero) ? 1.3 : 1.0;
    }

    static boolean prefersAwp(String hero) {
        return isMonesy(hero);
    }

    static boolean avoidsAwp(String hero) {
        return isDonk(hero);
    }

    static boolean preferMoveWhileShooting(String hero) {
        return isIm(hero);
    }

    static boolean rollWeakMatch(String hero) {
        return isNiko(hero) && Math.random() < 0.5;
    }

    private StarHero() {}
}
