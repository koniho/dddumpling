package com.dddumpling.game;

/** Native packet contract and gesture ownership, using the real game rules. */
public final class IOSInputTest extends Check {
    private static final class Host implements IOSGame.Host {
        int ticks, impacts, shares, rates;
        String privacy;
        public void tick() { ticks++; }
        public void impact() { impacts++; }
        public void openAppAction(boolean share) { if(share) shares++; else rates++; }
        public void openPrivacy(String url) { privacy = url; }
    }

    private static IOSGame game() {
        IOSGame game = new IOSGame(new Mem(), new Ear(), 9L);
        game.layout(393, 852, 0, 59, 0, 34);
        return game;
    }
    private static void cloudSaveUi() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        game.debugScene("progress:12345:0:2");
        check("debug grant persists score and rewards", c.best==12345 && c.collectionCounts[0]==2
                && c.progress.count("rewards_total")==2);
        byte[] progress=c.progress.snapshot();
        game.debugScene("progress:99999:0:11");
        check("invalid debug grant preserves progress",java.util.Arrays.equals(progress,c.progress.snapshot()));
        game.debugScene("progress:100:1:1");
        check("debug grant keeps best and adds distinct reward",c.best==12345 && c.collectionCounts[1]==1);
        game.cloudStatus(CloudSaveUi.DRIVE);c.cloudUi.collected(Collect.STAR_FIRST);
        c.state=GameCore.BONUS;game.update(DT);
        check("cloud introduction waits for reward",!c.cloudUi.open);
        c.state=GameCore.TITLE;game.update(DT);
        check("cloud introduction appears at safe title",c.cloudUi.open);
        for(int i=0;i<30;i++)game.update(DT);
        float time=c.time;
        game.keyDown(0,false);game.update(.05f);
        check("cloud modal freezes gameplay and consumes keys",c.time==time && c.cloudUi.open);
        float x=l.w*.5f,y=CloudSaveUi.top(l)+CloudSaveUi.unit(l)*23.5f;
        tap(game,x,y);
        check("cloud setup requests native action once",game.takeCloudAction()==1 && game.takeCloudAction()==0);
        check("cloud setup opens guidance and remembers intro",c.cloudUi.open && !c.cloudUi.introduction && c.cloudUi.seen);
        check("back dismisses cloud panel",game.back() && !c.cloudUi.open);
        game.cloudStatus(CloudSaveUi.OFF);
        check("disabled service hides cloud settings",!c.cloudUi.enabled);
        game.debugScene("cloud:intro");
        game.cloudStatus(CloudSaveUi.OFF);
        check("developer cloud preview survives native status refresh",game.cloudOpen() && c.cloudUi.status==CloudSaveUi.SIGN_IN);
        game.cloudChoose(true);
        check("preview setup cannot request native authentication",game.takeCloudAction()==0 && !c.cloudUi.introduction);
        for(String state:new String[]{"drive","pending","failed","account"}) {
            game.debugScene("cloud:"+state);
            check("developer cloud panel "+state,game.cloudOpen() && !game.cloudSummary().isEmpty());
            game.cloudChoose(false);
            check("developer cloud panel dismisses "+state,!game.cloudOpen());
        }
        game.debugScene("cloud:notice");
        check("developer failure notice starts without modal",!game.cloudOpen() && c.cloudUi.noticeVisible(c));
        game.debugScene("title");game.cloudStatus(CloudSaveUi.OFF);
        check("leaving preview restores native status",!c.cloudUi.enabled);
    }

    private static IOSTouch one(int action, int id, float x, float y) {
        return new IOSTouch(action, 0, new int[] {id}, new float[] {x}, new float[] {y});
    }

    private static IOSTouch two(int action, int index, int id0, float x0, float y0,
            int id1, float x1, float y1) {
        return new IOSTouch(action, index, new int[] {id0, id1},
                new float[] {x0, x1}, new float[] {y0, y1});
    }

    private static void tap(IOSGame game, float x, float y) {
        game.touch(one(IOSTouch.ACTION_DOWN, 42, x, y));
        game.touch(one(IOSTouch.ACTION_UP, 42, x, y));
    }

    private static void tapStart(IOSGame game) {
        GameCore c=game.core();Layout l=game.geometry();
        tap(game,l.w*.5f,TitleStart.visible(c)?TitleStart.y(l):ModeSelector.y(l));
    }

    private static void rainbowCatGestures() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.onboarding.saved=Onboarding.SKIPPED;c.startGame();c.enemies.clear();
        // Exercise all capture gestures without requiring the router test to defend damage flurries.
        c.devInfiniteLives=true;
        c.stage=30;c.stageBanner=0;c.boss.begin(Boss.RAINBOW_CAT,30,c.rnd,c.playRosterFull());
        c.boss.intro=0;game.update(DT);RainbowCat a=c.boss.cat;
        float hp=c.boss.hp;
        game.touch(one(0,151,a.x,a.y));
        check("native cat tap starts a rainbow dash",a.taps==1 && a.phase==RainbowCat.DASH);
        game.touch(one(2,151,a.x,a.y));game.touch(one(1,151,a.x,a.y));
        check("native move and lift do not double tap",a.taps==1 && a.pointer==-1);
        for(int hit=1;hit<2;hit++) {
            for(int i=0;i<90 && !a.canTap();i++)game.update(DT);
            tap(game,a.x,a.y);
        }
        for(int i=0;i<90 && a.phase!=RainbowCat.CIRCLE;i++)game.update(DT);
        check("two native taps wait for circle",a.phase==RainbowCat.CIRCLE && c.boss.hp==hp);
        game.touch(one(0,151,a.circleX()+a.circleRadius(),a.circleY()));
        for(int i=1;i<=40;i++) {
            float angle=Softbody.TAU*i/40f;
            game.touch(one(2,151,a.circleX()+(float)Math.cos(angle)*a.circleRadius(),a.circleY()+(float)Math.sin(angle)*a.circleRadius()));
        }
        game.touch(one(1,151,a.circleX()+a.circleRadius(),a.circleY()));
        check("native circle triggers net",a.phase==RainbowCat.CATCH);
        for(int i=0;i<50;i++)game.update(DT);
        check("native net catch opens prompt without damage",a.phase==RainbowCat.OPEN && c.boss.hp==hp);
        // Incoming stars are tested separately; isolate the alternating deck input here.
        c.boss.clearBolts();
        int g=a.promptKey;tap(game,c.keyX(l,g),c.keyY(l,g));
        check("native key deck alternates and damages the captured cat",a.windowHits==1 && a.promptKey!=g && c.boss.hp<hp);
        game.touch(one(0,152,l.playLeft,a.y));game.touch(one(3,152,l.playLeft,a.y));
        check("native cancellation releases cat touch",a.pointer==-1);
        for(int i=0;i<RainbowCat.HITS_PER_BAND && a.phase==RainbowCat.OPEN;i++) {
            g=a.promptKey;tap(game,c.keyX(l,g),c.keyY(l,g));
        }
        for(int i=0;i<600 && a.phase!=RainbowCat.CIRCLE;i++) {
            game.update(DT);if(a.canTap())tap(game,a.x,a.y);
        }
        for(int capture=1;capture<4;capture++) {
            float radius=a.circleRadius();
            game.touch(one(0,151,a.x+a.gesture.coordinate(0,0)*radius,a.y+a.gesture.coordinate(0,1)*radius));
            for(int step=1;step<=80;step++) {
                float at=a.gesture.length*step/80;
                game.touch(one(2,151,a.x+a.gesture.coordinate(at,0)*radius,a.y+a.gesture.coordinate(at,1)*radius));
            }
            game.touch(one(1,151,a.x,a.y));
            for(int frame=0;frame<50;frame++)game.update(DT);
            c.boss.clearBolts();
            for(int key=0;key<RainbowCat.HITS_PER_BAND && a.phase==RainbowCat.OPEN;key++) {g=a.promptKey;tap(game,c.keyX(l,g),c.keyY(l,g));}
            for(int frame=0;frame<600 && a.phase!=RainbowCat.CIRCLE;frame++) {game.update(DT);if(a.canTap())tap(game,a.x,a.y);}
        }
        check("native final capture shows star",a.starShape() && a.phase==RainbowCat.CIRCLE);
        float[] star=TraceGesture.star();float radius=a.circleRadius();
        game.touch(one(0,151,a.x+star[0]*radius,a.y+star[1]*radius));
        for(int i=1;i<=5;i++)game.touch(one(2,151,a.x+star[i*2]*radius,a.y+star[i*2+1]*radius));
        game.touch(one(1,151,a.x+star[0]*radius,a.y+star[1]*radius));
        check("native five crossing strokes catch cat",a.phase==RainbowCat.CATCH);

    }

    private static void alligatorSwipes() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.onboarding.saved=Onboarding.SKIPPED;c.startGame();c.enemies.clear();
        c.boss.begin(Boss.ALLIGATOR,Lands.firstStage(Lands.SWAMP)+4,c.rnd,c.playRosterFull());
        c.boss.intro=0;
        for(int i=0;i<35;i++)game.update(DT);
        Alligator a=c.boss.alligator;float x=a.tipX,y=a.tipY;
        game.touch(one(0,168,x-l.w*.12f,y));
        game.touch(one(1,168,x+l.w*.12f,y));
        check("alligator parry on final lift opens a short vulnerability through native router",
                a.blocked && a.daze>0 && !a.longWindow && a.pointer==-1);
        game.touch(one(0,168,x,y));game.touch(one(3,168,x,y));
        check("native cancellation releases alligator gesture",a.pointer==-1);
        a.daze=Alligator.DAZE;float hp=c.boss.hp;
        tap(game,c.keyX(l,0),c.keyY(l,0));
        check("native deck taps still damage a dazed alligator",c.boss.hp==hp-1);
    }

    private static void packets() {
        int[] ids = {9, 42};
        float[] xs = {10, 20}, ys = {30, 40};
        float[][] history = {{3, 4}, {5, 6}};
        IOSTouch event = new IOSTouch(IOSTouch.ACTION_MOVE, 0, ids, xs, ys, history, history);
        ids[0] = 0; xs[1] = 99; history[0][0] = 99;
        check("packet snapshots stable IDs and coordinates", event.getPointerId(0) == 9 && event.getX(1) == 20);
        check("pointer lookup uses identity rather than index", event.findPointerIndex(42) == 1 && event.findPointerIndex(1) == -1);
        check("coalesced samples are ordered and copied", event.getHistorySize() == 2
                && event.getHistoricalX(0, 0) == 3 && event.getHistoricalY(1, 1) == 6);
        boolean rejected = false;
        try { new IOSTouch(0, 0, new int[] {7, 7}, new float[2], new float[2]); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check("duplicate native identities are rejected", rejected);
    }

    private static void notificationPreview() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.openSettings();c.settingsPage=1;c.settingsTab=SettingsUi.PROGRESS;game.update(PlayerSettings.PANEL_TIME);
        SettingsUi ui=new SettingsUi();ui.compute(l,SettingsUi.PROGRESS);
        tap(game,l.w*.5f,ui.notificationY+ui.testH*.5f);
        check("native developer chip dispatches offline preview",game.takeLeaderboardNotice()==10 && game.leaderboardNoticePreview()
                && game.leaderboardNoticeCurrent(game.leaderboardNoticeOwner()));
        game.leaderboardNoticeResult(LeaderboardNotice.PREVIEW_OWNER,10,12,true);
        game.openLeaderboardNotification(10,LeaderboardNotice.PREVIEW_OWNER);
        check("native preview tap returns to progress tab",c.settingsPage==1 && c.settingsTab==SettingsUi.PROGRESS
                && c.leaderboards.next()==-1 && game.takeLeaderboardAction()==-1);
    }

    private static void leaderboardNotifications() {
        IOSGame game=game();GameCore c=game.core();
        game.leaderboardAccount("a",true);game.leaderboardsEnabled(true);
        c.startGame();c.score=100;c.highScores.finish(c);game.leaderboardSubmitted("a",10,100);
        check("native notification waits for rank",game.pendingLeaderboardRank()==10);
        game.leaderboardRank("a",10,100,100,12);
        check("native notification waits until run ends",game.takeLeaderboardNotice()==-1);
        c.toTitle();c.returnFade=0;c.rosterSceneT=0;c.landSeen=-1;c.onboarding.clear();game.update(DT);
        check("native system notification receives rank and owner",game.takeLeaderboardNotice()==10
                && game.leaderboardNoticeRank()==12 && game.leaderboardNoticeOwner().equals("a"));
        game.leaderboardNoticeResult("a",10,12,true);
        check("native posted result removes fallback",c.leaderboardNotice.board==-1);
        game.openLeaderboardNotification(10,"a");
        for(int i=0;i<20;i++)game.update(DT);
        check("native notification tap opens captured board",game.takeLeaderboardAction()==10);
        game.externalFinished();game.leaderboardAccount("b",true);
        check("delayed permission response cannot post previous owner's score",!game.leaderboardNoticeCurrent("a"));
    }

    private static void leaderboardNavigation() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        game.leaderboardsEnabled(true);
        c.highScoreScreen.show(c);c.highScoreScreen.update(HighScoreScreen.ENTRY_TIME);
        tap(game,l.w*.5f,LeaderboardUi.y(l));
        for(int i=0;i<20;i++)game.update(DT);
        int board=game.takeLeaderboardAction();
        check("native leaderboard dispatch uses captured board once",board==LeaderboardCatalog.ADVENTURE
                && game.takeLeaderboardAction()==-1);
        check("native leaderboard ID matches catalog",game.leaderboardID(board).equals(LeaderboardCatalog.appleId(board)));
        game.background(true);game.background(false);game.externalFinished();
        check("native leaderboard dismissal preserves records panel",c.highScoreScreen.open && !c.preferences.externalBusy);
        game.leaderboardsEnabled(false);
        for(int i=0;i<40;i++)game.update(DT);
        tap(game,l.w*.5f,LeaderboardUi.y(l));
        for(int i=0;i<20;i++)game.update(DT);
        check("native unavailable service cannot dispatch",game.takeLeaderboardAction()==-1 && !c.preferences.externalBusy);
    }

    private static void highScores() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.startGame();c.score=500;c.highScores.finish(c);c.toTitle();c.returnFade=0;
        tap(game,l.w*.5f,l.h*.292f);
        game.update(HighScoreScreen.ENTRY_TIME);
        check("title best opens high scores",c.highScoreScreen.open && !c.starting());
        tap(game,l.w*.5f,HighScoreScreen.listTop(l)+HighScoreScreen.size(l));
        check("native tap opens saved summary",c.highScoreScreen.selected==0);
        game.back();check("native back returns to score list",c.highScoreScreen.open && c.highScoreScreen.selected==-1);
        game.back();game.update(HighScoreScreen.ENTRY_TIME);check("native back returns to title",!c.highScoreScreen.open && c.state==GameCore.TITLE);
    }

    private static void slowRunIntro() {
        for (boolean selected : new boolean[]{false, true}) {
            IOSGame game=game(); GameCore c=game.core(); Layout l=game.geometry();
            if (selected) c.collected=1L;
            tapStart(game);
            check("smoke-test coordinate starts intro " + selected,c.starting());
            for (int i=0;i<16;i++) game.update(.2f);
            check("intro finishes on elapsed time at five frames per second " + selected,
                    c.state==GameCore.PLAY && !c.starting());
        }
    }

    private static void starterInput() {
        for(int choice=0;choice<Starter.CHOICES.length;choice++) {
            Mem store=new Mem();store.tutorials=store.powerTutorials=0;
            IOSGame game=new IOSGame(store,new Ear(),128);game.layout(393,852,0,59,0,34);
            GameCore c=game.core();Layout l=game.geometry();
            tap(game,l.w*.5f,l.h*.35f);
            check("native empty title tap hints without launching "+choice,c.titleKeyHighlight()>0f
                    && !c.starting() && !c.starter.open && !c.caseOpen);
            game.update(1.3f);
            tap(game,l.w*.02f,Showcase.iconCy(c, l,c.clock));
            check("space beside the first-play invitation still hints "+choice,c.titleKeyHighlight()>0f
                    && !c.caseOpen && !c.starter.open);
            tapStart(game);
            check("starting clears native title hint "+choice,c.titleKeyHint==0f);
            check("native fresh Start opens starter chooser "+choice,c.starter.open && !c.starting()
                    && c.collected==0 && game.debugStatus().contains("starter=true"));
            check("native starter status waits for arrival "+choice,game.debugStatus().contains("starterReady=false")
                    && game.debugStatus().contains("starterConfirm=false"));
            check("native back cancels chooser "+choice,game.back() && !c.starter.open && c.collected==0);
            tapStart(game);
            for(int i=0;i<10;i++)game.update(.2f);
            check("native starter status reports settled roster "+choice,game.debugStatus().contains("starterReady=true")
                    && game.debugStatus().contains("starterConfirm=false"));
            float x=Starter.x(l,choice),y=Starter.y(l,choice);
            game.touch(one(0,42,x,y));game.touch(one(3,42,x,y));game.touch(one(1,42,x,y));
            check("native cancellation cannot grant a starter "+choice,c.starter.open && c.collected==0);
            game.touch(one(0,42,x,y));game.background(true);game.background(false);
            game.touch(one(1,42,x,y));
            check("background releases pending starter choice "+choice,c.starter.open && c.collected==0);
            tap(game,x,y);
            check("native roster tap previews without granting "+choice,c.starter.selected==choice && c.collected==0);
            for(int i=0;i<4;i++)game.update(.2f);
            check("native starter status reports confirmation ready "+choice,game.debugStatus().contains("starterConfirm=true"));
            float hx=c.starter.drawX(l,choice),hy=c.starter.drawY(l,choice);
            game.touch(one(0,42,hx,hy));game.background(true);game.background(false);
            game.touch(one(1,42,hx,hy));
            check("background releases pending hero confirmation "+choice,c.collected==0);
            tap(game,hx,hy);
            check("native confirmation waits for roster departure "+choice,c.starter.exiting && !c.starting());
            check("native exit disables chooser status "+choice,game.debugStatus().contains("starterReady=false")
                    && game.debugStatus().contains("starterConfirm=false"));
            for(int i=0;i<5;i++)game.update(.2f);
            int who=Starter.CHOICES[choice];
            check("native choice saves and launches chosen friend "+choice,!c.starter.open && c.starting()
                    && c.launchWho==who && Collect.decode(store.collected)==(1L<<who) && store.collectTotal==1);
            for(int i=0;i<16;i++)game.update(.2f);
            check("native starter becomes first-run companion "+choice,c.state==GameCore.PLAY && c.runWho==who
                    && c.companion.who==who && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.COMPANION);
            float spawn=c.spawnTimer;
            tutorialContinue(game);game.update(DT);
            check("native companion introduction resumes the first stage "+choice,!c.onboarding.briefing
                    && c.spawnTimer<spawn && c.onboarding.learned(TutorialSpeech.COMPANION));
        }
    }

    private static void titleAndLifecycle() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        Host host = new Host(); game.setHost(host);
        check("scene soundtrack announced after backend attached", ((Ear) c.sound).musicCalls == 1);
        check("UIKit points preserve safe-area geometry", l.w == 393 && l.padT == 59 && l.padB == 34);
        check("title has no back navigation", !game.handlesBack() && !game.back());
        tap(game, l.w - 2*l.unit, l.dangerY);
        check("title settings open without launching privacy", c.settingsOpen && host.privacy==null && !c.starting());
        game.update(PlayerSettings.PANEL_TIME);
        tap(game,l.w*.5f,PlayerSettings.row(l,3));
        check("privacy link inside settings opens host URL",PrivacyUi.URL.equals(host.privacy));
        game.back();game.update(PlayerSettings.PANEL_TIME);
        tapStart(game);
        for (int i = 0; i < 180; i++) game.update(DT);
        check("visible title start control starts real run", c.state == GameCore.PLAY);
        check("native pause avoids duplicate shared control",game.showsBackButton()
                && l.nativePause && !Pause.entryVisible(c,l));
        // Exercise the shared entry route used by hosts without a native navigation strip.
        l.nativePause=false;
        c.beginStroke(l.w/2,l.h*.4f);
        game.touch(two(5,1,7,l.w/2,l.h*.4f,8,Pause.entryX(l),Pause.entryY(l)));
        float pausedClock=c.clock;
        game.update(1f);
        check("second finger can pause and releases active stroke",c.paused && !c.touchDown
                && c.clock==pausedClock && !c.settingsOpen);
        game.touch(one(1,8,l.w/2,Pause.buttonY(l,1)));
        check("pause entry lift cannot immediately resume",c.paused);
        tap(game,l.w/2,Pause.buttonY(l,1));
        check("shared pause resumes same run",!c.paused && c.state==GameCore.PLAY);
        l.nativePause=true;
        c.beginStroke(l.w/2, l.playTop + 20); c.stars.beginDrag();
        c.landPickerDragging = true; c.titleTouchDown = true; c.caseDragging = true;
        c.steamer.lidDrag = 30;
        game.background(true);
        float clock = c.clock; game.update(60);
        check("background pauses gameplay and freezes simulation", game.paused() && c.clock == clock);
        check("background releases all held controls", !c.touchDown && !c.stars.dragging
                && !c.landPickerDragging && !c.titleTouchDown && !c.caseDragging && c.steamer.lidDrag == 0);
        tap(game, l.w / 2, Pause.buttonY(l, 1));
        check("background ignores input", game.paused());
        game.background(false);
        check("foreground requires explicit resume", game.paused());
        game.touch(one(0, 8, l.w / 2, Pause.buttonY(l, 1)));
        game.touch(two(5, 1, 8, l.w / 2, Pause.buttonY(l, 1), 9, 0, 0));
        game.touch(one(1, 8, l.w / 2, Pause.buttonY(l, 1)));
        check("second finger cancels pause button selection", game.paused());
        tap(game, l.w / 2, Pause.buttonY(l, 1));
        check("resume button restores play", !game.paused());
        game.back();
        check("back opens pause", game.paused());
        tap(game, l.w / 2, Pause.buttonY(l, 2));
        check("end run requires confirmation", c.confirmEnd && c.state == GameCore.PLAY);
        game.back();
        check("back dismisses confirmation first", !c.confirmEnd && game.paused());
        game.back();
        check("second back resumes", !game.paused());
        clock = c.clock; game.update(Float.NaN); game.update(-1); game.update(Float.POSITIVE_INFINITY);
        check("invalid frame intervals do not poison simulation", c.clock == clock);
    }

    private static void firstTitleEntry() {
        Mem save=new Mem();save.tutorials=save.powerTutorials=0;save.rosterState=0;
        IOSGame game=new IOSGame(save,new Ear(),164);game.layout(393,852,0,59,0,34);
        GameCore c=game.core();Layout l=game.geometry();float x=l.w*.5f,y=TitleStart.y(l);
        game.touch(one(0,19,x,y));game.touch(one(2,19,x+l.unit,y));game.touch(one(1,19,x,y));
        check("native first prompt ignores drags",!c.starter.open);
        tap(game,x,y);check("native first prompt starts squishy selection",c.starter.open);
        c.cancelStart();
        tap(game,x,LandPicker.cardY(l)-LandPicker.sceneHalfHeight(c,l)*.9f);
        check("native fresh land scenery starts selection",c.starter.open);
        c.cancelStart();c.collected=1;c.onboarding.saved=Onboarding.CORE;
        tap(game,x,LandPicker.cardY(l)+LandPicker.sceneHalfHeight(c,l)*.9f);
        check("native returning single land starts run",c.starting());
    }

    private static void modeSelector() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.collected=1L|(1L<<Collect.BOSS_FIRST);c.landSeen=LandPicker.stateMask();c.landChoice=1;
        c.best=c.landBests[1]=567;
        float x=ModeSelector.arrowX(l,1),y=ModeSelector.y(l);
        tap(game,x,y);game.update(ModeSelector.CHANGE);
        check("native mode arrow selects Survival without starting",c.modes.selected==ModeSelector.SURVIVAL && !c.starting());
        tap(game,l.w*.5f,y);
        check("native Survival title starts the run",c.modes.confirmation>0 && c.starting());
        c.cancelStart();
        tap(game,l.w*.5f,l.h*.292f);
        check("native Survival opens its own records",c.highScoreScreen.open
                && HighScoreScreen.records(c)==c.survival.titleHistory(c));
        game.back();game.update(HighScoreScreen.ENTRY_TIME);
        tap(game,Showcase.iconCx(l,c.clock),Showcase.iconCy(c, l,c.clock));game.update(.5f);
        check("native display case opens from another mode",c.caseOpen && c.modes.selected==ModeSelector.SURVIVAL);
        game.back();game.update(.5f);
        check("native case back retains mode choice",!c.caseOpen && c.modes.selected==ModeSelector.SURVIVAL);
        tap(game,x,y);game.update(ModeSelector.CHANGE);
        check("native mode arrow selects Time Attack",c.modes.selected==ModeSelector.TIME_ATTACK);
        tap(game,l.w*.5f,HighScoreScreen.titleY(l));
        check("native Time Attack opens its own records",c.highScoreScreen.open && HighScoreScreen.displayCount(c)==0);
        game.back();game.update(HighScoreScreen.ENTRY_TIME);
        tap(game,l.w*.9f,TimeAttack.selectY(l));
        check("native boss arrow selects a locked encounter",c.timeAttack.selected==Boss.SPLITTER);
        tapStart(game);
        check("native start control cannot launch locked boss",c.state==GameCore.TITLE && !c.starting());
        tap(game,l.w*.1f,TimeAttack.selectY(l));
        tapStart(game);
        check("native start control launch unlocked boss",c.starting());
        c.cancelStart();
        game.back();game.update(ModeSelector.CHANGE);
        check("native Back restores Adventure land and score",c.modes.adventure() && c.landChoice==1 && c.best==567);
        game.touch(one(0,19,x,y));game.background(true);game.background(false);
        game.touch(one(1,19,x,y));
        check("background cancels an unfinished mode tap",c.modes.adventure() && c.modes.pointer==-1);
        game.touch(one(0,19,x,y));game.touch(two(5,1,19,x,y,20,x,y));
        game.touch(one(1,19,x,y));
        check("native second finger cancels mode selection",c.modes.adventure());
        game.touch(one(0,19,l.w*.5f,y));game.touch(one(2,19,l.w*.5f-l.w*.25f,y));
        game.touch(one(1,19,l.w*.5f-l.w*.25f,y));
        check("native swipe changes mode once",c.modes.selected==ModeSelector.SURVIVAL);
        game.back();game.update(ModeSelector.CHANGE);tap(game,l.w*.5f,y);
        check("native confirm animates chosen text and starts",c.modes.confirmation>0 && c.starting());
        c.cancelStart();
        tapStart(game);
        check("native Adventure start control starts its launch",c.starting());
        c.cancelStart();
        float sceneY=LandPicker.cardY(l);
        game.touch(one(0,19,l.w*.5f,sceneY));
        game.touch(one(2,19,l.w*.5f,sceneY+l.unit));
        game.touch(one(1,19,l.w*.5f,sceneY));
        check("native short land drag cannot launch",!c.starting());
        tap(game,l.w*.5f,sceneY);
        check("native selected Adventure scene starts run",c.starting());
        c.cancelStart();c.modes.restore(ModeSelector.SURVIVAL);
        tap(game,l.w*.5f,sceneY+l.unit*1.3f);
        check("native Survival scene starts run",c.starting());
        c.cancelStart();c.modes.restore(ModeSelector.TIME_ATTACK);
        tap(game,l.w*.5f,l.h*.677f);
        check("native boss scene starts run",c.starting());
    }

    private static void bossSummaryScroll() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.collected=Collect.MASK;c.landSeen=LandPicker.stateMask();c.modes.restore(ModeSelector.TIME_ATTACK);
        c.timeAttack.selected=TimeAttack.ALL;c.startGame();
        for(int boss=0;boss<Boss.COUNT;boss++) {
            c.boss.intro=0;c.timeAttack.tick(c,boss+1);c.hits+=boss+1;
            c.boss.beaten=true;c.boss.leaveT=0;BossPlay.endBoss(c,l);
        }
        c.toTitle();c.returnFade=0;
        tap(game,l.w*.5f,HighScoreScreen.titleY(l));game.update(HighScoreScreen.ENTRY_TIME);
        tap(game,l.w*.5f,HighScoreScreen.listTop(l)+HighScoreScreen.rowHeight(c,l)*.5f);
        check("native All Bosses record opens scrollable breakdown",c.highScoreScreen.selected==0 && c.highScoreScreen.maxScroll(c,l)>0);
        float x=l.w*.5f,y=(HighScoreScreen.listTop(l)+HighScoreScreen.listBottom(l))*.5f;
        game.touch(one(0,42,x,y));game.touch(one(2,42,x,y-l.unit*5));game.touch(one(1,42,x,y-l.unit*5));
        check("native swipe scrolls boss summaries",c.highScoreScreen.scroll>0 && c.highScoreScreen.selected==0);
        float scroll=c.highScoreScreen.scroll;
        game.touch(one(0,42,x,y));game.background(true);game.background(false);
        game.touch(one(1,42,x,y-l.unit*5));
        check("background releases score scroll gesture",c.highScoreScreen.scroll==scroll);
        tap(game,l.w*.13f,HighScoreScreen.top(l)+HighScoreScreen.size(l)*1.25f);
        check("fixed back control returns from scrolled details",c.highScoreScreen.selected==-1 && c.highScoreScreen.scroll==0);
    }

    private static void survival() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.collected=1L|(1L<<Collect.BOSS_FIRST);c.landSeen=LandPicker.stateMask();
        c.onboarding.saved|=Onboarding.SKIPPED;c.modes.select(c,ModeSelector.SURVIVAL,1);
        tapStart(game);
        check("native start control launches Survival",c.starting());
        for(int i=0;i<120;i++)game.update(.05f);
        check("native launch reaches continuous Survival",c.survival.active && c.state==GameCore.PLAY);
        double time=c.survival.seconds;game.background(true);game.update(20);
        check("background cannot add survival time",c.survival.seconds==time);
        game.background(false);Pause.resume(c);
        float rackX=Survival.rackX(l),ninjaY=Survival.rackY(l,1);
        game.touch(one(0,42,rackX,ninjaY));
        check("native rack tap activates Ninja without starting a blade",c.ninja()
                && c.survival.powerUsed(Power.NINJA) && !c.touchDown);
        game.touch(one(2,42,l.w*.6f,ninjaY));game.touch(one(1,42,l.w*.6f,ninjaY));
        check("drag from the activation button cannot slice or rescue",!c.touchDown && !c.pushUsed);
        tap(game,rackX,Survival.rackY(l,2));
        check("native busy rack preserves Team Squish",c.ninja() && !c.survival.powerUsed(Power.TEAM));
        c.modeLeft=.001f;game.update(DT);tap(game,rackX,ninjaY);
        check("native spent rack tap cannot reactivate Ninja",!c.powerActive());
        tap(game,rackX,Survival.rackY(l,0));
        check("native rack allows the next unused power",c.flurry() && c.survival.powerUsed(Power.FLURRY));
        c.lives=1;c.takeHit(l.w*.5f,l);
        tap(game,l.w*.1f,l.h*.4f);
        check("native Survival tap cannot skip death animation",c.state==GameCore.OVER && c.returnFade==0);
        for(int i=0;i<100;i++)game.update(.05f);
        check("native collectible waits for its full reading window",c.survival.reward.pending && !c.survival.reward.joining);
        for(int i=0;i<8;i++)game.update(.05f);
        check("native Survival automatically starts the collection parade",c.survival.reward.pending
                && c.survival.reward.joining && c.returnFade==0);
        tap(game,l.w*.1f,l.h*.4f);
        check("native taps cannot skip the parade",c.survival.reward.joining && c.returnFade==0);
        for(int i=0;i<120;i++)game.update(.05f);
        tap(game,l.w*.1f,l.h*.4f);
        check("native Survival tap anywhere dismisses the settled summary",c.returnFade>0 && !c.starting());
        for(int i=0;i<30;i++)game.update(.05f);
        check("native result title returns with Survival selected",c.state==GameCore.TITLE && !c.starting() && !c.survival.active
                && c.modes.selected==ModeSelector.SURVIVAL);
        check("native Survival accessory reward leaves title controls available",
                !c.wardrobe.screen.open && !c.starting());
        tap(game,l.w*.5f,HighScoreScreen.titleY(l));
        for(int i=0;i<15;i++)game.update(.05f);
        check("native Survival score entry opens its own saved history",c.highScoreScreen.open
                && HighScoreScreen.records(c)==c.survival.titleHistory(c)
                && HighScoreScreen.records(c).latestRun!=null);
        tap(game,l.w*.5f,HighScoreScreen.listTop(l)+HighScoreScreen.rowHeight(c,l)*.5f);
        check("native Survival score row opens its summary",c.highScoreScreen.selected==0);
    }

    private static void appActions() {
        for(boolean playing:new boolean[]{false,true}) {
            IOSGame game=game();Host host=new Host();game.setHost(host);
            GameCore c=game.core();Layout l=game.geometry();if(playing)c.startGame();PlayerSettings.open(c);game.update(PlayerSettings.PANEL_TIME);
            int score=c.score,stage=c.stage;float gap=c.stageGap;
            tap(game,l.w*.28f,PlayerSettings.socialY(l));
            tap(game,l.w*.72f,PlayerSettings.socialY(l));
            check("social tap leaves time for animation",host.shares==0 && host.rates==0);
            for(int i=0;i<10;i++)game.update(.05f);
            check("one pending share dispatch despite rapid rating tap",host.shares==1 && host.rates==0);
            game.background(true);game.background(false);game.externalFinished();
            check("cancel keeps settings and exact pause state",c.settingsOpen && c.settingsPage==0 && !c.paused
                    && c.score==score && c.stage==stage && c.stageGap==gap);
            for(int i=0;i<12;i++)game.update(.05f);
            tap(game,l.w*.72f,PlayerSettings.socialY(l));
            for(int i=0;i<10;i++)game.update(.05f);
            check("rating dispatches once after return",host.rates==1);
            game.externalFinished();game.background(true);game.background(false);
            check("store completion before background preserves pause",!c.paused && c.settingsOpen);
        }
    }
    private static void playerSettings() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        tap(game,l.w-l.unit,l.dangerY);
        check("public player tab is first",c.settingsOpen && c.settingsPage==0);
        game.update(PlayerSettings.PANEL_TIME);
        float s=PlayerSettings.unit(l),y=PlayerSettings.row(l,0)+s*3;
        c.preferences.music=.5f;
        float cx=(PlayerSettings.trackL(l)+PlayerSettings.trackR(l))*.5f;
        game.touch(one(0,17,cx+l.keyR*.5f,y));
        check("grabbing character edge does not jump the slider",c.preferences.music==.5f);
        game.touch(two(2,0,88,0,0,17,PlayerSettings.trackR(l)+l.keyR*.5f,y));
        check("volume follows its owner across pointer reorder",c.preferences.music==1f);
        game.touch(one(1,17,PlayerSettings.trackR(l)+l.keyR*.5f,y));
        tap(game,PlayerSettings.right(l)-s*3,PlayerSettings.row(l,0));
        check("native mute keeps slider value",c.preferences.musicMuted && c.preferences.music==1f && !c.preferences.effectsMuted);
        tap(game,l.w*.5f,PlayerSettings.row(l,2));
        check("kids setting persists from native settings",new GameCore(c.store,93L).preferences.kids);
        float kidsY=PlayerSettings.row(l,2),kidsX=PlayerSettings.right(l)-s*3.2f;
        game.touch(one(0,17,kidsX+s,kidsY));
        game.touch(one(2,17,kidsX-s,kidsY));game.touch(one(1,17,kidsX-s,kidsY));
        check("native left swipe disables and saves kids mode",!c.preferences.kids
                && !new GameCore(c.store,94L).preferences.kids);
        game.touch(one(0,17,kidsX-s,kidsY));
        game.touch(two(2,0,88,0,0,17,kidsX+s,kidsY));
        game.touch(one(1,17,kidsX+s,kidsY));
        check("native kids swipe follows its owner across pointer reorder",c.preferences.kids);
        game.touch(one(0,17,kidsX+s,kidsY));game.touch(one(2,17,kidsX-s,kidsY));
        game.touch(one(3,17,kidsX-s,kidsY));game.touch(one(1,17,kidsX-s,kidsY));
        check("native cancelled swipe keeps kids mode enabled",c.preferences.kids);

        tap(game,l.w*.75f,PlayerSettings.top(l)+s*4);
        check("native developer tab opens",c.settingsPage==1);
        SettingsUi ui=new SettingsUi();ui.compute(l);
        tap(game,(ui.testChipL(2,4)+ui.testChipR(2,4))*.5f,ui.stageY+ui.stageH*.5f);
        check("title stage chip cannot start a run",c.state==GameCore.TITLE && !c.starting());
        game.back();
        game.update(PlayerSettings.PANEL_TIME);
        check("closing native settings consumes gesture",!c.settingsOpen && !c.starting());
    }

    private static void bossRetryInput() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.startGame();c.enterStage(5);c.boss.intro=0;c.lives=1;c.takeHit(l.w*.5f,l);
        float x=l.w*.5f,y=BossRetry.buttonY(l,true);
        game.touch(one(0,42,x,y));
        for(int i=0;i<600 && !c.overReady();i++)game.update(DT);
        game.touch(one(1,42,x,y));
        check("held native touch cannot confirm a boss retry",c.bossRetry.pending && c.highScores.bossRetries==0);
        tap(game,0,0);check("outside native tap retains retry choice",c.bossRetry.pending);
        game.touch(one(0,42,x,y));
        check("native retry starts the same boss",c.state==GameCore.PLAY && c.boss.kind==Boss.SLIME && c.highScores.bossRetries==1);
        game.touch(one(2,42,l.keyX[0],l.keyY[0]));game.touch(one(1,42,l.keyX[0],l.keyY[0]));
        check("retry gesture cannot become a gameplay press",c.hits==0 && !c.fingerDown);
        c.boss.intro=0;c.lives=1;c.takeHit(x,l);
        for(int i=0;i<600 && !c.overReady();i++)game.update(DT);
        tap(game,x,BossRetry.buttonY(l,false));
        check("native end records retry count without dismissing summary",!c.bossRetry.pending && c.highScores.latestRun.bossRetries==1 && c.returnFade==0);
    }

    private static void gameOverDismissal() {
        for (int target = 0; target < 4; target++) {
            IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
            c.startGame();
            check("play retains pause button", game.showsBackButton());
            c.lives = 1; c.enemies.clear();
            add(c, l, new int[] {0}, l.dangerY - l.enemyR + 1);
            advance(c, l, GameCore.ATTACK_TIME + 2 * DT);
            check("game over hides pause but retains system back", !game.showsBackButton() && game.handlesBack());
            float x = target == 0 ? l.w/2 : target == 1 ? 1 : target == 2 ? l.w-1 : l.keyX[0];
            float y = target == 0 ? l.h/2 : target == 1 ? 1 : target == 2 ? l.h-1 : l.keyY[0];
            tap(game, x, y);
            game.back();
            check("tap and back preserve death animation", c.returnFade == 0 && c.state == GameCore.OVER);
            game.touch(one(0, 42, x, y));
            for (int i=0; i<900 && !c.overReady(); i++) game.update(DT);
            game.touch(one(1, 42, x, y));
            check("lifting a finger held through death cannot dismiss", c.overReady() && c.returnFade == 0);
            game.touch(one(0, 42, x, y));
            check("fresh tap anywhere dismisses settled summary", c.returnFade > 0);
            for (int i=0; i<60; i++) game.update(DT);
            game.touch(one(2, 42, l.keyX[0], l.keyY[0]));
            game.touch(two(5, 1, 42, x, y, 9, l.keyX[0], l.keyY[0]));
            game.touch(one(1, 42, l.keyX[0], l.keyY[0]));
            check("return gesture cannot start a run or browse title", c.state == GameCore.TITLE
                    && !c.starting() && !c.titleTouchDown && !c.caseOpen);
            c.onboarding.learn(c,TutorialSpeech.MODES);
            for(int i=0;i<240 && c.rosterSceneT>0;i++)game.update(DT);
            tapStart(game);
            check("next separate start tap starts after farewell", c.starting());
        }
    }

    private static void starsAndLand() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        c.startGame(); c.playtestStars(l);
        float x = c.stars.x, y = c.stars.characterY(l);
        game.touch(one(0, 17, x, y));
        check("flyer touch begins direct steering", c.stars.dragging);
        game.touch(two(2, 0, 88, 0, 0, 17, x + 30, y));
        check("flyer follows owner after pointer array reorder", Math.abs(c.stars.x - (x+30)) < .01f);
        game.touch(two(6, 0, 88, 0, 0, 17, x+30, y));
        check("another finger lifting retains flyer", c.stars.dragging);
        game.touch(one(1, 17, x+30, y));
        check("owner lift releases flyer", !c.stars.dragging);
        game.touch(one(0, 17, c.stars.x, y));
        game.touch(one(3, 17, c.stars.x, y));
        check("native cancellation releases flyer", !c.stars.dragging);

        game = game(); c = game.core(); l = game.geometry();
        c.collected |= 7L << Collect.BOSS_FIRST;
        game.touch(one(0, 25, l.w/2, LandPicker.cardY(l)));
        check("unlocked land picker begins drag", c.landPickerDragging);
        game.touch(two(2, 0, 90, l.w, 0, 25, l.w*0.25f, LandPicker.cardY(l)));
        check("land picker follows stable owner", c.landChoice == 1);
        game.touch(one(2,25,0,LandPicker.cardY(l)));
        check("native long swipe cannot skip another land",c.landChoice==1 && c.landTravelQueue.isEmpty());
        game.background(true); game.background(false);
        check("background releases title land picker", !c.landPickerDragging);
        game.touch(one(2, 25, l.w, LandPicker.cardY(l)));
        check("stale land move cannot revive canceled drag", c.landChoice == 1);
    }

    private static void bossOwnership() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        c.startGame(); c.stage = 20; c.boss.begin(Boss.MUSHROOM, 20, c.rnd);
        for (int i = 0; i < 600 && !c.boss.fighting(); i++) game.update(DT);
        float x = c.boss.body.centreX(), y = c.boss.body.centreY();
        game.touch(one(0, 71, x, y));
        check("mushroom cap captures its owner", c.boss.held == -2);
        Host host = new Host(); game.setHost(host);
        game.touch(two(5, 1, 71, x, y, 92, l.keyX[0], l.keyY[0]));
        check("second thumb reaches deck during cap carry", host.ticks == 1 && c.boss.held == -2);
        game.touch(two(6, 1, 71, x, y, 92, l.keyX[0], l.keyY[0]));
        check("non-owner lift retains cap", c.boss.held == -2);
        game.touch(two(2, 0, 92, 0, 0, 71, x+10, y));
        check("cap movement looks up owner identity", Math.abs(c.boss.mushroomCapDX-10) < .01f);
        game.touch(one(3, 71, x+10, y));
        check("cancel releases cap", c.boss.held == -1);

        game = game(); c = game.core(); l = game.geometry();
        c.startGame(); c.stage = 10; c.boss.begin(Boss.SPLITTER, 10, c.rnd);
        for (int i = 0; i < 600 && !c.boss.fighting(); i++) game.update(DT);
        for (int i = 0; i < Boss.DIVIDE_HITS; i++) c.tapKey(c.boss.pieceWant(0), l);
        x = c.boss.pieceX(0,l); y = c.boss.pieceY(0,l);
        float spread = c.boss.pieceBody(0).spanY() * 1.1f;
        game.touch(one(0, 17, x, y-spread*.5f));
        game.touch(two(5, 1, 17, x, y-spread*.5f, 83, x, y+spread*.5f));
        check("two-finger spread captures charged divide", c.boss.pinchNode >= 0);
        game.background(true);
        check("background releases divide pinch", c.boss.pinchNode == -1 && game.paused());
    }

    private static void ninjaHistory() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        c.startGame(); c.playtestMode(Power.NINJA,l); c.enemies.clear();
        GameCore.Enemy e = add(c,l,new int[] {0}, l.playTop + (l.deckTop-l.playTop)*.35f);
        float x = c.tileX(e,0,l), y = e.y;
        game.touch(one(0,4,x-50,y));
        game.touch(new IOSTouch(2,0,new int[] {4},new float[] {x-50},new float[] {y},
                new float[][] {{x+50}}, new float[][] {{y}}));
        check("coalesced ninja sample cuts despite identical final position", e.destroyed || e.gone[0]);
        game.touch(one(3,4,x-50,y));
        check("ninja cancellation extinguishes held stroke", !c.touchDown);
    }

    private static void headToHead() {
        IOSGame game=game();GameCore c=game.core();Layout L=game.geometry();
        Host host=new Host();game.setHost(host);
        float selector=ModeSelector.y(c,L);
        game.touch(one(0,42,L.w*.28f,selector));
        game.touch(one(2,42,L.w*.61f,selector));
        game.touch(one(1,42,L.w*.71f,selector));
        game.update(ModeSelector.CHANGE);
        check("right swipe wraps Adventure to Head to Head without playing",c.modes.headToHead() && c.duel==null);
        tap(game,L.w*.5f,selector);
        check("title touch opens a duel with two embedded controls",c.duel!=null
                && !game.showsBackButton() && !game.paused());
        if(c.duel==null)return;
        game.update(DT);
        Duel d=c.duel;DuelBoard b=d.board;float mid=L.h*.5f;
        float x=L.w*.645f,y=mid+b.h*.85f;
        game.touch(one(0,19,x,y));
        game.touch(two(5,1,19,x,y,3,L.w-x,L.h-y));
        game.touch(two(6,0,3,L.w-x,L.h-y,19,x,y));
        game.touch(one(1,19,x,y));
        check("both ready fingers survive iOS packet reordering",d.phase==Duel.VERSUS);
        for(int i=0;i<300 && d.phase==Duel.VERSUS;i++)game.update(DT);
        check("duel intro reaches play with one clash haptic",d.phase==Duel.PLAY && host.impacts==1);
        DuelHand a=d.hand[0],r=d.hand[1];
        for(int step=0;step<a.goal;step++) {
            for(DuelHand seat:d.hand) {
                int index=0;
                while(seat.glyph(index)!=seat.wanted())index++;
                float kx=b.keyX(seat.count,index),ky=b.keyY(seat.count,index);
                tap(game,seat==a?kx:L.w-kx,seat==a?mid+ky:mid-ky);
            }
            game.update(DT);
        }
        check("both seats score the quick opening sequence through iOS touches",a.score==30 && r.score==30);
        a.cooldown=r.cooldown=0;
        tap(game,b.splatX(),mid+b.splatY());tap(game,L.w-b.splatX(),mid-b.splatY());
        game.update(DT);
        check("both seats can throw on the same frame",a.incoming>0 && r.incoming>0);
        for(int i=0;i<150;i++)game.update(DT);
        check("both splats coat and leave scores intact",a.slimed>0 && r.slimed>0 && a.score==30 && r.score==30);
        a.deal(b,DuelHand.CUT);r.deal(b,DuelHand.CUT);
        float left=b.edge(-1),right=b.edge(1),near=mid+b.cy,far=mid-b.cy;
        // The Splat lane shifts each prompt off center in its own coordinates.
        game.touch(one(0,13,left,near));game.touch(two(5,1,13,left,near,47,L.w-left,far));
        int ticks=host.ticks;
        game.touch(new IOSTouch(2,0,new int[]{47,13},new float[]{L.w-left,left},new float[]{far,near},
                new float[][]{{L.w-right,right}},new float[][]{{far,near}}));
        game.update(DT);game.update(DT);
        check("slime halves both cuts and coalesces a single tick",a.clears==2 && r.clears==2
                && a.score==50 && r.score==50 && host.ticks==ticks+1);
        a.deal(b,DuelHand.DRAG);r.deal(b,DuelHand.DRAG);
        game.touch(one(0,9,b.cx,near));game.touch(two(5,1,9,b.cx,near,37,L.w-b.cx,far));
        check("both players grip their offset prompts",a.drag==9 && r.drag==37);
        game.touch(one(3,9,b.cx,near));
        check("iOS cancellation releases every duel pointer",a.drag<0 && r.drag<0);
        game.touch(one(0,9,b.cx,near));game.touch(two(5,1,9,b.cx,near,37,L.w-b.cx,far));
        float time=d.remaining;
        game.background(true);game.background(false);game.update(.24f);
        game.touch(two(2,0,9,right,near,37,L.w-right,far));
        check("app interruption freezes both players and clears gestures",c.paused && a.drag<0 && r.drag<0 && time==d.remaining);
        tap(game,L.w*.5f,mid-b.h*.60f);
        check("far player can resume after interruption",!c.paused);
        game.back();game.back();game.update(.05f);
        check("native back pauses and resumes",d.remaining<time && d.phase==Duel.PLAY);
        game.debugScene("duel:cpu");
        check("simulator preview uses the live VS and CPU",c.duel.cpu==2 && c.duel.phase==Duel.VERSUS);
    }

    private static void steamerAndPanic() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        c.startGame(); c.playtestSteamer(l);
        for (int i = 0; i < 600 && !c.bonusMashing(); i++) game.update(DT);
        c.steamer.swipeReady = true;
        float x = l.w/2, y = Screens.steamerLidY(c,l);
        game.touch(one(0,19,x,y));
        game.touch(two(2,0,90,0,0,19,x,y-l.unit*.5f));
        check("steamer lid follows owning finger", Math.abs(c.steamer.lidDrag-l.unit*.5f)<.01f);
        game.touch(two(6,0,90,0,0,19,x,y-l.unit*.5f));
        check("non-owner lift retains lid drag", c.steamer.lidDrag>0);
        game.touch(one(3,19,x,y));
        check("cancel restores armed lid without claiming reward", c.steamer.lidDrag==0 && c.steamer.swipeReady);
        game.touch(one(0,19,x,y));
        game.touch(one(2,19,x,y-l.unit*2));
        check("upward swipe releases armed steamer", !c.steamer.swipeReady && c.steamer.freedT>0);

        game = game(); c = game.core(); l = game.geometry(); c.startGame();
        for (int i=0;i<180;i++) game.update(DT);
        c.enemies.clear(); add(c,l,new int[] {0}, l.dangerY-10); game.update(DT);
        x = l.w/2; y = (l.h/2+l.deckTop)/2;
        game.touch(one(0,3,x,y));
        game.touch(one(2,3,x,y-l.enemyR*2));
        check("lower-field upward swipe triggers panic", c.pushT>0);
        game.touch(one(1,3,x,y-l.enemyR*2));
        c.pushUsed=false; c.onboarding.saved&=~(1<<(TutorialSpeech.RESCUE+9)); c.lives=3;
        c.enemies.clear(); add(c,l,new int[] {0},l.dangerY-10); game.update(DT);
        check("native available rescue freezes for lesson at full lives",c.onboarding.rescueGuide);
        tap(game,l.keyX[0],l.keyY[0]);
        check("native key cannot dismiss lesson",c.onboarding.rescueGuide);
        tutorialContinue(game);
        y=(l.dangerY+l.deckTop)*.5f;
        game.touch(one(0,3,x,y)); game.touch(one(3,3,x,y));
        game.touch(one(2,3,x,y-l.enemyR*2));
        check("native cancellation requires fresh swipe",c.onboarding.rescueGuide);
        game.touch(one(0,3,x,y)); game.background(true); game.background(false);
        Pause.resume(c);
        game.touch(one(2,3,x,y-l.enemyR*2));
        check("background cannot complete stale lesson swipe",c.onboarding.rescueGuide);
        game.touch(one(0,3,x,y)); game.touch(one(2,3,x,y-l.enemyR*2));
        check("native bar swipe finishes lesson and pushes",!c.onboarding.rescueGuide && c.pushUsed);
        game.touch(one(1,3,x,y-l.enemyR*2));
    }

    private static IOSGame rescueGame() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.startGame();c.stageGap=0;c.enemies.clear();
        add(c,l,new int[] {5,5},l.dangerY-l.enemyR);
        c.warnLevel=1;
        return game;
    }

    private static void forgivingRescue() {
        for(int start=0;start<4;start++) {
            IOSGame game=rescueGame();GameCore c=game.core();Layout l=game.geometry();
            float x=l.w*.5f,y=start==0?l.h*.36f:start==1?l.deckTop+l.unit
                    :start==2?RunCompanion.y(l):l.h-l.padB-l.unit;
            game.touch(one(0,19,x,y));
            game.touch(one(1,19,x,y-l.enemyR*2));
            check("quick rescue flick works from expanded start "+start,c.pushUsed && c.pushCount==1);
            game.touch(one(0,19,x,y));game.touch(one(1,19,x,y-l.enemyR*2));
            check("expanded rescue still fires only once per stage "+start,c.pushCount==1);
        }
        IOSGame game=rescueGame();GameCore c=game.core();Layout l=game.geometry();
        float x=l.w*.5f,y=l.deckTop+l.unit,kx=c.keyX(l,0),ky=c.keyY(l,0);
        game.touch(one(0,7,kx,ky));
        check("key taps still react immediately",c.keyPress[0]>0 && !c.pushUsed);
        game.touch(two(5,1,7,kx,ky,19,x,y));
        game.touch(two(2,0,7,kx,ky,19,x,y-l.enemyR*2));
        check("second finger can rescue while first holds a key",c.pushUsed);

        game=rescueGame();c=game.core();l=game.geometry();
        game.touch(one(0,19,x,y));
        game.touch(two(5,1,19,x,y,7,kx,ky));
        check("key stays responsive during an armed rescue",c.keyPress[0]>0);
        game.touch(two(2,0,7,kx,y-l.enemyR*3,19,x,y));
        check("moving another finger cannot trigger rescue",!c.pushUsed);
        game.touch(two(6,0,7,kx,y-l.enemyR*3,19,x,y));
        game.touch(one(1,19,x,y-l.enemyR*2));
        check("pointer reorder and non-owner lift keep rescue armed",c.pushUsed);

        game=rescueGame();c=game.core();l=game.geometry();
        game.touch(one(0,19,x,y));
        game.touch(two(5,1,19,x,y,7,x,l.h*.36f));
        game.touch(two(2,0,19,x,y-l.enemyR*2,7,x,l.h*.36f));
        check("another field finger cannot steal rescue ownership",c.pushUsed);

        for(int direction=0;direction<3;direction++) {
            game=rescueGame();c=game.core();l=game.geometry();
            game.touch(one(0,19,x,y));
            game.touch(one(1,19,x+(direction==1?l.enemyR*3:0),
                    y+(direction==0?-l.enemyR*.5f:direction==2?l.enemyR*2:0)));
            check("rescue rejects short sideways and downward drags "+direction,!c.pushUsed);
        }
        game=rescueGame();c=game.core();l=game.geometry();
        game.touch(one(0,7,kx,ky));game.touch(one(1,7,kx,ky-l.enemyR*3));
        check("a drag beginning on a key cannot spend rescue",!c.pushUsed);
        game.touch(one(0,19,x,y));game.touch(one(3,19,x,y));
        game.touch(one(1,19,x,y-l.enemyR*2));
        check("cancelled rescue cannot fire on lift",!c.pushUsed);
    }

    private static void starCompletionStorm() {
        IOSGame game=game();Host host=new Host();game.setHost(host);
        GameCore c=game.core();Layout l=game.geometry();
        c.startGame();c.state=GameCore.BONUS;c.starBonus=true;
        c.stars.begin(0,l);c.stars.won=true;c.stars.winT=StarPath.EXIT+.01f;
        c.paradeTimer=GameCore.PARADE_TIME;
        for(int frame=0;frame<12;frame++)game.update(DT);
        int before=host.ticks+host.impacts;
        check("native completion storm starts with light and heavy feedback",host.ticks>0 && host.impacts>0);
        game.background(true);game.update(1f);game.background(false);game.update(DT);
        check("background and paused foreground cannot replay storm pulses",host.ticks+host.impacts==before
                && c.starBlastHaptic==0);
        Pause.resume(c);
        for(int frame=0;frame<80;frame++)game.update(DT);
        check("native storm resumes and finishes exactly once",host.ticks==6 && host.impacts==4);
        c.startGame();c.state=GameCore.BONUS;c.starBonus=true;c.stars.begin(0,l);
        c.stars.timer=StarPath.REPORT+StarPath.EXIT;
        for(int frame=0;frame<80;frame++)game.update(DT);
        check("incomplete native exit does not trigger the storm",host.ticks==6 && host.impacts==4);
    }

    private static void starFeedback() {
        for (boolean finalOnly : new boolean[] {false, true}) {
            IOSGame game = game(); Host host = new Host(); game.setHost(host);
            GameCore c = game.core(); Layout l = game.geometry();
            c.startGame(); c.state = GameCore.BONUS; c.starBonus = true; c.starNext = true;
            c.stars.begin(-1, l);
            if (finalOnly) c.stars.collected = (1 << (StarPath.COUNT - 1)) - 1;
            int initial = c.stars.count();
            boolean exact = true;
            for (int frame = 0; frame < 600 && c.starBonus && !c.stars.won; frame++) {
                int target = 0;
                while (target < StarPath.COUNT && (c.stars.collected & (1 << target)) != 0) target++;
                if (target < StarPath.COUNT) c.stars.x = c.stars.starX(target, l);
                int before = c.stars.collected, ticks = host.ticks;
                game.update(DT);
                exact &= host.ticks - ticks == Integer.bitCount(c.stars.collected & ~before);
            }
            check("native haptics match only new stars, final-only=" + finalOnly, exact
                    && host.ticks == c.stars.count() - initial && host.ticks > 0);
            if (finalOnly) check("the final star has a haptic", c.stars.won && host.ticks == 1);
            int ticks = host.ticks;
            game.background(true); game.update(1f); game.update(1f);
            check("background cannot replay star feedback", host.ticks == ticks);
            game.background(false); game.update(DT);
            check("paused foreground has no pending star feedback", host.ticks == ticks && c.starPickups == 0);
        }
    }

    private static void caseBackSwipes() {
        for(float edge:new float[]{.01f,.04f,.96f,.99f})for(int end:new int[]{1,3}) {
            IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
            c.onboarding.saved=Onboarding.SKIPPED;c.openCase();c.caseT=1;c.caseTo(3);
            float x=l.w*edge,y=Showcase.focusCy(l),direction=edge<.5f?1:-1;
            int selected=c.caseIndex;
            game.touch(one(0,7,x,y));
            game.touch(one(2,7,x+direction*l.w*.12f,y));
            game.touch(one(2,7,x+direction*l.w*.30f,y));
            check("back swipe does not move case before system interception "+edge+"/"+end,
                    c.caseIndex==selected && c.caseSlide==0 && c.caseSlideY==0 && !c.caseDragging);
            game.touch(one(end,7,x+direction*l.w*.30f,y));
            check("back swipe release/cancel preserves selection and shelf "+edge+"/"+end,
                    c.caseIndex==selected && c.caseSlide==0 && !c.storyOpen() && !c.caseDragging);
            game.touch(one(0,8,l.w*.5f,y));
            game.touch(one(2,8,l.w*.3f,y));
            check("interior browsing works after edge gesture "+edge+"/"+end,
                    c.caseDragging && c.caseSlide!=0);
            game.touch(one(1,8,l.w*.3f,y));
        }
    }

    private static void caseAndSettings() {
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        tap(game,Showcase.iconCx(l,c.clock),Showcase.iconCy(c, l,c.clock));
        check("collection badge opens display case", c.caseOpen);
        game.touch(one(0,3,l.w/2,Showcase.focusCy(l)));
        game.touch(one(2,3,l.w/2-l.unit*2,Showcase.focusCy(l)));
        check("display case supports shelf drag", c.caseDragging);
        game.touch(one(3,3,l.w/2,Showcase.focusCy(l)));
        check("case cancellation releases shelf", !c.caseDragging);
        game.back();game.update(.5f);
        check("back closes case without starting run", !c.caseOpen && !c.starting());
        tapStart(game);
        for(int i=0;i<180;i++) game.update(DT);
        tap(game,l.w/2,l.hudY);
        check("stage readout opens developer settings", c.settingsOpen);
        game.update(PlayerSettings.PANEL_TIME);
        SettingsUi ui = new SettingsUi(); ui.compute(l);
        int before = c.stage;
        tap(game,(ui.testChipL(2,4)+ui.testChipR(2,4))/2,ui.stageY+ui.stageH/2);
        check("stage chip jumps stage rather than starting frenzy", c.stage==before+1 && c.mode==-1 && c.settingsOpen);
        tap(game,(ui.tabL(1)+ui.tabR(1))/2,ui.tabY+ui.tabH/2);
        check("native settings opens minigames tab", c.settingsTab == SettingsUi.MINIGAMES);
        ui.compute(l,c.settingsTab);
        c.stars.collected = 7;
        tap(game,(ui.testChipL(2,3)+ui.testChipR(2,3))/2,ui.difficultyStepY+ui.testH/2);
        check("native harder control edits saved level without erasing stars", c.stars.wins == 1 && c.stars.collected == 7);
        tap(game,(ui.testChipL(0,3)+ui.testChipR(0,3))/2,ui.difficultyStepY+ui.testH/2);
        check("native easier control edits level", c.stars.wins == 0);
        tap(game,(ui.tabL(0)+ui.tabR(0))/2,ui.tabY+ui.tabH/2);
        ui.compute(l);
        tap(game,ui.closeCx,ui.closeCy);
        game.update(PlayerSettings.PANEL_TIME);
        check("settings close resumes play", !c.settingsOpen);
        c.settingsOpen=true;c.settingsTab=SettingsUi.PROGRESS;ui.compute(l,c.settingsTab);
        tap(game,(ui.testChipL(0,2)+ui.testChipR(0,2))/2,ui.debuffY+ui.testH/2);
        check("native all lands chip enables reachable lands only",LandPicker.count(c)==Lands.playableCount() && !LandPicker.unlocked(c,Cave.LAND));
        tap(game,l.w*.5f,ui.difficultyY+ui.difficultyH/2);
        check("native reset news clears seen status without leaving settings",c.settingsOpen && c.store.loadReleaseSeen().equals(""));
        c.onboarding.learn(c,TutorialSpeech.RESCUE);
        // The old standalone reset action is gone, including stale numeric dispatch.
        SettingsInput.action(c,l,17);
        check("retired swipe reset cannot change tutorial progress",c.settingsOpen
                && c.onboarding.learned(TutorialSpeech.RESCUE));

        c.settingsOpen=false;
        for(int i=0;i<2;i++) {
            c.settingsOpen=true;c.settingsTab=SettingsUi.GENERAL;ui.compute(l,c.settingsTab);
            tap(game,(ui.testChipL(i,2)+ui.testChipR(i,2))/2,ui.debuffY+ui.testH/2);
            check("native debuff chip activates correct effect " + i,!c.settingsOpen
                    && c.debuff==Power.INCOGNITO+i && c.debuffLeft>0f && !c.powerActive());
        }
    }

    private static void debugScenes() {
        IOSGame game = game();
        String before = game.debugStatus();
        game.debugScene("stage:abc"); game.debugScene("unknown");
        check("malformed debug scenes leave the live game intact", before.equals(game.debugStatus()));
        game.debugScene("stage:10");
        check("debug stage uses actual boss setup", game.core().stage==10 && game.core().boss.kind==Boss.SPLITTER);
        game.debugScene("ninja");
        check("debug ninja starts the blade power", game.core().ninja());
        game.debugScene("pause");
        check("debug status exposes scene and pause for native UI assertions",
                game.debugStatus().contains("state=1;") && game.debugStatus().contains("paused=true;"));
        game.debugScene("title");
        check("debug title clears pause", !game.paused() && game.core().state==GameCore.TITLE);
        for(boolean full:new boolean[]{false,true}) {
            game=game();GameCore c=game.core();
            game.debugScene(full?"keyboard:6":"keyboard:4");
            int lives=c.lives,presses=0;
            for(char key:(full?"sdfjkl":"sdkl").toCharArray()) {
                // XCTest can spend seconds waiting for app idleness between events.
                for(int frame=0;frame<60*30;frame++)game.update(DT);
                game.keyDown(key,false);game.keyUp(key);presses++;
                check("keyboard fixture accepts delayed input "+full+":"+key,
                        game.debugStatus().contains("keyboardPresses="+presses+";"));
            }
            check("keyboard fixture stays alive without enemies or pickups "+full,
                    c.state==GameCore.PLAY && c.lives==lives && c.enemies.isEmpty() && c.power==null);
            Pause.open(c);game.keyDown('s',false);game.keyUp('s');
            check("keyboard fixture retains pause gating "+full,
                    game.debugStatus().contains("keyboardPresses="+presses+";"));
            Pause.resume(c);game.keyDown('s',false);game.keyUp('s');
            check("keyboard fixture resumes input "+full,
                    game.debugStatus().contains("keyboardPresses="+(presses+1)+";"));
            game.debugScene("play");
            for(int frame=0;frame<120;frame++)game.update(DT);
            check("normal play restores enemy spawning after keyboard fixture "+full,!c.enemies.isEmpty());
        }
    }

    private static void linkedChord() {
        for (float delay : new float[] {0f, 0.199f, 0.2f, 0.201f}) {
            IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
            c.startGame(); c.jumpToStage(16, l);
            c.stageGap = 0f; c.spawnTimer = 0f; c.powerTimer = 100f;
            game.update(DT);
            GameCore.Enemy a = c.enemies.get(0), b = c.enemies.get(1);
            float ax = c.keyX(l, a.word[0]), ay = c.keyY(l, a.word[0]);
            float bx = c.keyX(l, b.word[0]), by = c.keyY(l, b.word[0]);
            game.touch(one(IOSTouch.ACTION_DOWN, 9, ax, ay));
            check("native first thumb immediately cues partner", a.linkWaiting);
            game.update(delay);
            game.touch(two(IOSTouch.ACTION_POINTER_DOWN, 1, 9, ax, ay, 42, bx, by));
            check("native second thumb obeys 200ms window " + delay,
                    a.destroyed == (delay <= 0.2f) && b.destroyed == (delay <= 0.2f));
        }
    }

    private static void updatePrompt() {
        for(int choice=1;choice<=2;choice++) {
            Mem save=new Mem();save.appVersion="ios:0.1.31:32";
            save.updateState="1\nios:0.1.1:2\n0.1.1\n0,0";save.releaseSeen="old-news";
            IOSGame game=new IOSGame(save,new Ear(),204);game.layout(393,852,0,59,0,34);
            GameCore c=game.core();Layout l=game.geometry();game.update(.4f);
            check("native update opens at suitable title",c.updatePrompt.open);
            tap(game,l.keyX[0],l.keyY[0]);
            check("native title input stays behind update prompt",!c.starting());
            float y=UpdatePrompt.buttonY(l,choice);
            game.touch(one(0,8,l.w*.5f,y));game.touch(one(3,8,l.w*.5f,y));
            check("native cancelled choice keeps prompt pending",c.updatePrompt.pending);
            game.touch(one(0,8,l.w*.5f,y));
            game.touch(two(5,1,8,l.w*.5f,y,9,l.keyX[0],l.keyY[0]));
            game.touch(one(1,8,l.w*.5f,y));
            check("native two-finger choice does not dismiss",c.updatePrompt.pending);
            tap(game,l.w*.5f,y);game.update(.4f);
            check("native choice completes without launching play",!c.updatePrompt.open && !c.starting()
                    && c.releaseNotes.open==(choice==1));
            check("native skip leaves read marker independent",save.releaseSeen.equals(choice==1?ReleaseNotes.VERSIONS[0]:"old-news"));
            game=new IOSGame(save,new Ear(),204);game.layout(393,852,0,59,0,34);c=game.core();l=game.geometry();game.update(.4f);
            check("native acknowledged update does not repeat",!c.updatePrompt.open);
            c.openSettings();c.settingsPage=1;c.settingsTab=SettingsUi.PROGRESS;game.update(.4f);
            SettingsUi ui=new SettingsUi();ui.compute(l,SettingsUi.PROGRESS);
            String seen=save.releaseSeen;
            tap(game,(ui.testChipL(0,2)+ui.testChipR(0,2))*.5f,ui.updatePromptY+ui.testH*.5f);game.update(.4f);
            check("native developer chip re-arms without covering settings",c.updatePrompt.pending && !c.updatePrompt.open
                    && save.releaseSeen.equals(seen));
            game.back();game.update(.4f);game.update(.4f);
            check("native reset prompt appears after settings exit",c.updatePrompt.open);
            game.back();game.update(.4f);
            check("native Back skips only the update prompt",!c.updatePrompt.open && !c.updatePrompt.pending && !c.starting());
            c.openSettings();c.settingsPage=1;c.settingsTab=SettingsUi.PROGRESS;game.update(.4f);
            String reminders=save.storeUpdate;
            tap(game,(ui.testChipL(1,2)+ui.testChipR(1,2))*.5f,ui.updatePromptY+ui.testH*.5f);game.update(.4f);
            check("native update preview waits for settings",c.storeUpdate.preview && !c.updatePrompt.open);
            game.back();game.update(.4f);game.update(.4f);
            check("native store preview opens without a boss victory",c.updatePrompt.open && c.updatePrompt.storeOffer
                    && !ModeSelector.bossUnlocked(c,Boss.SLIME));
            tap(game,l.w*.5f,UpdatePrompt.buttonY(l,choice));game.update(.4f);
            check("native update action reaches host once",game.takeUpdateAction()==(choice==1) && !game.takeUpdateAction());
            check("native preview leaves reminders unchanged",reminders.equals(save.storeUpdate));
            c.openSettings();c.settingsPage=1;c.settingsTab=SettingsUi.PROGRESS;game.update(.4f);
            String reviewHistory=save.reviewPrompt;
            tap(game,(ui.testChipL(0,2)+ui.testChipR(0,2))*.5f,ui.reviewPromptY+ui.testH*.5f);
            check("native review chip waits for settings",c.reviewPrompt.preview && game.takeReviewAction()==0);
            game.back();game.update(.4f);game.update(.4f);
            check("native review preview reaches host exactly once",game.takeReviewAction()==2 && game.takeReviewAction()==0);
            check("native review preview preserves history",reviewHistory.equals(save.reviewPrompt));
            game.reviewAvailable(true);
            check("debug host never automatically requests reviews",!c.reviewPrompt.available);

        }
    }

    private static void releaseAttention() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.releaseMascot.reset(c);game.update(DT);
        tap(game,l.w*.95f,l.h*.55f);
        check("native outside tap keeps unread attention",c.releaseMascot.unread && !c.releaseNotes.open);
        tapStart(game);
        check("native title starts normally with unread notes",c.starting() && c.releaseMascot.unread);
        game=game();c=game.core();l=game.geometry();
        c.releaseMascot.reset(c);game.update(DT);
        tap(game,c.releaseMascot.x(l),c.releaseMascot.y(l));
        check("native steamer tap acknowledges current release",c.releaseNotes.open && !c.releaseMascot.unread
                && c.store.loadReleaseSeen().equals(ReleaseNotes.VERSIONS[0]));
    }

    private static void releaseFeedback() {
        IOSGame game=game();Host host=new Host();game.setHost(host);
        GameCore c=game.core();Layout l=game.geometry();Ear ear=(Ear)c.sound;
        tap(game,c.releaseMascot.x(l),c.releaseMascot.y(l));game.update(DT);
        check("native book opening bloops and ticks once",host.ticks==1 && ear.uiBloops==1);
        tap(game,0,0);game.update(DT);
        check("native opening ignores repeated input",host.ticks==1 && ear.uiBloops==1);
        for(int i=0;i<72;i++) game.update(DT);
        float x=ReleaseNotes.iconX(l,0,0),y=ReleaseNotes.rowY(l,0);
        game.touch(one(0,1,x,y));game.touch(one(2,1,x,y-150f));game.touch(one(1,1,x,y-150f));game.update(DT);
        check("native scrolling has no navigation feedback",host.ticks==1 && ear.uiBloops==1);
        c.releaseNotes.listScroll=0f;tap(game,x,y);game.update(DT);
        check("native item entry bloops and ticks once",host.ticks==2 && ear.uiBloops==2);
        for(int i=0;i<24;i++) game.update(DT);
        game.back();for(int i=0;i<24;i++) game.update(DT);
        tap(game,0,0);game.update(DT);
        check("native outside exit bloops and ticks once",host.ticks==3 && ear.uiBloops==3);
        tap(game,0,0);for(int i=0;i<72;i++) game.update(DT);
        check("native exit animation does not repeat feedback",host.ticks==3 && ear.uiBloops==3);
        tap(game,c.releaseMascot.x(l),c.releaseMascot.y(l));
        for(int i=0;i<72;i++) game.update(DT);
        game.back();game.back();game.update(DT);
        check("native back close has one feedback event",host.ticks==5 && ear.uiBloops==5);
    }
    private static void releaseNotes() {
        try(ReleaseExamples examples=new ReleaseExamples()) { releaseNoteExamples(); }
    }
    private static void releaseNoteExamples() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        game.touch(one(0,1,l.unit*3f,l.dangerY));
        game.touch(one(1,1,l.unit*3f,l.dangerY));
        check("title book opens through native input",c.releaseNotes.open);
        tap(game,l.keyX[0],l.keyY[0]);
        check("native transition blocks title keys",!c.starting() && c.releaseNotes.listing);
        for(int i=0;i<72;i++) game.update(DT);
        float row=ReleaseNotes.rowY(l,0);
        game.touch(one(0,2,l.w*0.5f,row));
        game.touch(one(2,2,l.w*0.5f,row-l.h*0.3f));
        game.touch(one(1,2,l.w*0.5f,row-l.h*0.3f));
        check("native release swipe scrolls without selecting",c.releaseNotes.listing && (c.releaseNotes.listScroll>0f || ReleaseNotes.maxScroll(l)==0f));
        c.releaseNotes.listScroll=Math.max(0f,Math.min(ReleaseNotes.maxScroll(l),ReleaseNotes.rowY(l,2)-(ReleaseNotes.listTop(l)+ReleaseNotes.listBottom(l))*.5f));
        float lastRow=ReleaseNotes.rowY(l,2)-c.releaseNotes.listScroll;
        game.touch(one(0,2,ReleaseNotes.iconX(l,2,0),lastRow));
        game.touch(one(1,2,ReleaseNotes.iconX(l,2,0),lastRow));
        check("native release row opens selected details",!c.releaseNotes.listing && c.releaseNotes.page==2);
        check("native feature selection slides in",c.releaseNotes.pageMoving());
        for(int i=0;i<24;i++) game.update(DT);
        GameCore.Enemy a=c.releaseNotes.demo.enemies.get(0),b=a.link;
        float ax=l.w*.14f+c.releaseNotes.demo.enemyCentreX(a),bx=l.w*.14f+c.releaseNotes.demo.enemyCentreX(b);
        float y=c.releaseNotes.demoTop(l)+a.y;
        game.touch(one(0,3,ax,y));game.update(0.1f);
        game.touch(two(5,1,3,ax,y,4,bx,y));
        check("book pair accepts two native fingers",a.destroyed && b.destroyed && !c.starting());
        game.touch(one(3,3,ax,y));
        game.back();
        check("native back reverses feature slide",c.releaseNotes.pageReturning && c.releaseNotes.open);
        for(int i=0;i<24;i++) game.update(DT);
        check("native feature back keeps release list open",c.releaseNotes.listing && c.releaseNotes.open);
        tap(game,ReleaseNotes.iconX(l,2,0),ReleaseNotes.rowY(l,2)-c.releaseNotes.listScroll);
        for(int i=0;i<24;i++) game.update(DT);
        float scroll=c.releaseNotes.listScroll;
        game.touch(one(0,7,0,0));game.touch(one(3,7,0,0));game.touch(one(1,7,0,0));
        check("native cancelled outside detail tap stays put",!c.releaseNotes.pageMoving());
        game.touch(one(0,7,0,0));
        check("native outside detail press waits for lift",!c.releaseNotes.pageReturning);
        game.touch(one(1,7,0,0));
        check("native outside detail tap reverses page only",c.releaseNotes.pageReturning && !c.releaseNotes.transition.closing && !c.starting());
        for(int i=0;i<24;i++) game.update(DT);
        check("native outside detail tap preserves list and scroll",c.releaseNotes.listing && c.releaseNotes.page==2 && c.releaseNotes.listScroll==scroll);
        tap(game,ReleaseNotes.iconX(l,2,0),ReleaseNotes.rowY(l,2)-scroll);
        for(int i=0;i<24;i++) game.update(DT);
        game.touch(one(0,8,l.w*.82f,c.releaseNotes.closeY(l)));
        game.touch(two(5,1,8,l.w*.82f,c.releaseNotes.closeY(l),9,l.keyX[0],l.keyY[0]));
        game.touch(one(1,8,l.keyX[0],l.keyY[0]));
        check("book closing gesture cannot start a run",c.releaseNotes.open && c.releaseNotes.transition.closing && !c.starting());
        for(int i=0;i<72;i++) game.update(DT);
        check("native exit finishes on the title",!c.releaseNotes.open && !c.starting());
        c.releaseNotes.show(c,l);
        for(int i=0;i<72;i++) game.update(DT);
        game.touch(one(0,10,l.w*.02f,ReleaseNotes.rowY(l,0)));
        check("native outside list tap begins exit",c.releaseNotes.transition.closing && !c.starting());
        for(int i=0;i<72;i++) game.update(DT);
        game.touch(one(2,10,l.keyX[0],l.keyY[0]));
        game.touch(one(1,10,l.keyX[0],l.keyY[0]));
        check("native outside dismiss gesture cannot reach title",!c.releaseNotes.open && !c.starting());
        tapStart(game);
        check("fresh input works after closing the book",c.starting());
    }

    private static void cave() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.startGame();c.jumpToStage(21,l);c.cave.begin(c,true);for(int i=0;i<45;i++)game.update(DT);
        tap(game,CaveSelection.x(l,2),CaveSelection.y(l,2));
        check("native cave selection saves chosen explorer",c.caveChoice==2 && ((Mem)c.store).caveChoice==2);
        for(int i=0;i<55;i++)game.update(DT);
        check("native cave introduction waits after explorer choice",c.stageBanner>0 && c.cave.z==0);
        for(int i=0;i<120;i++)game.update(DT);
        c.cave.phase=Cave.FORK;c.cave.z=c.cave.cameraZ=2f;c.cave.fork=0;
        tap(game,c.cave.branchScreenX(-1,l),c.cave.branchScreenY(-1,l));
        check("native lantern selects a cave route",c.cave.routes[0]==-1 && c.cave.phase==Cave.WALK);
        c.cave.encounter(c,Cave.ROCKS);float x=l.w*.5f,y=c.cave.playerY(l),before=c.cave.traps.targetX;
        game.touch(one(0,17,x,y));game.touch(two(2,0,88,0,0,17,x+30,y));
        check("native cave drag follows stable pointer",c.cave.input.pointer==17 && c.cave.traps.targetX>before);
        game.touch(two(6,0,88,0,0,17,x+30,y));
        check("other native finger cannot end cave drag",c.cave.input.pointer==17);
        game.touch(one(3,17,x+30,y));check("native cancel ends cave drag",c.cave.input.pointer<0);
        Host host=new Host();game.setHost(host);c.cave.effects.takeFeedback();
        c.cave.effects.cue(c,Sfx.CAVE_CRASH,1);game.update(DT);
        check("native cave impact vibrates once",host.ticks==1);
        game.update(DT);check("native cave impact does not repeat",host.ticks==1);
        c.cave.effects.cue(c,Sfx.CAVE_RUMBLE,.5f);Pause.release(c);game.update(DT);
        check("released cave cue cannot vibrate later",host.ticks==1);
    }

    private static void caveMining() {
        IOSGame game=game();GameCore c=game.core();Layout L=game.geometry();
        c.startGame();c.jumpToStage(22,L);c.cave.begin(c,true);CaveInterlude.select(c,true);Interlude.enterBonus(c,L);CaveMining m=c.mining;m.ready=0;
        check("iOS selects requested cave game without rhythm",m.active && !c.band.active);
        for(int load=0;load<5;load++) {
            for(int i=0;i<m.length;i++){int g=m.sequence[i];tap(game,c.keyX(L,g),c.keyY(L,g));}
            for(int frame=0;frame<31;frame++)game.update(DT);
        }
        check("native key taps fill cart after five sequences",m.swipeReady() && m.carts==0);
        for(int g=0;g<6;g++)tap(game,c.keyX(L,g),c.keyY(L,g));
        check("full cart ignores native key taps",m.loads==5 && m.carts==0);
        float x=m.cartX*L.w,y=CaveMiningScreen.cartY(L);
        game.touch(one(IOSTouch.ACTION_DOWN,42,x,y));
        game.touch(two(IOSTouch.ACTION_POINTER_DOWN,1,42,x,y,43,x,y));
        game.touch(two(IOSTouch.ACTION_POINTER_UP,1,42,x,y,43,x,y));
        check("second UIKit finger cannot release cart",m.input.pointer==42);
        game.touch(one(IOSTouch.ACTION_MOVE,42,x-L.w*.20f,y));
        check("UIKit swipe sends cart left and saves progress",m.phase==CaveMining.PUSH && m.direction==-1
                && m.carts==1 && ((Mem)c.store).mineCarts==1);
        game.touch(one(IOSTouch.ACTION_UP,42,x-L.w*.20f,y));
        check("lifting cannot dispatch again",m.carts==1);
        game.background(true);check("background releases minecart pointer",m.input.pointer<0);
    }

    private static void caveCart() {
        IOSGame game=game();GameCore c=game.core();Layout L=game.geometry();
        c.startGame();c.jumpToStage(21,L);c.cave.begin(c,true);Interlude.enterBonus(c,L);CaveCart m=c.cart;m.ready=0;
        check("iOS selects requested cave game without rhythm",m.active && !c.band.active);
        float x=L.w*.22f,y=StarScreen.sliderY(L);
        game.touch(one(IOSTouch.ACTION_DOWN,42,x,y));
        check("Star Path slider leans left",m.intent<0);
        game.touch(two(IOSTouch.ACTION_POINTER_DOWN,1,42,x,y,43,x,y));
        game.touch(two(IOSTouch.ACTION_POINTER_UP,1,42,x,y,43,x,y));
        check("second UIKit finger cannot release cart",m.input.pointer==42);
        game.touch(one(IOSTouch.ACTION_MOVE,42,L.w*.78f,y));
        check("UIKit drag leans right",m.intent>0);
        game.touch(one(IOSTouch.ACTION_UP,42,L.w*.78f,y));
        check("lifting keeps slider lean",m.input.pointer<0 && m.intent>0);
        game.touch(one(IOSTouch.ACTION_DOWN,44,x,y));
        game.background(true);check("background releases minecart pointer",m.input.pointer<0 && m.intent==0);
    }


    private static void townNavigation() {
        IOSGame game=game(); GameCore c=game.core(); Layout l=game.geometry();
        c.openTown();
        check("native fresh save cannot enter hidden town",!c.townOpen);
        c.collected=Collect.add(c.collected,Collect.BOSS_FIRST);
        c.collectionCounts[Collect.BOSS_FIRST]=1;
        c.landSeen=2;
        c.openTown(); c.town.dialogue=Town.TALK_NONE;
        for(int i=0;i<20;i++)game.update(DT);
        check("native town opens after first earned unlock",c.townOpen && game.handlesBack());
        float before=c.town.path;
        game.touch(one(0,42,StarScreen.sliderRight(l),StarScreen.sliderY(l)));
        for(int i=0;i<12;i++)game.update(DT);
        check("native town slider moves dumpling along path",c.town.path>before);
        game.touch(one(3,42,0,0));
        check("native cancellation clears town steering",c.town.steer==0);
        game.background(true);float stopped=c.town.path;
        game.update(1f);game.background(false);
        check("native background freezes town travel",c.town.path==stopped);
        game.back();
        for(int i=0;i<40;i++)game.update(DT);
        check("native back leaves town without launching combat",!c.townOpen && c.state==GameCore.TITLE);
    }

    private static void bossDeathFeedback() {
        for (int kind = 0; kind < Boss.COUNT; kind++) {
            IOSGame game = game(); GameCore c = game.core();
            Host host = new Host(); game.setHost(host);
            c.startGame(); c.stage = Boss.EVERY; c.enemies.clear();
            c.boss.begin(kind, c.stage, c.rnd); c.boss.intro = 0f;
            c.boss.beaten = true; c.boss.leaveT = Boss.LEAVE;
            game.update(DT);
            check("iOS boss death begins with a heavy impact " + kind, host.impacts == 1);
            game.background(true);
            for (int i = 0; i < 10; i++) game.update(DT);
            check("background cannot replay death feedback " + kind, host.impacts == 1 && host.ticks == 0);
            game.background(false); Pause.resume(c);
            for (int i = 0; i < 200; i++) game.update(DT);
            int impacts=kind==Boss.SLIME?3:2,ticks=kind==Boss.SLIME?12:3;
            check("iOS dispatches all death beats once " + kind, host.impacts == impacts && host.ticks == ticks);
            c.boss.leave(); game.update(DT);
            check("iOS death feedback ends with the boss " + kind, host.impacts == impacts && host.ticks == ticks);
        }

    }

    private static void playthroughExport() {
        Mem save=new Mem();save.playLog="";
        IOSGame game=new IOSGame(save,new Ear(),220);game.layout(393,852,0,59,0,34);
        GameCore c=game.core();c.startGame();c.settingsOpen=true;c.settingsPage=1;c.settingsTab=SettingsUi.GENERAL;
        SettingsUi ui=new SettingsUi();ui.compute(game.geometry(),SettingsUi.GENERAL);
        tap(game,game.geometry().w*.5f,ui.playthroughY+ui.testH*.5f);
        String log=game.takePlaythroughExport();
        check("native export chip supplies structured playthrough snapshot",log!=null && log.contains("export_snapshot") && log.contains("run_start"));
        check("native export is one-shot",game.takePlaythroughExport()==null);
    }

    private static void landBonuses() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        Host host=new Host();game.setHost(host);
        c.startGame();c.onboarding.clear();c.onboarding.saved=c.onboarding.savedPowers=-1;
        c.stageBanner=c.stageGap=c.startFade=0;c.enemies.clear();
        c.devLandBonuses=true;c.landBonus.update(c,1);
        GameCore.Enemy word=add(c,l,new int[]{0,0},l.dangerY-l.enemyR*2);
        float x=LandBonus.x(c,l),y=LandBonus.y(c,l),kx=c.keyX(l,0),ky=c.keyY(l,0);
        int score=c.score;
        c.landBonus.age=c.landBonus.delay+LandBonus.BUBBLE_RISE;
        y=LandBonus.y(c,l);c.skyClock+=6;
        tap(game,x,y);
        check("native old bonus position cannot collect after scrolling",c.score==score);
        y=LandBonus.y(c,l);
        game.touch(one(0,7,x,y));
        check("native bonus tap awards points and haptic",c.score==score+LandBonus.POINTS && host.ticks==1);
        game.touch(two(5,1,7,x,y,19,kx,ky));
        check("second thumb can score while bonus finger is held",word.pos==1 && host.ticks==2);
        game.touch(two(6,1,7,x,y,19,kx,ky));
        game.touch(one(2,7,x,y-l.enemyR*3));game.touch(one(1,7,x,y-l.enemyR*3));
        check("bonus finger cannot accidentally spend rescue",!c.pushUsed);
        c.openSettings();c.settingsPage=1;c.settingsTab=SettingsUi.GENERAL;
        c.preferences.updatePanel(c,PlayerSettings.PANEL_TIME);
        SettingsUi ui=new SettingsUi();ui.compute(l,SettingsUi.GENERAL);
        tap(game,l.w*.5f,ui.landBonusY+ui.testH*.5f);
        check("native developer chip switches bonus override off",!c.devLandBonuses);
        tap(game,l.w*.5f,ui.landBonusY+ui.testH*.5f);
        check("native developer chip switches bonus override on",c.devLandBonuses);
    }

    public static void main(String[] args) {
        landBonuses();
        playthroughExport();
        rainbowCatGestures();
        cloudSaveUi();
        alligatorSwipes();
        keyboardInput();
        keyboardPractice();
        bossSummaryScroll();
        onboarding();
        powerGuidanceInput();
        townNavigation();
        slowRunIntro();
        starterInput();
        caveMining();
        caveCart();

        bossDeathFeedback();
        appActions();
        playerSettings();
        bossRetryInput();gameOverDismissal();
        cave();
        highScores();leaderboardNavigation();leaderboardNotifications();notificationPreview();
        updatePrompt(); releaseAttention(); releaseNotes(); releaseFeedback(); packets(); titleAndLifecycle(); starsAndLand(); starFeedback(); starCompletionStorm(); bossOwnership(); ninjaHistory();
        steamerAndPanic(); forgivingRescue(); caseBackSwipes(); caseAndSettings(); storyDumplingInput(); outfitDragOff(); outfitFeedback(); outfitShake(); firstTitleEntry(); modeSelector(); survival();
        debugScenes(); headToHead(); swampReplay(); linkedChord();
        System.out.println("iOS input: " + pass + " passed, " + fail + " failed");
        if (fail != 0) throw new AssertionError("iOS input regressions");
    }

    private static void swampReplay() {
        IOSGame game=game();GameCore original=game.core();
        int state=original.state;float clock=original.skyClock;
        game.debugScene("profile:swamp");
        for(int i=0;i<36*60+2;i++)game.update(1f/60f);
        check("isolated swamp replay loops without player input",game.debugStatus().contains("loop=1")
                && game.debugStatus().contains("stage=21"));
        check("swamp replay leaves player game untouched",game.core()==original
                && original.state==state && original.skyClock==clock);
        game.debugScene("title");
        check("normal scene exits swamp replay",!game.debugStatus().contains("swamp-replay"));
    }

    private static void keyboardInput() {
        for (boolean full : new boolean[]{false, true}) {
            for (int g = 0; g < 6; g++) {
                IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
                c.startGame(); c.onboarding.clear(); c.runFullRoster = full; c.stageBanner = 0;
                c.enemies.clear();
                GameCore.Enemy word = add(c, l, new int[]{g, g}, l.playTop + 80);
                char key = "sdfjkl".charAt(g);
                boolean active = Roster.active(full, g);
                check("hardware mapping consumes only visible keys " + full + ":" + key,
                        game.keyDown(key, false) == active);
                check("hardware press advances the matching word " + full + ":" + key,
                        word.pos == (active ? 1 : 0));
                game.keyDown(key, false); game.keyDown(key, true);
                check("held key cannot advance twice " + full + ":" + key, word.pos == (active ? 1 : 0));
                game.keyUp(key); game.keyDown(key, false);
                check("release permits next press " + full + ":" + key, word.pos == (active ? 2 : 0));
            }
        }
        IOSGame game = game(); GameCore c = game.core(); Layout l = game.geometry();
        Host host = new Host(); game.setHost(host);
        c.startGame(); c.onboarding.clear(); c.runFullRoster = false;
        check("unrelated keys pass through", !game.keyDown('x', false));
        check("four-key deck excludes F and J", !game.keyDown('f', false) && !game.keyDown('j', false));
        c.runFullRoster = true;
        check("new roster mapping applies immediately", game.keyDown('f', false) && host.ticks == 1);
        game.keyUp('f');
        for (int gate = 0; gate < 9; gate++) {
            switch (gate) {
                case 0: c.paused = true; break;
                case 1: c.settingsOpen = true; break;
                case 2: c.releaseNotes.open = true; break;
                case 3: c.highScoreScreen.open = true; break;
                case 4: c.onboarding.briefing = true; break;
                case 5: c.onboarding.rescueGuide = true; break;
                case 6: c.rosterSceneT = 1; break;
                case 7: c.state = GameCore.OVER; break;
                case 8: game.background(true); break;
            }
            game.keyDown('s', false); game.keyUp('s');
            check("blocked keyboard cannot reach gameplay " + gate, host.ticks == 1);
            c.paused = c.settingsOpen = c.releaseNotes.open = c.highScoreScreen.open = false;
            c.onboarding.clear(); c.rosterSceneT = 0; c.state = GameCore.PLAY;
            game.background(false);
        }
        c.paused = false;
        game.keyDown('s', false); game.cancelKeyboard(); game.keyDown('s', false);
        check("disconnect releases held keys", host.ticks == 3);
        game.background(true); game.background(false); Pause.resume(c);
        game.keyDown('s', false);
        check("background releases held keys", host.ticks == 4);
        game.keyUp('s');
        game.keyDown('d', true);
        check("repeat after lifecycle reset stays ignored", host.ticks == 4);
        game.debugScene("steamer"); c.onboarding.clear();
        game.keyDown('k', false);
        check("steamer accepts physical deck key", host.ticks == 5);
    }

    private static void keyboardPractice() {
        for(boolean full:new boolean[]{false,true}) {
          for(int lesson:new int[]{Onboarding.CORE,Onboarding.STEAMER,Onboarding.CART,Onboarding.MINE,Onboarding.SLIME}) {
            IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
            c.startGame();c.onboarding.clear();c.runFullRoster=full;
            c.onboarding.begin(c,lesson,l);
            GameCore q=c.onboarding.practice;
            c.onboarding.sceneWait=0;c.onboarding.briefing=false;
            if(lesson==Onboarding.STEAMER)q.bonusTimer=q.bonusRollEnd;
            if(lesson==Onboarding.MINE)q.mining.ready=0;
            for(int g=0;g<6;g++) {
                if(!Roster.active(full,g))continue;
                q.keyPress[g]=0;
                char key="sdfjkl".charAt(g);
                boolean active=q.keyActive(g);
                game.keyDown(key,false);
                check("keyboard respects practice key availability "+lesson+":"+full+":"+g,
                        (q.keyPress[g]>0)==active);
                check("practice keyboard leaves live deck untouched",c.keyPress[g]==0);
                q.keyPress[g]=0;game.keyDown(key,false);game.keyDown(key,true);
                check("practice suppresses held and repeat keys",q.keyPress[g]==0);
                game.keyUp(key);
            }
            if(lesson==Onboarding.STEAMER) {
                int hits=q.steamer.hits;
                for(int i=0;i<2;i++) {
                    char key="sdfjkl".charAt(q.steamer.wanted());
                    game.keyDown(key,false);game.keyUp(key);
                }
                check("keyboard alternating pair scores in Steamer tutorial",q.steamer.hits>hits);
            }
            c.onboarding.briefing=true;q.keyPress[0]=0;
            game.keyDown('s',false);game.keyUp('s');
            check("practice explanation gates keyboard",q.keyPress[0]==0);
            c.onboarding.briefing=false;c.onboarding.success=1;
            game.keyDown('s',false);game.keyUp('s');
            check("practice completion gates keyboard",q.keyPress[0]==0);
          }
        }
        IOSGame game=game();GameCore c=game.core();c.onboarding.clear();
        game.keyDown('s',false);game.keyUp('s');
        check("title keyboard starts game",c.starter.open || c.starting());
        game=game();c=game.core();c.onboarding.clear();c.state=GameCore.OVER;c.time=100;
        game.keyDown('k',false);game.keyUp('k');
        check("settled game over keyboard returns to title",c.returnFade>0 || c.state==GameCore.TITLE);
        game=game();c=game.core();game.debugScene("stars");c.onboarding.clear();
        game.keyDown('s',false);game.keyUp('s');
        check("star flight has no tappable deck keys",c.keyPress[0]==0);
    }

    private static void onboarding() {
        Mem store=new Mem();store.tutorials=0;
        IOSGame game=new IOSGame(store,new Ear(),114);game.layout(393,852,0,59,0,34);
        GameCore c=game.core();Layout l=game.geometry();c.startGame();game.update(DT);
        check("native fresh run has no upfront tutorial",c.onboarding.practice==null);
        Host tutorialHost=new Host();game.setHost(tutorialHost);
        c.onboarding.begin(c,Onboarding.CORE,l);
        GameCore q=c.onboarding.practice;
        tap(game,q.keyX(l,0),q.keyY(l,0));game.update(DT);
        check("native explanation blocks gameplay keys",c.onboarding.briefing && c.onboarding.word.pos==0);
        check("blocked tutorial key is haptically quiet",tutorialHost.ticks==0);
        tap(game,l.w*.5f,TutorialSpeech.buttonY(l));
        check("native invisible continue cannot skip companion arrival",c.onboarding.briefing && c.onboarding.bubbleProgress()==0);
        tutorialAwaitBubble(game);
        game.touch(one(0,42,l.w*.5f,TutorialSpeech.buttonY(l)));
        game.background(true);game.background(false);game.back();
        game.touch(one(1,42,l.w*.5f,TutorialSpeech.buttonY(l)));
        check("background cancels explanation button press",c.onboarding.briefing);
        tutorialContinue(game);
        int tutorialTicks=tutorialHost.ticks;
        tap(game,q.keyX(l,0),q.keyY(l,0));game.update(DT);
        check("native tutorial key gives one haptic",tutorialHost.ticks==tutorialTicks+1);
        game.update(DT);
        check("tutorial release and frame do not repeat key haptic",tutorialHost.ticks==tutorialTicks+1);
        for(int i=0;i<60 && c.onboarding.step==0;i++)game.update(DT);
        check("native character key advances introduction",c.onboarding.step==1 && c.hits==0);
        game.background(true);float age=c.onboarding.age;game.update(60);
        check("background freezes tutorial",c.paused && c.onboarding.age==age);
        game.background(false);game.back();
        tutorialContinue(game);
        for(int key:new int[]{1,4,0}) { tap(game,q.keyX(l,key),q.keyY(l,key));game.update(DT); }
        for(int i=0;i<120;i++)game.update(DT);
        check("native controls finish core lesson",(store.tutorials&Onboarding.CORE)!=0 && c.onboarding.practice==null);
        steamerTutorialFeedback();
        bossGuidanceInput();
        starGuidanceInput();
        collectionGuidanceInput();

        c.onboarding.begin(c,Onboarding.MINE,l);q=c.onboarding.practice;
        for(int i=0;i<600 && !q.mining.swipeReady();i++) {
            tutorialContinue(game);
            if(q.mining.digging()) { int key=q.mining.sequence[q.mining.pos];tap(game,q.keyX(l,key),q.keyY(l,key)); }
            game.update(DT);
        }
        tutorialContinue(game);
        float x=q.mining.cartX*l.w,y=CaveMiningScreen.cartY(l);
        game.touch(one(0,19,x,y));game.background(true);game.background(false);game.back();
        game.touch(one(2,19,x+l.w*.25f,y));
        check("background cancels stale mine lesson drag",q.mining.carts==0 && q.mining.input.pointer<0);
        game.touch(one(0,27,x,y));
        game.touch(two(5,1,27,x,y,52,x,y));
        game.touch(two(2,0,52,x-l.w*.3f,y,27,x,y));
        check("second tutorial pointer cannot dispatch cart",q.mining.carts==0);
        game.touch(one(2,27,x+l.w*.25f,y));game.touch(one(1,27,x+l.w*.25f,y));game.update(DT);
        check("native mine swipe completes practice without saving a cart",c.onboarding.success>0 && store.mineCarts==0);

        c.onboarding.begin(c,Onboarding.SLIME,l);q=c.onboarding.practice;
        for(int i=0;i<600 && !q.boss.hasGlob();i++) {
            tutorialContinue(game);
            if(q.boss.open()) { int key=q.boss.chainLetter();tap(game,q.keyX(l,key),q.keyY(l,key)); }
            game.update(DT);
        }
        tutorialContinue(game);
        int glob=0;while(glob<Boss.ELEMS && q.boss.etype[glob]!=Boss.E_GLOB)glob++;
        check("native slime chain produces glob",glob<Boss.ELEMS);
        if(glob<Boss.ELEMS) {
            x=q.boss.ex[glob];y=q.boss.ey[glob];game.touch(one(0,31,x,y));
            game.touch(new IOSTouch(2,0,new int[]{31},new float[]{l.w*.5f},new float[]{y},
                    new float[][]{{l.w*.5f},{-l.w*.2f}},new float[][]{{y},{y}}));
            game.update(DT);
            check("historical drag samples finish slime practice",c.onboarding.success>0);
        }
        c.onboarding.begin(c,Onboarding.CART,l);
        tap(game,l.w*.84f,Onboarding.skipY(l));
        check("native Skip consumes whole gesture",c.onboarding.practice==null && !c.onboarding.ownsTouch
                && (store.tutorials&Onboarding.CART)!=0 && (store.tutorials&Onboarding.SKIPPED)==0 && c.score==0);
        PlayerSettings.open(c);game.update(PlayerSettings.PANEL_TIME);
        tap(game,(PlayerSettings.tabEdge(l,1)+PlayerSettings.tabEdge(l,2))*.5f,
                PlayerSettings.top(l)+PlayerSettings.unit(l)*4f);
        check("native Settings opens Progress",c.settingsPage==PlayerSettings.SERVICES_PAGE);
        tap(game,l.w*.5f,PlayerSettings.tutorialY(l));
        check("native Settings resets tutorials without clearing progress",store.tutorials==0 && !c.onboarding.learned(TutorialSpeech.RESCUE) && c.settingsOpen);
    }
    private static void steamerTutorialFeedback() {
        Mem save=new Mem();save.tutorials=save.powerTutorials=0;
        IOSGame game=new IOSGame(save,new Ear(),238);game.layout(393,852,0,59,0,34);
        Host host=new Host();game.setHost(host);
        GameCore c=game.core();Layout l=game.geometry();c.startGame();
        c.onboarding.begin(c,Onboarding.STEAMER,l);GameCore q=c.onboarding.practice;
        tap(game,q.keyX(l,0),q.keyY(l,0));
        check("Steamer reveal blocks key haptics",host.ticks==0);
        for(int i=0;i<300 && (c.onboarding.sceneWait>0 || q.bonusRolling());i++)game.update(DT);
        tap(game,q.keyX(l,q.steamer.wanted()),q.keyY(l,q.steamer.wanted()));
        check("Steamer explanation blocks key haptics",host.ticks==0);
        tutorialContinue(game);
        int key=q.steamer.wanted();
        tap(game,q.keyX(l,key),q.keyY(l,key));
        check("Steamer tutorial tap vibrates immediately once",host.ticks==1 && q.keyPress[key]>0);
        game.update(DT);game.background(true);game.background(false);game.back();game.update(DT);
        check("Steamer haptic cannot replay on frame or resume",host.ticks==1);
        for(int i=0;i<80 && !q.bonusSwipeReady();i++) {
            key=q.steamer.wanted();tap(game,q.keyX(l,key),q.keyY(l,key));game.update(DT);
        }
        tutorialContinue(game);
        int ticks=host.ticks;float y=Screens.steamerLidY(q,l);
        game.touch(one(0,238,l.w*.5f,y));
        game.touch(one(2,238,l.w*.5f,y-l.h*.6f));
        game.touch(one(2,238,l.w*.5f,y-l.h*.65f));
        game.touch(one(1,238,l.w*.5f,y-l.h*.65f));
        check("Steamer lid win gives one haptic despite repeated move samples",q.bonusPrizeWon() && host.ticks==ticks+1);
    }

    private static void tutorialContinue(IOSGame game) {
        int message=game.core().onboarding.speech;
        for(int i=0;i<12 && game.core().onboarding.briefing && game.core().onboarding.speech==message;i++) {
            tutorialAwaitBubble(game);
            tap(game,game.geometry().w*.5f,TutorialSpeech.buttonY(game.geometry()));
        }
    }
    private static void tutorialAwaitBubble(IOSGame game) {
        for(int i=0;i<40 && game.core().onboarding.briefing && game.core().onboarding.bubbleProgress()<1;i++)game.update(DT);
    }
    private static void storyDumplingInput() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        int chosen=Showcase.across(0,1);c.collected=1L | (1L<<chosen);c.caseIndex=0;c.openCase();
        for(int i=0;i<60;i++)game.update(DT);
        float x=l.w*.5f+Showcase.step(l),y=Showcase.focusCy(l);
        game.touch(one(0,1,x,y));game.touch(one(3,1,x,y));
        check("cancelled tile tap cannot open a story",!c.storyOpen() && c.caseIndex==0);
        tap(game,x,y);
        check("native neighbour tap centers and opens story in one gesture",c.story==chosen && c.caseIndex==chosen);
        for(int i=0;i<90;i++)game.update(DT);
        float age=c.storyT;
        tap(game,Storybook.heroX(c,l),Storybook.heroY(c,l));
        check("native featured-dumpling tap reacts without dismissing",c.story==chosen && c.storyPulse==0f && c.storyT==age);
        tap(game,l.w*.02f,l.h*.40f);
        check("native popup starts modal return",c.storyOpen() && c.wardrobe.screen.exiting);
        tap(game,l.w*.02f,l.h*.40f);game.back();
        for(int frame=0;frame<50;frame++)game.update(DT);
        check("native popup tap still dismisses without starting a run",!c.storyOpen() && c.caseOpen && !c.starting());
        c.caseIndex=0;c.caseSlide=c.caseSlideY=0;
        game.touch(one(0,2,x,y));game.touch(one(2,2,x-l.unit*2,y));game.touch(one(1,2,x-l.unit*2,y));
        check("shelf drag does not accidentally open a story",!c.storyOpen() && !c.caseDragging);
        c.caseOpen=true;c.caseIndex=0;c.collected=Collect.add(c.collected,0);c.openStory();
        check("native story includes inline wardrobe",c.wardrobe.screen.open && c.storyOpen());
        c.wardrobe.developer(c,1);c.storyT=2;
        WardrobeScreen ui=c.wardrobe.screen;ui.trayT=1;
        float cardY=WardrobeToybox.itemY(ui,l,Accessories.count(ui.slot),0);
        tap(game,WardrobeToybox.itemX(ui,l,Accessories.count(ui.slot),0),cardY);
        check("native accessory tap saves immediately",c.wardrobe.equipped(0,Accessories.HAT)==0 && c.storyOpen());
        check("native tap starts accessory arrival",ui.flight.hidesIncoming());
        for(int frame=0;frame<35;frame++)game.update(DT);
        check("native accessory arrival reveals saved outfit",!ui.flight.active() && c.wardrobe.equipped(0,Accessories.HAT)==0);
        c.wardrobe.screen.danceT=3;c.storyPulse=2;
        c.wardrobe.screen.choose(c,10+Accessories.GLASSES);
        c.wardrobe.screen.picking.capture(c,l);
        float[] wornHat=c.wardrobe.screen.picking.targets[Accessories.HAT];
        tap(game,(wornHat[0]+wornHat[4])*.5f,(wornHat[1]+wornHat[5])*.5f);
        check("native worn hat opens its category without removing",c.wardrobe.screen.slot==Accessories.HAT
                && c.wardrobe.equipped(0,Accessories.HAT)==0 && c.storyOpen());
        ui.trayT=1;cardY=WardrobeToybox.itemY(ui,l,Accessories.count(ui.slot),1);
        game.touch(one(0,4,WardrobeToybox.itemX(ui,l,Accessories.count(ui.slot),1),cardY));
        game.touch(one(2,4,Storybook.heroX(c,l),Storybook.heroY(c,l)));
        game.touch(one(1,4,Storybook.heroX(c,l),Storybook.heroY(c,l)));
        check("native drag equips without dismissing story",c.wardrobe.equipped(0,Accessories.HAT)==1 && c.storyOpen());
        ui.choose(c,10+Accessories.MASK);ui.trayT=1;
        float ribbonX=WardrobeToybox.itemX(ui,l,4,1),ribbonY=WardrobeToybox.itemY(ui,l,4,1);
        game.touch(one(0,5,ribbonX,ribbonY));game.update(.1f);
        game.touch(one(2,5,ribbonX-l.w*.3f,ribbonY));
        game.touch(one(1,5,ribbonX-l.w*.3f,ribbonY));
        for(int i=0;i<60;i++)game.update(DT);
        check("native horizontal swoosh reveals next style without equipping",ui.scroll==1 && !ui.dragging && c.wardrobe.equipped(0,Accessories.MASK)<0 && c.storyOpen());
        tap(game,WardrobeToybox.itemX(ui,l,4,3),WardrobeToybox.itemY(ui,l,4,3));
        check("native tap after swoosh equips revealed style",c.wardrobe.equipped(0,Accessories.MASK)==Accessories.item(Accessories.MASK,3));
        tap(game,l.w*.02f,l.h*.4f);
        for(int frame=0;frame<50;frame++)game.update(DT);
        check("native dismissal closes inline wardrobe",!c.wardrobe.screen.open && !c.storyOpen() && !c.starting());

    }

    private static void outfitDragOff() {
        IOSGame game=game();GameCore c=game.core();Layout l=game.geometry();
        c.collected=1;c.wardrobe.developer(c,1);c.wardrobe.equip(c,Accessories.item(Accessories.HAT,0),0);
        c.caseOpen=true;c.caseIndex=0;c.openStory();c.storyT=2;c.storyPulse=2;
        WardrobeScreen ui=c.wardrobe.screen;ui.picking.capture(c,l);
        float[] hat=ui.picking.targets[Accessories.HAT];float x=(hat[0]+hat[4])*.5f,y=(hat[1]+hat[5])*.5f;
        tap(game,x,y);check("native worn tap selects category",ui.slot==Accessories.HAT && c.wardrobe.equipped(0,Accessories.HAT)>=0);
        game.touch(one(0,42,x,y));game.touch(one(2,42,l.w*.02f,l.h*.94f));
        check("native worn drag does not dismiss story",ui.dragging && c.storyOpen());
        game.touch(one(1,42,l.w*.02f,l.h*.94f));
        check("native worn drop removes without closing story",c.wardrobe.equipped(0,Accessories.HAT)<0 && c.storyOpen() && !ui.dragging);
    }

    private static void outfitFeedback() {
        IOSGame game=game();GameCore c=game.core();Host host=new Host();game.setHost(host);Layout l=game.geometry();
        c.collected=1;c.wardrobe.developer(c,1);c.caseOpen=true;c.caseIndex=0;c.openStory();c.storyT=2;
        WardrobeScreen ui=c.wardrobe.screen;ui.update(c,1);
        tap(game,WardrobeToybox.categoryX(l,Accessories.HAT),WardrobeToybox.categoryY(l));game.update(DT);
        check("native accessory category haptic",host.ticks==1);
        ui.trayT=1;tap(game,WardrobeToybox.itemX(ui,l,Accessories.count(ui.slot),1),WardrobeToybox.itemY(ui,l,Accessories.count(ui.slot),1));game.update(DT);
        check("native accessory selection haptic",host.ticks==2);
        game.update(DT);check("wardrobe feedback is not replayed",host.ticks==2);
    }

    private static void outfitShake() {
        IOSGame game=game();GameCore c=game.core();Host host=new Host();game.setHost(host);
        c.collected=1;c.wardrobe.developer(c,1);
        check("native shake outside editor ignored",!game.shakeOutfit());
        c.caseOpen=true;c.caseIndex=0;c.openStory();c.storyT=2;c.wardrobe.screen.update(c,1);
        check("native shake equips and gives feedback",game.shakeOutfit() && host.ticks==1 && c.wardrobe.equipped(0,0)>=0);
        check("native repeated shake blocked",!game.shakeOutfit() && host.ticks==1);
        c.wardrobe.screen.update(c,2);game.background(true);byte[] before=c.progress.snapshot();
        check("background motion cannot change outfits",!game.shakeOutfit() && java.util.Arrays.equals(before,c.progress.snapshot()));
        game.background(false);c.paused=false;c.closeStory();
        check("shake after leaving editor ignored",!game.shakeOutfit());
    }

    private static void collectionGuidanceInput() {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        Ear ear=new Ear();IOSGame game=new IOSGame(store,ear,114);game.layout(393,852,0,59,0,34);
        GameCore c=game.core();Layout l=game.geometry();c.startGame();c.collected=store.collected=1;c.collectTotal=store.collectTotal=2;c.toTitle();
        for(int i=0;i<120 && !c.onboarding.briefing;i++)game.update(DT);
        tap(game,Showcase.iconCx(l,c.clock),Showcase.iconCy(c, l,c.clock));
        check("collection explanation blocks taps through to title",c.onboarding.briefing && !c.caseOpen);
        tutorialContinue(game);tap(game,Showcase.iconCx(l,c.clock),Showcase.iconCy(c, l,c.clock));
        for(int i=0;i<120 && !c.onboarding.briefing;i++)game.update(DT);
        check("real case tap advances to story instruction",c.caseOpen && c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.STORIES);
        tutorialAwaitBubble(game);
        float x=l.w*.5f,y=TutorialSpeech.buttonY(l);
        game.touch(one(0,42,x,y));game.touch(one(3,42,x,y));game.touch(one(1,42,x,y));
        check("cancelled collection continue stays on its instruction",c.onboarding.briefing && !c.storyOpen());
        tutorialContinue(game);tap(game,l.w*.5f,Showcase.focusCy(l));game.update(DT);
        check("real focused-dumpling tap opens narrated story and learns lesson",c.storyOpen()
                && ear.narrations==1 && c.onboarding.learned(TutorialSpeech.STORIES) && !c.onboarding.titleGuide);
    }
    private static void starGuidanceInput() {
        Mem store=new Mem();store.tutorials=0;
        IOSGame game=new IOSGame(store,new Ear(),114);game.layout(393,852,0,59,0,34);
        GameCore c=game.core();Layout l=game.geometry();c.startGame();c.starNext=true;Interlude.enterBonus(c,l);
        game.update(DT);float timer=c.stars.timer,x=c.stars.x,y=StarScreen.sliderY(l);
        check("native Star Path reveals its course before explanation",c.onboarding.starGuide
                && c.onboarding.sceneWait>0 && !c.onboarding.briefing);
        game.touch(one(0,42,x,y));game.touch(one(2,42,x+l.unit*3,y));game.touch(one(1,42,x+l.unit*3,y));
        game.update(Onboarding.SCENE_REVEAL*.5f);
        check("native Star Path reveal blocks flight controls",c.onboarding.sceneWait>0
                && !c.onboarding.briefing && !c.stars.dragging && c.stars.timer==timer && c.stars.x==x);
        for(int frame=0;frame<120 && c.onboarding.sceneWait>0;frame++)game.update(DT);
        game.touch(one(0,42,x,y));game.touch(one(2,42,x+l.unit*3,y));game.touch(one(1,42,x+l.unit*3,y));
        game.update(DT);
        check("native Star Path explanation blocks flight controls",c.onboarding.briefing
                && c.onboarding.sceneWait==0 && !c.stars.dragging
                && c.onboarding.practice==null && c.stars.timer==timer && c.stars.x==x);
        tutorialContinue(game);
        game.touch(one(0,42,x,y));game.touch(one(2,42,x+l.unit*3,y));
        check("native tutorial immediately steers actual Star Path",c.stars.dragging && c.stars.x>x
                && c.stars.steered && c.onboarding.practice==null);
        game.background(true);game.background(false);game.back();
        check("background releases real tutorial flyer",!c.stars.dragging && !c.stars.left && !c.stars.right);
        game.touch(one(0,43,c.stars.x,y));
        for(int frame=0;frame<600 && c.stars.count()==0;frame++) {
            game.touch(one(2,43,c.stars.starX(0,l),y));game.update(DT);
        }
        game.update(DT);game.touch(one(1,43,c.stars.x,y));
        check("native star pickup finishes instruction without restarting course",c.stars.count()>0
                && c.onboarding.learned(TutorialSpeech.STARS) && !c.onboarding.starGuide
                && c.stars.timer<timer && c.onboarding.practice==null);
    }
    private static void powerGuidanceInput() {
        {
            Mem store=new Mem();store.tutorials=store.powerTutorials=0;
            IOSGame game=new IOSGame(store,new Ear(),114);game.layout(393,852,0,59,0,34);
            GameCore c=game.core();Layout l=game.geometry();c.startGame();c.stage=6;c.spawnTimer=9999;
            c.enemies.clear();Power p=c.power=new Power();p.effect=Power.NINJA;
            p.x=l.w*.5f;p.y=l.playTop+l.enemyR*4;game.update(DT);
            tap(game,p.x,p.y);
            check("native pickup popup prevents collecting through explanation",!p.hit
                    && c.onboarding.briefing && !c.onboarding.learned(TutorialSpeech.POWER_PICKUP));
            tutorialAwaitBubble(game);
            float x=l.w*.5f,y=TutorialSpeech.buttonY(l);
            game.touch(one(0,42,x,y));game.background(true);game.background(false);game.back();
            game.touch(one(1,42,x,y));
            check("background cancels pickup acknowledgement",c.onboarding.briefing && !p.hit);
            tap(game,p.x,p.y);
            check("native play-area tap closes one-page explanation without collecting underneath",!c.onboarding.briefing
                    && c.onboarding.speechPage==0 && !p.hit && !c.onboarding.learned(TutorialSpeech.POWER_PICKUP));
            tap(game,p.x,p.y);game.update(DT);
            check("native direct pickup tap learns collection and introduces Ninja",p.hit
                    && c.onboarding.learned(TutorialSpeech.POWER_PICKUP) && c.onboarding.briefing
                    && c.onboarding.speech==TutorialSpeech.POWER_NINJA);
        }
        for(int kind:Power.OFFERED) {
            Mem store=new Mem();store.tutorials=store.powerTutorials=0;store.collected=1;
            IOSGame game=new IOSGame(store,new Ear(),114);game.layout(393,852,0,59,0,34);
            GameCore c=game.core();Layout l=game.geometry();c.startGame();c.stage=6;c.spawnTimer=9999;
            c.enemies.clear();GameCore.Enemy e=add(c,l,new int[]{0},l.playTop+l.enemyR*4);
            c.startFrenzy(kind,l);game.update(DT);float left=c.modeLeft;
            tap(game,c.keyX(l,0),c.keyY(l,0));game.update(.5f);
            check("native power popup owns keys and timer "+kind,c.onboarding.briefing && e.pos==0 && c.modeLeft==left);
            tutorialAwaitBubble(game);
            float x=l.w*.5f,y=TutorialSpeech.buttonY(l);
            game.touch(one(0,42,x,y));game.background(true);game.background(false);game.back();
            game.touch(one(1,42,x,y));
            check("interrupted power continue cannot resume gameplay "+kind,c.onboarding.briefing);
            tutorialContinue(game);
            if(kind==Power.NINJA) {
                x=c.tileX(e,0,l);y=e.y;
                game.touch(one(0,42,x-l.enemyR*2,y));
                game.touch(one(2,42,x+l.enemyR*2,y));game.touch(one(1,42,x+l.enemyR*2,y));
            } else tap(game,c.keyX(l,kind==Power.FLURRY?1:0),c.keyY(l,kind==Power.FLURRY?1:0));
            game.update(DT);
            check("real native power gesture completes guidance "+kind,!c.onboarding.powerGuide
                    && c.onboarding.learned(Onboarding.powerSpeech(kind)));
        }
    }
    private static void bossGuidanceInput() {
        for(int target=0;target<2;target++)for(int kind=0;kind<Boss.COUNT;kind++) {
            Mem store=new Mem();store.tutorials=0;Ear ear=new Ear();
            IOSGame game=new IOSGame(store,ear,114);game.layout(393,852,0,59,0,34);
            GameCore c=game.core();Layout l=game.geometry();c.startGame();c.stage=(kind+1)*5;
            c.boss.begin(kind,c.stage,c.rnd);c.boss.intro=0;game.update(DT);
            float x=target==0?TutorialSpeech.helpX(l):RunCompanion.x(l);
            float y=target==0?TutorialSpeech.helpY(l):RunCompanion.y(l);
            game.touch(one(0,42,x,y));game.background(true);game.background(false);game.back();
            game.touch(one(1,42,x,y));
            check("background cancels pending boss help tap "+kind,!c.onboarding.briefing);
            game.touch(one(0,42,x,y));game.touch(one(2,42,x+l.unit*.1f,y));game.touch(one(1,42,x,y));
            float clock=c.clock,hp=c.boss.hp,phase=c.boss.phase;
            game.update(.5f);tap(game,c.keyX(l,0),c.keyY(l,0));game.update(DT);
            check("native question pauses and narrates boss help "+kind,c.onboarding.briefing && ear.explanations==1
                    && c.clock==clock && c.boss.phase==phase && c.boss.hp==hp);
            int guard=0;while(c.onboarding.briefing && guard++<5)tutorialContinue(game);
            game.update(DT);
            check("native explanation resumes actual fight "+kind,!c.onboarding.briefing && c.clock>clock
                    && c.onboarding.practice==null && c.onboarding.bossGuide);
            c.onboarding.clear();c.onboarding.companionTravel=0;
            check("native used help stays hidden after guide clears "+kind,!c.onboarding.offersBossHelp(c));
            c.startGame();c.stage=(kind+1)*5;c.boss.begin(kind,c.stage,c.rnd);game.update(DT);
            int before=ear.explanations;tap(game,x,y);
            check("native next-run arrival help opens again "+kind,c.onboarding.briefing
                    && c.boss.intro>0 && ear.explanations==before+1);
        }
    }
}
