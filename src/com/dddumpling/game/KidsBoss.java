package com.dddumpling.game;

/**
 * Every Kids Mode boss tuning value, for players aged about four to six.
 *
 * Normal encounters never read this file. Each boss keeps its own mechanic; Kids Mode asks for
 * fewer repetitions of it, waits longer, and accepts a rougher gesture.
 */
final class KidsBoss {
    private KidsBoss() {}

    /** Lost attempts at the same boss that still add help. */
    static final int MAX_ASSIST = 2;
    /** Boss projectiles take this much longer to land; unlaunched volleys keep their schedule. */
    private static final float FLIGHT = 1.75f, FLIGHT_ASSIST = .25f;

    // Slime: taps per glob, seconds to answer, and seconds locked by a slip.
    static final int SLIME_HITS = 3;
    static final float SLIME_PROMPT = 5f, SLIME_LOCK = .25f, GLOB_AGING = .5f;
    // Any clear tug counts, as well as reaching a wall. Fractions of the view width.
    static final float PULL = .22f, EDGE_PULL = .03f, TOUCH = 1.4f;

    // Divide: two generations instead of three, so 7 stretches rather than 15.
    static final int DIVIDE_LEVELS = 2, DIVIDE_HITS = 3;
    static final float DIVIDE_SCALE = 1.25f, DIVIDE_REACH = 1.5f, DIVIDE_DRIFT = .5f, DIVIDE_WAIT = 2f;

    // Octopulse: only one key can ever be stolen; later misses and wrong keys are harmless.
    static final int OCTO_STEALS = 1;
    static final float OCTO_STRIKE = 3f, OCTO_GRAB = 2f;

    // Fly Agaric: any side-to-side passes, at any rhythm, kept across lifted fingers.
    static final int MUSHROOM_SHAKES = 4;
    static final float MUSHROOM_WIDTH = .20f, MUSHROOM_GAP = 8f;

    // Gummy Gator: one slow limb at a time and long openings.
    static final int GATOR_ROUNDS = 2;
    static final float GATOR_SPEED = .6f, GATOR_GAP = 1.2f, GATOR_OPEN = 2.4f, GATOR_DAZE = 5.5f,
            GATOR_REACH = .16f, GATOR_SWIPE = .04f;

    // Rainbow Cat: circle, heart and diamond only; one star at a time while roaming.
    static final int CAT_BANDS = 3, CAT_HITS = 8, CAT_FLURRY = 2;
    static final float CAT_SPEED = .5f, CAT_TOUCH = 1.6f, CAT_ATTACK = 4f, CAT_PROMPT = 2f,
            CAT_FLURRY_GAP = 1.6f;

    /** Health by boss, before assistance. Later chapters do not add toughness in Kids Mode. */
    static float health(int kind, int assist) {
        switch (kind) {
            // Tied to the pieces and shapes themselves, so assistance eases other rules instead.
            case Boss.SPLITTER: return 1 << DIVIDE_LEVELS;
            case Boss.RAINBOW_CAT: return CAT_BANDS;
            case Boss.ALLIGATOR: return 24f - 5f * assist;
            case Boss.OCTOPUS: return 4f - assist;
            default: return assist >= MAX_ASSIST ? 1f : 2f; // Slime globs, Fly Agaric shakes.
        }
    }

    static int divideHits(int assist) { return DIVIDE_HITS - (assist > 0 ? 1 : 0); }
    static int catHits(int assist) { return CAT_HITS - 2 * assist; }
    static float flight(int assist) { return FLIGHT + FLIGHT_ASSIST * assist; }
    static float gatorSpeed(int assist) { return GATOR_SPEED * (1f - .15f * assist); }

    static int assist(int losses) { return Math.max(0, Math.min(MAX_ASSIST, losses)); }
}
