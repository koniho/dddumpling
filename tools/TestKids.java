package com.dddumpling.game;

/** Kids Mode bosses and Star Path, played by a hand far slower and rougher than {@link Bot}'s. */
final class TestKids extends Check {
    /** One action every 0.9 s, a quarter of them wrong, and slow short drags. */
    private static final float BEAT = .9f, MISS = .25f;

    private static GameCore encounter(Layout L, int kind, boolean kids, long seed) {
        GameCore c = new GameCore(new Mem(), seed);
        c.preferences.kids = kids;
        c.onboarding.saved = Onboarding.SKIPPED;
        c.onboarding.savedPowers = -1;
        c.startGame();
        c.enterStage(WorldCatalog.bossStage(kind));
        c.stageBanner = c.stageGap = 0;
        c.boss.intro = 0;
        c.boss.update(0, L, c.rnd);
        return c;
    }

    /** Seconds to win, or -1 for a lost or endless fight. */
    private static float fight(GameCore c, Layout L, long seed) {
        java.util.Random hand = new java.util.Random(seed);
        Boss b = c.boss;
        int kind = b.kind;
        float think = BEAT, traced = 0;
        for (float t = 0; t < 240; t += DT) {
            if (b.beaten) return t;
            if (c.state != GameCore.PLAY || c.dying() || b.kind != kind) return -1;
            c.update(DT, L);
            think -= DT;
            if (think > 0 || b.beaten) continue;
            think = BEAT;
            boolean slip = hand.nextFloat() < MISS;
            int bolt = -1;
            for (int i = 0; i < Boss.MAX_BOLTS; i++)
                if (b.blive[i] && b.bt[i] > .1f && (bolt < 0 || b.bt[i] > b.bt[bolt])) bolt = i;
            if (bolt >= 0) { tap(c, L, b.bglyph[bolt], slip, hand); continue; }
            switch (kind) {
                case Boss.SLIME:
                    if (!b.hasGlob()) { tap(c, L, b.chainLetter(), slip, hand); break; }
                    for (int i = 0; i < Boss.ELEMS; i++) if (b.etype[i] == Boss.E_GLOB && c.boss.held < 0 && !slip) {
                        float x = b.ex[i], y = b.ey[i];
                        c.grabBoss(x, y);
                        c.dragBoss(x, y + L.w * .12f, L);
                        c.dragBoss(x, y + L.w * .24f, L);
                        c.releaseBoss();
                    }
                    break;
                case Boss.SPLITTER:
                    if (b.vulnerablePiece() < 0) tap(c, L, b.pieceWant(0), slip, hand);
                    else if (!slip) { c.beginBossPinch(100f); c.pinchBoss(130f, L); }
                    break;
                case Boss.OCTOPUS:
                    if (b.octoVulnerableArm >= 0) {
                        int tip = Boss.OCTO_NODES - 1, arm = b.octoVulnerableArm;
                        float x = b.octoX[arm][tip], y = b.octoY[arm][tip];
                        c.grabBoss(x, y);
                        if (!slip) c.dragBoss(x, y - L.w * .24f, L);
                        c.releaseBoss();
                    } else if (b.octoTarget >= 0) tap(c, L, b.octoTarget, slip, hand);
                    break;
                case Boss.MUSHROOM:
                    // One short sweep per touch, sometimes the same way twice.
                    float side = slip ? 1 : hand.nextBoolean() ? 1 : -1, x = b.body.centreX(), y = b.body.centreY();
                    if (c.grabBoss(x, y)) { c.dragBoss(x + side * L.w * .22f, y, L); c.releaseBoss(); }
                    break;
                case Boss.ALLIGATOR:
                    Alligator a = b.alligator;
                    if (a.daze > 0) tap(c, L, 0, false, hand);
                    else if (a.limb >= 0 && !a.blocked && a.attack > .5f && !slip) {
                        a.touch(c, L, 0, 9, a.tipX + L.w * .12f, a.tipY);
                        a.touch(c, L, 1, 9, a.tipX + L.w * .18f, a.tipY);
                    } else tap(c, L, 0, false, hand);
                    break;
                default:
                    RainbowCat cat = b.cat;
                    if (cat.phase == RainbowCat.OPEN) tap(c, L, cat.promptKey, slip, hand);
                    else if (cat.phase == RainbowCat.CIRCLE) {
                        // Trace a short piece, wobble off, and lift.
                        for (int i = 0; i <= 12 && cat.phase == RainbowCat.CIRCLE; i++) {
                            float along = traced + i * .12f, off = i == 6 ? 2.4f : 1.15f, r = cat.circleRadius();
                            cat.touch(c, L, i == 0 ? 0 : 2, 9, cat.circleX() + cat.gesture.coordinate(along, 0) * r * off,
                                    cat.circleY() + cat.gesture.coordinate(along, 1) * r * off);
                        }
                        cat.touch(c, L, 1, 9, cat.circleX(), cat.circleY());
                        traced += 1.2f;
                    } else if (cat.canTap()) {
                        float miss = slip ? cat.r * 4 : cat.r * .9f;
                        cat.touch(c, L, 0, 9, cat.x + miss, cat.y);
                        cat.touch(c, L, 1, 9, cat.x + miss, cat.y);
                    }
            }
        }
        return -1;
    }

