package com.dddumpling.game;

import android.content.Context;
import android.graphics.Canvas;
import android.hardware.input.InputManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

/** Input, insets and the frame loop. All drawing is delegated to {@link Renderer}. */
public class GameView extends View implements InputManager.InputDeviceListener, SensorEventListener {

    private final GameCore core;
    private final OutfitShake outfitShake=new OutfitShake();
    private SensorManager motion;
    private Sensor accelerometer;
    private boolean motionListening;
    private void stopOutfitMotion() {
        if(motionListening){motion.unregisterListener(this);motionListening=false;}
        outfitShake.reset();
    }
    private void syncOutfitMotion() {
        boolean wanted=!background && isAttachedToWindow() && hasWindowFocus()
                && gatorReplay==null && core.wardrobe.screen.acceptsShake(core);
        if(!wanted){stopOutfitMotion();return;}
        if(!motionListening && accelerometer!=null)
            motionListening=motion.registerListener(this,accelerometer,SensorManager.SENSOR_DELAY_GAME);
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}
    @Override public void onSensorChanged(SensorEvent event) {
        if(background || !hasWindowFocus() || gatorReplay!=null || !core.wardrobe.screen.acceptsShake(core)){
            stopOutfitMotion();return;
        }
        float g=SensorManager.GRAVITY_EARTH;
        if(outfitShake.sample(event.values[0]/g,event.values[1]/g,event.values[2]/g,event.timestamp/1000000L)
                && core.wardrobe.screen.shake(core)) {tick();invalidate();stopOutfitMotion();}
    }
    private final Layout layout = new Layout();
    private final CanvasPainter painter;
    private final SettingsInput settingsInput = new SettingsInput();
    private final KeyboardInput keyboard = new KeyboardInput();
    private GatorReplay gatorReplay;
    private String replayMode,replayToken;
    private int replayLoops;
    private boolean replayReady;
    void gatorProfile(String mode) {
        gatorProfile(mode,"");
    }
    void gatorProfile(String mode,String token) {
        if(!BuildFlags.DEVELOPER)return;
        boolean monochrome=mode.contains("mono-");
        String sceneMode=mode.replace("mono-","");
        boolean swamp="swamp-cached".equals(sceneMode) || "swamp-baseline".equals(sceneMode);
        boolean crystal="crystal-cached".equals(sceneMode) || "crystal-vector".equals(sceneMode);
        boolean slime="slime-cached".equals(sceneMode) || "slime-vector".equals(sceneMode);
        boolean divide="divide-cached".equals(sceneMode) || "divide-vector".equals(sceneMode);
        boolean water="underwater-cached".equals(sceneMode) || "underwater-vector".equals(sceneMode);
        if(!swamp && !slime && !divide && !water && !crystal && !"cached".equals(sceneMode) && !"vector".equals(sceneMode) && !"stop".equals(mode))return;
        cancelPointers();
        painter.cacheArt=!mode.endsWith("vector");
        painter.cacheSwampScene=!"swamp-baseline".equals(sceneMode);
        gatorReplay="stop".equals(mode)?null:new GatorReplay(water?Boss.OCTOPUS:divide || crystal?Boss.SPLITTER:slime?Boss.SLIME:Boss.ALLIGATOR,monochrome,water || crystal,swamp);
        replayMode=mode;replayToken=token;replayReady=false;replayLoops=0;
        if(gatorReplay!=null)painter.warmArt();
        last=0;refreshNavigation();invalidate();
    }

