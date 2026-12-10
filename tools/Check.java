package com.dddumpling.game;

/**
 * Shared test harness: the pass/fail tally, the assertion and grouping helpers, the
 * simulation drivers, and the Store/Sound stubs.
 *
 * The Test* classes extend this purely so that check(), advance(), add(), Mem and Ear
 * resolve unqualified — it keeps the assertions terse, which is the whole point of them.
 */
abstract class Check {
    /** Explicit fixture: caves are retained for rework but absent from Adventure routing. */
    static void enterCave(GameCore c,int stage,Layout L) {
        c.jumpToStage(stage,L);c.boss.leave();c.cave.begin(c,true);c.startMusic();
    }
    /** Stable interaction examples, independent of release-list ordering. */
    static final class ReleaseExamples implements AutoCloseable {
        final int[][] saved=ReleaseChange.ITEMS.clone();
        ReleaseExamples() {
            int[][] icons={{ReleaseChange.TRAVEL,ReleaseChange.STARS,ReleaseChange.BUGS},
                    {ReleaseChange.SHUFFLE,ReleaseChange.DISGUISE,ReleaseChange.SLIME,ReleaseChange.BUGS},
                    {ReleaseChange.PAIR}};
            for(int row=0;row<icons.length;row++) {
                int[] items=icons[row].clone();
                for(int i=0;i<items.length;i++) {
                    int id=0;
                    while(id<ReleaseContent.ICONS.length && ReleaseContent.ICONS[id]!=items[i]) id++;
                    if(id==ReleaseContent.ICONS.length) throw new AssertionError("Missing release example "+items[i]);
                    items[i]=id;
                }
                ReleaseChange.ITEMS[row]=items;
            }
        }
        public void close() { for(int i=0;i<saved.length;i++) ReleaseChange.ITEMS[i]=saved[i]; }
    }

    static final float DT = 1f / 60f;
    static int pass, fail;

