package com.dddumpling.game;

import java.io.File;
import java.util.Arrays;

/** Compiled separately with developer controls disabled; exercises the actual production branches. */
final class TestProduction extends Check {
    public static void main(String[] args) throws Exception {
        check("production flag is compiled off", !BuildFlags.DEVELOPER);
        Layout L = new Layout();
        L.compute(640, 1400, 0, 0, 0, 0);
        TestReviewPrompt.run(L);
        GameCore table=TestModeSelector.title();
        TestModeSelector.tap(table,L,-1);
        check("production wraps left past the developer duel",table.modes.selected==ModeSelector.TIME_ATTACK);
        TestModeSelector.tap(table,L,1);
        check("production wraps right to Adventure",table.modes.adventure());
        Mem dueling=new Mem();dueling.collected=1L|(1L<<Collect.BOSS_FIRST);
        dueling.playerSettings=PlayerSettings.DEFAULT|ModeSelector.HEAD_TO_HEAD<<17;
        GameCore saved=new GameCore(dueling,148);
        check("a saved duel choice opens on Adventure",saved.modes.adventure() && saved.modes.playable(saved));
        table.modes.restore(ModeSelector.HEAD_TO_HEAD);
        check("production cannot restore the developer duel",table.modes.adventure());
        Duel.open(table);
        check("production cannot open a duel",table.duel==null && table.state==GameCore.TITLE);
        check("production mode lesson leaves out the duel",
                !TutorialSpeech.spoken(TutorialSpeech.MODES).contains("Head to Head"));
        boolean advertised=false;
        for(int icon:ReleaseContent.ICONS)advertised |= icon==ReleaseChange.DUEL;
        check("release notes leave out the duel",!advertised);
        GameCore preview=new GameCore(new Mem(),237L);
        preview.leaderboardNotice.test(preview);
        check("production cannot create notification preview",!preview.leaderboardNotice.preview && preview.leaderboardNotice.board<0);
        GameCore landTest=new GameCore(new Mem(),244L);landTest.startGame();landTest.onboarding.clear();
        landTest.devLandBonuses=true;
        int unselected=landTest.landBonus.selectedStage==1?2:1;
        landTest.enterStage(unselected);landTest.landBonus.update(landTest,1);
        check("production ignores forced land bonuses",!landTest.landBonus.visible(landTest));
        landTest.enterStage(landTest.landBonus.selectedStage);landTest.stageBanner=landTest.stageGap=landTest.startFade=0;
        landTest.landBonus.update(landTest,landTest.landBonus.delay+.1f);
        check("production retains naturally selected bonus",landTest.landBonus.visible(landTest));
        GameCore reader=new GameCore(new Mem(),7190L);
        reader.releaseNotes.show(reader,L);
        check("release notes are available in production",reader.releaseNotes.open);
        reader.screenKey(0);
        check("production release notes keep key taps modal",!reader.starting());
        reader.releaseNotes.close();
        Mem store = new Mem();
        store.collected = 1L;
        store.collectionCounts[0] = 7;
        store.collectTotal = 7;
        store.steamerOpens = 5;
        store.starWins = 3;
        GameCore c = new GameCore(store, 412L);
        Ear ear=new Ear(); c.sound=ear; c.startMusic();
        check("production uses automatic music", ear.music == Music.SWING_STYLE);
        check("production retains progression and collection counts",
                c.collectionCounts[0] == 7 && c.steamer.opens == 5 && c.stars.wins == 3);
        c.openSettings();
        check("settings open on player page", c.settingsOpen && c.settingsPage==0);
        c.closeSettings();
        SettingsUi ui = new SettingsUi();
        ui.compute(L);
        boolean targetsGone = true;
        for (float y = 0; y < L.h; y += 7f) {
            for (float x = 0; x < L.w; x += 11f)
                targetsGone &= ui.hit(x,y) == SettingsUi.HIT_NONE;
        }
        check("production has no developer touch targets", targetsGone);
        boolean roster = c.fullRoster;
        c.setNextRoster(!roster);
        c.resetDifficultyScaling();
        c.setStarDifficulty(0);
        c.tapClearCase(); c.tapClearCase();
        DevSettings.resetProgress(c);DevSettings.resetProgress(c);
        SettingsInput.action(c,L,SettingsUi.HIT_RESET_PROGRESS);
        SettingsInput.action(c,L,SettingsUi.HIT_TEST_UPDATE);c.storeUpdate.preview();
        check("production cannot simulate an update",!c.storeUpdate.preview && c.storeUpdate.available.isEmpty());
        check("settings actions cannot change music", ear.music == Music.SWING_STYLE);
        check("settings actions cannot change the roster", c.fullRoster == roster && store.rosterSaves == 0);
        check("settings actions cannot reset progression", c.steamer.opens == 5 && c.stars.wins == 3);
        check("settings actions cannot clear collections", c.collected == 1L
                && c.collectionCounts[0] == 7 && store.collectionCounts[0] == 7 && !c.clearArmed);
        check("policy accessible on title", PrivacyUi.hit(c,L,L.w-L.unit,L.dangerY));
        PlayerSettings.open(c);
        check("public settings open in production",c.settingsOpen && c.settingsPage==0);
        check("production has the public sync tab",PlayerSettings.hit(c,L,L.w*.5f,
                PlayerSettings.top(L)+PlayerSettings.unit(L)*3.5f)==PlayerSettings.SERVICES);
        SettingsInput.action(c,L,1000+PlayerSettings.SERVICES);
        check("sync tab is available without developer controls",c.settingsPage==PlayerSettings.SERVICES_PAGE);
        SettingsInput.action(c,L,1000+PlayerSettings.PLAYER);
        check("music mute remains below tabs",PlayerSettings.hit(c,L,
                PlayerSettings.right(L)-PlayerSettings.unit(L)*3f,PlayerSettings.row(L,0))==PlayerSettings.MUSIC_MUTE);
        SettingsInput.action(c,L,1000+PlayerSettings.DEVELOPER);
        check("developer tab cannot be selected in production",c.settingsPage==0);
        SettingsInput.action(c,L,1000+PlayerSettings.KIDS);
        check("kids preference persists in production",new GameCore(store,71L).preferences.kids);
        c.preferences.kids=false;c.preferences.save(c);c.closeSettings();
        c.startGame();
        check("policy hidden in play", !PrivacyUi.hit(c,L,L.w-L.unit,L.dangerY));
        int stage = c.stage, lives = c.lives;
        c.playtestMode(Power.NINJA,L);
        c.playtestStars(L);
        c.playtestSteamer(L);
        CaveInterlude.playtest(c,L,false);
        CaveInterlude.playtest(c,L,true);
        c.jumpToStage(20,L);
        c.endCurrentRun();
        check("playtest actions cannot start modes, skip stages or end a run",
                c.state == GameCore.PLAY && c.stage == stage && c.lives == lives && c.mode == -1);
        check("production stage readout is a settings target",L.inStageTap(L.w*.5f,Hud.labelY(L)));
        c.openSettings();
        check("in-run settings open only player page",c.settingsOpen && c.settingsPage==0 && c.state==GameCore.PLAY);
        float clock = c.time;
        c.update(PlayerSettings.PANEL_TIME,L);
        check("player settings pause production", c.time == clock);
        RasterPainter hidden = new RasterPainter(640,1400,1);
        RasterPainter normal = new RasterPainter(640,1400,1);
        Renderer.draw(hidden,c,L);
        Png.write(new File("out/production-run-settings.png"),hidden.resolve(),640,1400);
        c.closeSettings();
        Renderer.draw(normal,c,L);
        check("player settings render in production", !Arrays.equals(hidden.resolve(),normal.resolve()));
        c.update(DT,L);
        check("closing player settings resumes run",c.time>clock && c.state==GameCore.PLAY);
        int[] before = normal.resolve();
        Screens.settings(normal,c,L);
        check("direct panel rendering is disabled", Arrays.equals(before,normal.resolve()));
        File out = new File("out"); out.mkdirs();
        Png.write(new File(out,"production-play.png"),normal.resolve(),640,1400);
        Interlude.awardPrize(c);
        Interlude.awardStarPrize(c);
        Interlude.awardBossPrize(c,Boss.OCTOPUS);
        check("normal production rewards still work", c.collectTotal == 10
                && c.collectionCounts[Collect.BOSS_FIRST + Boss.OCTOPUS] == 1);
        Interlude.enterBonus(c,L);
        c.bonusTimer = 0.001f;
        c.update(DT,L);
        check("normal stage progression still works", c.stage == stage + 1);
        caveGate(L);
        TestProgress.all(L);
        TestSettings.scoreReset(L);
        TestOnboarding.all(L);
        System.out.printf("%d passed, %d failed%n",pass,fail);
        if (fail > 0) System.exit(1);
    }
    private static void caveGate(Layout L) {
        Mem store=new Mem();store.collected=Collect.MASK;store.caveChoice=CaveDumpling.GOLDEN;
        GameCore c=new GameCore(store,981L);
        c.allLandsEnabled=true;
        check("production exposes original lands and swamp",LandPicker.count(c)==5);
        check("town stays hidden with all rewards and developer override",!LandPicker.townUnlocked(c));
        LandPicker.select(c,LandPicker.TOWN);c.openTown();
        check("production cannot select or enter town",c.landChoice==0 && !c.townOpen);
        c.landChoice=LandPicker.TOWN;c.beginStart();
        check("stale town selection starts an ordinary run",c.landChoice==0 && c.starting() && !c.townOpen);
        c.state=GameCore.OVER;c.time=c.deathDuration()+GameCore.OVER_FADE;
        RasterPainter tickets=new RasterPainter(640,1400,1),without=new RasterPainter(640,1400,1);
        c.townRunTickets=123;Screens.gameOver(tickets,c,L);
        c.townRunTickets=0;Screens.gameOver(without,c,L);
        check("production hides run-end town ticket text",Arrays.equals(tickets.resolve(),without.resolve()));
        c=new GameCore(store,981L);
        check("cave stays locked with all rewards and developer override",!LandPicker.unlocked(c,Cave.LAND));
        c.landSeen=14|(1<<Lands.SWAMP);LandPicker.updateDiscovery(c,1f);
        check("production never tours the cave",c.landDiscovery<0);
        LandPicker.select(c,Cave.LAND);
        check("production cannot select cave from picker",c.landChoice==0);
        c.landChoice=Cave.LAND;c.startGame();
        check("stale cave selection starts a normal run",c.stage==1 && !Cave.active(c));
        check("production swamp starts at 21 and boss ends chapter at 25",Lands.firstStage(Lands.SWAMP)==21 && Boss.kindFor(25)==Boss.ALLIGATOR);
        check("production rainbow follows swamp at stages 26 through 30",
                Lands.firstStage(Lands.RAINBOW)==26 && Lands.forStage(26)==Lands.RAINBOW
                && Lands.forStage(30)==Lands.RAINBOW && Boss.kindFor(30)==Boss.RAINBOW_CAT);
        boolean catalogCycle=true;int stage=1;
        for(int cycle=0;cycle<4;cycle++)for(WorldCatalog.BossEntry chapter:WorldCatalog.BOSSES)
            for(int wave=0;wave<WorldCatalog.STAGES_PER_CHAPTER;wave++,stage++)
                catalogCycle &= Lands.forStage(stage)==chapter.land && !Cave.stage(stage);
        check("production scenery repeats every catalog chapter and skips cave",catalogCycle);
        c.stage=20;Interlude.enterBonus(c,L);c.bonusTimer=.001f;
        c.update(DT,L);c.update(DT,L);
        check("leaving stage 20 enters ordinary stage 21",c.stage==21 && c.state==GameCore.PLAY && !c.cave.running);
        for(int frame=0;frame<240;frame++)c.update(DT,L);
        check("stage 21 still spawns ordinary enemies",!c.enemies.isEmpty() && c.spawnedThisStage>0);
        c.cave.running=true;
        check("stale cave state cannot enable production cave input",!Cave.active(c)
                && !c.cave.input.down(c,L,1,L.w*.5f,L.playTop+L.w*.4f));
        c.landSeen|=1<<Cave.LAND;LandPicker.save(c);
        GameCore reload=new GameCore(store,982L);
        check("gate preserves saved cave choices and visits",reload.caveChoice==CaveDumpling.GOLDEN
                && (reload.landSeen&(1<<Cave.LAND))!=0);
    }

}