    private float padL, padT, padR, padB;
    private long last;
    private boolean background;
    private int pausePress;
    private boolean overGesture;
    private int settingsPointer=-1;
    private Runnable navigationChanged;
    void navigationChanged(Runnable listener) { navigationChanged = listener; }
    private void refreshNavigation() { if (navigationChanged != null) navigationChanged.run(); }
    boolean handlesBack() { return gatorReplay!=null || Pause.handlesBack(core); }
    boolean paused() { return core.paused; }
    private void cancelPointers() {
        keyboard.clear();
        core.cancelTownInput();
        settingsInput.cancel();
        core.releaseNotes.cancelTouch();
        core.updatePrompt.cancelTouch();
        starDragPointer = bonusSwipePointer = bossDragPointer = -1;
        bossDragging = bossPinching = false;
        pushPointer = -1;
        caseGesture = CASE_IDLE; pausePress = 0; overGesture = false;
        Pause.release(core);
    }
    boolean back() {
        if(gatorReplay!=null) {gatorProfile("stop");return true;}
        core.diagnostic("android-back");
        if (!handlesBack()) return false;
        cancelPointers();
        boolean handled = Pause.back(core);
        last = 0; refreshNavigation(); invalidate();
        return handled;
    }
    void background(boolean hidden) {
        background = hidden; last = 0;
        if(hidden)stopOutfitMotion();
        if (hidden) { cancelPointers(); if(!core.settingsOpen) Pause.open(core); }
        refreshNavigation(); invalidate();
    }


    GameView(Context ctx, GameCore.Store store, GameCore.Sound sound) {
        super(ctx);
        Localization.systemLanguage(android.os.LocaleList.getDefault().toLanguageTags());
        motion=(SensorManager)ctx.getSystemService(Context.SENSOR_SERVICE);
        accelerometer=motion==null?null:motion.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        painter = new CanvasPainter(loadFace(ctx));
        core = new GameCore(store, SystemClock.elapsedRealtimeNanos(),
                !BuildFlags.DEVELOPER || BuildFlags.PLAY_GAMES);
        if(BuildFlags.DEVELOPER)core.diagnostics=RuntimeDiagnostics::record;
        core.sound = sound;
        // Has to be after the sound is attached, and before the Activity resumes: the loaded
        // choice is otherwise never announced and the backend picks its own fallback.
        core.startMusic();
        setKeepScreenOn(true);
        setClickable(true);
        // Allocate/upload the small immutable textures before a boss can enter.
        post(painter::warmArt);
    }

    /**
     * The bundled Bungee face, or null to let {@link CanvasPainter} fall back to the
     * platform sans-serif. A missing or unreadable font must never stop the game starting.
     */
    private static android.graphics.Typeface loadFace(Context ctx) {
        try {
            return android.graphics.Typeface.createFromAsset(ctx.getAssets(),
                    "fonts/Bungee-Regular.ttf");
        } catch (Throwable e) {
            return null;
        }
    }

    GameCore core() { return core; }