    static final class Mem implements GameCore.Store {
        int tutorials=Onboarding.CORE|Onboarding.STEAMER|Onboarding.STARS|Onboarding.CART|Onboarding.MINE|Onboarding.SLIME
                |Onboarding.WORD_HINT|Onboarding.WRONG_HINT|Onboarding.STACK_HINT
                |(1<<(TutorialSpeech.GLOB+9))|(1<<(TutorialSpeech.RESCUE+9)); // Ordinary boss simulations already know the contextual drag.
        public int loadTutorials() { return tutorials; }
        public void saveTutorials(int value) { tutorials=value; }
        int powerTutorials=127|(15<<17)|(1<<22); // Ordinary simulations know powers, collection and advanced enemies.
        public int loadPowerTutorials() { return powerTutorials; }
        public void savePowerTutorials(int value) { powerTutorials=value; }
        byte[] progress;
        public byte[] loadProgress() { return progress == null ? null : progress.clone(); }
        public void saveProgress(byte[] data) { progress = data.clone(); }
        public String progressReplica() { return "test"; }
        boolean resetFails;
        int scoreResets;
        public boolean resetHighScores(byte[] data) {
            if(resetFails) return false;
            scoreResets++;
            return GameCore.Store.super.resetHighScores(data);
        }
        int caseIndex;
        public int loadCaseIndex() { return caseIndex; }
        public void saveCaseIndex(int value) { caseIndex=value; }
        String leaderboardSubmissions="";
        boolean leaderboardSaveFails;
        public String loadLeaderboards() {return leaderboardSubmissions;}
        public boolean saveLeaderboards(String value) {if(leaderboardSaveFails)return false;leaderboardSubmissions=value;return true;}
        String survivalAward="";
        public String loadSurvivalAward() {return survivalAward;}
        public void saveSurvivalAward(String value) {survivalAward=value;}
        String survival="";
        String timeAttack="";
        public String loadTimeAttack() {return timeAttack;}
        public void saveTimeAttack(String value) {timeAttack=value;}
        public String loadSurvival() { return survival; }
        public void saveSurvival(String value) { survival=value; }
        String highScores="";
        public String loadHighScores() { return highScores; }
        public void saveHighScores(String value) { highScores=value; }
        String reviewPrompt="";
        public String loadReviewPrompt() { return reviewPrompt; }
        public void saveReviewPrompt(String value) { reviewPrompt=value; }
        String storeUpdate="";
        long updateTime=1800000000000L;
        public long updateTimeMillis() { return updateTime; }
        public String loadStoreUpdate() { return storeUpdate; }
        public void saveStoreUpdate(String value) { storeUpdate=value; }
        String appVersion="test:1:1", updateState="";
        public String appVersion() { return appVersion; }
        public String loadUpdateState() { return updateState; }
        public void saveUpdateState(String value) { updateState=value; }
        String releaseSeen=BuildFlags.BUILD_ID;
        public String loadReleaseSeen() { return releaseSeen; }
        public void saveReleaseSeen(String value) { releaseSeen=value; }
        int language;
        public int loadLanguage() {return language;}
        public void saveLanguage(int value) {language=value;}
        int playerSettings = PlayerSettings.DEFAULT;
        public int loadPlayerSettings() { return playerSettings; }
        public void savePlayerSettings(int value) { playerSettings=value; }
        boolean cloudIntro;
        public boolean loadCloudIntro() { return cloudIntro; }
        public void saveCloudIntro(boolean value) { cloudIntro=value; }
        int best;
        int caveChoice = -1;
        public int loadCaveChoice() { return caveChoice; }
        public void saveCaveChoice(int value) { caveChoice=value; }
        int landState;
        public int loadLandState() { return landState; }
        public void saveLandState(int value) { landState = value; }
        String townState = "";
        int townSaves, townSaveAttempts;
        boolean townSaveSucceeds = true;
        public String loadTown() { return townState; }
        public boolean saveTown(String value) {
            townSaveAttempts++;
            if (!townSaveSucceeds) return false;
            townState = value;
            townSaves++;
            return true;
        }
        int[] landBests = new int[Lands.COUNT];
        public int loadLandBest(int land) { return land == 0 ? best : landBests[land]; }
        public void saveLandBest(int land, int value) { if (land == 0) saveBest(value); else landBests[land] = value; }
        int saves;
        long collected;
        int collectedSaves;
        int collectTotal;
        int[] collectionCounts = new int[Collect.COUNT];
        int collectTotalSaves;
        int steamerOpens, steamerOpenSaves;
        int starWins, starWinSaves;
        String playLog;int playLogSaves;
        public String loadPlaythroughLog() {return playLog;}
        public boolean savePlaythroughLog(String text) {playLog=text;playLogSaves++;return true;}
        int rosterState = 1, rosterSaves;
        public int loadBest() { return best; }
        public void saveBest(int b) { best = b; saves++; }
        public long loadCollected() { return collected; }
        public void saveCollected(long v) { collected = v; collectedSaves++; }
        public int[] loadCollectionCounts() { return collectionCounts.clone(); }
        public void saveCollectionCounts(int[] v) { collectionCounts = v.clone(); }
        public int loadCollectTotal() { return collectTotal; }
        public void saveCollectTotal(int v) { collectTotal = v; collectTotalSaves++; }
        boolean caveMiningNext;
        public boolean loadCaveMiningNext(){return caveMiningNext;}
        public void saveCaveMiningNext(boolean mining){caveMiningNext=mining;}
        int cartTrack,cartSaves;
        public int loadCartTrack(){return cartTrack;}
        public void saveCartTrack(int progress){cartTrack=progress;cartSaves++;}
        int mineCarts, mineSaves;
        public int loadMineCarts() { return mineCarts; }
        public void saveMineCarts(int carts) { mineCarts=carts;mineSaves++; }
        public int loadStarWins() { return starWins; }
        public void saveStarWins(int v) { starWins = v; starWinSaves++; }
        public int loadSteamerOpens() { return steamerOpens; }
        public void saveSteamerOpens(int v) { steamerOpens = v; steamerOpenSaves++; }
        public int loadRosterState() { return rosterState; }
        public void saveRosterState(int v) { rosterState = v; rosterSaves++; }
    }

