package com.dddumpling.game;

/** UIKit point-coordinate input and frame adapter. Gesture routing mirrors GameView. */
public final class IOSGame {
    public interface Host {
        void tick();
        void impact();
        void openPrivacy(String url);
        void openAppAction(boolean share);
    }

    private final GameCore core;
    private GatorReplay profileReplay;
    private final Layout layout = new Layout();
    private final SettingsInput settingsInput = new SettingsInput();
    private final KeyboardInput keyboard = new KeyboardInput();

    private Host host;
    private float elapsedClock, delayedHaptic;
    private boolean background;
    private int pausePress;
    private boolean overGesture;
    private int settingsPointer=-1;
    private boolean cloudPreview;
    public void setHost(Host host) { this.host = host; }
    public boolean beginUpdateCheck() { return !BuildFlags.DEVELOPER && core.storeUpdate.beginCheck(core); }
    public void storeUpdateAvailable(String version) { core.storeUpdate.result(version); }
    public boolean takeUpdateAction() { return !core.updatePrompt.open && core.storeUpdate.takeRequest(); }
    public void reviewAvailable(boolean enabled) { core.reviewPrompt.available=enabled && !BuildFlags.DEVELOPER; }
    public String takePlaythroughExport() {return core.playthrough.takeExport();}
    public int takeReviewAction() { return core.reviewPrompt.takeRequest(core); }
    public boolean reviewSafe() { return ReviewPrompt.safe(core); }
    public static String storeCountry(String alpha3) { return StoreUpdate.country(alpha3); }
    private int leaderboardAction=-1;
    public void externalFinished() { core.preferences.externalFinished(core); }
    public void leaderboardsEnabled(boolean enabled) {core.leaderboardUi.enabled=enabled;}
    public int takeLeaderboardAction() {int board=leaderboardAction;leaderboardAction=-1;return board;}
    public String leaderboardID(int board) {return LeaderboardCatalog.appleId(board);}
    public void leaderboardAccount(String owner,boolean enabled) {core.leaderboards.account(owner,enabled);}
    public int takeLeaderboardNotice() {return core.leaderboardNotice.takeSystem(core);}
    public boolean leaderboardNoticePreview() {return BuildFlags.DEVELOPER && core.leaderboardNotice.preview;}
    public long leaderboardNoticeRank() {return core.leaderboardNotice.rank;}
    public String leaderboardNoticeOwner() {return core.leaderboardNotice.owner;}
    public String leaderboardTitle(int board) {return Localization.text(LeaderboardCatalog.title(board));}
    public boolean leaderboardNoticeCurrent(String owner) {return core.leaderboardNotice.current(core,owner) && core.leaderboardNotice.ready(core);}
    public void leaderboardNoticeResult(String owner,int board,long rank,boolean shown) {
        core.leaderboardNotice.systemResult(core,owner,board,rank,shown);
    }
    public void openLeaderboardNotification(int board,String owner) {LeaderboardNotice.openNotification(core,board,owner);}
    public int pendingLeaderboardRank() {return core.leaderboards.nextRank();}
    public long pendingLeaderboardRankValue(int board) {return core.leaderboards.rankedValue(board);}
    public void leaderboardRank(String owner,int board,long value,long score,long rank) {
        core.leaderboards.confirmRank(owner,board,value,score,rank,true);
    }
    public int pendingLeaderboard() {return core.leaderboards.nextApple();}
    public long pendingLeaderboardValue(int board) {return core.leaderboards.value(board);}
    public void leaderboardSubmitted(String owner,int board,long value) {core.leaderboards.acknowledge(owner,board,value);}
    public long leaderboardAppleScore(int board,long value) {return LeaderboardCatalog.appleScore(board,value);}

    public int achievementCount() { return Achievements.size(); }
    public void achievementsEnabled(boolean enabled) { core.preferences.achievementsEnabled=enabled; }
    public boolean takeAchievementAction() {
        boolean requested=core.preferences.achievementRequested;
        core.preferences.achievementRequested=false; return requested;
    }
    public String achievementID(int index) { return "com.dddumpling.game." + Achievements.id(index); }
    public double achievementPercent(int index) {
        return 100.0 * Achievements.steps(core.progress,index) / Achievements.target(index);
    }
    public void cloudStatus(int status) { if(!cloudPreview)core.cloudUi.status(status); }
    public void cloudReduceMotion(boolean value) { core.cloudUi.reduceMotion=value; }
    public int takeCloudAction() { int action=core.cloudUi.takeAction();return cloudPreview?0:action; }
    public boolean cloudOpen() { return core.cloudUi.open; }
    public String cloudSummary() { return Localization.text(core.cloudUi.summary()); }
    public String cloudPrimary() { return Localization.text(core.cloudUi.primary()); }
    public void cloudChoose(boolean primary) { core.cloudUi.choose(core,primary?1:2); }
    public boolean handlesBack() { return Pause.handlesBack(core); }
    public boolean showsBackButton() { return core.duel==null && !core.cloudUi.open && core.state != GameCore.OVER && core.returnFade <= 0f && handlesBack(); }
    public boolean paused() { return core.paused; }
    public boolean developerServicesVisible() {
        return BuildFlags.DEVELOPER && core.duel==null && (core.state == GameCore.TITLE || core.settingsOpen || core.paused);
    }
    private void cancelPointers() {
        keyboard.clear();
        core.cancelTownInput();
        settingsInput.cancel();
        core.releaseNotes.cancelTouch();
        core.updatePrompt.cancelTouch();
        core.cave.input.release();
        landPointer = starDragPointer = bonusSwipePointer = bossDragPointer = -1;
        bossDragging = bossPinching = false;
        pushPointer = -1;
        caseGesture = CASE_IDLE; pausePress = 0; overGesture = false;
        delayedHaptic = 0f;
        core.endBossPinch();
        Pause.release(core);
    }
    public boolean back() {
        if(core.cloudUi.open) {core.cloudUi.close(core);return true;}
        if (!handlesBack()) return false;
        cancelPointers();
        boolean handled = Pause.back(core);
        return handled;
    }
    public void background(boolean hidden) {
        background = hidden;
        if (hidden) { cancelPointers(); if(!core.settingsOpen) Pause.open(core); }
    }


