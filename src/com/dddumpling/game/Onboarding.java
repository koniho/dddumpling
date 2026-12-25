package com.dddumpling.game;

/** Contextual guidance and practice; Star Path stays live and Steamer claims its real win. */
final class Onboarding extends Draw {
    static final int CORE=1, STEAMER=2, STARS=4, CART=8, MINE=16, SLIME=32,
            SKIPPED=64, WORD_HINT=128, WRONG_HINT=256, STACK_HINT=512;
    // Power-tutorial bits 23-25 are scheduling flags, not message completion bits.
    static final int DIVIDE_PENDING=1<<23, MENU_USED=1<<24, COLLECTION_OFFERED=1<<25;
    int menuTopic;
    int saved, savedPowers, lesson, step, pointer=-1, speech, hintKind, speechPointer=-1;
    long introduced;
    boolean bossHelp, bossGuide, powerGuide, starGuide, titleGuide, rescueGuide, helpArmed;
    int helpPointer=-1, bossHelpUsed, speechPage;
    GameCore practice, teacher, narrator;
    GameCore.Enemy word, enemyLesson, keyWord;
    boolean ownsTouch, lid, briefing, continueArmed, keyLesson;
    static final float SCENE_REVEAL=.8f, BUBBLE_OPEN=.14f, SLIME_HINT_DELAY=1.5f;
    float age, success, startY, globAge, companionTravel, sceneWait, bubbleAge, speechX, speechY;
    float slimeHintAge, divideStretchHintAge;