    static class Ear implements GameCore.Sound {
        float musicVolume, effectsVolume, squishVolume;
        public void volumes(float music,float effects) { musicVolume=music;effectsVolume=effects; }
        int squishes, clears, wrongs, damages, achievements, bossLaughs, bossDamages, slimeSquishes, slimeHits, slimeSplits, slimeDamages, bossSplits,
                bossChargeCalls, boltPops, boltDeaths, shieldBounces, octoDamages, octoWaves, octoCues, octoLocks, mushroomShakeSounds, mushroomSporeSounds, divideDamages, divideSplits, divideDeactivates, divideSupernovas, divideBoings, swishes, lastSwish, ninjaChimes, zaps;
        int catMeows,lastCatMeow=-1,catFlurries,lastFlurryNote=-1;
        boolean catFlurryOrdered=true;
        public void catFlurry(int note,int count) {catFlurryOrdered&=note==lastFlurryNote+1;lastFlurryNote=note;catFlurries++;}
        public void catMeow(int variant) {catMeows++;lastCatMeow=variant;}
        int lastSlimeSquish=-1;
        final int[] slimeSquishCounts=new int[6];
        float bossCharge, maxBossCharge;
        float lastDivideBoingWeight = -1f;
        int accessoryChanges,lastAccessorySlot=-1;boolean accessoryRemoved;
        public void accessoryChange(int slot,boolean removing) {accessoryChanges++;lastAccessorySlot=slot;accessoryRemoved=removing;}
        int collects,landBonuses,lastBonusLand=-1;
        /** Stars taken, and the count the last one announced. */
        int stars;
        int lastStar = -1;
        /** Every haul position announced, in the order it was announced. */
        final java.util.List<Integer> shelved = new java.util.ArrayList<Integer>();
        int lastZapHop = -1;
        int lastGlyph = -1, lastDepth = -1;
        int music = -1, musicCalls;
        int starts, stageClears, powerClears, frenzyCalls;
        /** Interlude punctuation: course launches, tallies read out, parade joins, runs ended. */
        int courseFinishes, courseStarts, rocketCalls, tallies, joins, gameOvers, survivalGameOvers, survivalCheers, survivalAnnouncements, bossTaunts;
        int lastBossTaunt = -1;
        float rocketThrust, firstRocket = -1f, maxRocket;
        int rocketStops;
        int lastTally = -1;
        boolean frenzyOn;
        boolean bossMusic;
        int bossMusicCalls,versusMusicCalls;
        public void versusMusic() {versusMusicCalls++;bossMusic=false;}
        int narrations, hushes;
        int explanations,companionExclaims;
        public void companionExclaim(String text) {companionExclaims++;explanation=text;}
        String explanation;
        int catLasers;
        public void catLaser() {catLasers++;}
        public void explain(String text) { explanations++;explanation=text; }
        int versusCalls,versusWho=-1,versusBoss=-1,versusOffset=-1;
        public int versusSpeechOffset() {return versusOffset;}
        public void announceVersus(int entry,int boss) {versusCalls++;versusWho=entry;versusBoss=boss;}
        int narrated = -1;
        int nameCalls, announcedName=-1;
        public void announceSquishy(int entry) { nameCalls++; announcedName=entry; }
        public void squish(int glyph, int depth) {
            squishVolume=effectsVolume;
            squishes++;
            lastGlyph = glyph;
            lastDepth = depth;
        }
        public void clearWord() { clears++; }
        int uiBloops;
        public void uiBloop() { uiBloops++; }
        int scoreResetConfirms,scoreResetBrushes,lastScoreResetBrush=-1;
        public void scoreResetConfirm() { scoreResetConfirms++; }
        public void scoreResetBrush(int stroke) { scoreResetBrushes++;lastScoreResetBrush=stroke; }
        int landShuffles;
        public void landShuffle() { landShuffles++; }
        int slimeCovers, slimeReleases, slimeVulnerables, slimeDragBoips;
        public void slimeDragBoip() { slimeDragBoips++; }
        public void slimeVulnerable() { slimeVulnerables++; }
        public void slimeCover(boolean release) { if(release) slimeReleases++; else slimeCovers++; }
        int shuffleBlips, debuffDowns;
        public void shuffleBlip() { shuffleBlips++; }
        public void debuffDown() { debuffDowns++; }
        int caveSounds,lastCaveSound;
        public void caveEvent(int sound) { caveSounds++;lastCaveSound=sound; }
        int linkedThuds;
        public void linkedThud() { linkedThuds++; }
        public void wrong() { wrongs++; }
        public void damage() { damages++; }
        public void achievement() { achievements++; }
        public void bossLaugh() { bossLaughs++; }
        public void bossDamage() { bossDamages++; }
        public void slimeSquish(int variant) { slimeSquishes++;lastSlimeSquish=variant;slimeSquishCounts[variant]++;if(variant<2)slimeHits++;else if(variant<4)slimeSplits++;else slimeDamages++; }
        public void bossSplit() { bossSplits++; }
        public void divideDamage() { divideDamages++; }
        public void divideSplit() { divideSplits++; }
        public void divideDeactivate() { divideDeactivates++; }
        public void divideSupernova() { divideSupernovas++; }
        public void divideBoing(float weight) {
            divideBoings++;
            lastDivideBoingWeight = weight;
        }
        public void boltPop() { boltPops++; }
        public void boltDeath() { boltDeaths++; }
        public void shieldBounce() { shieldBounces++; }
        int gatorParries, gatorCues, gatorEntries, gatorSplashes, gatorCueMask;
        boolean gatorCueRepeated;
        final java.util.List<Integer> gatorGrowls=new java.util.ArrayList<>();
        public void gatorTaunt(int variant) {gatorGrowls.add(variant);}
        public void gatorPrompt(int variant) {
            gatorCues++;gatorCueRepeated|=(gatorCueMask&(1<<variant))!=0;gatorCueMask|=1<<variant;
        }
        public void gatorSplash(boolean entry) {if(entry)gatorEntries++;else gatorSplashes++;}
        public void gatorParry() { gatorParries++; }
        public void octoDamage() { octoDamages++; }
        public void octoWave() { octoWaves++; }
        public void octoCue() { octoCues++; }
        public void octoLock() { octoLocks++; }
        public void mushroomShake() { mushroomShakeSounds++; }
        public void mushroomSpore() { mushroomSporeSounds++; }
        public void bossCharge(float charge) {
            bossChargeCalls++;
            bossCharge = charge;
            maxBossCharge = Math.max(maxBossCharge, charge);
        }
        public void ninjaCombo() { ninjaChimes++; }
        public void ninjaSwish(int variant) { swishes++; lastSwish = variant; }
        public void zap(int hop) { zaps++; lastZapHop = hop; }
        public void landBonus(int land) {landBonuses++;lastBonusLand=land;}
        public void collect(int nth) { collects++; shelved.add(nth); }
        public void star(int nth) { stars++; lastStar = nth; }
        public void courseStart() { courseStarts++; }
        public void courseFinish() { courseFinishes++; }
        public void rocket(float thrust) {
            rocketCalls++;
            rocketThrust = thrust;
            if (thrust > 0f && firstRocket < 0f) firstRocket = thrust;
            if (thrust > maxRocket) maxRocket = thrust;
            if (thrust == 0f) rocketStops++;
        }
        public void tally(int nth) { tallies++; lastTally = nth; }
        public void paradeJoin() { joins++; }
        public void rosterJoin() { achievements++; }
        public void gameOver() { gameOvers++; }
        public void survivalGameOver() { survivalGameOvers++; }
        public void survivalCheer() { survivalCheers++; }
        public void announceSurvival() { survivalAnnouncements++; }
        public void bossTaunt(int kind) { bossTaunts++; lastBossTaunt = kind; }
        public void selectMusic(int choice) { music = choice; musicCalls++; }
        public void bossMusic(boolean active) { bossMusic = active; bossMusicCalls++; }
        public void gameStart() { starts++; }
        public void stageClear() { stageClears++; }
        public void powerClear() { powerClears++; }
        public void frenzy(boolean on) { frenzyCalls++; frenzyOn = on; }
        public void narrate(int entry) { narrations++; narrated = entry; }
        public void hush() { hushes++; }
    }