    boolean keyboardEvent(KeyEvent event) {
        if(gatorReplay!=null && event.getKeyCode()>=KeyEvent.KEYCODE_A
                && event.getKeyCode()<=KeyEvent.KEYCODE_Z)return true;
        InputDevice device = event.getDevice();
        // UHID keyboards (including scrcpy) can report isExternal() == false.
        // Require a non-virtual alphabetic keyboard and reject IME events instead.
        if (background || !hasWindowFocus() || device == null || device.isVirtual()
                || !device.supportsSource(InputDevice.SOURCE_KEYBOARD)
                || device.getKeyboardType() != InputDevice.KEYBOARD_TYPE_ALPHABETIC
                || (event.getFlags() & KeyEvent.FLAG_SOFT_KEYBOARD) != 0) return false;
        int letter = event.getKeyCode() - KeyEvent.KEYCODE_A + 'a';
        if (event.getAction() == KeyEvent.ACTION_UP) return keyboard.up(letter);
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.isCtrlPressed()
                || event.isAltPressed() || event.isMetaPressed() || event.isFunctionPressed()) return false;
        int result = keyboard.down(core, layout, letter, event.getRepeatCount() > 0);
        if (result > 0) {
            if (BuildFlags.DEVELOPER) android.util.Log.d("DDDKeyboard",
                    "press=" + keyboard.presses + " glyph=" + keyboard.lastGlyph);
            tick(); invalidate();
        }
        return result >= 0;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        last = 0;
        ((InputManager)getContext().getSystemService(Context.INPUT_SERVICE))
                .registerInputDeviceListener(this, null);
    }
    @Override protected void onDetachedFromWindow() {
        stopOutfitMotion();
        ((InputManager)getContext().getSystemService(Context.INPUT_SERVICE)).unregisterInputDeviceListener(this);
        keyboard.clear();
        super.onDetachedFromWindow();
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) {keyboard.clear();stopOutfitMotion();}
    }
    @Override public void onInputDeviceAdded(int id) { keyboard.clear(); }
    @Override public void onInputDeviceChanged(int id) { keyboard.clear(); }
    @Override public void onInputDeviceRemoved(int id) { keyboard.clear(); }

    private void relayout() {
        if (getWidth() > 0 && getHeight() > 0) {
            layout.compute(getWidth(), getHeight(), padL, padT, padR, padB);
        }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        relayout();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        float[] p = Build.VERSION.SDK_INT >= 30 ? modernInsets(in) : legacyInsets(in);
        padL = p[0]; padT = p[1]; padR = p[2]; padB = p[3];
        relayout();
        return super.onApplyWindowInsets(in);
    }

    // Isolated so the API-30 types are never resolved on older devices.
    private static float[] modernInsets(WindowInsets in) {
        android.graphics.Insets i = in.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        return new float[] {i.left, i.top, i.right, i.bottom};
    }

    @SuppressWarnings("deprecation")
    private static float[] legacyInsets(WindowInsets in) {
        return new float[] {in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom()};
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        if(gatorReplay!=null)return true;
        if(BuildFlags.DEVELOPER && (core.onboarding.briefing || core.onboarding.hintKind!=0)
                && ev.getActionMasked()!=MotionEvent.ACTION_MOVE)
            core.diagnostic("tutorial-touch action="+ev.getActionMasked()+" fingers="+ev.getPointerCount()
                    +" x="+ev.getX(ev.getActionIndex())+" y="+ev.getY(ev.getActionIndex()));
        try { return touch(ev); }
        finally { refreshNavigation(); }
    }
    private boolean touch(MotionEvent ev) {
        if (background) return true;
        int cloudIndex=ev.getActionIndex();
        if(core.cloudUi.open)
            return core.cloudUi.touch(core,layout,ev.getActionMasked(),ev.getPointerId(cloudIndex),
                    ev.getX(cloudIndex),ev.getY(cloudIndex));
        if(core.cloudUi.noticeTouch(core,layout,ev.getActionMasked(),ev.getPointerId(cloudIndex),
                ev.getX(cloudIndex),ev.getY(cloudIndex)))return true;
        if(core.duel!=null) {
            int action=ev.getActionMasked(),i=ev.getActionIndex();
            if(action==MotionEvent.ACTION_MOVE) {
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
            if (action == MotionEvent.ACTION_DOWN) pausePress = hit;
            else if (action == MotionEvent.ACTION_MOVE && hit != pausePress) pausePress = 0;
            else if (action == MotionEvent.ACTION_UP) {
                int selected = pausePress; pausePress = 0;
                if (selected != 0 && selected == hit) { Pause.action(core, hit); last = 0; tick(); }
            } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN)
                pausePress = 0;
            return true;
        }
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int i = ev.getActionIndex();
            if (Pause.entryHit(core,layout,ev.getX(i),ev.getY(i))) {
                cancelPointers();
                Pause.open(core);
                last = 0; tick();
                return true;
            }
        }
        if(core.wardrobe.screen.touch(core,layout,action,ev.getPointerId(ev.getActionIndex()),
                ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex())))return true;
        if(core.updatePrompt.touch(core,layout,action,ev.getPointerId(ev.getActionIndex()),
                ev.getX(ev.getActionIndex()),ev.getY(ev.getActionIndex())))return true;
        if (core.starter.open) {
            int i=action==MotionEvent.ACTION_MOVE?0:ev.getActionIndex();
            core.starter.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            return true;
        }
        if (core.townOpen) {
            if (action == MotionEvent.ACTION_CANCEL) core.cancelTownInput();
            else if (action == MotionEvent.ACTION_MOVE) {
                for (int i=0;i<ev.getPointerCount();i++)
                    core.townTouch(layout,2,ev.getPointerId(i),ev.getX(i),ev.getY(i));
            } else {
                int i=ev.getActionIndex();
                int townAction=(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN) ? 0 : 1;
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
            int i=action==MotionEvent.ACTION_MOVE?ev.findPointerIndex(settingsPointer):ev.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN) settingsPointer=ev.getPointerId(ev.getActionIndex());
            if(i>=0 && settingsInput.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i))) {
                try {
                    getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(PrivacyUi.URL)));
                } catch (android.content.ActivityNotFoundException unavailable) {
                    new android.app.AlertDialog.Builder(getContext()).setTitle(Localization.text("Privacy policy"))
                            .setMessage(PrivacyUi.URL).setPositiveButton(Localization.text("OK"), null).show();
                }
            }
            return true;
        }
        // Own the whole gesture, even if the return fade reaches the title before lift.
        if (overGesture || core.state == GameCore.OVER || core.returnFade > 0f) {
            if (action == MotionEvent.ACTION_DOWN) {
                overGesture = true;
                core.tapGameOver(ev.getX(),ev.getY(),layout);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                overGesture = false;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN && PrivacyUi.hit(core, layout, ev.getX(), ev.getY())) {
            cancelPointers();
            PlayerSettings.open(core);
            return true;
        }

        int modePointer=action==MotionEvent.ACTION_MOVE?ev.findPointerIndex(core.modes.pointer):ev.getActionIndex();
        if(modePointer>=0 && core.modes.touch(core,layout,action,ev.getPointerId(modePointer),
                ev.getX(modePointer),ev.getY(modePointer)))return true;

        if (handleLandPicker(ev, action)) return true;

        if (core.state == GameCore.TITLE) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN
                    || action == MotionEvent.ACTION_MOVE) {
                int titlePointer = action == MotionEvent.ACTION_MOVE ? 0 : ev.getActionIndex();
                core.titleTouchDown = true;
                core.titleTouchX = ev.getX(titlePointer);
                core.titleTouchY = ev.getY(titlePointer);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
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
        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN)
                && core.tapPower(ev.getX(ev.getActionIndex()), ev.getY(ev.getActionIndex()), layout)) {
            tick();
            return true;
        }

        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN)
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
        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN)
                && core.tapCompanion(ev.getX(ev.getActionIndex()), ev.getY(ev.getActionIndex()),
                        layout)) {
            handlePush(ev,action);
            tick();
            return true;
        }

        // Rescue swipe: an upward drag from the field or empty space around the keys.
        // Needs MOVE events, so it is handled before the down-only filter. After the blade,
        // because during a NINJA frenzy a stroke through that strip is a cut and should stay one.
        if (handlePush(ev, action)) return true;

        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN) {
            return true;
        }
        // Both thumbs are first-class: pointer-down counts, not just the primary pointer.
        int idx = ev.getActionIndex();
        float x = ev.getX(idx), y = ev.getY(idx);

        if (core.state == GameCore.BONUS) {
            // Mash any key to hammer the steamer open.
            int mash = core.keyAt(x, y, layout);
            if (mash >= 0) {
                core.tapBonus(mash, (android.os.SystemClock.uptimeMillis()-ev.getEventTime())/1000f);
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
    private boolean handleMining(MotionEvent ev,int action) {
        CaveMiningInput input=core.mining.input;
        if(!core.mining.active){input.release();return false;}
        int i=ev.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN)
            return input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i));
        if(action==MotionEvent.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0)return input.move(core,layout,input.pointer,ev.getX(owner),ev.getY(owner));
            input.release();return true;
        }
        if(action==MotionEvent.ACTION_CANCEL)input.release();
        else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleCart(MotionEvent ev,int action) {
        CaveCartInput input=core.cart.input;
        if(!core.cart.active){input.release();return false;}
        int i=ev.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN)
            return input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i));
        if(action==MotionEvent.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0)return input.move(core,layout,input.pointer,ev.getX(owner),ev.getY(owner));
            input.release();return true;
        }
        if(action==MotionEvent.ACTION_CANCEL)input.release();
        else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleCave(MotionEvent ev, int action) {
        CaveInput input=core.cave.input;
        if (!Cave.active(core)) { input.release(); return false; }
        int i=ev.getActionIndex();
        if (action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN) {
            if (input.down(core,layout,ev.getPointerId(i),ev.getX(i),ev.getY(i))) { tick(); return true; }
        } else if (action==MotionEvent.ACTION_MOVE && input.pointer>=0) {
            int owner=ev.findPointerIndex(input.pointer);
            if(owner>=0) return input.move(core,layout,input.pointer,ev.getX(owner));
            input.release();
        } else if (action==MotionEvent.ACTION_CANCEL) input.release();
        else if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP)
            input.up(ev.getPointerId(i));
        return false;
    }

    private boolean handleLandPicker(MotionEvent ev, int action) {
        if (action == MotionEvent.ACTION_DOWN) {
            landPointer = -1;
            if (!LandPicker.down(core, layout, ev.getX(), ev.getY())) return false;
            if (core.landPickerDragging) landPointer = ev.getPointerId(0);
            tick(); return true;
        }
        if (landPointer < 0) return false;
        if (!LandPicker.visible(core) || action == MotionEvent.ACTION_CANCEL) {
            core.landPickerDragging = false; landPointer = -1; return true;
        }
        int index = ev.findPointerIndex(landPointer);
        if (index < 0) { core.landPickerDragging = false; landPointer = -1; return true; }
        int before = core.landChoice;
        if (action == MotionEvent.ACTION_MOVE) LandPicker.move(core, layout, ev.getX(index), ev.getY(index));
        else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                && ev.getPointerId(ev.getActionIndex()) == landPointer) {
            LandPicker.up(core, layout, ev.getX(index), ev.getY(index)); landPointer = -1;
        }
        if (before != core.landChoice) tick();
        return true;
    }

    private int starDragPointer = -1;
    private float starDragOffsetX;

    /** Grab the Starpath flyer and move it directly left or right. */
    private boolean handleStarDrag(MotionEvent ev, int action) {
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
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
        } else if (action == MotionEvent.ACTION_MOVE && starDragPointer >= 0) {
            int i = ev.findPointerIndex(starDragPointer);
            if (i >= 0) core.stars.dragTo(ev.getX(i) + starDragOffsetX, layout);
            return true;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            // Let the caller also release every held arrow key.
            starDragPointer = -1;
            core.stars.endDrag();
        } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP)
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
    private boolean handleBonusSwipe(MotionEvent ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (!core.bonusSwipeReady() || !Screens.inSteamerLid(core, layout, x, y)) return false;
            bonusSwipePointer = ev.getPointerId(i);
            bonusSwipeStartY = y;
            return true;
        }
        if (bonusSwipePointer < 0) return false;
        if (action == MotionEvent.ACTION_MOVE) {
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
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (action != MotionEvent.ACTION_CANCEL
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
    private boolean handleCase(MotionEvent ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            // Story touches go to the featured dumpling or dismiss the popup.
            if (core.storyOpen() || core.keyAt(x, y, layout) >= 0) return false;
            caseHit = Showcase.hit(core, layout, x, y);
            caseDownX = x;
            caseDownY = y;
            caseGesture = CASE_TAP;
            return true;
        }
        if (caseGesture == CASE_IDLE) return false;

        if (action == MotionEvent.ACTION_MOVE) {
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
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_POINTER_UP) {
            if (caseGesture == CASE_TAP && action != MotionEvent.ACTION_CANCEL) tapCase(caseHit);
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
    /** Android pointer that owns the drag; other fingers remain free to tap the key deck. */
    private int bossDragPointer = -1;
    private boolean bossPinching;
    private long lastBossDragHaptic;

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
    private boolean handleRainbowCat(MotionEvent ev,int action) {
        RainbowCat a=core.boss.cat;
        int i=action==MotionEvent.ACTION_MOVE && a.pointer>=0?ev.findPointerIndex(a.pointer):ev.getActionIndex();
        if(i<0)return false;
        if(action==MotionEvent.ACTION_MOVE)for(int h=0;h<ev.getHistorySize();h++)
            a.touch(core,layout,action,ev.getPointerId(i),ev.getHistoricalX(i,h),ev.getHistoricalY(i,h));
        return a.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
    }

    private boolean handleAlligator(MotionEvent ev,int action) {
        Alligator a=core.boss.alligator;
        int i=action==MotionEvent.ACTION_MOVE && a.pointer>=0?ev.findPointerIndex(a.pointer):ev.getActionIndex();
        if(i<0)return false;
        if(action==MotionEvent.ACTION_MOVE)for(int h=0;h<ev.getHistorySize();h++)
            a.touch(core,layout,action,ev.getPointerId(i),ev.getHistoricalX(i,h),ev.getHistoricalY(i,h));
        return a.touch(core,layout,action,ev.getPointerId(i),ev.getX(i),ev.getY(i));
    }

    private boolean handleBoss(MotionEvent ev, int action) {
        if (core.state != GameCore.PLAY) return false;
        // A second finger during a carry is not a new boss gesture. In particular, let a pointer
        // landing on the deck fall through to ordinary key routing without replacing the cap owner.
        if (bossDragging && action == MotionEvent.ACTION_POINTER_DOWN) return false;
        if (action == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() == 2) {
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
            if (action == MotionEvent.ACTION_MOVE && ev.getPointerCount() >= 2) {
                float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
                if (core.pinchBoss((float) Math.sqrt(dx * dx + dy * dy),
                        ev.getX(0), ev.getY(0), ev.getX(1), ev.getY(1), layout)) tick();
                return true;
            }
            if (action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                core.endBossPinch();
                bossPinching = false;
                return true;
            }
        }
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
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

        if (action == MotionEvent.ACTION_MOVE) {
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
        boolean ownerUp = action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP
                && ev.getPointerId(ev.getActionIndex()) == bossDragPointer;
        if (ownerUp || action == MotionEvent.ACTION_CANCEL) {
            // Let go part-way: whatever was held stays where it was dropped and carries on
            // counting down. Giving up on a drag is a decision, not a mistake.
            core.releaseBoss();
            bossDragging = false;
            bossDragPointer = -1;
            return true;
        }
        // A non-owner POINTER_UP belongs to its own key tap, not to this continuing drag.
        return action != MotionEvent.ACTION_POINTER_UP;
    }

    private int pushPointer = -1;
    private float pushStartY;

    /** Track the rescue finger independently of thumbs tapping keys. */
    private boolean handlePush(MotionEvent ev, int action) {
        if (action == MotionEvent.ACTION_CANCEL) {
            boolean owned = pushPointer >= 0;
            pushPointer = -1;
            return owned;
        }
        if (action == MotionEvent.ACTION_DOWN) pushPointer = -1;
        int i = action == MotionEvent.ACTION_MOVE ? ev.findPointerIndex(pushPointer) : ev.getActionIndex();
        if (i < 0) { pushPointer = -1; return false; }
        int id = ev.getPointerId(i);
        float x = ev.getX(i), y = ev.getY(i);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (pushPointer >= 0 || core.state != GameCore.PLAY
                    || !layout.inPushZone(x,y) || core.keyAt(x,y,layout) >= 0) return false;
            pushPointer = id;
            pushStartY = y;
            return true;
        }
        if (pushPointer != id) return false;
        // A quick flick may deliver its final travel only on lift.
        if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP) {
            if (pushStartY-y >= layout.enemyR*1.6f) {
                if (core.swipeUp(layout)) tick();
                pushPointer = -1;
            }
            if (action != MotionEvent.ACTION_MOVE) pushPointer = -1;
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
    private boolean handleNinja(MotionEvent ev, int action) {
        int i = ev.getActionIndex();
        float x = ev.getX(i), y = ev.getY(i);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (y > layout.deckTop) return false;          // that is the key deck
            core.beginStroke(x, y);
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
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

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_POINTER_UP) {
            boolean had = core.touchDown;
            core.endStroke();
            return had;
        }
        return core.touchDown;
    }

    private void dragHaptic() {
        long now = SystemClock.uptimeMillis();
        if (now - lastBossDragHaptic < 55) return;
        lastBossDragHaptic = now;
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }

    private void completedBossDragHaptic() {
        if (core.boss.kind != Boss.OCTOPUS || core.boss.octoDeath <= 0f) {
            tick();
            return;
        }
        // A hard tear at release, then a second lower beat as the head catches the recoil.
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        postDelayed(() -> performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING), 72L);
    }

    private void bossDeathHaptic() {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }

    private void bossImpactHaptic() {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }

    private void tutorialFeedback() {
        int feedback=core.onboarding.takeFeedback(core);
        if(feedback>1)bossImpactHaptic();
        else if(feedback>0)tick();
    }

    private void tick() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 1f / 60f : (now - last) / 1000f;
        last = now;
        float elapsed = !background ? dt : 0f;
        if (dt > 0.05f) dt = 0.05f;   // a backgrounded app must not teleport the wave

        try {
            if(gatorReplay!=null) {
                if(!background)gatorReplay.update(elapsed,layout);
                painter.bind(c);Renderer.draw(painter,gatorReplay.core,layout);
                if(!background && c.isHardwareAccelerated()) {
                    if(!replayReady) {
                        android.util.Log.i("GatorProfile","ready="+replayMode+" token="+replayToken);
                        replayReady=true;
                    }
                    if(gatorReplay.loops!=replayLoops) {
                        replayLoops=gatorReplay.loops;
                        android.util.Log.i("GatorProfile","loop="+replayLoops+" token="+replayToken);
                    }
                }
                postInvalidateOnAnimation();return;
            }
            boolean playingBeforeUpdate = core.state == GameCore.PLAY && !core.paused && !background && !core.cloudUi.open;
            if (!background) {
                if(core.cloudUi.update(core,elapsed)) {
                    cancelPointers();core.clock+=Math.min(elapsed,.1f);
                } else core.update(dt, elapsed, layout);
                if (!KeyboardInput.available(core)) keyboard.clear();
                if(!core.updatePrompt.open && core.storeUpdate.takeRequest())
                    ((MainActivity)getContext()).openUpdateListing();
                String playLog=core.playthrough.takeExport();
                if(playLog!=null)((MainActivity)getContext()).exportPlaythroughs(playLog);
                int review=core.reviewPrompt.takeRequest(core);
                if(review!=0)((MainActivity)getContext()).requestReview(review==2);
                ((MainActivity)getContext()).updateLeaderboardNotifications();
                int external=core.preferences.takeExternal(core);
                if(external!=0) {
                    if(external==PlayerSettings.LEADERBOARD)cancelPointers();
                    ((MainActivity)getContext()).openAppAction(external);
                }
                if(core.cloudUi.takeAction()!=0) ((MainActivity)getContext()).signInPlayGames();
                tutorialFeedback();
                if(core.duel!=null) {
                    int feedback=core.duel.takeFeedback();
                    if(feedback==2)performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    else if(feedback==1)tick();
                }
                int caveFeedback=Math.max(core.cart.scene.takeFeedback(),Math.max(core.cave.effects.takeFeedback(),core.mining.scene.takeFeedback()));
                if(caveFeedback>0 && !core.paused && !core.settingsOpen)
                    performHapticFeedback(caveFeedback>1?HapticFeedbackConstants.LONG_PRESS:HapticFeedbackConstants.KEYBOARD_TAP);
                int wardrobeFeedback=core.wardrobe.screen.takeFeedback();
                if(wardrobeFeedback>0)performHapticFeedback(wardrobeFeedback==2?HapticFeedbackConstants.LONG_PRESS:HapticFeedbackConstants.KEYBOARD_TAP);
                for (int i = 0, n = core.releaseNotes.takeFeedback(); i < n; i++) tick();
                for (int i = 0; i < core.starPickups; i++) tick();
                if(core.starBlastHaptic>0)
                    performHapticFeedback(core.starBlastHaptic==2?HapticFeedbackConstants.LONG_PRESS:
                            HapticFeedbackConstants.KEYBOARD_TAP,HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            }
            refreshNavigation();
            if (playingBeforeUpdate && core.boss.octoImpact) bossImpactHaptic();
            if (playingBeforeUpdate && core.bossDeathHaptic > 0) {
                if (core.bossDeathHaptic == 2) bossDeathHaptic();
                else tick();
            }
            syncOutfitMotion();
            painter.bind(c);
            Renderer.draw(painter, core, layout);
            core.cloudUi.draw(painter,core,layout);
        } catch (Throwable t) {
            // A throw from inside onDraw would otherwise kill the process with no trace.
            if (getContext() instanceof android.app.Activity) {
                Crash.show((android.app.Activity) getContext(), t);
            }
            return;
        }
        postInvalidateOnAnimation();
    }
}