    public IOSGame(GameCore.Store store, GameCore.Sound sound, long seed) {
        layout.nativePause = true;
        // iOS developer saves have their own bundle/container; exercise the real progress model.
        core = new GameCore(store, seed, true);
        core.sound = sound;
        // Has to be after the sound is attached, and before the Activity resumes: the loaded
        // choice is otherwise never announced and the backend picks its own fallback.
        core.startMusic();
    }

    GameCore core() { return core; }
    Layout geometry() { return layout; }

    public void layout(float width, float height, float left, float top, float right, float bottom) {
        if(core.duel!=null && (layout.w!=width || layout.h!=height))core.duel.cancel();
        if (width > 0 && height > 0) layout.compute(width, height, left, top, right, bottom);
    }
    public boolean touch(IOSTouch ev) { return touch(ev,0f); }
    public boolean keyDown(int letter, boolean repeat) {
        if (profileReplay != null) return true;
        if(core.cloudUi.open)return true;
        if (background) return false;
        int result = keyboard.down(core, layout, letter, repeat);
        if (result > 0) tick();
        return result >= 0;
    }
    public boolean keyUp(int letter) { return keyboard.up(letter); }
    public void cancelKeyboard() { keyboard.clear(); }
    public boolean shakeOutfit() {
        if(background || !core.wardrobe.screen.shake(core))return false;
        tick();return true;
    }
    public boolean touch(IOSTouch ev,float inputAge) {
        if (profileReplay != null) return true;
        if (background) return true;
        if(core.cloudUi.open) {
            int i=ev.getActionIndex();
            return core.cloudUi.touch(core,layout,ev.getActionMasked(),ev.getPointerId(i),ev.getX(i),ev.getY(i));
        }
        int cloudIndex=ev.getActionIndex();
        if(core.cloudUi.noticeTouch(core,layout,ev.getActionMasked(),ev.getPointerId(cloudIndex),ev.getX(cloudIndex),ev.getY(cloudIndex)))return true;
        if (ev.getActionMasked() == IOSTouch.ACTION_CANCEL) { cancelPointers(); return true; }
        if(core.duel!=null) {
            int action=ev.getActionMasked(),i=ev.getActionIndex();
            if(action==IOSTouch.ACTION_MOVE) {
                for(int h=0;h<ev.getHistorySize();h++)for(int j=0;j<ev.getPointerCount();j++)
                    core.duel.touch(core,layout,action,ev.getPointerId(j),ev.getHistoricalX(j,h),ev.getHistoricalY(j,h));
                for(int j=0;j<ev.getPointerCount();j++)
                    core.duel.touch(core,layout,action,ev.getPointerId(j),ev.getX(j),ev.getY(j));
            } else core.duel.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            return true;
        }
        if (core.paused) {
            int action = ev.getActionMasked();
            int hit = Pause.hit(layout, ev.getX(), ev.getY());
            if (action == IOSTouch.ACTION_DOWN) pausePress = hit;
            else if (action == IOSTouch.ACTION_MOVE && hit != pausePress) pausePress = 0;
            else if (action == IOSTouch.ACTION_UP) {
                int selected = pausePress; pausePress = 0;
                if (selected != 0 && selected == hit) { Pause.action(core, hit); tick(); }
            } else if (action == IOSTouch.ACTION_CANCEL || action == IOSTouch.ACTION_POINTER_DOWN)
                pausePress = 0;
            return true;
        }
        int action = ev.getActionMasked();
        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            int i = ev.getActionIndex();
            if (Pause.entryHit(core,layout,ev.getX(i),ev.getY(i))) {
                cancelPointers();
                Pause.open(core);
                tick();
                return true;
            }
        }
        if(core.wardrobe.screen.touch(core,layout,action,ev.getPointerId(ev.getActionIndex()),
                ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex())))return true;
        if(core.updatePrompt.touch(core,layout,action,ev.getPointerId(ev.getActionIndex()),
                ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex())))return true;
        if (core.starter.open) {
            int i=action==IOSTouch.ACTION_MOVE?0:ev.getActionIndex();
            core.starter.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            return true;
        }
        if (core.townOpen) {
            if (action == IOSTouch.ACTION_CANCEL) core.cancelTownInput();
            else if (action == IOSTouch.ACTION_MOVE) {
                for (int i=0;i<ev.getPointerCount();i++)
                    core.townTouch(layout,2,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            } else {
                int i=ev.getActionIndex();
                int townAction=(action==IOSTouch.ACTION_DOWN || action==IOSTouch.ACTION_POINTER_DOWN) ? 0 : 1;
                core.townTouch(layout,townAction,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            }
            core.saveTown();
            return true;
        }
        if(!core.settingsOpen && core.onboarding.wantsTouch(core,layout,action,ev.getX(),ev.getY())) {
            if(action==2) {
                for(int i=0;i<ev.getPointerCount();i++) {
                    for(int h=0;h<ev.getHistorySize();h++)core.onboarding.touch(core,layout,2,ev.getPointerId(i),ev.getHistoricalX(i,h),ev.getHistoricalY(i,h));
                    core.onboarding.touch(core,layout,2,ev.getPointerId(i),ev.getX(i),ev.getY(i));
                }
            } else {
                int i=ev.getActionIndex();
                core.onboarding.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            }
            tutorialFeedback();
            return true;
        }
        if (core.onboarding.rescueGuide) {
            handlePush(ev, action);
            return true;
        }
        if(action==0 && HighScoreScreen.entryHit(core,layout,ev.getX(),ev.getY())) {
            cancelPointers();core.highScoreScreen.show(core);return true;
        }
        if(core.highScoreScreen.open) {
            int i=action==2?ev.findPointerIndex(settingsPointer):ev.getActionIndex();
            if(action==0) settingsPointer=ev.getPointerId(ev.getActionIndex());
            if(i>=0) settingsInput.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            return true;
        }
        if(core.releaseNotes.handleTouch(core,layout,action,ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex())))
            return true;
        if (core.settingsOpen) {
            int i=action==IOSTouch.ACTION_MOVE?ev.findPointerIndex(settingsPointer):ev.getActionIndex();
            if(action==IOSTouch.ACTION_DOWN) settingsPointer=ev.getPointerId(ev.getActionIndex());
            if(i>=0 && settingsInput.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i))) {
                if (host != null) host.openPrivacy(PrivacyUi.URL);
            }
            return true;
        }
        // Own the whole gesture, even if the return fade reaches the title before lift.
        if (overGesture || core.state == GameCore.OVER || core.returnFade > 0f) {
            if (action == IOSTouch.ACTION_DOWN) {
                overGesture = true;
                core.tapGameOver(ev.getX(),ev.getY(),layout);
            } else if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_CANCEL) {
                overGesture = false;
            }
            return true;
        }
        if (action == IOSTouch.ACTION_DOWN && PrivacyUi.hit(core, layout, ev.getX(), ev.getY())) {
            cancelPointers();
            PlayerSettings.open(core);
            return true;
        }

        int modePointer=action==IOSTouch.ACTION_MOVE?ev.findPointerIndex(core.modes.pointer):ev.getActionIndex();
        if(modePointer>=0 && core.modes.touch(core,layout,action,ev.getPointerId(modePointer),
                ev.getX(modePointer),ev.getY(modePointer)))return true;

        if (handleLandPicker(ev, action)) return true;

        if (core.state == GameCore.TITLE) {
            if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN
                    || action == IOSTouch.ACTION_MOVE) {
                int titlePointer = action == IOSTouch.ACTION_MOVE ? 0 : ev.getActionIndex();
                core.titleTouchDown = true;
                core.titleTouchX = ev.getX(titlePointer);
                core.titleTouchY = ev.getY(titlePointer);
            } else if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_CANCEL) {
                core.titleTouchDown = false;
            }
        }

        if (core.state == GameCore.BONUS && core.starBonus) {
            handleStarDrag(ev, action);
            return true;
        }

        if (handleCart(ev, action)) return true;
        if (handleMining(ev, action)) return true;
        if (handleCave(ev, action)) return true;
        if (handleBonusSwipe(ev, action)) return true;

        // The display case browses by touch. Needs MOVE events, so it comes before the down-only
        // filter, and it holds on to a gesture that outlives the case being closed.
        if (core.state == GameCore.TITLE && (core.caseOpen || caseGesture != CASE_IDLE)
                && handleCase(ev, action)) {
            return true;
        }

        // A visible powerup owns a direct down on its icon before field gestures.
        if ((action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN)
                && core.tapPower(ev.getX(ev.getActionIndex()), ev.getY(ev.getActionIndex()), layout)) {
            tick();
            return true;
        }

        if ((action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN)
                && core.landBonus.tap(core,layout,ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex()))) {
            tick();return true;
        }

        // The boss.s own elements: taps and drags on the things it puts on the field. Needs MOVE
        // events, so it comes before the down-only filter, and before both the blade and the panic
        // swipe — a finger that landed on a glob is carrying that glob, not slicing or shoving.
        if (handleRainbowCat(ev, action)) return true;
        if (handleAlligator(ev, action)) return true;
        if (handleBoss(ev, action)) return true;

        // NINJA: swipe through letters to slice them. Handled before the key routing so a drag that
        // starts on a letter is never mistaken for a key press.
        if (core.ninja() && handleNinja(ev, action)) return true;

        // A companion poke reacts immediately and can continue into a rescue swipe.
        if ((action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN)
                && core.tapCompanion(ev.getX(ev.getActionIndex()), ev.getY(ev.getActionIndex()),layout)) {
            handlePush(ev,action);
            tick();
            return true;
        }

        // Rescue swipe: an upward drag from the field or empty space around the keys.
        // Needs MOVE events, so it is handled before the down-only filter. After the blade,
        // because during a NINJA frenzy a stroke through that strip is a cut and should stay one.
        if (handlePush(ev, action)) return true;

        if (action != IOSTouch.ACTION_DOWN && action != IOSTouch.ACTION_POINTER_DOWN) {
            return true;
        }
        // Both thumbs are first-class: pointer-down counts, not just the primary pointer.
        int idx = ev.getActionIndex();
        float x = ev.getX(idx), y = ev.getY(idx);

        if (core.state == GameCore.BONUS) {
            // Mash any key to hammer the steamer open.
            int mash = core.keyAt(x, y, layout);
            if (mash >= 0) {
                core.tapBonus(mash,inputAge);
                tick();
            }
            return true;
        }

        if (core.state != GameCore.PLAY) {
            // The featured dumpling reacts; other story touches dismiss the modal.
            if (core.storyOpen()) {
                Storybook.tap(core,layout,x,y);
                tick();
                return true;
            }
            // Otherwise the keys act, and on the title a tap on the badge opens the display
            // case. Empty space points the player toward the keys.
            int screen = core.keyAt(x, y, layout);
            if (screen >= 0) {
                core.screenKey(screen);
                tick();
            } else if (core.state == GameCore.TITLE && !core.caseOpen && !Starter.hideCase(core)
                    && Showcase.inIcon(core, layout, core.clock, x, y)) {
                core.openCase();
                tick();
            } else {
                core.hintTitleKeys();
            }
            return true;
        }
        // The stage readout opens settings, so check it before the keys.
        if (layout.inStageTap(x, y)) {
            cancelPointers();
            core.openSettings();
            tick();
            return true;
        }
        int key = core.keyAt(x, y, layout);
        if (key >= 0) {
            core.tapKey(key, layout);
            tick();
        }
        return true;
    }

    private int landPointer = -1;
    private boolean handleMining(IOSTouch ev,int action) {
        CaveMiningInput input=core.mining.input;
        if(!core.mining.active){input.release();return false;}
        int i=ev.getActionIndex();
        if(action==IOSTouch.ACTION_DOWN || action==IOSTouch.ACTION_POINTER_DOWN)
            return input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i));
        if(action==IOSTouch.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0)return input.move(core,layout,input.pointer,ev.getX(owner),ev.getY(owner));
            input.release();return true;
        }
        if(action==IOSTouch.ACTION_CANCEL)input.release();
        else if(action==IOSTouch.ACTION_UP || action==IOSTouch.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleCart(IOSTouch ev,int action) {
        CaveCartInput input=core.cart.input;
        if(!core.cart.active){input.release();return false;}
        int i=ev.getActionIndex();
        if(action==IOSTouch.ACTION_DOWN || action==IOSTouch.ACTION_POINTER_DOWN)
            return input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i));
        if(action==IOSTouch.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0)return input.move(core,layout,input.pointer,ev.getX(owner),ev.getY(owner));
            input.release();return true;
        }
        if(action==IOSTouch.ACTION_CANCEL)input.release();
        else if(action==IOSTouch.ACTION_UP || action==IOSTouch.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleCave(IOSTouch ev, int action) {
        CaveInput input=core.cave.input;
        if (!Cave.active(core)) { input.release(); return false; }
        int i=ev.getActionIndex();
        if (action==IOSTouch.ACTION_DOWN || action==IOSTouch.ACTION_POINTER_DOWN) {
            if (input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i))) { tick(); return true; }
        } else if (action==IOSTouch.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0) return input.move(core,layout,input.pointer,ev.getX(owner));
            input.release();
        } else if (action==IOSTouch.ACTION_CANCEL) input.release();
        else if (action==IOSTouch.ACTION_UP || action==IOSTouch.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleLandPicker(IOSTouch ev, int action) {
        if (action == IOSTouch.ACTION_DOWN) {
            landPointer = -1;
            if (!LandPicker.down(core, layout, ev.getX(), ev.getY())) return false;
            if (core.landPickerDragging) landPointer = ev.getPointerId(0);
            tick(); return true;
        }
        if (landPointer < 0) return false;
        if (!LandPicker.visible(core) || action == IOSTouch.ACTION_CANCEL) {
            core.landPickerDragging = false; landPointer = -1; return true;
        }
        int index = ev.findPointerIndex(landPointer);
        if (index < 0) { core.landPickerDragging = false; landPointer = -1; return true; }
        int before = core.landChoice;
        if (action == IOSTouch.ACTION_MOVE) LandPicker.move(core, layout, ev.getX(index), ev.getY(index));
        else if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_POINTER_UP
                && ev.getPointerId(ev.getActionIndex()) == landPointer) {
            LandPicker.up(core, layout, ev.getX(index), ev.getY(index)); landPointer = -1;
        }
        if (before != core.landChoice) tick();
        return true;
    }

    private int starDragPointer = -1;
    private float starDragOffsetX;

    /** Grab the Starpath flyer and move it directly left or right. */
    private boolean handleStarDrag(IOSTouch ev, int action) {
        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            int i = ev.getActionIndex();
            float dx = ev.getX(i) - core.stars.x;
            float dy = ev.getY(i) - core.stars.characterY(layout);
            float grab = StarPath.flyerR(layout) * 1.45f;
            boolean flyer = dx * dx + dy * dy <= grab * grab;
            boolean slider = StarScreen.inSlider(layout, ev.getX(i), ev.getY(i));
            if ((core.stars.ready() || core.stars.flying()) && (flyer || slider)) {
                starDragPointer = ev.getPointerId(i);
                core.stars.beginDrag();
                starDragOffsetX = flyer ? core.stars.x - ev.getX(i) : 0f;
                core.stars.dragTo(ev.getX(i) + starDragOffsetX, layout);
                return true;
            }
        } else if (action == IOSTouch.ACTION_MOVE && starDragPointer >= 0) {
            int i = ev.findPointerIndex(starDragPointer);
            if (i >= 0) core.stars.dragTo(ev.getX(i) + starDragOffsetX, layout);
            return true;
        } else if (action == IOSTouch.ACTION_CANCEL) {
            // Let the caller also release every held arrow key.
            starDragPointer = -1;
            core.stars.endDrag();
        } else if ((action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_POINTER_UP)
                && ev.getPointerId(ev.getActionIndex()) == starDragPointer) {
            starDragPointer = -1;
            core.stars.endDrag();
            return true;
        }
        return false;
    }

    private int bonusSwipePointer = -1;
    private float bonusSwipeStartY;

    /** Upward drag beginning on the armed steamer lid. */
    private boolean handleBonusSwipe(IOSTouch ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);
        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            if (!core.bonusSwipeReady() || !Screens.inSteamerLid(core, layout, x, y)) return false;
            bonusSwipePointer = ev.getPointerId(i);
            bonusSwipeStartY = y;
            return true;
        }
        if (bonusSwipePointer < 0) return false;
        if (action == IOSTouch.ACTION_MOVE) {
            i = ev.findPointerIndex(bonusSwipePointer);
            if (i < 0) return true;
            y = ev.getY(i);
            core.dragBonusLid(bonusSwipeStartY - y);
            if (Screens.steamerLidY(core, layout) <= Screens.steamerReleaseY(core, layout)) {
                core.swipeBonus();
                bonusSwipePointer = -1;
                tick();
            }
            return true;
        }
        if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_POINTER_UP
                || action == IOSTouch.ACTION_CANCEL) {
            if (action != IOSTouch.ACTION_CANCEL
                    && ev.getPointerId(ev.getActionIndex()) != bonusSwipePointer) return true;
            bonusSwipePointer = -1;
            core.dragBonusLid(0f);
            return true;
        }
        return true;
    }

    private static final int CASE_IDLE = 0, CASE_TAP = 1, CASE_SHELF = 2, CASE_EDGE = 3;
    private int caseGesture;
    private float caseDownX, caseDownY;
    private int caseHit;

    /**
     * The display case: taps step the shelf, a sideways drag scrolls it, and the position bar
     * drags straight to an entry.
     *
     * Which one it is only becomes clear as the finger moves, so the tap is held until it lifts.
     * That is affordable here and nowhere else in this game: on the title screen a touch is
     * browsing, not a keystroke. Key taps are handed straight back to the caller instead of
     * being swallowed as "outside" — a key still lights up and still puts the case away, so the
     * deck behaves the same whether the case is up or not.
     */
    private boolean handleCase(IOSTouch ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            // Story touches go to the featured dumpling or dismiss the popup.
            if (core.storyOpen() || core.keyAt(x, y, layout) >= 0) return false;
            caseHit = Showcase.hit(core, layout, x, y);
            caseDownX = x;
            caseDownY = y;
            caseGesture = CASE_TAP;
            return true;
        }
        if (caseGesture == CASE_IDLE) return false;

        if (action == IOSTouch.ACTION_MOVE) {
            // A drag can move freely on both axes.
            float dx = x - caseDownX;
            if (caseGesture == CASE_TAP && Math.max(Math.abs(dx), Math.abs(y - caseDownY)) > layout.unit * 0.7f) {
                caseGesture = CaseUi.canStartDrag(caseDownX, layout) ? CASE_SHELF : CASE_EDGE;
                if (caseGesture == CASE_SHELF) core.beginCaseDrag(caseDownX, caseDownY);
            }
            if (caseGesture == CASE_SHELF) {
                int before = core.caseIndex;
                core.caseDragTo(x, y, layout);
                if (core.caseIndex != before)
                    tick();
            }
            return true;
        }
        if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_CANCEL
                || action == IOSTouch.ACTION_POINTER_UP) {
            if (caseGesture == CASE_TAP && action != IOSTouch.ACTION_CANCEL) tapCase(caseHit);
            core.endCaseDrag();
            caseGesture = CASE_IDLE;
        }
        return true;
    }

    /** A touch that lifted without becoming a drag. */
    private void tapCase(int hit) {
        if (hit >= Showcase.HIT_ENTRY) {
            CaseUi.tap(core, hit - Showcase.HIT_ENTRY);
        } else if (hit == Showcase.HIT_FOCUS) {
            CaseUi.tap(core,core.caseIndex);
        } else if (hit == Showcase.HIT_PREV) {
            core.scrollCase(-1);
        } else if (hit == Showcase.HIT_NEXT) {
            core.scrollCase(1);
        } else if (hit == Showcase.HIT_UP) {
            core.scrollCaseRow(-1);
        } else if (hit == Showcase.HIT_DOWN) {
            core.scrollCaseRow(1);
        } else if (hit == Showcase.HIT_CLOSE || hit == Showcase.HIT_OUTSIDE) {
            core.closeCase();
        } else {
            return;
        }
        tick();
    }

    /** True while a finger is carrying one of the boss's elements. */
    private boolean bossDragging;
    /** Stable pointer that owns the drag; other fingers remain free to tap the key deck. */
    private int bossDragPointer = -1;
    private boolean bossPinching;
    private float lastBossDragHaptic = -1f;

    /**
     * The boss's elements: a tap on one acts at once, a drag on one carries it.
     *
     * Which of the two it is needs no waiting, and that is the whole reason this can exist in play at
     * all. A drag may not start on a key, because telling a drag from a tap means holding the tap
     * back and every tap here is a keystroke — but a boss element is not a key and nothing else
     * claims a touch on one, so the element itself does the disambiguating. A touch that lands on a
     * draggable element is a drag from that frame; a touch on a tappable one is a tap on that frame.
     * The display case's position bar works the same way and for the same reason.
     *
     * Elements sit in the upper field, clear of the panic swipe's catchment in the lower half, so the
     * two gestures cannot be confused either.
     */
    private boolean handleRainbowCat(IOSTouch ev,int action) {
        RainbowCat a=core.boss.cat;
        int i=action==IOSTouch.ACTION_MOVE && a.pointer>=0?ev.findPointerIndex(a.pointer):ev.getActionIndex();
        if(i<0)return false;
        if(action==IOSTouch.ACTION_MOVE)for(int h=0;h<ev.getHistorySize();h++)
            a.touch(core,layout,action,ev.getPointerId(i),ev.getHistoricalX(i,h),ev.getHistoricalY(i,h));
        return a.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
    }

    private boolean handleAlligator(IOSTouch ev,int action) {
        Alligator a=core.boss.alligator;
        int i=action==IOSTouch.ACTION_MOVE && a.pointer>=0?ev.findPointerIndex(a.pointer):ev.getActionIndex();
        if(i<0)return false;
        if(action==IOSTouch.ACTION_MOVE)for(int h=0;h<ev.getHistorySize();h++)
            a.touch(core,layout,action,ev.getPointerId(i),ev.getHistoricalX(i,h),ev.getHistoricalY(i,h));
        return a.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
    }

    private boolean handleBoss(IOSTouch ev, int action) {
        if (core.state != GameCore.PLAY) return false;
        // A second finger during a carry is not a new boss gesture. In particular, let a pointer
        // landing on the deck fall through to ordinary key routing without replacing the cap owner.
        if (bossDragging && action == IOSTouch.ACTION_POINTER_DOWN) return false;
        if (action == IOSTouch.ACTION_POINTER_DOWN && ev.getPointerCount() == 2) {
            float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
            if (core.beginBossPinch((float) Math.sqrt(dx * dx + dy * dy),
                    ev.getX(0), ev.getY(0), ev.getX(1), ev.getY(1))) {
                bossPinching = true;
                bossDragging = false;
                bossDragPointer = -1;
                return true;
            }
        }
        if (bossPinching) {
            if (action == IOSTouch.ACTION_MOVE && ev.getPointerCount() >= 2) {
                float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
                if (core.pinchBoss((float) Math.sqrt(dx * dx + dy * dy),
                        ev.getX(0), ev.getY(0), ev.getX(1), ev.getY(1), layout)) tick();
                return true;
            }
            if (action == IOSTouch.ACTION_POINTER_UP || action == IOSTouch.ACTION_UP
                    || action == IOSTouch.ACTION_CANCEL) {
                core.endBossPinch();
                bossPinching = false;
                return true;
            }
        }
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            if (y > layout.deckTop) return false;          // that is the key deck
            if (core.grabBoss(x, y)) {
                bossDragging = true;
                bossDragPointer = ev.getPointerId(i);
                tick();
                return true;
            }
            if (core.tapBoss(x, y, layout)) {
                tick();
                return true;
            }
            return false;
        }
        if (!bossDragging) return false;

        if (action == IOSTouch.ACTION_MOVE) {
            i = ev.findPointerIndex(bossDragPointer);
            if (i < 0) return true;
            x = ev.getX(i);
            y = ev.getY(i);
            // Every sample in the batch, so a quick carry off the edge is not missed between frames.
            for (int h = 0; h < ev.getHistorySize(); h++) {
                if (core.dragBoss(ev.getHistoricalX(i, h), ev.getHistoricalY(i, h), layout)) {
                    bossDragging = false;
                    bossDragPointer = -1;
                    completedBossDragHaptic();
                    return true;
                }
            }
            if (core.dragBoss(x, y, layout)) {
                bossDragging = false;
                bossDragPointer = -1;
                completedBossDragHaptic();
            } else {
                // A rejected mushroom sweep cancels ownership inside Boss.dragTo().
                if (core.boss.held < 0 && core.boss.held != -2 && core.boss.held != -3) {
                    bossDragging = false;
                    bossDragPointer = -1;
                }
                dragHaptic();
            }
            return true;
        }
        boolean ownerUp = action == IOSTouch.ACTION_UP
                || action == IOSTouch.ACTION_POINTER_UP
                && ev.getPointerId(ev.getActionIndex()) == bossDragPointer;
        if (ownerUp || action == IOSTouch.ACTION_CANCEL) {
            // Let go part-way: whatever was held stays where it was dropped and carries on
            // counting down. Giving up on a drag is a decision, not a mistake.
            core.releaseBoss();
            bossDragging = false;
            bossDragPointer = -1;
            return true;
        }
        // A non-owner POINTER_UP belongs to its own key tap, not to this continuing drag.
        return action != IOSTouch.ACTION_POINTER_UP;
    }

    private int pushPointer = -1;
    private float pushStartY;

    /** Track the rescue finger independently of thumbs tapping keys. */
    private boolean handlePush(IOSTouch ev, int action) {
        if (action == IOSTouch.ACTION_CANCEL) {
            boolean owned = pushPointer >= 0;
            pushPointer = -1;
            return owned;
        }
        if (action == IOSTouch.ACTION_DOWN) pushPointer = -1;
        int i = action == IOSTouch.ACTION_MOVE ? ev.findPointerIndex(pushPointer) : ev.getActionIndex();
        if (i < 0) { pushPointer = -1; return false; }
        int id = ev.getPointerId(i);
        float x = ev.getX(i), y = ev.getY(i);
        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            if (pushPointer >= 0 || core.state != GameCore.PLAY
                    || !layout.inPushZone(x,y) || core.keyAt(x,y,layout) >= 0) return false;
            pushPointer = id;
            pushStartY = y;
            return true;
        }
        if (pushPointer != id) return false;
        // A quick flick may deliver its final travel only on lift.
        if (action == IOSTouch.ACTION_MOVE || action == IOSTouch.ACTION_UP
                || action == IOSTouch.ACTION_POINTER_UP) {
            if (pushStartY-y >= layout.enemyR*1.6f) {
                if (core.swipeUp(layout)) tick();
                pushPointer = -1;
            }
            if (action != IOSTouch.ACTION_MOVE) pushPointer = -1;
        }
        return true;
    }

    /**
     * NINJA is a blade: a stroke cuts every letter it sweeps past. Returns true when the event
     * belonged to the gesture, so the caller leaves it alone.
     *
     * This used to grab a letter and drag it, which is why the mode felt weak — one letter per
     * gesture, and only if the gesture happened to start on one.
     *
     * One touch may hold several strokes: the core rests a stroke that stops moving and wakes a
     * new one on the next move, so there is nothing to send from here for that — every MOVE sample
     * already goes to {@link GameCore#sliceTo}, which is where both decisions are made. What this
     * tracks is only whether the finger is on the glass at all, hence {@code touchDown}.
     */
    private boolean handleNinja(IOSTouch ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == IOSTouch.ACTION_DOWN || action == IOSTouch.ACTION_POINTER_DOWN) {
            if (y > layout.deckTop) return false;          // that is the key deck
            core.beginStroke(x, y);
            return true;
        }

        if (action == IOSTouch.ACTION_MOVE) {
            // Every sample in the batch, not just the newest. A fast swipe arrives as one event
            // carrying several positions, and slicing only the last one leaves gaps in the cut.
            for (int h = 0; h < ev.getHistorySize(); h++) {
                if (core.sliceTo(ev.getHistoricalX(i, h), ev.getHistoricalY(i, h), layout) > 0) {
                    tick();
                }
            }
            if (core.sliceTo(x, y, layout) > 0) tick();
            return true;
        }

        if (action == IOSTouch.ACTION_UP || action == IOSTouch.ACTION_CANCEL
                || action == IOSTouch.ACTION_POINTER_UP) {
            boolean had = core.touchDown;
            core.endStroke();
            return had;
        }
        return core.touchDown;
    }

    private void dragHaptic() {
        if (elapsedClock - lastBossDragHaptic < .055f) return;
        lastBossDragHaptic = elapsedClock;
        tick();
    }

    private void completedBossDragHaptic() {
        if (core.boss.kind != Boss.OCTOPUS || core.boss.octoDeath <= 0f) {
            tick();
            return;
        }
        tick();
        delayedHaptic = .072f;
    }

    private void tutorialFeedback() {
        int feedback=core.onboarding.takeFeedback(core);
        if(feedback>1 && host!=null)host.impact();
        else if(feedback>0)tick();
    }

    private void tick() {
        if (host != null) host.tick();
    }

    /** Native display-link elapsed seconds, with physics capped after an interrupted frame. */
    public void update(float elapsed) {
        if (background || layout.w <= 0 || elapsed < 0f || Float.isNaN(elapsed)
                || Float.isInfinite(elapsed)) return;
        if (profileReplay != null) { profileReplay.update(elapsed, layout); return; }
        elapsedClock += elapsed;
        if (delayedHaptic > 0f) {
            delayedHaptic -= elapsed;
            if (delayedHaptic <= 0f) tick();
        }
        boolean playing = core.state == GameCore.PLAY && !core.paused;
        if(core.cloudUi.update(core,elapsed)) {cancelPointers();core.clock+=Math.min(elapsed,.1f);}
        else core.update(Math.min(elapsed, .05f), elapsed, layout);
        if (!KeyboardInput.available(core)) keyboard.clear();
        int external=core.preferences.takeExternal(core);
        if(external!=0) {
            if(external==PlayerSettings.LEADERBOARD) {
                cancelPointers();leaderboardAction=core.leaderboardUi.take(core);
            } else if(external==PlayerSettings.ACHIEVEMENTS) core.preferences.achievementRequested=true;
            else if(host!=null) host.openAppAction(external==PlayerSettings.SHARE);
            else externalFinished();
        }
        tutorialFeedback();
        if(core.duel!=null) {
            int feedback=core.duel.takeFeedback();
            if(feedback==2 && host!=null)host.impact();
            else if(feedback==1)tick();
        }
        int caveFeedback=Math.max(core.cart.scene.takeFeedback(),Math.max(core.cave.effects.takeFeedback(),core.mining.scene.takeFeedback()));
        if(caveFeedback>0 && !core.paused && !core.settingsOpen)tick();
        int wardrobeFeedback=core.wardrobe.screen.takeFeedback();
        if(wardrobeFeedback==2 && host!=null)host.impact();
        else if(wardrobeFeedback>0)tick();
        for (int i = 0, n = core.releaseNotes.takeFeedback(); i < n; i++) tick();
        for (int i = 0; i < core.starPickups; i++) tick();
        if(core.starBlastHaptic==2 && host!=null) host.impact();
        else if(core.starBlastHaptic==1) tick();
        if (playing && core.boss.octoImpact) tick();
        if (playing && host != null && core.bossDeathHaptic > 0) {
            if (core.bossDeathHaptic == 2) host.impact();
            else tick();
        }
    }

    public void draw(Painter painter) {
        if (profileReplay != null) { Renderer.draw(painter, profileReplay.core, layout); return; }
        if (layout.w > 0) {Renderer.draw(painter, core, layout);core.cloudUi.draw(painter,core,layout);}
    }

    /** Simulator scenes use the same setup methods as the developer panel. */
    public String debugStatus() {
        if (!BuildFlags.DEVELOPER) return "";
        if(core.duel!=null) {
            Duel d=core.duel;DuelHand near=d.hand[0],far=d.hand[1];
            return "duel="+d.phase+";rule="+d.rule+";cpu="+d.cpu+";paused="+core.paused
                    +";nearScore="+d.value(near)+";farScore="+d.value(far)
                    +";nearKey="+near.wanted()+";farKey="+far.wanted();
        }
        if (profileReplay != null) return "swamp-replay;loop=" + profileReplay.loops
                + ";tick=" + profileReplay.tick + ";stage=" + profileReplay.core.stage
                + ";lives=" + profileReplay.core.lives;
        return "state=" + core.state + ";stage=" + core.stage + ";paused=" + core.paused
                + ";score=" + core.score + ";lives=" + core.lives + ";case=" + core.caseOpen
                + ";stars=" + core.starBonus + ";mode=" + core.mode + ";starter=" + core.starter.open
                + ";starterReady=" + (core.starter.open && !core.starter.exiting && core.starter.age>=Starter.READY)
                + ";starterConfirm=" + core.starter.canConfirm()
                + ";firstStart=" + TitleStart.visible(core)
                + ";selectedMode=" + core.modes.selected + ";firstMenu=" + Starter.hideCase(core)
                + ";menuIdle=" + (core.modes.transition>=1 && core.modes.swipeOffset==0)
                + ";keyboardPresses=" + keyboard.presses + ";keyboardGlyph=" + keyboard.lastGlyph;
    }

    public void debugScene(String scene) {
        if (!BuildFlags.DEVELOPER || scene == null || layout.w <= 0) return;
        if (scene.equals("profile:swamp") || scene.equals("profile:swamp-mono")) {
            cancelPointers();
            profileReplay = new GatorReplay(Boss.ALLIGATOR, scene.endsWith("-mono"), true, true);
            return;
        }
        profileReplay = null;
        // Explicit launch-only grants exercise the normal durable progress and sync path.
        if (scene.startsWith("progress:")) {
            String[] values = scene.split(":");
            if (values.length != 4) return;
            int score, who, count;
            try {
                score = Integer.parseInt(values[1]);
                who = Integer.parseInt(values[2]);
                count = Integer.parseInt(values[3]);
            } catch (NumberFormatException invalid) { return; }
            if (score < 0 || score > 1000000 || who < 0 || who >= Collect.COUNT
                    || count < 0 || count > 10) return;
            if (!core.progress.available()) return;
            cancelPointers(); Pause.resume(core); core.toTitle();
            core.progress.startRun(0);
            for (int i = 0; i < count; i++)
                core.progress.reward(who, core.collectionCounts[who] == 0 && i == 0, "steamer", score);
            core.progress.finishRun(score, false);
            core.progress.apply(core);
            return;
        }
        if(scene.startsWith("cloud:")) {
            String state=scene.substring(6);
            int status;
            switch(state) {
                case "intro":case "sign-in":status=CloudSaveUi.SIGN_IN;break;
                case "drive":status=CloudSaveUi.DRIVE;break;
                case "pending":status=CloudSaveUi.PENDING;break;
                case "failed":case "notice":status=CloudSaveUi.FAILED;break;
                case "account":status=CloudSaveUi.ACCOUNT;break;
                default:return;
            }
            cancelPointers();Pause.resume(core);core.toTitle();
            core.releaseNotes.open=false;core.onboarding.clear();
            core.onboarding.saved|=Onboarding.SKIPPED;
            cloudPreview=true;
            core.cloudUi.status(status);core.cloudUi.failureShown=false;
            core.cloudUi.notice=state.equals("notice");
            core.cloudUi.character=Collect.STAR_FIRST;
            core.cloudUi.pending=-1;
            core.cloudUi.show(state.equals("intro"));
            if(state.equals("notice"))core.cloudUi.open=false;
            return;
        }
        cloudPreview=false;
        if(scene.equals("duel") || scene.equals("duel:rush") || scene.equals("duel:splat") || scene.equals("duel:tug")) {
            cancelPointers();Pause.resume(core);core.toTitle();
            core.modes.restore(ModeSelector.HEAD_TO_HEAD);
            core.modes.start(core);
            if(core.duel==null)return;
            if(!scene.equals("duel")) {
                core.duel.cpu=2;
                core.duel.rule=scene.equals("duel:splat")?Duel.SPLAT:scene.equals("duel:tug")?Duel.TUG:Duel.RUSH;
                core.duel.start(core,layout);
            }
            return;
        }
        int stage = 0;
        if (scene.startsWith("stage:")) {
            try { stage = Integer.parseInt(scene.substring(6)); }
            catch (NumberFormatException invalid) { return; }
        } else if (!scene.equals("title") && !scene.equals("case") && !scene.equals("play")
                && !scene.equals("keyboard:4") && !scene.equals("keyboard:6")
                && !scene.equals("stars") && !scene.equals("steamer") && !scene.equals("ninja")
                && !scene.equals("pause")) return;
        cancelPointers();
        Pause.resume(core);
        if(core.duel!=null)core.duel.leave(core);
        if (scene.equals("title")) { core.toTitle(); return; }
        if (scene.equals("case")) { core.toTitle(); core.openCase(); return; }
        if(core.modes.headToHead())core.modes.restore(ModeSelector.ADVENTURE);
        core.startGame();
        if (scene.startsWith("keyboard:")) {
            core.runFullRoster = core.fullRoster = scene.equals("keyboard:6");
            core.rosterSceneT = core.stageBanner = 0;
            core.onboarding.clear();
            core.onboarding.saved |= Onboarding.SKIPPED;
            // Test native input without racing enemies while XCTest waits for app idleness.
            core.spawnTimer = core.powerTimer = Float.POSITIVE_INFINITY;
        }
        else if (scene.equals("stars")) core.playtestStars(layout);
        else if (scene.equals("steamer")) core.playtestSteamer(layout);
        else if (scene.equals("ninja")) core.playtestMode(Power.NINJA, layout);
        else if (scene.startsWith("stage:")) core.jumpToStage(stage, layout);
        else if (scene.equals("pause")) Pause.open(core);
    }
}