    static void rainbowCircle(GameCore c,Layout L,int direction) {
        RainbowCat a=c.boss.cat;float radius=a.circleRadius();
        float sx=a.circleX()+a.gesture.coordinate(0,0)*radius,sy=a.circleY()+a.gesture.coordinate(0,1)*radius;
        a.touch(c,L,0,151,sx,sy);
        for(int i=1;i<=80;i++) {
            float along=direction*a.gesture.length*i/80f;
            a.touch(c,L,2,151,a.circleX()+a.gesture.coordinate(along,0)*radius,a.circleY()+a.gesture.coordinate(along,1)*radius);
        }
        a.touch(c,L,1,151,sx,sy);
    }

    /**
     * One frame of competent boss play, for the drivers that are not measuring bosses but now have
     * to get past them.
     *
     * A boss has to be beaten for its stage to end, so any long-running driver that only types will
     * sit on stage 5 until its clock runs out — which silently turns "frenzies happen over a long
     * run" and "every mode turns up" into tests of the first four stages. This is the smallest thing
     * that keeps them measuring what they were written to measure: no reaction limit and no miss
     * rate, because it is not pretending to be a player. {@link Bot} is the one with hands.
     *
     * @return true when it did something with the boss this frame
     */
    static boolean bossPlay(GameCore c, Layout L) {
        if (!c.bossFighting()) return false;
        Boss b = c.boss;
        if(b.kind==Boss.RAINBOW_CAT) {
            RainbowCat a=b.cat;
            int bolt=-1;for(int i=0;i<Boss.MAX_BOLTS;i++)if(b.blive[i]){bolt=i;break;}
            if(bolt>=0)c.tapKey(b.bglyph[bolt],L);
            else if(a.phase==RainbowCat.OPEN)c.tapKey(a.promptKey,L);
            else if(a.phase==RainbowCat.CIRCLE)rainbowCircle(c,L,1);
            else if(a.phase==RainbowCat.CHASE) {a.touch(c,L,0,151,a.x,a.y);a.touch(c,L,1,151,a.x,a.y);}
            return true;
        }
        if(b.kind==Boss.ALLIGATOR && b.boltCount()==0 && (!b.open()
                || (b.alligator.comboActive && !b.alligator.longWindow && (b.alligator.windowHit
                    || b.alligator.attack*b.alligator.tempo>=Alligator.WARN)))) {
            Alligator a=b.alligator;
            if(a.retaliation==0 && a.limb>=0 && !a.blocked && a.attack>.15f) {
                a.touch(c,L,0,168,a.tipX-L.w*.12f,a.tipY);
                a.touch(c,L,1,168,a.tipX+L.w*.12f,a.tipY);
            }
            return true;
        }
        if (b.kind == Boss.OCTOPUS && b.octoVulnerableArm >= 0) {
            if (b.held == -3) {
                if (!b.octoDragStarted || !b.octoDragCanDamage)
                    c.dragBoss(L.w * 0.5f, Math.min(b.octoDragY, L.dangerY - L.keyR), L);
                if (b.held == -3) c.dragBoss(L.playLeft, b.octoDragY, L);
                return true;
            }
            if (b.octoCoil < 0.72f) return true;
            int tip = Boss.OCTO_NODES - 1;
            return c.grabBoss(b.octoX[b.octoVulnerableArm][tip],
                    b.octoY[b.octoVulnerableArm][tip]);
        }
        if (b.kind == Boss.MUSHROOM) {
            if (b.held != -2) return b.grabBody(b.body.centreX(), b.body.centreY());
            if (b.mushroomMeterAlpha == 0f) {
                c.dragBoss(b.mushroomLastX + L.w * 0.02f, b.body.centreY(), L);
                return true;
            }
            if (Math.abs(b.mushroomGuideX - b.mushroomGuideTarget) > Boss.MUSHROOM_GUIDE_WINDOW) return true;
            float x = b.mushroomLastX + b.mushroomGuideTarget * L.w * 0.36f;
            c.dragBoss(x, b.body.centreY(), L);
            return true;
        }
        if (b.kind == Boss.SPLITTER && b.vulnerablePiece() >= 0) {
            b.beginPinch(100f);
            return b.pinch(100f * (Boss.DIVIDE_SCALE + 0.01f));
        }
        // Bolts first: the only thing on a boss stage that costs a life.
        for (int g = 0; g < Glyph.COUNT; g++) {
            if (b.boltWants(g)) return c.tapKey(g, L);
        }
        // Carry anything held straight to where it goes. One frame, since this is not a hand.
        if (b.held >= 0) {
            int i = b.held;
            c.dragBoss(L.playRight + 1f, b.ey[i], L);
            if (b.held >= 0) c.releaseBoss();
            return true;
        }

        for (int i = 0; i < Boss.ELEMS; i++) {
            if (b.draggable(i)) return c.grabBoss(b.ex[i], b.ey[i]);
        }
        // Nothing engaged is the boss's precedence condition, so a press only reaches it then.
        boolean engaged = c.target != null && c.enemies.contains(c.target) && c.target.typeable();
        if (engaged) return false;
        for (int g = 0; g < Glyph.COUNT; g++) {
            if (b.wants(g)) return c.tapKey(g, L);
        }
        return false;
    }

