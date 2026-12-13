package com.dddumpling.game;

final class TestModeSelector extends Check {
    static GameCore title() {
        Mem store=new Mem();store.collected=1L|(1L<<Collect.BOSS_FIRST);
        GameCore c=new GameCore(store,148);c.landSeen=LandPicker.stateMask();
        c.landChoice=1;c.best=c.landBests[1]=456;
        return c;
    }
    static void tap(GameCore c,Layout L,int direction) {
        float x=direction==0?L.w*.5f:ModeSelector.arrowX(L,direction),y=ModeSelector.y(c,L);
        c.modes.touch(c,L,0,12,x,y);c.modes.touch(c,L,1,12,x,y);
    }
    private static void sceneStarts(Layout L) {
        for(int mode=1;mode<ModeSelector.NAMES.length;mode++) {
            GameCore c=title();c.modes.restore(mode);
            float x=L.w*.5f,y=mode==ModeSelector.TIME_ATTACK?L.h*.677f:
                    LandPicker.cardY(L)+(mode==ModeSelector.SURVIVAL?L.unit*1.3f:0);
            check("mode scene captures tap "+mode,c.modes.touch(c,L,0,7,x,y));
            c.modes.touch(c,L,2,7,x+L.unit*2,y);
            c.modes.touch(c,L,1,7,x,y);
            check("scene short drag cannot launch "+mode,!c.starting() && c.duel==null);
            c.modes.touch(c,L,0,7,x,y);c.modes.touch(c,L,1,7,x,y);
            check("scene tap starts selected mode "+mode,c.modes.selected==mode
                    && (mode==ModeSelector.HEAD_TO_HEAD?c.duel!=null:c.starting()));
        }
        GameCore c=title();float x=LandPicker.cardX(c,L,c.landChoice),y=LandPicker.cardY(L);
        check("multi-land scene captures touch",LandPicker.down(c,L,x,y));
        LandPicker.move(c,L,x,y+L.unit);LandPicker.up(c,L,x,y);
        check("land drag returning home cannot launch",!c.starting());
        LandPicker.down(c,L,x,y);LandPicker.up(c,L,x,y);
        check("selected land tap launches Adventure",c.starting());
        c.cancelStart();c.onboarding.titleGuide=true;
        LandPicker.down(c,L,x,y);LandPicker.up(c,L,x,y);
        check("land tutorial cannot be bypassed with a scene tap",!c.starting());
    }
    private static void firstEntry(Layout L) {
        Mem save=new Mem();save.tutorials=save.powerTutorials=0;save.rosterState=0;
        GameCore c=new GameCore(save,164);float x=L.w*.5f,y=TitleStart.y(L);
        check("first Adventure invitation sits inside the mode selector",TitleStart.visible(c) && c.modes.visible(c));
        c.modes.touch(c,L,0,5,x,y);c.modes.touch(c,L,2,5,x+L.unit*2,y);
        c.modes.touch(c,L,1,5,x,y);
        check("dragging invitation cannot start",!c.starter.open);
        c.modes.touch(c,L,0,5,x,y);c.modes.touch(c,L,3,5,x,y);
        c.modes.touch(c,L,1,5,x,y);
        check("cancelled invitation cannot start",!c.starter.open);
        c.modes.touch(c,L,0,5,x,y);c.modes.touch(c,L,1,5,x,y);
        check("invitation starts first squishy flow and disappears",c.starter.open && !TitleStart.visible(c));
        check("first start retains letters for the transition",TitleStart.transitioning(c));
        c.update(TitleStart.SQUEEZE,L);
        check("compressed invitation is no longer tappable",TitleStart.transitioning(c) && !TitleStart.hit(c,L,x,y));
        c.update(TitleStart.BURST+.01f,L);
        check("burst finishes while selection stays open",!TitleStart.transitioning(c) && c.starter.open);
        c.cancelStart();
        check("cancel restores the idle invitation",!TitleStart.transitioning(c) && TitleStart.visible(c));
        c.settingsOpen=true;
        check("settings owns invitation touches",!TitleStart.hit(c,L,x,y));
        c.settingsOpen=false;c.onboarding.titleGuide=true;
        check("tutorial owns invitation touches",!TitleStart.hit(c,L,x,y));
        c.onboarding.clear();
        float landY=LandPicker.cardY(L)-LandPicker.sceneHalfHeight(c,L)*.9f;
        check("single land captures visible upper scenery",LandPicker.down(c,L,x,landY));
        LandPicker.up(c,L,x,landY);
        check("fresh land tap also starts selection",c.starter.open);
        c.cancelStart();c.collected=1;c.onboarding.saved=Onboarding.CORE;
        check("returning player has no first-play prompt",!TitleStart.visible(c));
        LandPicker.down(c,L,x,landY);LandPicker.move(c,L,x+L.unit,landY);LandPicker.up(c,L,x,landY);
        check("single land drag does not start",!c.starting());
        LandPicker.down(c,L,x,landY);LandPicker.up(c,L,x,landY);
        check("single land starts returning Adventure run",c.starting());
    }
    private static void letterSprings(Layout L) {
        Mem save=new Mem();save.tutorials=save.powerTutorials=0;
        GameCore a=new GameCore(save,164),b=new GameCore(save,164);
        a.titleStart.ox[0]=b.titleStart.ox[0]=.5f;
        a.titleStart.ox[1]=b.titleStart.ox[1]=-.5f;
        b.titleStart.oy[1]=2f; // Same tethers, but no contact between these two letters.
        a.titleStart.update(a,1f/120,L);b.titleStart.update(b,1f/120,L);
        check("letters push neighbors with equal opposite contact",a.titleStart.vx[0]<b.titleStart.vx[0]
                && a.titleStart.vx[1]>b.titleStart.vx[1]);
        boolean bounded=true,moved=false;
        for(int frame=0;frame<2400;frame++) {
            float dt=frame%120==0?3f:frame%2==0?1f/30:1f/120;
            a.update(dt,L);
            for(int i=0;i<TitleStart.COUNT;i++) {
                bounded &= Float.isFinite(a.titleStart.ox[i]) && Float.isFinite(a.titleStart.oy[i])
                        && Math.abs(a.titleStart.ox[i])<=TitleStart.MAX_OFFSET && Math.abs(a.titleStart.oy[i])<=TitleStart.MAX_OFFSET
                        && Math.abs(a.titleStart.vx[i])<=TitleStart.MAX_SPEED && Math.abs(a.titleStart.vy[i])<=TitleStart.MAX_SPEED
                        && Math.abs(a.titleStart.squash[i])<=.24f;
                moved |= Math.abs(a.titleStart.ox[i])+Math.abs(a.titleStart.oy[i])>.01f;
            }
        }
        check("spring bodies remain bounded through long idle and hitches",bounded && moved);
        a.beginStart();
        for(int frame=0;frame<60;frame++)a.update(1f/120,L);
        check("squeeze contacts keep spring shapes finite",Float.isFinite(a.titleStart.squash[0])
                && Math.abs(a.titleStart.ox[0])<=TitleStart.MAX_OFFSET);
        a.cancelStart();
        boolean clear=true;
        for(int i=0;i<TitleStart.COUNT;i++)clear &= a.titleStart.ox[i]==0 && a.titleStart.oy[i]==0
                && a.titleStart.vx[i]==0 && a.titleStart.vy[i]==0 && a.titleStart.squash[i]==0 && a.titleStart.squashV[i]==0;
        check("cancel clears all letter momentum",clear);
        a.titleStart.ox[0]=.4f;a.settingsOpen=true;a.update(.1f,L);
        check("hidden invitation retains no spring motion",a.titleStart.ox[0]==0);
        check("letter physics leaves gameplay random sequence alone",a.rnd.nextLong()==b.rnd.nextLong());
    }
    private static boolean lockedBossInFront(GameCore c,Layout L) {
        java.util.ArrayList<String> order=new java.util.ArrayList<>();
        Painter p=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if(method.getName().equals("fillPoly") && ((float[])args[0]).length>100)order.add("boss");
                    if(method.getName().equals("text") && args[0].equals("LOCKED"))order.add("label");
                    if(method.getName().equals("arc"))order.add("lock");
                    return method.getReturnType()==boolean.class?Boolean.FALSE:null;
                });
        c.modes.draw(p,c,L);
        check("locked scene draws the boss, padlock and label",order.contains("boss") && order.contains("lock") && order.contains("label"));
        check("boss and lock text share the correct depth",(order.indexOf("boss")>order.indexOf("label"))
                ==(order.indexOf("boss")>order.indexOf("lock")));
        return order.indexOf("boss")>order.indexOf("lock");
    }
    private static int lockAlpha(GameCore c,Layout L) {
        java.util.ArrayList<Integer> alphas=new java.util.ArrayList<>();
        Painter p=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if(method.getName().equals("arc"))alphas.add(((Integer)args[6])>>>24);
                    if(method.getName().equals("text") && (args[0].equals("LOCKED")
                            || args[0].equals("BEAT YOUR FIRST BOSS")))alphas.add(((Integer)args[4])>>>24);
                    return method.getReturnType()==boolean.class?Boolean.FALSE:null;
                });
        c.modes.draw(p,c,L);
        check("lock and copy fade together",alphas.size()==3 && alphas.get(0).equals(alphas.get(1))
                && alphas.get(1).equals(alphas.get(2)));
        return alphas.get(0);
    }
    private static void lockedPresentation(Layout L) {
        GameCore c=title();c.collected=1;
        for(int mode:new int[]{ModeSelector.SURVIVAL,ModeSelector.TIME_ATTACK}) {
            c.modes.restore(mode);c.modes.update(c,.7f);
            check("Slime boss rests behind the lock "+mode,!lockedBossInFront(c,L));
            java.util.ArrayList<String> labels=new java.util.ArrayList<>();
            Painter p=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                    new Class<?>[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                        if(method.getName().equals("text"))labels.add((String)args[0]);
                        return method.getReturnType()==boolean.class?Boolean.FALSE:null;
                    });
            c.modes.draw(p,c,L);
            check("locked modes share the first boss instruction "+mode,labels.contains("LOCKED")
                    && labels.contains("BEAT YOUR FIRST BOSS"));
            check("locked mode has no boss selection controls "+mode,c.timeAttack.hit(c,L,L.w*.15f,TimeAttack.selectY(L))==0);
            if(mode==ModeSelector.SURVIVAL)check("locked Survival keeps animated title stripes",stripeCaps(c,L)>0);
            tap(c,L,0);check("locked title cannot start "+mode,!c.starting() && c.modes.unavailable>0);
            c.beginStart();check("keys cannot bypass locked mode "+mode,!c.starting());
            check("reaction starts with visible lock "+mode,lockAlpha(c,L)==255);
            c.modes.update(c,.05f);
            check("lock fades out smoothly "+mode,lockAlpha(c,L)>0 && lockAlpha(c,L)<255);
            c.modes.update(c,.11f);
            check("blocked start brings Slime in front of lock "+mode,lockedBossInFront(c,L) && lockAlpha(c,L)==0);
            c.modes.update(c,.4f);
            check("lock fades back smoothly "+mode,lockAlpha(c,L)>0 && lockAlpha(c,L)<255);
            c.modes.update(c,.2f);
            check("settled lock is fully visible "+mode,lockAlpha(c,L)==255);
            check("Slime returns behind lock after reaction "+mode,!lockedBossInFront(c,L));
            c.collected|=1L<<Collect.BOSS_FIRST;
            labels.clear();c.modes.draw(p,c,L);
            check("boss reward replaces lock immediately "+mode,!labels.contains("LOCKED") && c.modes.playable(c));
            c.collected=1;
        }
    }
    static void all(Layout L) {
        lockedPresentation(L);
        letterSprings(L);
        firstEntry(L);
        sceneStarts(L);
        swipePreview(L);
        persistence(L);
        landPersistence(L);
        skit(L);
        GameCore c=title();Ear ear=new Ear();c.sound=ear;
        check("title defaults to Adventure",c.modes.adventure() && c.modes.visible(c) && c.modes.playable(c));
        long collection=c.collected;int best=c.best,land=c.landChoice;
        check("Adventure shows its lands",LandPicker.visible(c));
        check("enlarged label edges remain confirmation targets",c.modes.hit(c,L,L.w*.13f,ModeSelector.y(L))==2
                && c.modes.hit(c,L,L.w*.87f,ModeSelector.y(L))==2);
        tap(c,L,1);
        check("text arrow selects Survival with sound",c.modes.selected==ModeSelector.SURVIVAL && ear.uiBloops==1);
        check("other modes immediately stop land input",!LandPicker.visible(c) && !LandPicker.down(c,L,L.w*.5f,LandPicker.cardY(L)));
        c.update(ModeSelector.CHANGE*.5f,L);
        check("mode change animates land departure",c.modes.transition>0 && c.modes.transition<1
                && c.modes.adventureFade>0 && c.modes.adventureFade<1);
        c.update(ModeSelector.CHANGE,L);
        check("land departure finishes",c.modes.adventureFade==0);
        check("Survival has a high-score entry",HighScoreScreen.entryHit(c,L,L.w*.5f,L.h*.292f));
        check("Survival entry uses its own records",HighScoreScreen.records(c)==c.survival.titleHistory(c)
                && HighScoreScreen.records(c)!=c.highScores);
        tap(c,L,0);
        check("unlocked Survival confirms with a chime",c.modes.playable(c) && ear.collects==1 && c.starting());
        c.cancelStart();
        c.openCase();c.update(.5f,L);
        check("display case stays shared and covers mode selector",c.caseOpen && !c.modes.visible(c));
        c.closeCase();c.update(.5f,L);
        check("closing case restores the browsed mode",c.modes.selected==ModeSelector.SURVIVAL && c.modes.visible(c));
        tap(c,L,1);c.update(ModeSelector.CHANGE,L);
        check("Time Attack also hides lands",c.modes.selected==ModeSelector.TIME_ATTACK && !LandPicker.visible(c));
        c.timeAttack.selected=Boss.MUSHROOM;
        tap(c,L,0);c.screenKey(0);c.beginStart();c.startGame();
        check("locked Time Attack boss cannot start Adventure",!c.starting() && c.state==GameCore.TITLE
                && c.modes.unavailable>0 && ear.collects==1 && ear.starts==1);
        check("browsing preserves Adventure progress",c.landChoice==land && c.best==best && c.collected==collection);
        c.toTitle();
        check("returning to title retains the mode",c.modes.selected==ModeSelector.TIME_ATTACK);
        check("Back restores Adventure",Pause.back(c) && c.modes.adventure());
        c.update(ModeSelector.CHANGE,L);tap(c,L,0);
        check("confirmation has its own chime and pulse",ear.collects==2 && c.modes.confirmation==1 && c.starting());
        c.cancelStart();
        check("returning restores lands and original record",LandPicker.visible(c) && c.best==best && c.landChoice==land);
        c.screenKey(0);
        check("normal keys still launch Adventure",c.starting());

        GameCore locked=new GameCore(new Mem(),149);
        check("new modes require boss victories",!ModeSelector.unlocked(locked,ModeSelector.SURVIVAL)
                && !ModeSelector.unlocked(locked,ModeSelector.TIME_ATTACK));
        locked.collected=1L<<(Collect.BOSS_FIRST+Boss.OCTOPUS);
        check("each Time Attack boss keeps its own unlock",ModeSelector.unlocked(locked,ModeSelector.TIME_ATTACK)
                && !ModeSelector.unlocked(locked,ModeSelector.SURVIVAL)
                && ModeSelector.bossUnlocked(locked,Boss.OCTOPUS) && !ModeSelector.bossUnlocked(locked,Boss.SLIME)
                && !ModeSelector.allBossesUnlocked(locked));
        for(int boss=0;boss<Boss.COUNT;boss++)locked.collected|=1L<<(Collect.bossPrize(boss));
        check("boss rush requires all authored bosses",ModeSelector.allBossesUnlocked(locked));
        check("all shipped modes are implemented",ModeSelector.implemented(ModeSelector.SURVIVAL)
                && ModeSelector.implemented(ModeSelector.TIME_ATTACK));

        c=title();float x=ModeSelector.arrowX(L,1),y=ModeSelector.y(L);
        c.modes.touch(c,L,0,8,x,y);c.modes.touch(c,L,3,8,x,y);c.modes.touch(c,L,1,8,x,y);
        check("cancelled mode tap is inert",c.modes.adventure());
        c.modes.touch(c,L,0,8,x,y);c.modes.touch(c,L,5,9,x,y);c.modes.touch(c,L,1,8,x,y);
        check("second finger cancels mode tap",c.modes.adventure());
        c.modes.touch(c,L,0,8,L.w*.5f,y);
        c.modes.touch(c,L,2,8,L.w*.5f-L.unit*3,y);
        c.modes.touch(c,L,2,8,L.w*.1f,y);c.modes.touch(c,L,1,8,L.w*.1f,y);
        check("one swipe changes exactly one mode",c.modes.selected==ModeSelector.SURVIVAL);
        c.modes.touch(c,L,0,8,x,y);Pause.release(c);c.modes.touch(c,L,1,8,x,y);
        check("lifecycle release cancels selector ownership",c.modes.pointer==-1 && c.modes.selected==ModeSelector.SURVIVAL);
        c.onboarding.titleGuide=true;c.onboarding.speech=TutorialSpeech.LANDS;
        check("active tutorial owns title before mode selector",!c.modes.visible(c));
        int selected=c.modes.selected;tap(c,L,1);
        check("tutorial cannot be skipped by mode input",c.modes.selected==selected);

        Mem first=new Mem();first.tutorials=first.powerTutorials=0;
        GameCore fresh=new GameCore(first,151);
        check("first friend flow still defaults to Adventure",fresh.modes.adventure() && TitleStart.visible(fresh));
        fresh.beginStart();
        check("initial key still opens first squishy selection",fresh.starter.open);
        for(int width:new int[]{320,393,640}) {
            Layout phone=new Layout();phone.compute(width,width*1.775f,0,0,0,0);
            c=title();
            check("mode touches clear land and case targets at "+width,
                    ModeSelector.y(phone)+phone.unit*1.75f<LandPicker.cardY(phone)-phone.h*.05f
                    && !Showcase.inIcon(c, phone,c.clock,phone.w*.5f,ModeSelector.y(phone)));
        }
    }
    private static void swipePreview(Layout L) {
        GameCore c=title();Ear ear=new Ear();c.sound=ear;
        float x=L.w*.5f,y=ModeSelector.y(L);
        c.modes.touch(c,L,0,1,x,y);c.modes.touch(c,L,2,1,x-L.w*.12f,y);
        check("partial mode swipe follows finger without selecting",c.modes.adventure()
                && Math.abs(c.modes.swipeOffset+.12f)<.001f && ear.uiBloops==0);
        c.modes.touch(c,L,1,1,x-L.w*.12f,y);
        check("short mode swipe does not tap or save",c.modes.adventure() && c.modes.confirmation==0
                && new GameCore((Mem)c.store,1483).modes.adventure() && c.modes.swipeOffset<0);
        c.modes.update(c,ModeSelector.SWIPE_RETURN*.5f);
        check("short swipe animates toward its starting position",c.modes.swipeOffset<0 && c.modes.swipeOffset>-.12f);
        c.modes.update(c,ModeSelector.SWIPE_RETURN);
        check("short swipe finishes centered",c.modes.swipeOffset==0 && c.modes.adventure());
        c.modes.touch(c,L,0,1,x,y);c.modes.touch(c,L,2,1,x-L.w*.25f,y);
        check("long mode swipe waits for release",c.modes.adventure());
        c.modes.touch(c,L,1,1,x-L.w*.25f,y);
        check("long mode swipe commits once with feedback",c.modes.selected==ModeSelector.SURVIVAL
                && ear.uiBloops==1 && c.modes.swipeOffset==0);
        c.modes.update(c,ModeSelector.CHANGE);
        c.modes.touch(c,L,0,1,x,y);c.modes.touch(c,L,2,1,x+L.w*.25f,y);
        c.modes.touch(c,L,2,1,x+L.w*.08f,y);c.modes.touch(c,L,1,1,x+L.w*.08f,y);
        check("pulling back below threshold cancels selection",c.modes.selected==ModeSelector.SURVIVAL && ear.uiBloops==1);
        c.modes.update(c,ModeSelector.SWIPE_RETURN);
        c.modes.touch(c,L,0,1,x,y);c.modes.touch(c,L,1,1,x+L.w*.25f,y);
        check("long right swipe returns to previous mode",c.modes.adventure() && ear.uiBloops==2);
        c.modes.restore(ModeSelector.SURVIVAL);c.clock=1;
        c.modes.touch(c,L,0,1,x,y);c.modes.touch(c,L,2,1,x-L.w*.12f,y);
        check("Survival stripes remain while dragging its title",stripeCaps(c,L)>0);
        c.modes.touch(c,L,1,1,x-L.w*.12f,y);c.modes.update(c,ModeSelector.SWIPE_RETURN*.5f);
        check("Survival stripes remain while title returns",stripeCaps(c,L)>0);
        c.modes.select(c,ModeSelector.ADVENTURE,-1);c.modes.update(c,ModeSelector.CHANGE*.3f);
        check("Survival stripes remain on departing title",stripeCaps(c,L)>0);
    }
    private static int stripeCaps(GameCore c,Layout L) {
        int[] count={0};
        Painter p=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if(method.getName().equals("fillCircle")) {
                        float y=((Number)args[1]).floatValue(),r=((Number)args[2]).floatValue();
                        if(y<ModeSelector.y(L)-L.unit && y>ModeSelector.y(L)-L.unit*3
                                && Math.abs(r-L.unit*.19f)<.001f)count[0]++;
                    }
                    return method.getReturnType()==boolean.class?Boolean.FALSE:null;
                });
        c.modes.draw(p,c,L);return count[0];
    }
    private static void persistence(Layout L) {
        GameCore c=title();Mem saved=(Mem)c.store;
        c.preferences.music=.35f;c.preferences.effectsMuted=true;c.preferences.kids=true;
        tap(c,L,1);
        GameCore reopened=new GameCore(saved,1481);
        check("mode selection survives app reopening without a confirmation tap",
                reopened.modes.selected==ModeSelector.SURVIVAL && reopened.modes.previous==ModeSelector.SURVIVAL
                && reopened.modes.transition==1 && reopened.modes.adventureFade==0);
        check("saving mode preserves audio and Kids preferences",reopened.preferences.music==.35f
                && reopened.preferences.effectsMuted && reopened.preferences.kids);
        reopened.preferences.music=.6f;reopened.preferences.save(reopened);
        check("saving another preference retains the selected mode",new GameCore(saved,1482).modes.selected==ModeSelector.SURVIVAL);
        c.startGame();c.lives=1;c.takeHit(L.w*.5f,L);c.update(10,10,L);c.dismissGameOver();
        c.update(GameCore.PARADE_TIME,GameCore.PARADE_TIME,L);c.toTitle();
        check("completed run retains the mode in memory and on reopen",c.modes.selected==ModeSelector.SURVIVAL
                && new GameCore(saved,1483).modes.selected==ModeSelector.SURVIVAL);
        c.modes.back(c);
        check("Back saves Adventure as the next launch mode",new GameCore(saved,1484).modes.adventure());
        c=title();saved=(Mem)c.store;c.modes.select(c,ModeSelector.TIME_ATTACK,1);
        reopened=new GameCore(saved,1485);
        check("unlocked Time Attack remains playable after reopening",
                reopened.modes.selected==ModeSelector.TIME_ATTACK && reopened.modes.playable(reopened));
        saved.playerSettings=PlayerSettings.DEFAULT;
        check("older preference saves default to Adventure",new GameCore(saved,1486).modes.adventure());
        c=title();saved=(Mem)c.store;tap(c,L,-1);
        reopened=new GameCore(saved,1487);
        check("the fourth mode survives reopening without opening a lobby",reopened.modes.headToHead()
                && reopened.modes.playable(reopened) && reopened.duel==null);
        check("duels have no solo records or land picker",!HighScoreScreen.available(reopened)
                && !HighScoreScreen.entryHit(reopened,L,L.w*.5f,HighScoreScreen.titleY(L)) && !LandPicker.visible(reopened));
        tap(reopened,L,1);
        check("the selector wraps right to Adventure",reopened.modes.adventure());
        reopened.modes.restore(ModeSelector.NAMES.length);
        check("out of range modes still fall back to Adventure",reopened.modes.adventure());
    }
    private static void landPersistence(Layout L) {
        Mem saved=new Mem();saved.collected=Collect.MASK;saved.best=123;saved.landBests[2]=789;
        GameCore c=new GameCore(saved,181);c.landSeen=LandPicker.stateMask();
        LandPicker.select(c,2);
        check("land travel queues a distant selection",c.landChoice==1 && !c.landTravelQueue.isEmpty());
        GameCore reopened=new GameCore(saved,182);
        check("reopen restores requested destination even during travel",reopened.landChoice==2 && reopened.best==789
                && reopened.landTravelFrom<0 && reopened.landTravelQueue.isEmpty() && reopened.landPickerSlide==0);
        LandPicker.updateDiscovery(reopened,.1f);
        check("restoring a seen land does not replay its discovery",reopened.landDiscovery<0);
        for(int mode=ModeSelector.SURVIVAL;mode<=ModeSelector.TIME_ATTACK;mode++) {
            reopened.modes.select(reopened,mode,1);
            reopened=new GameCore(saved,183+mode);
            check("other mode preserves saved Adventure destination "+mode,reopened.landChoice==2);
            reopened.modes.select(reopened,ModeSelector.ADVENTURE,-1);
            reopened.modes.update(reopened,ModeSelector.CHANGE);
            check("returning to Adventure restores selected land record "+mode,reopened.landChoice==2
                    && reopened.best==789 && LandPicker.visible(reopened));
        }
        reopened.startGame();reopened.toTitle();
        check("playthrough retains Adventure selection",new GameCore(saved,186).landChoice==2);
        int seen=LandPicker.stateMask();
        for(int invalid:new int[]{Cave.LAND,LandPicker.TOWN,255}) {
            saved.landState=(1<<30)|seen|(invalid<<16);
            reopened=new GameCore(saved,187);
            check("invalid or unavailable destination falls back "+invalid,reopened.landChoice==0
                    && reopened.best==123 && reopened.landSeen==seen && (saved.landState>>>16&255)==0);
        }
        saved.collected=0;saved.landState=(1<<30)|seen|(2<<16);
        reopened=new GameCore(saved,188);
        check("locked saved land cannot bypass boss unlock",reopened.landChoice==0 && (saved.landState>>>16&255)==0);
        saved.collected=Collect.MASK;saved.landState=(1<<30)|seen|(2<<16)|(4<<8);
        reopened=new GameCore(saved,189);
        check("suppressed saved land falls back without clearing suppression",reopened.landChoice==0 && reopened.landSuppressed==4);
        for(int legacy:new int[]{0,14|(2<<4),(1<<30)|seen}) {
            saved.landState=legacy;reopened=new GameCore(saved,190);
            check("older land saves start on Slime Hills "+legacy,reopened.landChoice==0);
        }
        if(BuildFlags.DEVELOPER) {
            saved.landState=(1<<30)|seen|(2<<16);reopened=new GameCore(saved,191);
            LandPicker.reset(reopened);
            check("land reset persists Slime Hills",new GameCore(saved,192).landChoice==0 && (saved.landState>>>16&255)==0);
            LandPicker.enableAll(reopened);LandPicker.select(reopened,2);
            DevSettings.resetProgress(reopened);DevSettings.resetProgress(reopened);
            GameCore fresh=new GameCore(saved,193);
            check("progress reset clears saved land and unlocks",fresh.landChoice==0 && fresh.collected==0 && LandPicker.count(fresh)==1);
            LandPicker.enableAll(fresh);fresh.landSeen=seen;LandPicker.select(fresh,2);
            check("temporary developer unlock cannot survive restart",new GameCore(saved,194).landChoice==0);
        }
    }
    private static void skit(Layout L) {
        GameCore c=title(),control=title();c.collected|=1L<<1;c.caseIndex=1;
        check("Survival skit uses the selected collected squishy",SurvivalDemo.companion(c)==1);
        c.caseIndex=Collect.COUNT-1;
        check("unowned case entries use an owned squishy for the skit",Collect.has(c.collected,SurvivalDemo.companion(c)));
        Painter sink=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class},(proxy,method,args)->method.getName().equals("skin")?Integer.valueOf(Skins.DEFAULT):method.getName().equals("accessory")?Integer.valueOf(-1):method.getReturnType()==boolean.class?Boolean.FALSE:null);
        int settings=((Mem)c.store).playerSettings;
        for(int i=0;i<160;i++) {c.clock=i*.05f;SurvivalDemo.draw(sink,c,L,1f);}
        check("title skit leaves combat, saves and gameplay randomness untouched",c.state==GameCore.TITLE
                && c.enemies.isEmpty() && c.particles.isEmpty() && c.shots.isEmpty() && c.target==null
                && ((Mem)c.store).playerSettings==settings && c.rnd.nextLong()==control.rnd.nextLong());
    }
}