    // Preserve the original ten lesson bits; successful actions have independent durable bits.
    private static boolean extraMessage(int message) {
        return message>=TutorialSpeech.POWER_FLURRY && message<=TutorialSpeech.DIVIDE_TAPS;
    }
    private static int extraBit(int message) {
        // Bit 8 is the persisted first-companion introduction pending flag.
        return 1<<(message-TutorialSpeech.POWER_FLURRY+(message>=TutorialSpeech.LANDS?1:0));
    }
    boolean learned(int message) {
        if(extraMessage(message))return !eligible(SKIPPED)
                || (savedPowers&extraBit(message))!=0;
        return !eligible(1<<(message+9));
    }
    void learn(GameCore c,int message) {
        if(teacher!=null) { teacher.onboarding.learn(teacher,message);return; }
        if(learned(message))return;
        c.diagnostic("tutorial-learn "+message);
        if(message==TutorialSpeech.DIVIDE_TAPS)savedPowers&=~DIVIDE_PENDING;
        if(extraMessage(message))savedPowers|=extraBit(message);
        else saved|=1<<(message+9);
        if(message==TutorialSpeech.DANGER)saved|=WORD_HINT;
        if(message==TutorialSpeech.RETRY)saved|=WRONG_HINT;
        if(message==TutorialSpeech.STACK)saved|=STACK_HINT;
        if(message==TutorialSpeech.STARS)saved|=STARS;
        save(c);
        if(message==speech)hintKind=0;
    }
    void bossDamaged(GameCore c) {
        if(c.boss.kind>=0)bossHelpUsed|=1<<c.boss.kind;
        if(c.boss.kind==Boss.SLIME)learn(c,TutorialSpeech.GLOB);
        else for(int message:bossSteps(c.boss.kind))learn(c,message);
    }
    static int powerSpeech(int kind) {
        if(kind==Power.FLURRY)return TutorialSpeech.POWER_FLURRY;
        if(kind==Power.NINJA)return TutorialSpeech.POWER_NINJA;
        if(kind==Power.TEAM)return TutorialSpeech.POWER_TEAM;
        return 0; // Debuffs and the retired MULTI mode are not offered tutorials.
    }
    private void powerHint(GameCore c) {
        if(powerGuide || !c.powerActive() || c.state!=GameCore.PLAY || rescueGuide)return;
        int message=powerSpeech(c.mode);
        if(message==0 || learned(message))return;
        hintKind=0;bossGuide=false;powerGuide=briefing=true;speech=message;age=0;
        Pause.release(c);narrate(c);
    }
    private void pickupHint(GameCore c,Layout L) {
        Power p=c.power;
        if(powerGuide || c.powerActive() || c.state!=GameCore.PLAY || rescueGuide
                || p==null || !p.catchable() || learned(TutorialSpeech.POWER_PICKUP)
                || !p.mystery && powerSpeech(p.effect)==0)return;
        // Pickups spawn offscreen; wait until the whole icon is visible and easy to tap.
        float margin=L.enemyR*2.05f;
        if(p.x<L.playLeft+margin || p.x>L.playRight-margin)return;
        hintKind=0;bossGuide=false;powerGuide=briefing=true;speech=TutorialSpeech.POWER_PICKUP;age=0;
        Pause.release(c);narrate(c);
    }
    private boolean powerGuideEnded(GameCore c) {
        if(learned(speech))return true;
        if(speech==TutorialSpeech.POWER_PICKUP)return c.power==null || !c.power.catchable();
        return !c.powerActive() || speech!=powerSpeech(c.mode);
    }
    private static int[] bossSteps(int kind) {
        if(kind==Boss.RAINBOW_CAT)return new int[]{TutorialSpeech.CAT_RUSH,TutorialSpeech.CAT_TAPS,TutorialSpeech.CAT_PROMPT};
        if(kind==Boss.ALLIGATOR)return new int[]{TutorialSpeech.ALLIGATOR};
        if(kind==Boss.SLIME)return new int[]{TutorialSpeech.CLOSED};
        if(kind==Boss.SPLITTER)return new int[]{TutorialSpeech.PINCH};
        if(kind==Boss.OCTOPUS)return new int[]{TutorialSpeech.DEFEND,TutorialSpeech.TEAR};
        return new int[]{TutorialSpeech.SHAKE};
    }
    boolean offersBossHelp(GameCore c) {
        if(c.state!=GameCore.PLAY || c.timeAttack.versus.active(c) || !c.boss.active() || c.boss.beaten || c.boss.hp<c.boss.hpMax
                || (bossHelpUsed&(1<<c.boss.kind))!=0
                || practice!=null || briefing || hintKind!=0 || bossHelp || bossGuide || powerGuide
                || companionTravel>0 || !eligible(SKIPPED) && c.boss.kind!=Boss.RAINBOW_CAT)return false;
        return true;
    }
    private boolean nextBossHelp(GameCore c) {
        for(int message:bossSteps(c.boss.kind))if((introduced&(1L<<message))==0) {
            speech=message;introduced|=1L<<message;briefing=true;age=0;
            Pause.release(c);narrate(c);return true;
        }
        return false;
    }
    boolean moreBossHelp(GameCore c) {
        if(!bossHelp)return false;
        for(int message:bossSteps(c.boss.kind))if((introduced&(1L<<message))==0)return true;
        return false;
    }
    private void slimeGlobHint(GameCore c,float elapsed) {
        int message=TutorialSpeech.GLOB;
        if(c.state!=GameCore.PLAY || !c.boss.fighting() || c.boss.kind!=Boss.SLIME
                || !c.boss.hasGlob() || learned(message) || (introduced&(1L<<message))!=0) {
            slimeHintAge=0;return;
        }
        if(briefing || practice!=null || powerGuide || rescueGuide)return;
        slimeHintAge+=elapsed;
        if(slimeHintAge<SLIME_HINT_DELAY)return;
        // Teach the drag on the real vulnerable patch, not in the upfront help pages.
        introduced|=1L<<message;speech=message;bossGuide=briefing=true;hintKind=0;age=0;
        Pause.release(c);narrate(c);
    }
    private void divideStretchHint(GameCore c,float elapsed) {
        int message=TutorialSpeech.PINCH, bossBit=1<<Boss.SPLITTER;
        if(c.state!=GameCore.PLAY || c.lives<=0 || !c.boss.fighting() || c.boss.kind!=Boss.SPLITTER
                || c.boss.divideSplits!=0 || !c.boss.nodeActive(0) || c.boss.pieceHits[0]<c.boss.divideHitsNeeded()
                || learned(message) || (bossHelpUsed&bossBit)!=0) {
            divideStretchHintAge=0;return;
        }
        if(briefing || practice!=null || powerGuide || rescueGuide)return;
        divideStretchHintAge+=elapsed;
        if(divideStretchHintAge<5f)return;
        bossHelpUsed|=bossBit;introduced|=1L<<message;
        speech=message;bossGuide=briefing=true;hintKind=0;age=0;
        Pause.release(c);narrate(c);
    }
    void narrate(GameCore c) {
        speechPage=0;speakPage(c);
    }
    private void speakPage(GameCore c) {
        bubbleAge=0;
        c.diagnostic("tutorial-explain");
        narrator=c;
        if(c.sound!=null)c.sound.explain(TutorialSpeech.spokenPage(speech,speechPage,c.preferences.skin,c.mouseStretch));
    }
    boolean moreSpeech(GameCore c) { return speechPage+1<TutorialSpeech.pageCount(speech,c.preferences.skin,c.mouseStretch); }
    void rescue(GameCore c) {
        clear();speech=TutorialSpeech.RESCUE;rescueGuide=briefing=true;age=0;narrate(c);
    }
    static float rescueTriggerY(Layout L) {
        return L.dangerY-Math.max(1f,(L.dangerY-L.playTop)*GameCore.WARN_BAND);
    }
    boolean rescueHint(GameCore c,Layout L) {
        if(rescueGuide)return true;
        if(teacher!=null || practice!=null || briefing || powerGuide || learned(TutorialSpeech.RESCUE)
                || c.state!=GameCore.PLAY || c.paused || c.settingsOpen || c.pushUsed
                || c.pendingBonus || c.boss.active() || Cave.active(c))return false;
        for(GameCore.Enemy e:c.enemies) {
            if(e.destroyed || e.dying || e.linkWaiting || e.slideT>0)continue;
            if(e.attacking || e.y>=rescueTriggerY(L)) {
                Pause.release(c);rescue(c);c.warnLevel=Math.max(.5f,c.warnLevel);return true;
            }
        }
        return false;
    }
    void rescued(GameCore c) {
        learn(c,TutorialSpeech.RESCUE);
        if(rescueGuide)clear();
    }
    void introduceCompanion(GameCore c) {
        clear();speech=TutorialSpeech.COMPANION;briefing=true;age=0;narrate(c);
    }
    boolean promptHit(GameCore c,Layout L,float x,float y) {
        return offersBossHelp(c) && (TutorialSpeech.helpHit(L,x,y) || RunCompanion.hit(c,L,x,y));
    }
    boolean wantsTouch(GameCore c,Layout L,int action,float x,float y) {
        return sceneWait>0 || practice!=null || briefing || ownsTouch || action==0 && (promptHit(c,L,x,y)
                || (hintKind!=0 || bossGuide || powerGuide || starGuide || titleGuide || rescueGuide) && skipHit(c,L,x,y));
    }
    boolean speaking(GameCore c) {
        if(sceneWait>0 || practice!=null && lesson==STEAMER && practice.bonusRolling())return false;
        if(titleGuide && speech==TutorialSpeech.LANDS && !LandPicker.visible(c))return false;
        return briefing || titleGuide || (practice!=null || hintKind!=0 || bossGuide || powerGuide) && success<=0 && !learned(speech)
                || rescueGuide;
    }
    boolean movingCompanion(GameCore c) { return companionTravel>0 || speaking(c); }
    boolean companionAway(GameCore c) {
        return teacher==null?movingCompanion(c):teacher.onboarding.movingCompanion(teacher);
    }
    private int feedback;
    int takeFeedback(GameCore c) {
        int result=feedback;feedback=0;
        if(practice!=null) {
            GameCore q=practice;
            result=Math.max(result,Math.max(q.cart.scene.takeFeedback(),q.mining.scene.takeFeedback()));
            result=Math.max(result,q.bossDeathHaptic);q.bossDeathHaptic=0;
        }
        return c.paused || c.settingsOpen || c.cloudUi.open?0:result;
    }
    int companionSpeech;
    private void moveCompanion(GameCore c,float dt) {
        float target=speaking(c)?1:0;
        if(target>0)companionSpeech=speech;
        float remaining=(1-companionTravel)*.45f;
        companionTravel+=Math.max(-dt/.45f,Math.min(dt/.45f,target-companionTravel));
        if(target==0 || companionTravel<1)bubbleAge=0;
        else bubbleAge=Math.min(BUBBLE_OPEN,bubbleAge+Math.max(0,dt-remaining));
    }
    float bubbleProgress() { return companionTravel<1?0:Math.min(1,bubbleAge/BUBBLE_OPEN); }