    static GameCore.Enemy urgent(GameCore c) {
        GameCore.Enemy best = null;
        for (int i = 0; i < c.enemies.size(); i++) {
            GameCore.Enemy e = c.enemies.get(i);
            if (e.dying) continue;
            if (best == null || e.y > best.y) best = e;
        }
        return best;
    }

    /**
     * Steps through the whole death sequence: the hold, the summary fading up, and the grace
     * after it. A press before this lands is ignored by design, so every test that means to
     * dismiss the game-over screen has to get past it.
     */
    static void advancePastDeath(GameCore c, Layout L) {
        advance(c, L, GameCore.DEATH_TIME + GameCore.OVER_FADE + GameCore.OVER_GRACE + 0.2f);
    }

    /**
     * Presses one word of the current stage costs, averaged over the real generator rather than
     * estimated: word length and stack depth both move with the ramp, and the press budget caps the
     * total, so this is not a formula anybody should be writing out by hand.
     */
    static float pressesPerWord(GameCore c, long seed) {
        java.util.Random rnd = new java.util.Random(seed);
        int lo = c.minWordLen(), hi = c.maxWordLen();
        int n = 20000;
        float total = 0f;
        for (int i = 0; i < n; i++) {
            GameCore.Enemy e = new GameCore.Enemy();
            Words.fill(e, lo + rnd.nextInt(hi - lo + 1), c.stackChance(), rnd);
            total += e.totalPresses();
        }
        return total / n;
    }

