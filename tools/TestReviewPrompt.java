package com.dddumpling.game;

final class TestReviewPrompt extends Check {
    private static GameCore ready(Mem save) {
        save.collected=Collect.encode(Collect.add(0,Collect.bossPrize(Boss.SLIME)));save.landState=2;
        GameCore c=new GameCore(save,213);c.reviewPrompt.available=true;
        return c;
    }
    static void run(Layout L) {
        group("native review timing");
        Mem save=new Mem();save.appVersion="android:0.1.36:38";
        GameCore c=ready(save);ReviewPrompt r=c.reviewPrompt;
        check("launch alone never requests a review",r.takeRequest(c)==0);
        c.collected=0;Interlude.awardBossPrize(c,Boss.SLIME);
        check("Slime collectible qualifies on the first day",r.pending && r.eligible(c));
        r.milestone(c);c.state=GameCore.PLAY;
        check("milestones coalesce and wait for gameplay",r.takeRequest(c)==0 && r.pending);
        c.state=GameCore.TITLE;c.settingsOpen=true;
        check("review waits for settings",r.takeRequest(c)==0);
        c.settingsOpen=false;c.highScoreScreen.open=true;
        check("review waits for summary",r.takeRequest(c)==0);
        c.highScoreScreen.open=false;c.onboarding.briefing=true;
        check("review waits for tutorials",r.takeRequest(c)==0);
        c.onboarding.briefing=false;c.updatePrompt.pending=true;
        check("news takes precedence without discarding the milestone",r.takeRequest(c)==0 && r.pending);
        c.updatePrompt.pending=false;c.storeUpdate.shown=true;
        check("review never stacks after another notice",r.takeRequest(c)==0);
        save.updateTime+=ReviewPrompt.SESSION_GAP;
        check("deferred milestone can use the next session",r.takeRequest(c)==1);
        check("eligible milestone requests native flow once",r.takeRequest(c)==0);
        check("review reserves the session notice slot",c.storeUpdate.shown);
        long firstAttempt=r.lastAttempt;
        r.milestone(c);
        check("another victory cannot queue a second request",!r.pending && !r.eligible(c));
        c=ready(save);r=c.reviewPrompt;r.play(c);r.milestone(c);
        check("quick restart cannot bypass saved attempt",!r.pending && r.takeRequest(c)==0);
        save.updateTime=firstAttempt+ReviewPrompt.COOLDOWN-1;r.play(c);r.milestone(c);
        check("five days minus one millisecond is too soon",!r.pending && !r.eligible(c));
        save.appVersion="android:0.1.37:39";
        check("new version cannot bypass cooldown",!r.eligible(c));
        save.updateTime=firstAttempt-1;r.play(c);r.milestone(c);
        check("clock rollback cannot bypass cooldown",!r.eligible(c) && !r.pending);
        save.updateTime=firstAttempt+ReviewPrompt.COOLDOWN;r.play(c);
        save.appVersion="android:0.1.36:38";
        check("cooldown expiry alone does not queue a request",r.eligible(c) && r.takeRequest(c)==0);
        r.milestone(c);
        check("same version can retry at exactly five days",r.takeRequest(c)==1);
        // Even a session kept active for five days cannot request twice.
        for(int i=0;i<241;i++) {save.updateTime+=ReviewPrompt.SESSION_GAP-1;r.takeRequest(c);}
        r.milestone(c);
        check("continuous play retains the session cap after cooldown",!r.pending && r.takeRequest(c)==0);
        save.updateTime+=ReviewPrompt.SESSION_GAP;r.play(c);r.milestone(c);
        check("a later session and boss milestone can retry",r.takeRequest(c)==1);

        c=ready(new Mem());c.collected=0;Interlude.awardBossPrize(c,Boss.SLIME);
        check("first Slime acquisition queues directly",c.reviewPrompt.pending);
        Mem queued=(Mem)c.store;
        check("unattempted milestone survives app restart",ready(queued).reviewPrompt.pending);
        for(int boss=0;boss<Boss.COUNT;boss++) {
            c=TestTimeAttack.start(boss);c.collected=0;
            TestTimeAttack.beat(c,L);
            check("boss victory qualifies without Slime ownership "+boss,c.reviewPrompt.pending);
        }
        c=TestTimeAttack.start(Boss.SPLITTER);c.timeAttack.finish(c,false);
        check("failed boss attempt does not qualify",!c.reviewPrompt.pending);
        c=TestTimeAttack.start(TimeAttack.ALL);TestTimeAttack.beat(c,L);c.timeAttack.finish(c,false);
        check("later gauntlet failure preserves an earned opportunity",c.reviewPrompt.pending);
        c=ready(new Mem());c.startGame();c.reviewPrompt.milestone(c);c.lives=1;c.takeHit(L.w*.5f,L);
        check("death preserves an earlier victory request",c.reviewPrompt.pending);
        c.reviewPrompt.play(c);
        check("starting another run preserves a deferred request",c.reviewPrompt.pending);
        c=ready(new Mem());Interlude.awardStarPrize(c);
        check("ordinary collectible does not qualify",!c.reviewPrompt.pending);

        c=ready(new Mem());c.survival.reward.select(c);c.survival.reward.commit(c);
        check("Survival collectible does not qualify",!c.reviewPrompt.pending);

        Mem legacy=new Mem();long oldAttempt=legacy.updateTime-ReviewPrompt.DAY;
        legacy.reviewPrompt="1\n3\n2\n1\n"+oldAttempt+"\n"+oldAttempt+"\nandroid:0.1.36\nend";
        c=ready(legacy);r=c.reviewPrompt;r.play(c);r.milestone(c);
        check("legacy history retains the actual attempt cooldown",r.lastAttempt==oldAttempt && !r.pending);
        legacy.updateTime=oldAttempt+ReviewPrompt.COOLDOWN;r.play(c);r.milestone(c);
        check("legacy ninety-day gate becomes five days",r.takeRequest(c)==1 && legacy.reviewPrompt.startsWith("2\n"));

        c=ready(new Mem());r=c.reviewPrompt;
        SettingsUi ui=new SettingsUi();ui.compute(L,SettingsUi.PROGRESS);
        if(BuildFlags.DEVELOPER) {
            check("test review chip has its own target",ui.hit((ui.testChipL(0,2)+ui.testChipR(0,2))*.5f,ui.reviewPromptY+ui.testH*.5f)==SettingsUi.HIT_TEST_REVIEW);
            check("reset review chip has its own target",ui.hit((ui.testChipL(1,2)+ui.testChipR(1,2))*.5f,ui.reviewPromptY+ui.testH*.5f)==SettingsUi.HIT_RESET_REVIEW);
            Mem dev=(Mem)c.store;String history=dev.reviewPrompt;
            c.settingsOpen=true;SettingsInput.action(c,L,SettingsUi.HIT_TEST_REVIEW);
            check("developer request waits for settings exit",r.takeRequest(c)==0 && r.preview);
            c.settingsOpen=false;
            check("developer preview bypasses thresholds exactly once",r.takeRequest(c)==2 && r.takeRequest(c)==0);
            check("preview does not change real attempt history",history.equals(dev.reviewPrompt));
            r.play(c);r.lastAttempt=dev.updateTime;
            SettingsInput.action(c,L,SettingsUi.HIT_RESET_REVIEW);
            check("developer reset clears only review state",r.lastSession==0 && r.lastAttempt==0 && ModeSelector.bossUnlocked(c,Boss.SLIME));
        } else {
            r.lastAttempt=123;r.test();r.reset(c);
            check("production cannot preview or reset review history",!r.preview && r.lastAttempt==123);
        }
        Mem damaged=new Mem();damaged.reviewPrompt="1\n3\n2\nbad\n0\n0\nversion\nend";
        check("malformed review history is ignored",new GameCore(damaged,213).reviewPrompt.lastAttempt==0);
    }
}