    boolean eligible(int bit) { return (saved & (bit|SKIPPED))==0; }
    void save(GameCore c) {
        if(c.store!=null) { c.store.saveTutorials(saved);c.store.savePowerTutorials(savedPowers); }
    }
    void reset(GameCore c) {
        clear();menuTopic=0;saved=savedPowers=bossHelpUsed=0;companionTravel=0;
        save(c);
    }
    void clear() {
        if(narrator!=null && narrator.sound!=null)narrator.sound.hush();
        narrator=null;
        cancelTouch();practice=null;word=enemyLesson=keyWord=null;lesson=step=speech=speechPage=hintKind=0;introduced=0;
        keyLesson=false;success=sceneWait=bubbleAge=slimeHintAge=divideStretchHintAge=0;briefing=bossHelp=bossGuide=powerGuide=starGuide=titleGuide=rescueGuide=false;
    }
    void cancelTouch() {
        feedback=0;pointer=-1;ownsTouch=lid=false;
        speechPointer=-1;continueArmed=false;
        helpPointer=-1;helpArmed=false;
        if(practice!=null)Pause.release(practice);
    }
    void skip(GameCore c) {
        c.diagnostic("tutorial-skip");
        if(c.sound!=null)c.sound.hush();
        if(speech==TutorialSpeech.COMPANION)savedPowers&=~Starter.INTRO_PENDING;
        if(bossHelp || bossGuide || lesson==SLIME) {
            int kind=lesson==SLIME?Boss.SLIME:c.boss.kind;
            if(kind>=0) {
                bossHelpUsed|=1<<kind;
                for(int message:bossSteps(kind))learn(c,message);
                if(kind==Boss.SLIME) {
                    saved|=SLIME;learn(c,TutorialSpeech.CHAIN);learn(c,TutorialSpeech.GLOB);
                }
            }
        } else {
            for(int message:skipMessages())learn(c,message);
            saved|=lesson;
        }
        clear();save(c);
    }
    /** A set covers one encounter or title task, never unrelated guidance. */
    private int[] skipMessages() {
        if(lesson==STEAMER || speech==TutorialSpeech.WAIT || speech==TutorialSpeech.ALTERNATE || speech==TutorialSpeech.LIFT)
            return new int[]{TutorialSpeech.WAIT,TutorialSpeech.ALTERNATE,TutorialSpeech.LIFT};
        if(starGuide || lesson==STARS)return new int[]{TutorialSpeech.STARS};
        if(lesson==MINE)return new int[]{TutorialSpeech.DIG,TutorialSpeech.CART};
        if(lesson==CART)return new int[]{TutorialSpeech.LEAN};
        if(lesson==CORE || speech==TutorialSpeech.MATCH || speech==TutorialSpeech.WORD
                || speech==TutorialSpeech.DANGER || speech==TutorialSpeech.RETRY)
            return new int[]{TutorialSpeech.MATCH,TutorialSpeech.WORD,TutorialSpeech.DANGER,TutorialSpeech.RETRY};
        if(speech==TutorialSpeech.DISPLAY_CASE || speech==TutorialSpeech.STORIES)
            return new int[]{TutorialSpeech.DISPLAY_CASE,TutorialSpeech.STORIES};
        if(speech==TutorialSpeech.SCORES || speech==TutorialSpeech.SCORE_DETAILS)
            return new int[]{TutorialSpeech.SCORES,TutorialSpeech.SCORE_DETAILS};
        if(speech==TutorialSpeech.MODES)return new int[]{TutorialSpeech.MODES};
        return speech==0?new int[0]:new int[]{speech};
    }
    void begin(GameCore c,int which,Layout L) {
        Pause.release(c);clear();lesson=which;age=globAge=0;
        if(which==STARS) {
            // Let the real course fade in and its flyer arrive before explaining it.
            starGuide=true;speech=TutorialSpeech.STARS;sceneWait=SCENE_REVEAL;return;
        }
        GameCore q=practice=new GameCore(null,114L+which);
        q.preferences.skin=c.preferences.skin;q.cloudUi.reduceMotion=c.cloudUi.reduceMotion;
        q.startGame();q.runFullRoster=c.runFullRoster;q.runWho=c.runWho;
        q.stageBanner=0;q.spawnTimer=9999f;q.companion.begin(q.runWho);
        if(which==CORE) makeWord(L,new int[]{0});
        else if(which==SLIME) {
            q.kidsRun=c.kidsRun;
            q.stage=5;q.boss.begin(Boss.SLIME,5,q.rnd,q.playRosterFull(),q.kidsRun);
            q.boss.intro=0;q.boss.slimeCoverLearned=true;
        } else if(which==CART || which==MINE) {
            q.stage=21;q.state=GameCore.BONUS;q.bonusTimer=1;
            if(which==MINE)q.mining.begin(q);else q.cart.begin(q);
        } else {
            q.kidsRun=c.kidsRun;
            q.earnedMash=GameCore.MASH_PERFECT;
            Interlude.enterBonus(q,L);
        }
        q.update(0,L);
        if(which==STEAMER)inheritScenery(c,q);
        if(which==STEAMER && c.bonusMashing())q.bonusTimer=q.bonusRollEnd;
        // Recreate only the next unlearned action, never make a player repeat an earlier one.
        if(which==STEAMER && learned(TutorialSpeech.ALTERNATE)) {
            q.bonusTimer=q.bonusRollEnd;q.steamer.hits=q.steamer.goal();q.steamer.swipeReady=true;
        }
        if(which==MINE && learned(TutorialSpeech.DIG)) {
            q.mining.ready=0;q.mining.loads=CaveMining.LOADS;q.mining.phase=CaveMining.FULL;
        }
        if(which==SLIME && learned(TutorialSpeech.CLOSED)) {
            q.boss.age=q.boss.phase=1.35f;
            if(learned(TutorialSpeech.CHAIN))
                for(int i=0;i<q.boss.splitHits();i++)q.tapKey(q.boss.chainLetter(),L);
        }
        q.onboarding.teacher=c;
        // Attach after setup so practice does not replay run-start or stage-clear sounds.
        if(which==STEAMER)q.sound=c.sound;
        if(which==STEAMER) { sceneWait=SCENE_REVEAL;return; }
        introduce(c);
    }
    private static void inheritScenery(GameCore c,GameCore q) {
        // Practice replaces the rendered run, so its reveal must not replay the title-to-land fade.
        q.stage=c.stage;q.landChoice=c.landChoice;q.landBlend=c.landBlend;
        q.landFrom=c.landFrom;q.landFromBg=c.landFromBg;q.landFromTint=c.landFromTint;
        q.skyClock=c.skyClock;q.clock=c.clock;
        System.arraycopy(c.landCloudFrom,0,q.landCloudFrom,0,c.landCloudFrom.length);
        for(int layer=0;layer<GameCore.CLOUD_LAYERS;layer++) {
            System.arraycopy(c.cloudX[layer],0,q.cloudX[layer],0,GameCore.CLOUDS_PER_LAYER);
            System.arraycopy(c.cloudY[layer],0,q.cloudY[layer],0,GameCore.CLOUDS_PER_LAYER);
            System.arraycopy(c.cloudW[layer],0,q.cloudW[layer],0,GameCore.CLOUDS_PER_LAYER);
            System.arraycopy(c.cloudSeed[layer],0,q.cloudSeed[layer],0,GameCore.CLOUDS_PER_LAYER);
        }
    }
    static int discoveredLand(GameCore c) {
        for(int land=1;land<Lands.COUNT;land++)
            if(LandPicker.unlocked(c,land) && (c.landSeen&(1<<land))!=0)return land;
        return -1;
    }
    boolean collectionPending(GameCore c) {
        return c.collectTotal>=2 && c.collected!=0 && !learned(TutorialSpeech.STORIES);
    }
    void newMenuVisit(GameCore c) {
        menuTopic=0;savedPowers&=~MENU_USED;save(c);
    }
    boolean claimMenuTopic(GameCore c,int message) {
        int topic=message==TutorialSpeech.STORIES?TutorialSpeech.DISPLAY_CASE:
                message==TutorialSpeech.SCORE_DETAILS?TutorialSpeech.SCORES:message;
        if(menuTopic==topic)return true;
        if((savedPowers&MENU_USED)!=0)return false;
        menuTopic=topic;savedPowers|=MENU_USED;
        if(topic==TutorialSpeech.DISPLAY_CASE)savedPowers|=COLLECTION_OFFERED;
        save(c);return true;
    }
    private boolean titleUpdate(GameCore c,float elapsed,Layout L) {
        if(c.settingsOpen || c.paused || c.townOpen || c.releaseNotes.open || c.updatePrompt.open)return false;
        if(c.highScoreScreen.open) {
            if(TitleTour.active(c))age+=elapsed;
            moveCompanion(c,elapsed);
            return false;
        }
        if(TitleTour.active(c) && speech==TutorialSpeech.SCORE_DETAILS)clear();
        if(c.starting() || Starter.hideCase(c)) {
            if(titleGuide)clear();
            moveCompanion(c,elapsed);
            return false;
        }
        if(c.storyOpen()) {
            if(titleGuide && learned(speech))clear();
            companionTravel=0;return false;
        }
        // Let the return animation land the first prize before introducing its home.
        if(c.returnFade>0 || c.homeT>0 || c.time<SCENE_REVEAL)return false;
        if(c.caseOpen && c.caseFade<1)return false;
        if(titleGuide && learned(speech) && (speech!=TutorialSpeech.DISPLAY_CASE || c.caseOpen))clear();
        if(!titleGuide) {
            int message=0;
            boolean collection=collectionPending(c);
            if(menuTopic==TutorialSpeech.DISPLAY_CASE && collection)
                message=c.caseOpen?TutorialSpeech.STORIES:TutorialSpeech.DISPLAY_CASE;
            else if(menuTopic==TutorialSpeech.SCORES && !learned(TutorialSpeech.SCORE_DETAILS) && c.modes.adventure())
                message=TutorialSpeech.SCORES;
            else if((savedPowers&MENU_USED)==0) {
                if(collection && (savedPowers&COLLECTION_OFFERED)==0)
                    message=c.caseOpen?TutorialSpeech.STORIES:TutorialSpeech.DISPLAY_CASE;
                else if(TitleTour.ready(c))
                    message=learned(TutorialSpeech.SCORE_DETAILS)?TutorialSpeech.MODES:TutorialSpeech.SCORES;
                else if(LandPicker.visible(c) && c.landDiscovery<0 && LandDiscovery.next(c)<0
                        && discoveredLand(c)>=0 && !learned(TutorialSpeech.LANDS))message=TutorialSpeech.LANDS;
                else if(collection)message=c.caseOpen?TutorialSpeech.STORIES:TutorialSpeech.DISPLAY_CASE;
            }
            if(message==0 || !claimMenuTopic(c,message)) {moveCompanion(c,elapsed);return false;}
            if(message==TutorialSpeech.SCORES || message==TutorialSpeech.MODES) {
                TitleTour.begin(c,message);moveCompanion(c,elapsed);return false;
            }
            if(message==TutorialSpeech.STORIES && !Collect.has(c.collected,c.caseIndex)) {
                for(int who=0;who<Collect.COUNT;who++)if(Collect.has(c.collected,who)) { CaseUi.to(c,who);break; }
            }
            titleGuide=true;speech=message;briefing=!learned(message);age=0;
            if(briefing) { Pause.release(c);narrate(c); }
        }
        age+=elapsed;moveCompanion(c,elapsed);
        return briefing;
    }
    private void makeWord(Layout L,int[] letters) {
        GameCore q=practice;
        word=new GameCore.Enemy();word.word=letters;word.need=new int[letters.length];
        java.util.Arrays.fill(word.need,1);
        word.gone=new boolean[letters.length];word.goneT=new float[letters.length];
        word.goneDx=new float[letters.length];word.goneDy=new float[letters.length];
        word.baseX=L.w*.5f;word.y=L.playTop+(L.dangerY-L.playTop)*.45f;
        q.enemies.add(word);
    }
    void divideDamaged(GameCore c) {
        if(c.boss.kind!=Boss.SPLITTER || !c.boss.fighting() || learned(TutorialSpeech.DIVIDE_TAPS))return;
        savedPowers|=DIVIDE_PENDING;save(c);
    }
    private void divideHint(GameCore c) {
        if((savedPowers&DIVIDE_PENDING)==0 || learned(TutorialSpeech.DIVIDE_TAPS)
                || c.state!=GameCore.PLAY || c.lives<=0 || c.boss.kind!=Boss.SPLITTER || !c.boss.fighting()
                || briefing || practice!=null || rescueGuide)return;
        clear();speech=TutorialSpeech.DIVIDE_TAPS;briefing=true;Pause.release(c);narrate(c);
    }
    boolean update(GameCore c,float dt,float elapsed,Layout L) {
        if(c.state==GameCore.TITLE && teacher==null)return titleUpdate(c,elapsed,L);
        if(c.state!=GameCore.PLAY && c.state!=GameCore.BONUS) { clear();companionTravel=0;return false; }
        if(c.settingsOpen || c.paused || c.townOpen)return false;
        if(teacher!=null)return false;
        if(practice!=null && lesson==STEAMER && practice.bonusPrizeWon() && winSteamer(c))return true;
        if(starGuide && (c.state!=GameCore.BONUS || !c.starBonus || learned(TutorialSpeech.STARS)
                || c.stars.won || c.stars.exiting() || c.stars.reporting())) {
            boolean touch=ownsTouch;clear();ownsTouch=touch;
        }
        if(enemyLesson!=null && (c.state!=GameCore.PLAY || c.dying() || c.boss.active() || c.powerActive()
                || !enemyLesson.typeable() || !c.enemies.contains(enemyLesson)))clear();
        if(hintKind==STACK_HINT && (c.ninja() || c.team())) {
            // These powers bypass repeated taps; defer, rather than learn, an existing hint.
            boolean touch=ownsTouch;clear();ownsTouch=touch;
        }
        if(powerGuide && powerGuideEnded(c)) {
            powerGuide=false;
            if(briefing) { briefing=false;if(c.sound!=null)c.sound.hush();narrator=null; }
        }
        if(keyWord!=null && (c.powerActive() || c.boss.active() || c.state!=GameCore.PLAY)) {
            keyWord=null;if(hintKind==WORD_HINT)hintKind=0;
        }
        if(!briefing && !rescueGuide && practice==null) { powerHint(c);if(!briefing)pickupHint(c,L); }
        rescueHint(c,L);
        if(bossGuide && (!c.boss.fighting() || learned(speech)
                || speech==TutorialSpeech.GLOB && !c.boss.hasGlob()))bossGuide=false;
        slimeGlobHint(c,elapsed);
        divideHint(c);
        divideStretchHint(c,elapsed);
        moveCompanion(c,elapsed);
        if(briefing || rescueGuide) {
            if(practice!=null) {
                practice.steamer.fadeSelection(elapsed);
                practice.companion.steamer.update(practice,elapsed);
            }
            age+=elapsed;return true;
        }
        if(practice==null) {
            int next=0;
            if(c.state==GameCore.BONUS && !c.bossReward) {
                if(c.cart.active)next=CART;
                else if(c.mining.active)next=MINE;
                else if(c.starBonus) {
                    if(!starGuide && (c.stars.ready() || c.stars.flying()))next=STARS;
                }
                else if(!c.band.active && (c.bonusRolling() || c.bonusMashing()))next=STEAMER;
                if(!eligible(next))next=0;
            }
            if(next!=0 && !learned(mechanic(c,next)))begin(c,next,L);
        }
        if(starGuide && sceneWait>0) {
            float reveal=Math.min(sceneWait,elapsed);
            c.time+=reveal;c.clock+=reveal;sceneWait=Math.max(0,sceneWait-reveal);
            if(sceneWait==0) { briefing=true;narrate(c); }
            return true;
        }
        if(practice==null) { age+=elapsed;EnemyTutorial.introduce(c,L);if(!briefing)hints(c,L);return briefing || waitingForKey(); }
        GameCore q=practice;age+=elapsed;
        if(sceneWait>0) {
            // Only the presentation fades in. Selection, countdowns and rewards stay frozen.
            q.time+=elapsed;q.clock+=elapsed;q.companion.update(q,elapsed);
            sceneWait=Math.max(0,sceneWait-elapsed);
            if(sceneWait==0)introduce(c);
            return true;
        }
        if(briefing)return true;
        if(success>0) {
            success-=elapsed;q.clock+=dt;
            if(success<=0) {
                saved|=lesson;save(c);
                boolean touch=ownsTouch;clear();ownsTouch=touch;
            }
            return true;
        }
        // Remove deadlines only inside practice. All inputs and outcomes use ordinary rules.
        q.spawnTimer=9999f;
        if(lesson==CORE)word.speed=word.y<L.dangerY-L.enemyR*2?L.enemyR*1.2f:0;
        if(lesson==STEAMER && !q.bonusRolling() && !q.bonusPrizeWon())q.bonusTimer=q.bonusRollEnd;
        if(lesson==MINE)q.mining.left=CaveMining.TIME;
        if(lesson==CART) { q.cart.elapsed=0;q.cart.danger=0; }
        if(lesson==SLIME) {
            q.boss.promptT=q.boss.promptDelay();
            if(q.boss.hasGlob())globAge+=dt;
            // Keep the birth animation and the existing repeating full-drag gesture alive.
            float shown=globAge<.35f?globAge:.35f+(globAge-.35f)%1.8f;
            for(int i=0;i<Boss.ELEMS;i++)if(q.boss.etype[i]==Boss.E_GLOB)q.boss.elife[i]=Boss.GLOB_TIME-shown;
        }
        boolean picking=lesson==STEAMER && q.bonusRolling();
        q.update(dt,elapsed,L);
        if(picking && !q.bonusRolling())learn(c,TutorialSpeech.WAIT);
        if(lesson==SLIME && q.boss.open() && (introduced&(1<<TutorialSpeech.CLOSED))!=0)
            learn(c,TutorialSpeech.CLOSED);
        if(lesson==CORE && !q.enemies.contains(word)) {
            if(step==0) { step=1;makeWord(L,new int[]{1,4,0}); }
            else complete();
        } else if(lesson==STEAMER && q.bonusPrizeWon()) {
            if(winSteamer(c))return true;
            complete();
        }
        else if(lesson==MINE && q.mining.carts>0)complete();
        else if(lesson==CART && q.cart.progress>0)complete();
        else if(lesson==SLIME && q.boss.hp<q.boss.hpMax)complete();
        if(success==0)introduce(c);
        return true;
    }
    private boolean winSteamer(GameCore c) {
        if(c.bonusPrizeWon() || !(c.bonusRolling() || c.bonusMashing()))return false;
        // Reuse the real payout once, then show its celebration instead of another attempt.
        c.bonusTimer=c.bonusRollEnd;
        c.steamer.hits=c.steamer.goal();c.steamer.swipeReady=true;
        c.steamer.lidDrag=practice.steamer.freedLidLift;
        c.swipeBonus();
        saved|=STEAMER;save(c);
        boolean touch=ownsTouch;clear();ownsTouch=touch;
        return true;
    }
    private int mechanic() {
        if(lesson==CORE)return step==0?TutorialSpeech.MATCH:TutorialSpeech.WORD;
        return mechanic(practice,lesson);
    }
    private static int mechanic(GameCore q,int lesson) {
        if(lesson==STEAMER)return q.bonusRolling()?TutorialSpeech.WAIT:
                q.bonusSwipeReady()?TutorialSpeech.LIFT:TutorialSpeech.ALTERNATE;
        if(lesson==STARS)return TutorialSpeech.STARS;
        if(lesson==CART)return TutorialSpeech.LEAN;
        if(lesson==MINE)return q.mining.swipeReady()?TutorialSpeech.CART:TutorialSpeech.DIG;
        if(q.boss.hasGlob())return TutorialSpeech.GLOB;
        return q.boss.open()?TutorialSpeech.CHAIN:TutorialSpeech.CLOSED;
    }
    private void introduce(GameCore c) {
        speech=mechanic();
        // The spinner explains itself; pause only for the two actions the player performs.
        if(lesson==STEAMER && speech==TutorialSpeech.WAIT)return;
        long bit=1L<<speech;
        if((introduced&bit)!=0 || learned(speech))return;
        introduced|=bit;briefing=true;age=0;
        Pause.release(c);narrate(c);
    }
    private void acknowledge(GameCore c) {
        c.diagnostic("tutorial-acknowledge");
        if(c.sound!=null)c.sound.hush();
        narrator=null;
        if(moreSpeech(c)) { speechPage++;speakPage(c);return; }
        if(speech==TutorialSpeech.COMPANION) {
            savedPowers&=~Starter.INTRO_PENDING;
            learn(c,TutorialSpeech.COMPANION);
        }
        if(enemyLesson!=null) { learn(c,speech);clear();return; }
        if(speech==TutorialSpeech.DIVIDE_TAPS) {learn(c,speech);clear();return;}
        if(speech==TutorialSpeech.RETRY)learn(c,TutorialSpeech.RETRY);
        if(bossHelp && nextBossHelp(c))return;
        if(bossHelp)bossGuide=true;
        briefing=false;
        bossHelp=false;
        // Acknowledgement resumes play; only a successful action retires the guidance.
    }
    private void complete() { success=1f;boolean touch=ownsTouch;cancelTouch();ownsTouch=touch; }
    boolean waitingForKey() { return keyWord!=null && keyWord.typeable() && !learned(TutorialSpeech.MATCH); }
    int guidedKey() { return keyWord!=null && keyWord.typeable()?keyWord.word[keyWord.pos]:-1; }
    void sequenceReset(GameCore c,GameCore.Enemy reset) {
        if(teacher!=null || practice!=null || c.powerActive() || !eligible(WRONG_HINT) || learned(TutorialSpeech.RETRY))return;
        keyWord=reset;hintKind=WRONG_HINT;speech=TutorialSpeech.RETRY;briefing=true;age=0;
        Pause.release(c);narrate(c);
    }
    private void hints(GameCore c,Layout L) {
        if(keyWord!=null && (!keyWord.typeable() || !c.enemies.contains(keyWord))) {
            keyWord=null;if(hintKind==WORD_HINT)hintKind=0;
        }
        if(hintKind!=0 || powerGuide || c.powerActive() || rescueGuide || c.state!=GameCore.PLAY || c.stage>4
                || c.boss.active() || !eligible(SKIPPED))return;
        int bit=0;
        for(GameCore.Enemy e:c.enemies) {
            if(!e.typeable() || e.slideT>0 || e.linkWaiting)continue;
            if(eligible(STACK_HINT) && e.stacked(e.pos)) { bit=STACK_HINT;speech=TutorialSpeech.STACK;break; }
            if(e.y>L.playTop+L.enemyR*2 && (eligible(WORD_HINT) || keyLesson) && !learned(TutorialSpeech.WORD)) {
                keyLesson=true;keyWord=e;hintKind=WORD_HINT;
                speech=learned(TutorialSpeech.MATCH)?TutorialSpeech.WORD:TutorialSpeech.MATCH;
                age=0;Pause.release(c);narrate(c);return;
            }
        }
        if(bit!=0) { hintKind=bit;briefing=true;age=0;Pause.release(c);narrate(c); }
    }
    static float skipY(Layout L) { return L.topSafe+L.unit*2.7f; }
    static boolean skipHit(Layout L,float x,float y) {
        return x>=L.w*.70f && x<=L.w*.98f && Math.abs(y-skipY(L))<L.unit*1.2f;
    }
    private boolean skipHit(GameCore c,Layout L,float x,float y) {
        return TitleTour.active(c)?x>=L.w*.70f && x<=L.w*.98f
                && Math.abs(y-TitleTour.skipY(L))<L.unit*1.2f:skipHit(L,x,y);
    }
    // Both native hosts pass stable pointer IDs, including historical move samples.
    boolean touch(GameCore c,Layout L,int action,int id,float x,float y) {
        if(c.paused || c.settingsOpen)return false;
        if(action==0 && promptHit(c,L,x,y)) {
            ownsTouch=helpArmed=true;helpPointer=id;return true;
        }
        if(helpPointer>=0) {
            if(action==3) { cancelTouch();return true; }
            if(action==2 && id==helpPointer && !promptHit(c,L,x,y))helpArmed=false;
            if(action==5 || action==6)helpArmed=false;
            if(action==1) {
                boolean open=helpArmed && id==helpPointer && promptHit(c,L,x,y);
                cancelTouch();
                if(open) { bossHelpUsed|=1<<c.boss.kind;bossHelp=true;introduced=0;nextBossHelp(c); }
            }
            return true;
        }
        boolean visible=practice!=null || briefing || hintKind!=0 || bossGuide || powerGuide || starGuide || titleGuide || rescueGuide;
        if(action==0 && visible && skipHit(c,L,x,y)) { skip(c);ownsTouch=true;return true; }
        if(sceneWait>0) {
            if(action==0)ownsTouch=true;
            if(action==1 || action==3)ownsTouch=false;
            return true;
        }
        if(briefing) {
            ownsTouch=true;
            if(bubbleProgress()<1) {
                speechPointer=-1;continueArmed=false;
                if(action==1 || action==3)ownsTouch=false;
                return true;
            }
            if(action==0) { speechPointer=id;speechX=x;speechY=y;continueArmed=continueHit(L,x,y); }
            else if(action==2 && id==speechPointer && !continueTap(L,x,y))continueArmed=false;
            else if(action==3 || action==5 || action==6) { speechPointer=-1;continueArmed=false; }
            else if(action==1) {
                boolean advance=id==speechPointer && continueArmed && continueTap(L,x,y);
                cancelTouch();
                if(advance)acknowledge(c);
            }
            return true;
        }
        if(practice==null) {
            if(!ownsTouch)return false;
            if(action==1 || action==3)ownsTouch=false;
            return true;
        }
        ownsTouch=true;
        if(action==3) { cancelTouch();return true; }
        GameCore q=practice;
        if(success>0) { if(action==1)ownsTouch=false;return true; }
        if(action==0 || action==5) {
            if(lesson==CART && q.cart.input.down(q,L,id,x,y))feedback=1;
            if(lesson==MINE && q.mining.input.down(q,L,id,x,y))feedback=1;
            if(pointer<0 && lesson==STEAMER && q.bonusSwipeReady() && Screens.inSteamerLid(q,L,x,y)) {
                pointer=id;lid=true;startY=y;
            } else if(pointer<0 && lesson==SLIME && y<L.deckTop && q.grabBoss(x,y)) {pointer=id;feedback=1;}
            else {
                int g=q.keyAt(x,y,L);
                if(g>=0) {
                    if(q.state==GameCore.BONUS)q.tapBonus(g);
                    else q.tapKey(g,L);
                    feedback=1;
                }
            }
        } else if(action==2) {
            q.cart.input.move(q,L,id,x,y);q.mining.input.move(q,L,id,x,y);
            if(id==pointer) {
                if(lid) {
                    q.dragBonusLid(startY-y);
                    if(Screens.steamerLidY(q,L)<=Screens.steamerReleaseY(q,L))swipeSteamer(c,q);
                } else if(q.dragBoss(x,y,L))feedback=1;
            }
        } else if(action==1 || action==6) {
            q.cart.input.up(id);q.mining.input.up(id);
            if(id==pointer) { pointer=-1;lid=false;q.dragBonusLid(0);q.releaseBoss(); }
            if(action==1)ownsTouch=false;
        }
        return true;
    }
    private void swipeSteamer(GameCore c,GameCore q) {
        GameCore.Sound sound=q.sound;
        // A live lesson hands its win to the waiting run, which plays the celebration once.
        if(c.bonusRolling() || c.bonusMashing())q.sound=null;
        boolean won=q.bonusPrizeWon();
        try { q.swipeBonus(); }
        finally { q.sound=sound; }
        if(!won && q.bonusPrizeWon())feedback=1;
    }
    private static boolean continueHit(Layout L,float x,float y) {
        return x>=L.playLeft && x<=L.playRight && y>=L.playTop && y<L.deckTop
                || TutorialSpeech.buttonHit(L,x,y);
    }
    private boolean continueTap(Layout L,float x,float y) {
        float dx=x-speechX,dy=y-speechY;
        return continueHit(L,x,y) && dx*dx+dy*dy<=L.unit*L.unit*.64f;
    }
    int demoKey(GameCore c) {
        if(practice==null) {
            if(c.boss.fighting())return c.boss.kind==Boss.SLIME?c.boss.chainLetter():Math.max(0,c.boss.octoTarget);
            for(GameCore.Enemy e:c.enemies)if(e.typeable()
                    && (hintKind!=STACK_HINT || e.stacked(e.pos)))return e.word[e.pos];
            return 0;
        }
        if(lesson==CORE)return word.word[Math.min(word.pos,word.word.length-1)];
        if(lesson==STEAMER)return practice.steamer.wanted();
        if(lesson==MINE)return practice.mining.sequence[practice.mining.pos];
        if(lesson==SLIME)return practice.boss.chainLetter();
        return 0;
    }
    static void draw(Painter p,GameCore c,Layout L) {
        Onboarding o=c.onboarding;
        if(o.teacher!=null || TitleTour.active(c))return;
        if(c.settingsOpen && o.practice==null)return;
        if(o.practice!=null) {
            Renderer.draw(p,o.practice,L);
            p.text("PRACTICE",L.w*.05f,skipY(L)+L.unit*.3f,type(L.unit*.65f),INK,Painter.LEFT,true);
        }
        if(c.settingsOpen || o.starGuide && o.sceneWait>0
                || o.titleGuide && o.speech==TutorialSpeech.LANDS && !LandPicker.visible(c))return;
        if(o.offersBossHelp(c))TutorialSpeech.help(p,c,L);
        if(o.rescueGuide)TutorialSpeech.rescueGesture(p,c,L);
        if(o.enemyLesson!=null)EnemyTutorial.draw(p,c,L);
        else if(o.briefing)TutorialSpeech.large(p,c,L,o.speech,true);
        else if(o.practice!=null) {
            if(o.speaking(c))TutorialSpeech.reminder(p,c,L,o.speech);
            int key=-1;GameCore q=o.practice;
            if(o.lesson==CORE && o.word.pos<o.word.word.length)key=o.word.word[o.word.pos];
            if(o.lesson==STEAMER && q.bonusMashing() && !q.bonusSwipeReady())key=q.steamer.wanted();
            if(o.lesson==MINE && q.mining.digging())key=q.mining.sequence[q.mining.pos];
            if(o.lesson==SLIME && q.boss.open() && q.boss.slimePromptCover()<.3f && !q.boss.hasGlob())key=q.boss.chainLetter();
            if(key>=0 && o.success<=0)Renderer.touchHint(p,q.keyX(L,key),q.keyY(L,key),L.keyR*.65f,1f,.85f,o.age);
            if(o.success<=0)o.gesture(p,L);
        } else if(o.rescueGuide)TutorialSpeech.large(p,c,L,TutorialSpeech.RESCUE,false);
        else if(o.hintKind!=0 || o.bossGuide || o.powerGuide || o.starGuide || o.titleGuide)TutorialSpeech.reminder(p,c,L,o.speech);
        if(o.titleGuide && !o.briefing) {
            boolean lands=o.speech==TutorialSpeech.LANDS;
            float direction=LandPicker.order(c.landChoice)>LandPicker.order(LandPicker.first(c))?1f:-1f;
            float x=lands?L.w*.5f+direction*LandPicker.spacing(c,L)*(.9f*TutorialSpeech.swipeProgress(o.age)-.45f)
                    :c.caseOpen?L.w*.5f:Showcase.iconCx(L,c.clock);
            float y=lands?LandPicker.cardY(L):c.caseOpen?Showcase.focusCy(L):Showcase.iconCy(c, L,c.clock);
            Renderer.touchHint(p,x,y,L.keyR*.8f,1f,.85f,o.age);
        }
        if(!o.briefing && o.powerGuide && o.speech==TutorialSpeech.POWER_PICKUP && c.power!=null) {
            float y=c.power.y+(float)Math.sin(c.power.t*3.2f)*L.enemyR*.22f;
            Renderer.touchHint(p,c.power.x,y,L.keyR*.65f,1f,.85f,o.age);
        }
        if(o.briefing && o.speech==TutorialSpeech.DIVIDE_TAPS) {
            int key=Roster.at(c.playRosterFull(),(int)(o.age*4)%Roster.count(c.playRosterFull()));
            Renderer.touchHint(p,c.keyX(L,key),c.keyY(L,key),L.keyR*.65f,1f,.85f,o.age);
        }
        if(!o.briefing && o.practice==null && o.guidedKey()>=0) {
            int key=o.guidedKey();
            Renderer.touchHint(p,c.keyX(L,key),c.keyY(L,key),L.keyR*.65f,1f,.85f,o.age);
        }
        if(o.movingCompanion(c))TutorialSpeech.companion(p,c,L);
        if(o.practice!=null || o.briefing || o.hintKind!=0 || o.bossGuide || o.powerGuide || o.starGuide || o.titleGuide || o.rescueGuide) {
            skipButton(p,L,skipY(L));
        }
    }
    static void skipButton(Painter p,Layout L,float y) {
        float[] shape=pill(L.w*.84f,y,L.w*.135f,L.unit*.95f,12);
        p.strokePoly(shape,0xFF201729,L.unit*.24f);
        p.fillPoly(shape,0xFF493953);
        p.strokePoly(shape,GOLD,L.unit*.10f);
        p.text("SKIP",L.w*.84f,y+L.unit*.3f,type(L.unit*.62f),INK,Painter.CENTER,true);
    }
    private void gesture(Painter p,Layout L) {
        GameCore q=practice;
        float t=TutorialSpeech.swipeProgress(age),x,y,angle=1f;
        if(lesson==STEAMER && q.bonusSwipeReady() && !lid) {
            x=L.w*.5f;y=Screens.steamerLidY(q,L)-L.unit*2.5f*t;
        } else if(lesson==MINE && q.mining.swipeReady() && q.mining.input.pointer<0) {
            x=q.mining.cartX*L.w+L.w*.24f*t;y=CaveMiningScreen.cartY(L);angle=2.4f;
        } else if(lesson==CART && q.cart.input.pointer<0) {
            x=L.w*.5f+q.cart.turn*L.w*.34f*t;y=StarScreen.sliderY(L);
        } else return;
        Renderer.touchHint(p,x,y,L.keyR*.65f,angle,.8f,age);
    }
}