    /** How fast the TEAM SQUISH buddy is going, in px/s. */
    static float speedOf(Buddy b) {
        return (float) Math.sqrt(b.vx * b.vx + b.vy * b.vy);
    }

    static GameCore.Enemy add(GameCore c, Layout L, int[] word, float y) {
        int[] need = new int[word.length];
        for (int i = 0; i < need.length; i++) need[i] = 1;
        return add(c, L, word, need, y);
    }

    static GameCore.Enemy add(GameCore c, Layout L, int[] word, int[] need, float y) {
        GameCore.Enemy e = new GameCore.Enemy();
        e.word = word;
        e.need = need;
        e.gone = new boolean[word.length];
        e.goneT = new float[word.length];
        e.goneDx = new float[word.length];
        e.goneDy = new float[word.length];
        e.baseX = (L.playLeft + L.playRight) / 2f;
        e.y = y;
        e.speed = 0f;
        e.sway = 0f;
        c.enemies.add(e);
        return e;
    }

    /**
     * Steps until the interlude opens, sitting through the flawless-wave celebration that
     * now precedes it. Bounded, so a core that never gets there fails rather than hangs.
     */
    static boolean advanceToBonus(GameCore c, Layout L) {
        for (int i = 0; i < 60 * 30 && c.state != GameCore.BONUS; i++) c.update(DT, L);
        return c.state == GameCore.BONUS;
    }

    /** Steps out the far side of the interlude, whatever its current length. */
    static boolean advancePastBonus(GameCore c, Layout L) {
        advanceToBonus(c, L);
        for (int i = 0; i < 60 * 30 && c.state == GameCore.BONUS; i++) c.update(DT, L);
        return c.state != GameCore.BONUS;
    }

    /**
     * Steps to the interlude and then through the spinner, so the caller can press. Presses
     * are refused for the whole of the spin, which silently zeroes any test that taps the
     * moment BONUS begins.
     */
    static boolean advanceToMash(GameCore c, Layout L) {
        if (!advanceToBonus(c, L)) return false;
        for (int i = 0; i < 60 * 10 && c.bonusRolling(); i++) c.update(DT, L);
        return c.bonusMashing();
    }

    /**
     * Presses a start key on the title screen and steps through the fade-out, so the caller
     * lands in play. A bare press only begins the dissolve — play starts when it finishes.
     */
    static boolean startFromTitle(GameCore c, Layout L, int key) {
        c.tapKey(key, L);
        for (int i = 0; i < 60 * 5 && c.state == GameCore.TITLE; i++) c.update(DT, L);
        return c.state == GameCore.PLAY;
    }

    static void advance(GameCore c, Layout L, float seconds) {
        for (float t = 0; t < seconds; t += DT) c.update(DT, L);
    }

    /**
     * True when every character has a bitmap in the harness font. A character it does not know
     * silently vanishes from the PNGs, so text that only renders on the device is text nobody
     * ever checks.
     */
    static boolean printable(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Font.rows(s.charAt(i)) == null) return false;
        }
        return true;
    }

    static void group(String name) {
        System.out.println("\n[" + name + "]");
    }

    static void check(String what, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + what);
        } else {
            fail++;
            System.out.println("  FAIL " + what);
        }
    }
}
