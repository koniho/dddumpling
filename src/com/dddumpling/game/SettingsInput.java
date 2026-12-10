package com.dddumpling.game;

/** One gesture owner and action router for both native settings panels. */
final class SettingsInput {
    private int pressed, pointer=-1;
    private float downX, downY, offset,scrollStart;
    private boolean moved, kidsVertical,scoreScroll;
    void cancel() { pressed=0; pointer=-1;scoreScroll=false; }
    static boolean runAction(int hit) {
        return hit==SettingsUi.HIT_GAMEOVER || hit>=SettingsUi.HIT_TEST;
    }
    static boolean enabled(GameCore c,int hit) {
        if(c.state==GameCore.BONUS && (hit==SettingsUi.HIT_EASIER || hit==SettingsUi.HIT_HARDER
                || hit==SettingsUi.HIT_RESET_DIFFICULTY)) return false;
        return !runAction(hit) || (c.state==GameCore.PLAY && !c.pendingBonus && !c.starting());
    }
    private static boolean slider(int hit) {
        return hit==1000+PlayerSettings.MUSIC || hit==1000+PlayerSettings.EFFECTS;
    }
    private int hit(GameCore c,Layout L,float x,float y) {
        if(c.highScoreScreen.open) return c.highScoreScreen.hit(c,L,x,y);
        int player=PlayerSettings.hit(c,L,x,y);
        if(player!=0) return 1000+player;
        if(c.settingsPage!=1 || !BuildFlags.DEVELOPER) return 0;
        SettingsUi u=new SettingsUi();u.compute(L,c.settingsTab);
        int h=u.hit(x,y);return enabled(c,h)?h:0;
    }
    // Android and IOSTouch share action numbers. Only the owning finger may drag or release.
    boolean touch(GameCore c,Layout L,int action,int id,float x,float y) {
        if(action==5 && c.highScoreScreen.open) {cancel();return false;}
        if(action==3 || (c.settingsOpen && c.preferences.panelMoving())) { cancel();return false; }
        if(action==0) {
            pointer=id; pressed=hit(c,L,x,y); downX=x;downY=y;moved=kidsVertical=false;offset=0;
            scoreScroll=c.highScoreScreen.open && !c.highScoreScreen.moving() && c.highScoreScreen.maxScroll(c,L)>0
                    && y>=HighScoreScreen.listTop(L) && y<=HighScoreScreen.listBottom(L)
                    && x>=L.w*.07f && x<=L.w*.93f;
            scrollStart=c.highScoreScreen.scroll;
            if(pressed==1000+PlayerSettings.MUSIC || pressed==1000+PlayerSettings.EFFECTS) {
                float v=pressed==1000+PlayerSettings.MUSIC?c.preferences.music:c.preferences.effects;
                float knob=PlayerSettings.trackL(L)+(PlayerSettings.trackR(L)-PlayerSettings.trackL(L))*v;
                if(Math.abs(x-knob)<=PlayerSettings.knobR(c,L)) offset=knob-x;
            }
            if(slider(pressed)) drag(c,L,x+offset);
        } else if(id==pointer && action==2) {
            if(Math.abs(x-downX)+Math.abs(y-downY)>L.unit*.4f) moved=true;
            if(pressed==1000+PlayerSettings.KIDS && Math.abs(y-downY)>L.unit*.4f
                    && Math.abs(y-downY)>Math.abs(x-downX)) kidsVertical=true;
            if(slider(pressed)) drag(c,L,x+offset);
            if(scoreScroll && moved && Math.abs(y-downY)>Math.abs(x-downX))c.highScoreScreen.scrollTo(c,L,scrollStart+downY-y);
        } else if(id==pointer && (action==1 || action==6)) {
            if(Math.abs(x-downX)+Math.abs(y-downY)>L.unit*.4f)moved=true;
            if(scoreScroll && moved && Math.abs(y-downY)>Math.abs(x-downX))c.highScoreScreen.scrollTo(c,L,scrollStart+downY-y);
            int h=pressed;cancel();
            if(h==1000+PlayerSettings.KIDS && h==hit(c,L,x,y)) {
                float dx=x-downX,dy=Math.abs(y-downY);
                if(!kidsVertical && Math.abs(dx)>=L.unit*.8f && Math.abs(dx)>dy*1.5f) {
                    // Direction chooses the state; another swipe toward ON must not turn it off.
                    if(c.preferences.kids!=(dx>0f)) return action(c,L,h);
                    return false;
                }
                if(kidsVertical || Math.abs(dx)+dy>L.unit*.4f) return false;
            }
            if(!moved && h!=0 && h==hit(c,L,x,y) && !slider(h)) return action(c,L,h);
        }
        return false;
    }
    private void drag(GameCore c,Layout L,float x) {
        float v=PlayerSettings.volumeAt(L,x);
        if(pressed==1000+PlayerSettings.MUSIC) {
            if(c.preferences.music==v) return;
            c.preferences.music=v;
            c.preferences.musicMuted=false;
        } else {
            if(c.preferences.effects==v) return;
            c.preferences.effects=v;
            c.preferences.effectsMuted=false;
        }
        c.preferences.save(c);
        if(pressed==1000+PlayerSettings.EFFECTS && !c.preferences.effectsMuted && v>0f && c.sound!=null)
            c.sound.squish(Kawaii.BLOB,0);
    }
    static boolean action(GameCore c,Layout L,int h) {
        if(c.highScoreScreen.open) { c.highScoreScreen.action(c,h);return false; }
        if(c.preferences.scoreReset.active() && h!=1000+ScoreReset.CONFIRM
                && h!=1000+ScoreReset.CANCEL) return false;
        if(h!=SettingsUi.HIT_RESET_PROGRESS) c.resetProgressArmed=false;
        if(h>=1000) {
            int action=h-1000;
            if(!c.externalServices && (action==PlayerSettings.SHARE || action==PlayerSettings.RATE
                    || action==PlayerSettings.PRIVACY || action==PlayerSettings.CLOUD || action==PlayerSettings.ACHIEVEMENTS))return false;
            switch(h-1000) {
                case ScoreReset.OPEN:
                case ScoreReset.CONFIRM:
                case ScoreReset.CANCEL: c.preferences.scoreReset.action(c,h-1000);break;
                case SkinSettings.OPEN: c.preferences.skinsOpen=true;break;
                case SkinSettings.BACK: c.preferences.skinsOpen=false;break;
                case SkinSettings.DEFAULT:
                case SkinSettings.HALLOWEEN: SkinSettings.choose(c,h-1000-SkinSettings.DEFAULT);break;
                case PlayerSettings.LANGUAGE: c.preferences.cycleLanguage(c);break;
                case PlayerSettings.CLOSE: PlayerSettings.close(c);break;
                case PlayerSettings.CLOUD: c.cloudUi.show(false);break;
                case PlayerSettings.PLAYER: c.settingsPage=0;c.clearArmed=false;break;
                case PlayerSettings.SERVICES: c.settingsPage=PlayerSettings.SERVICES_PAGE;c.clearArmed=false;break;
                case PlayerSettings.DEVELOPER: if(BuildFlags.DEVELOPER) { c.settingsPage=1;c.clearArmed=false; } break;
                case PlayerSettings.MUSIC_MUTE:
                    c.preferences.musicMuted=!c.preferences.musicMuted;
                    c.preferences.save(c);break;
                case PlayerSettings.EFFECTS_MUTE: c.preferences.effectsMuted=!c.preferences.effectsMuted;c.preferences.save(c);break;
                case PlayerSettings.KIDS: c.preferences.toggleKids(c);break;
                case PlayerSettings.TUTORIALS:
                    c.onboarding.reset(c);c.preferences.tutorialResetUntil=c.clock+2f;break;
                case PlayerSettings.SHARE:
                case PlayerSettings.ACHIEVEMENTS:
                case PlayerSettings.RATE: c.preferences.requestExternal(c,h-1000);break;
                case PlayerSettings.PRIVACY: return true;
                default: break;
            }
            return false;
        }
        if(!BuildFlags.DEVELOPER || !enabled(c,h)) return false;
        if(h!=SettingsUi.HIT_CLEAR) c.clearArmed=false;
        if(h==SettingsUi.HIT_CLOSE || h==SettingsUi.HIT_OUTSIDE) PlayerSettings.close(c);
        else if(h==SettingsUi.HIT_GENERAL) c.settingsTab=SettingsUi.GENERAL;
        else if(h==SettingsUi.HIT_MINIGAMES) c.settingsTab=SettingsUi.MINIGAMES;
        else if(h==SettingsUi.HIT_COLLECTION) c.settingsTab=SettingsUi.COLLECTION;
        else if(h==SettingsUi.HIT_PROGRESS) c.settingsTab=SettingsUi.PROGRESS;
        else if(h==SettingsUi.HIT_EASIER || h==SettingsUi.HIT_HARDER) c.setStarDifficulty(c.stars.wins+(h==SettingsUi.HIT_EASIER?-1:1));
        else if(h==SettingsUi.HIT_CLEAR) c.tapClearCase();
        else if(h==SettingsUi.HIT_RESET_PROGRESS) DevSettings.resetProgress(c);
        else if(h==SettingsUi.HIT_COLLECT_ALL) CaseUi.collectAll(c);
        else if(h==SettingsUi.HIT_COMPLETE_BOSSES) DevSettings.completeBosses(c);
        else if(h==SettingsUi.HIT_EXPORT_PLAYTHROUGHS) c.playthrough.requestExport(c);
        else if(h==SettingsUi.HIT_ROSTER) c.setNextRoster(!c.fullRoster);
        else if(h==SettingsUi.HIT_GAMEOVER) c.endCurrentRun();
        else if(h==SettingsUi.HIT_INFINITE_LIVES) {
            c.devInfiniteLives=!c.devInfiniteLives;
            if(c.devInfiniteLives && c.state==GameCore.PLAY)c.lives=GameCore.START_LIVES;
        }
        else if(h==SettingsUi.HIT_LAND_BONUSES) {
            c.devLandBonuses=!c.devLandBonuses;
            if(c.devLandBonuses)c.landBonus.restartEntrance(c);
        }
        else if(h==SettingsUi.HIT_RESET_NEWS) c.releaseMascot.reset(c);
        else if(h>=SettingsUi.HIT_ACCESSORY_GRANT && h<=SettingsUi.HIT_ACCESSORY_RESET) c.wardrobe.developer(c,h-SettingsUi.HIT_ACCESSORY_GRANT);
        else if(h>=SettingsUi.HIT_ACCESSORY_CATEGORY && h<SettingsUi.HIT_ACCESSORY_CATEGORY+Accessories.SLOTS)
            c.wardrobe.developer(c,3+h-SettingsUi.HIT_ACCESSORY_CATEGORY);
        else if(h==SettingsUi.HIT_TEST_NOTIFICATION) c.leaderboardNotice.test(c);
        else if(h==SettingsUi.HIT_TEST_REVIEW) c.reviewPrompt.test();
        else if(h==SettingsUi.HIT_RESET_REVIEW) c.reviewPrompt.reset(c);
        else if(h==SettingsUi.HIT_TEST_UPDATE) c.storeUpdate.preview();
        else if(h==SettingsUi.HIT_RESET_UPDATE_PROMPT) c.updatePrompt.rearm(c);
        else if(h==SettingsUi.HIT_ALL_LANDS) LandPicker.enableAll(c);
        else if(h==SettingsUi.HIT_RESET_LANDS) LandPicker.reset(c);
        else if(h==SettingsUi.HIT_RESET_DIFFICULTY) c.resetDifficultyScaling();
        else if(h>=SettingsUi.HIT_STAGE && h<SettingsUi.HIT_STAGE+SettingsUi.STAGE_STEP.length)
            c.jumpToStage(c.stage+SettingsUi.STAGE_STEP[h-SettingsUi.HIT_STAGE],L);
        else if(h>=SettingsUi.HIT_DEBUFF && h<SettingsUi.HIT_DEBUFF+2) c.playtestDebuff(Power.INCOGNITO+h-SettingsUi.HIT_DEBUFF);
        else if(h>=SettingsUi.HIT_TEST && h<SettingsUi.HIT_TEST+SettingsUi.TEST_CHIPS) {
            int i=h-SettingsUi.HIT_TEST;
            if(i==SettingsUi.TEST_STARS) c.playtestStars(L);
            else if(i==SettingsUi.TEST_STEAMER) c.playtestSteamer(L);
            else if(i==SettingsUi.TEST_BAND || i==SettingsUi.TEST_MINE)
                CaveInterlude.playtest(c,L,i==SettingsUi.TEST_MINE);
            else c.playtestMode(Power.offeredAt(i),L);
        }
        return false;
    }
}