    private static void tap(GameCore c, Layout L, int key, boolean slip, java.util.Random hand) {
        if (key < 0) return;
        c.tapKey(slip ? Roster.randomExcept(false, key, hand) : key, L);
    }

    private static void bosses(Layout L) {
        group("kids bosses are beatable by small hands");
        final int runs = 12;
        for (int kind = 0; kind < Boss.COUNT; kind++) {
            int won = 0, normal = 0;
            float seconds = 0;
            for (int seed = 0; seed < runs; seed++) {
                float t = fight(encounter(L, kind, true, 700 + seed), L, 40 + seed);
                if (t >= 0) { won++; seconds += t; }
                if (fight(encounter(L, kind, false, 700 + seed), L, 40 + seed) >= 0) normal++;
            }
            System.out.printf("    boss %d: kids %d/%d in %.0fs, normal %d/%d%n",
                    kind, won, runs, won == 0 ? 0 : seconds / won, normal, runs);
            check("a slow, clumsy player usually beats boss on the first try " + kind, won >= runs * 3 / 4);
            check("kids mode is easier than normal " + kind, won > normal);
            check("kids boss still takes a real fight " + kind, won > 0 && seconds / won >= 5f);
        }
    }

    private static void profile(Layout L) {
        group("kids boss profile and assistance");
        for (int kind = 0; kind < Boss.COUNT; kind++) {
            GameCore c = encounter(L, kind, true, 90 + kind), n = encounter(L, kind, false, 90 + kind);
            check("kids health is reduced " + kind, c.boss.kids && c.boss.hpMax < n.boss.hpMax && !n.boss.kids);
            c.boss.blive[0] = n.boss.blive[0] = true;
            c.boss.bt[0] = n.boss.bt[0] = 0;
            c.boss.update(.1f, L, c.rnd);
            n.boss.update(.1f, L, n.rnd);
            check("kids projectiles fly slower, normal ones do not change " + kind,
                    Math.abs(n.boss.bt[0] / c.boss.bt[0] - KidsBoss.flight(0)) < .001f);
            int stage = c.stage;
            float health = c.boss.hpMax;
            for (int loss = 1; loss <= 3; loss++) {
                c.boss.intro = 0;
                c.lives = 1;
                c.takeHit(L.w * .5f, L);
                for (int i = 0; i < 60 * 20 && !c.overReady(); i++) c.update(DT, L);
                c.bossRetry.retry(c);
                check("a kids retry adds bounded help " + kind + "/" + loss, c.stage == stage
                        && c.boss.assist == Math.min(loss, KidsBoss.MAX_ASSIST) && c.boss.hpMax <= health
                        && c.boss.hpMax >= 1);
                health = c.boss.hpMax;
            }
            float full = n.boss.hpMax;
            n.lives = 1;
            n.takeHit(L.w * .5f, L);
            for (int i = 0; i < 60 * 20 && !n.overReady(); i++) n.update(DT, L);
            n.bossRetry.retry(n);
            check("normal retries never get easier " + kind, n.boss.assist == 0 && n.boss.hpMax == full);
            c.startGame();
            check("help ends with the run " + kind, c.bossRetry.losses(stage) == 0);
        }
        GameCore c = encounter(L, Boss.OCTOPUS, true, 77);
        Boss b = c.boss;
        for (int i = 0; i < 600 && b.octoReach < 0; i++) c.update(DT, L);
        int lives = c.lives, target = b.octoTarget;
        c.tapKey(Roster.randomExcept(false, target, c.rnd), L);
        check("a wrong kids key costs nothing and keeps the reach", b.octoTarget == target && b.octoLash == 0);
        for (int i = 0; i < 60 * 60; i++) c.update(DT, L);
        check("ignored kids reaches steal at most one key and no lives",
                Integer.bitCount(b.disabledKeys) == 1 && c.lives == lives);
    }

    private static StarPath course(Layout L, long seed) {
        StarPath q = new StarPath();
        q.kids = true;
        q.wins = StarPath.MAX_DIFFICULTY;
        q.make(new java.util.Random(seed));
        q.begin(0, L);
        return q;
    }

    private static float fly(StarPath q, Layout L, float reaction, float speed, boolean jitter) {
        float since = 0, aim = q.x;
        for (float t = 0; t < 180; t += DT) {
            since += DT;
            int next = q.nextStar();
            if (since >= reaction && next >= 0) { since = 0; aim = q.starX(next, L); }
            float step = L.w * speed * DT;
            if (speed > 0) q.dragTo(q.x + Math.max(-step, Math.min(step, aim - q.x)), L);
            if (jitter) q.dragTo(L.playLeft + (t * 60 % 2 < 1 ? 0 : 1), L);
            q.update(DT, L);
            if (q.won) return t;
            if (q.exiting() || q.reporting()) return -1;
        }
        return -1;
    }

    private static void stars(Layout L) {
        group("kids star path");
        float slow = 0, idle = 0;
        boolean all = true, resting = true;
        for (long seed = 1; seed <= 32; seed++) {
            float a = fly(course(L, seed), L, 1f, .35f, false), b = fly(course(L, seed), L, 1f, 0, false);
            all &= a > 0 && b > 0;
            resting &= fly(course(L, seed), L, 9f, 0, true) > 0;
            slow += a;
            idle += b;
        }
        System.out.printf("    kids course: slow hand %.1fs, no hands %.1fs%n", slow / 32, idle / 32);
        check("every kids course completes in one attempt, steered or not", all);
        check("a finger resting in the wrong place cannot block the help", resting);
        check("steering is still quicker than waiting", slow < idle * .8f);
        StarPath q = course(L, 5);
        check("kids touches steer from anywhere; normal ones need the flyer or slider",
                q.grabs(L.playLeft, L.playTop + 5, L));
        q.kids = false;
        check("normal touch targets are unchanged", !q.grabs(L.playLeft, L.playTop + 5, L)
                && q.grabs(q.x, q.characterY(L), L));
        GameCore c = new GameCore(new Mem(), 8L);
        c.preferences.kids = true;
        c.startGame();
        c.starNext = true;
        Interlude.enterBonus(c, L);
        int prizes = c.collectTotal;
        boolean paraded = false;
        for (int i = 0; i < 60 * 180 && c.state == GameCore.BONUS; i++) {
            c.update(DT, L);
            paraded |= c.bonusParading();
        }
        check("a kids course still pays its prize, tableau and parade",
                paraded && c.collectTotal == prizes + 1 && c.state == GameCore.PLAY && !c.starNext);
    }

    static void all(Layout L) {
        profile(L);
        bosses(L);
        stars(L);
    }
}
