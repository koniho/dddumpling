package com.dddumpling.game;

/** Real controls finish lessons; only a completed live Steamer lesson claims a reward. */
final class TestOnboarding extends Check {
    static GameCore fresh(Layout L,Mem store) {
        store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,114);c.startGame();c.update(DT,L);return c;
    }
    static void touch(GameCore c,Layout L,int action,float x,float y) {
        c.onboarding.touch(c,L,action,7,x,y);
    }
    static void key(GameCore c,Layout L,int key) {
        acknowledge(c,L);
        GameCore q=c.onboarding.practice;
        touch(c,L,0,q.keyX(L,key),q.keyY(L,key));
        touch(c,L,1,q.keyX(L,key),q.keyY(L,key));
        c.update(DT,L);
    }
    static void acknowledge(GameCore c,Layout L) {
        reveal(c,L);
        int message=c.onboarding.speech;
        for(int i=0;i<12 && c.onboarding.briefing && c.onboarding.speech==message;i++)advancePage(c,L);
    }
    static void advancePage(GameCore c,Layout L) {
        if(!c.onboarding.briefing)return;
        awaitBubble(c,L);
        touch(c,L,0,L.w*.5f,TutorialSpeech.buttonY(L));
        touch(c,L,1,L.w*.5f,TutorialSpeech.buttonY(L));
    }
    static void reveal(GameCore c,Layout L) {
        if(c.onboarding.sceneWait>0)c.update(c.onboarding.sceneWait,L);
        for(int i=0;i<300 && c.onboarding.practice!=null && c.onboarding.lesson==Onboarding.STEAMER
                && c.onboarding.practice.bonusRolling();i++)c.update(DT,L);
    }
    static void awaitBubble(GameCore c,Layout L) {
        for(int i=0;i<40 && c.onboarding.bubbleProgress()<1;i++)c.update(DT,L);
    }
    static void finish(GameCore c,Layout L) { for(int i=0;i<120;i++)c.update(DT,L); }
    private static void titleKeyHint(Layout L) {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,137);
        check("fresh title has no unsolicited key hint",c.titleKeyHighlight()==0f);
        c.hintTitleKeys();
        check("empty title tap highlights keys without starting",c.titleKeyHighlight()==1f
                && !c.starting() && !c.starter.open && c.collected==0);
        c.update(.6f,L);
        check("key hint stays readable then fades",Math.abs(c.titleKeyHighlight()-.5f)<.001f);
        c.hintTitleKeys();
        check("another empty tap renews the hint",c.titleKeyHighlight()==1f);
        c.update(1.3f,L);
        check("key hint finishes",c.titleKeyHighlight()==0f);
        c.hintTitleKeys();c.screenKey(0);
        check("hinted key still opens companion selection",c.starter.open && c.titleKeyHint==0f);
        c.hintTitleKeys();check("chooser cannot highlight title keys",c.titleKeyHighlight()==0f);
        c.cancelStart();c.settingsOpen=true;c.hintTitleKeys();
        check("settings cannot highlight title keys",c.titleKeyHighlight()==0f);
        c.settingsOpen=false;c.caseOpen=true;c.hintTitleKeys();
        check("display case cannot highlight title keys",c.titleKeyHighlight()==0f);
        c.caseOpen=false;c.hintTitleKeys();c.startGame();
        c.hintTitleKeys();check("gameplay clears and ignores title hint",c.titleKeyHint==0f);
        c.toTitle();check("returning to title has no stale hint",c.titleKeyHint==0f);
    }
    private static void starter(Layout L) {
        long choices=0;
        check("starter offers five friends",Starter.CHOICES.length==5);
        for(int choice=0;choice<Starter.CHOICES.length;choice++) {
            int who=Starter.CHOICES[choice];
            check("starter is a distinct common "+choice,Collect.TIER[who]==Collect.COMMON && !Collect.has(choices,who));
            choices=Collect.add(choices,who);
            Mem store=new Mem();store.tutorials=store.powerTutorials=0;
            GameCore c=new GameCore(store,125,true);
            check("fresh title hides case",Starter.hideCase(c));
            c.openCase();check("hidden case cannot open",!c.caseOpen && c.onboarding.savedPowers==0);
            Ear ear=new Ear();c.sound=ear;
            c.beginStart();
            check("first Start plays the normal tone immediately",ear.starts==1);
            check("starter begins off the left edge",c.starter.drawX(L,choice)<-Starter.rosterRadius(L));
            c.starter.choose(c,choice);check("arrival cannot be skipped by an early tap",c.starter.selected==-1);
            c.update(5,L);
            check("each arrival sounds once",ear.squishes==Starter.CHOICES.length);
            c.update(.1f,L);check("arrival sounds do not repeat",ear.squishes==Starter.CHOICES.length);
            check("start waits for a choice",c.starter.open && c.state==GameCore.TITLE && !c.starting() && c.collected==0);
            float x=Starter.x(L,choice),y=Starter.y(L,choice);
            c.starter.touch(c,L,0,7,x,y);c.starter.touch(c,L,3,7,x,y);
            c.starter.touch(c,L,1,7,x,y);
            check("cancelled touch grants nothing",c.collected==0);
            c.starter.touch(c,L,0,7,x,y);c.starter.touch(c,L,2,7,0,0);
            c.starter.touch(c,L,1,7,x,y);
            check("dragging off a card grants nothing",c.collected==0);
            c.starter.touch(c,L,0,7,x,y);c.starter.touch(c,L,1,8,x,y);
            check("another pointer cannot select",c.collected==0);
            c.starter.touch(c,L,0,7,x,y);c.starter.touch(c,L,1,7,x,y);
            check("roster tap only previews",c.starter.selected==choice && c.collected==0 && !c.starting());
            c.starter.confirm(c);check("flying preview cannot confirm",c.collected==0);
            c.update(Starter.FOCUS,L);
            check("preview is enlarged below the row",c.starter.drawRadius(L,choice)>Starter.rosterRadius(L)*2
                    && c.starter.drawY(L,choice)>Starter.y(L,choice)+Starter.rosterRadius(L)*2);
            float heroX=c.starter.drawX(L,choice),heroY=c.starter.drawY(L,choice);
            c.starter.touch(c,L,0,7,heroX,heroY);c.starter.touch(c,L,3,7,heroX,heroY);
            c.starter.touch(c,L,1,7,heroX,heroY);check("cancelled hero tap does not confirm",c.collected==0);
            c.starter.touch(c,L,0,7,heroX,heroY);c.starter.touch(c,L,1,7,heroX,heroY);
            c.starter.choose(c,(choice+1)%Starter.CHOICES.length);c.starter.confirm(c);
            check("confirmation saves before departure and ignores repeat taps",c.starter.exiting
                    && !c.starting() && c.collected==(1L<<who) && store.collectedSaves==1);
            c.update(Starter.EXIT-.01f,L);
            boolean offscreen=true;
            for(int i=0;i<Starter.CHOICES.length;i++)if(i!=choice)
                offscreen&=c.starter.drawX(L,i)-c.starter.drawRadius(L,i)*2>L.w;
            check("unselected roster leaves before the normal bounce",offscreen && !c.starting());
            check("chosen preview settles at the launch origin",Math.abs(c.starter.drawX(L,choice)-L.w*.5f)<.01f
                    && Math.abs(c.starter.drawY(L,choice)-L.h*.5f)<.01f
                    && Math.abs(c.starter.drawRadius(L,choice)-Starter.heroRadius(L))<.01f);
            c.update(.02f,L);
            check("chooser hands off at the normal greeting",c.launchFromStarter
                    && Math.abs(c.launchT-(Launch.TIME-Launch.CENTER_TIME))<.001f && ear.starts==2);
            check("choice is saved and launches exactly once",!c.starter.open && c.starting()
                    && c.launchWho==who && c.collected==(1L<<who) && store.collectedSaves==1
                    && store.collectTotal==1 && store.collectionCounts[who]==1 && c.caseIndex==who);
            for(int i=0;i<180 && c.state==GameCore.TITLE;i++)c.update(DT,L);
            check("first run keeps the friend without repeating the confirmation cue",c.state==GameCore.PLAY
                    && c.runWho==who && ear.starts==2 && !c.launchFromStarter);
            GameCore restored=new GameCore(store,125,true);
            check("starter persists across app restart",restored.collected==(1L<<who)
                    && restored.caseIndex==who && restored.collectionCounts[who]==1
                    && restored.collectTotal==1 && !Starter.eligible(restored));
            check("starter progress merges without duplicating the grant",restored.progress.count("prize_"+who)==1
                    && restored.progress.count("rewards_total")==1 && restored.progress.count("rewards_starter")==1
                    && restored.progress.count("runs_started")==1);
            restored.beginStart();
            for(int i=0;i<180 && restored.state==GameCore.TITLE;i++)restored.update(DT,L);
            check("interrupted introduction resumes with selected companion",restored.state==GameCore.PLAY
                    && restored.runWho==who && restored.companion.who==who
                    && restored.onboarding.briefing && restored.onboarding.speech==TutorialSpeech.COMPANION);
            float spawn=restored.spawnTimer,banner=restored.stageBanner;
            restored.update(10,L);
            check("intro freezes the first stage",restored.spawnTimer==spawn && restored.stageBanner==banner && restored.enemies.isEmpty());
            acknowledge(restored,L);
            check("intro acknowledgement is durable",!restored.onboarding.briefing && !Starter.introPending(restored)
                    && new GameCore(store,125).onboarding.learned(TutorialSpeech.COMPANION));
            restored.update(DT,L);
            check("chosen companion guides live play",restored.spawnTimer<spawn && restored.companion.who==who);
            restored.toTitle();finish(restored,L);
            check("first earn has no accessory popup or case lesson",!restored.wardrobe.screen.open
                    && !restored.onboarding.collectionPending(restored));
            restored.onboarding.reset(restored);restored.beginStart();
            check("tutorial reset with a collection grants no starter",!restored.starter.open && store.collectTotal==1);
        }
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,125);c.beginStart();
        check("back cancels selection without granting",Pause.handlesBack(c) && Pause.back(c) && !c.starter.open && c.collected==0);
        c.beginStart();check("cancelled selection can reopen",c.starter.open);c.cancelStart();
        c.onboarding.saved=Onboarding.WORD_HINT;c.beginStart();
        check("empty case with learned tutorials uses normal launch",!c.starter.open && c.starting());c.cancelStart();
        c.onboarding.saved=0;c.onboarding.savedPowers=1;c.beginStart();
        check("learned extra tutorials exclude starter",!c.starter.open && c.starting());c.cancelStart();
        c.onboarding.reset(c);c.onboarding.skip(c);c.beginStart();
        check("skip without an active lesson leaves starter available",c.starter.open && !c.starting());c.cancelStart();
        c.onboarding.reset(c);c.beginStart();c.update(Starter.READY,L);c.starter.choose(c,0);
        c.update(Starter.FOCUS,L);c.starter.confirm(c);c.update(Starter.EXIT,L);
        c.startGame();c.onboarding.skip(c);c.toTitle();c.beginStart();c.startGame();
        check("skip retires only active companion introduction",!c.onboarding.briefing);
    }
    private static void starterWaves(Layout L) {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,138),control=new GameCore(new Mem(),138);
        Ear ear=new Ear();c.sound=ear;c.beginStart();
        check("selection entry uses the character selection chime",ear.starts==1 && ear.collects==1);
        int seen=0,previous=-1,turns=0;boolean solo=true,uniqueFirstRound=true;
        for(int frame=0;frame<1000;frame++) {
            c.update(DT,L);int active=0,current=-1;
            for(int i=0;i<Starter.CHOICES.length;i++)if(c.starter.waveProgress(i)>=0f) { active++;current=i; }
            solo&=active<=1;
            if(current>=0 && current!=previous) {
                if(turns<Starter.CHOICES.length) { uniqueFirstRound&=(seen&(1<<current))==0;seen|=1<<current; }
                turns++;
            }
            previous=current;
        }
        check("waiting friends take individual shuffled turns",solo && uniqueFirstRound && seen==31 && turns>5);
        c.starter.choose(c,2);c.update(Starter.FOCUS,L);
        check("preview uses the same entry chime",ear.collects==2);
        boolean skipsSelected=true,othersWave=false;
        for(int frame=0;frame<500;frame++) {
            c.update(DT,L);skipsSelected&=c.starter.waveProgress(2)<0f;
            for(int i=0;i<Starter.CHOICES.length;i++)if(i!=2)othersWave|=c.starter.waveProgress(i)>=0f;
        }
        check("unselected friends keep inviting during the preview",skipsSelected && othersWave);
        check("invitations leave gameplay randomness untouched",c.rnd.nextLong()==control.rnd.nextLong());
        c.starter.confirm(c);boolean quiet=true;
        for(int i=0;i<Starter.CHOICES.length;i++)quiet&=c.starter.waveProgress(i)<0f;
        check("confirmation matches the entrance cue and stops invitations",quiet && ear.collects==3 && ear.starts==2);
        c.starter.confirm(c);
        check("repeated confirmation cannot replay the chime",ear.collects==3 && ear.starts==2);
        c.cancelStart();c.update(2,L);
        check("cancel clears all invitation state",c.starter.waveProgress(0)<0f && !c.starter.open);
    }
    private static void starterTitleTransition(Layout L) {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,138);c.beginStart();
        check("chooser controls start at title positions",c.starter.controlsOut()==0f && c.starter.keyOffset(L)==0f);
        float sky=c.skyClock,time=c.time;
        c.update(Starter.CONTROLS*.5f,L);
        check("title controls slide through intermediate positions",c.starter.controlsOut()>0f
                && c.starter.controlsOut()<1f && c.starter.keysOut()==c.starter.controlsOut());
        check("title background remains animated during selection",c.skyClock>sky && c.time>time);
        c.update(Starter.READY,L);
        check("title controls and keys move completely offscreen",c.starter.controlsOut()==1f
                && L.deckTop+c.starter.keyOffset(L)-L.keyR>L.h);
        c.starter.choose(c,0);c.update(Starter.FOCUS,L);
        check("preview leaves controls offscreen",c.starter.keysOut()==1f);
        c.starter.confirm(c);c.update(Starter.EXIT*.5f,L);
        check("confirmation slides only keys back up",c.starter.keysOut()>0f && c.starter.keysOut()<1f
                && c.starter.controlsOut()==1f);
        c.update(Starter.EXIT*.5f,L);
        check("normal launch starts with returned keys and intact title fade",c.starting()
                && c.starter.keyOffset(L)==0f && c.startFade==GameCore.START_FADE && Starter.controlsOut(c)==1f);
        c.update(.1f,L);check("title then fades with the normal launch",c.startFade>0f && c.startFade<GameCore.START_FADE);
        c.cancelStart();check("cancel resets control offsets",c.starter.controlsOut()==0f && c.starter.keysOut()==0f);
    }
    private static void starterPreview(Layout L) {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,138);Ear ear=new Ear();c.sound=ear;c.beginStart();
        c.update(Starter.ROSTER_DELAY+Starter.ENTER+Starter.HOP*.25f,L);
        check("arrival makes a small jump",c.starter.drawY(L,4)<Starter.y(L,4)
                && Math.abs(c.starter.drawX(L,4)-Starter.x(L,4))<.01f && ear.squishes==1);
        c.update(Starter.READY,L);c.starter.choose(c,0);c.update(Starter.FOCUS,L);
        c.starter.choose(c,4);c.update(Starter.FOCUS,L);
        check("changing preview returns the previous friend to the line",c.starter.selected==4
                && c.starter.focus[0]==0f && c.starter.focus[4]==1f && c.collected==0);
        float y=c.starter.drawY(L,4);c.update(.19f,L);
        check("enlarged preview keeps dancing",Math.abs(c.starter.drawY(L,4)-y)>.1f);
        check("back cancels a preview without granting",Pause.back(c) && c.collected==0 && c.starter.selected==-1);
        c.beginStart();check("reopening chooser plays a new start tone",ear.starts==2);
        c.update(Starter.READY,L);c.starter.choose(c,1);c.update(Starter.FOCUS,L);
        c.starter.confirm(c);
        check("confirmed choice survives back during departure",Pause.back(c) && !c.starter.open
                && Collect.has(c.collected,Starter.CHOICES[1]) && Starter.introPending(c));
        c.beginStart();check("confirmed restart bypasses chooser",!c.starter.open && c.starting() && ear.starts==4);
        for(int i=0;i<180 && c.state==GameCore.TITLE;i++)c.update(DT,L);
        check("normal launch does not repeat its tone",c.state==GameCore.PLAY && ear.starts==4 && !c.launchFromStarter);
    }
    private static void starterNarration(Layout L) {
        Mem store=new Mem();store.tutorials=store.powerTutorials=0;
        GameCore c=new GameCore(store,138);Ear ear=new Ear();c.sound=ear;
        c.beginStart();
        check("chooser narrates its instruction on entry",ear.explanations==1
                && "Choose your first squishy".equals(ear.explanation));
        c.update(Starter.READY,L);c.starter.choose(c,0);c.update(Starter.FOCUS,L);
        check("waiting and previewing do not repeat the instruction",ear.explanations==1);
        int hushes=ear.hushes;Pause.back(c);
        check("leaving chooser stops its narration",ear.hushes==hushes+1);
        c.beginStart();check("reopening chooser narrates again",ear.explanations==2);
        c.update(Starter.READY,L);c.starter.choose(c,1);c.update(Starter.FOCUS,L);
        hushes=ear.hushes;c.starter.confirm(c);
        check("confirmation stops the prompt before launch",ear.hushes==hushes+1);
        c.update(Starter.EXIT,L);
        check("launch handoff neither repeats nor stops unrelated speech",ear.explanations==2 && ear.hushes==hushes+1);
    }
    private static void divideStretchHint(Layout L) {
        group("first vulnerable Divide stretch lesson");
        GameCore c=TestBoss.enterBoss(L,Boss.SPLITTER,269);
        c.update(.1f,L);
        check("Divide timer waits for vulnerability",c.onboarding.divideStretchHintAge==0);
        c.boss.pieceHits[0]=Boss.DIVIDE_HITS;
        for(int i=0;i<49;i++) {c.boss.clearBolts();c.update(.1f,L);}
        check("Divide allows five seconds to discover stretching",!c.onboarding.briefing
                && c.onboarding.divideStretchHintAge>4.8f);
        float timer=c.onboarding.divideStretchHintAge;
        c.settingsOpen=true;c.update(10,L);c.settingsOpen=false;
        Pause.open(c);c.update(10,L);Pause.resume(c);
        check("menus and pause do not spend stretch discovery time",c.onboarding.divideStretchHintAge==timer);
        c.boss.clearBolts();c.update(.11f,L);
        check("five vulnerable seconds open existing stretch tutorial",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.PINCH && c.onboarding.bossGuide);
        float age=c.boss.age;c.update(1,L);
        check("stretch explanation freezes the vulnerable fight",c.boss.age==age);
        acknowledge(c,L);
        for(int i=0;i<60;i++) {c.boss.clearBolts();c.update(.1f,L);}
        check("acknowledged stretch explanation does not repeat",!c.onboarding.briefing);
        c.onboarding.reset(c);c.boss.pieceHits[0]=Boss.DIVIDE_HITS;
        c.update(.2f,L);c.boss.pieceHits[0]=0;c.update(.1f,L);
        check("lost vulnerability clears discovery timer",c.onboarding.divideStretchHintAge==0);
        c.boss.pieceHits[0]=Boss.DIVIDE_HITS;c.update(.2f,L);
        c.toTitle();check("leaving fight clears discovery timer",c.onboarding.divideStretchHintAge==0);
        c=TestBoss.enterBoss(L,Boss.SPLITTER,270);c.boss.pieceHits[0]=Boss.DIVIDE_HITS;
        check("player can discover the stretch before help",c.boss.beginPinch(100f)
                && c.pinchBoss(100f*Boss.DIVIDE_SCALE+1f,L));
        GameCore loaded=new GameCore(c.store,271);
        check("successful stretch permanently learns the tutorial",loaded.onboarding.learned(TutorialSpeech.PINCH));
        loaded.startGame();loaded.boss.begin(Boss.SPLITTER,5,loaded.rnd);loaded.boss.intro=0;
        loaded.boss.pieceHits[0]=Boss.DIVIDE_HITS;
        for(int i=0;i<60;i++) {loaded.boss.clearBolts();loaded.update(.1f,L);}
        check("learned stretch does not auto-prompt on later fights",!loaded.onboarding.briefing
                && loaded.onboarding.divideStretchHintAge==0);
        loaded.onboarding.reset(loaded);loaded.onboarding.speech=TutorialSpeech.PINCH;
        loaded.onboarding.bossGuide=true;loaded.onboarding.skip(loaded);
        check("skipping stretch persists",new GameCore(loaded.store,272).onboarding.learned(TutorialSpeech.PINCH));
    }

    private static void divideDamageHint(Layout L) {
        GameCore c=TestBoss.enterBoss(L,Boss.SPLITTER,267);c.onboarding.savedPowers&=~(1<<22);
        c.tapKey(5,L);c.update(DT,L);
        check("wrong Divide tap alone does not queue lesson",(c.onboarding.savedPowers&Onboarding.DIVIDE_PENDING)==0);
        c.takeHit(L.w*.5f,L);c.update(DT,L);
        check("first Divide damage opens rapid-tapping lesson",c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.DIVIDE_TAPS);
        float clock=c.clock,age=c.boss.age;int lives=c.lives;
        for(int i=0;i<120;i++)c.update(DT,L);
        check("Divide explanation freezes combat",c.clock==clock && c.boss.age==age && c.lives==lives);
        acknowledge(c,L);
        check("acknowledgement persists and clears pending",new GameCore(c.store,1).onboarding.learned(TutorialSpeech.DIVIDE_TAPS)
                && (c.onboarding.savedPowers&Onboarding.DIVIDE_PENDING)==0);
        c.takeHit(L.w*.5f,L);c.update(DT,L);
        check("later damage does not repeat explanation",!c.onboarding.briefing);
        c=TestBoss.enterBoss(L,Boss.SPLITTER,268);c.onboarding.savedPowers&=~(1<<22);c.lives=1;
        c.takeHit(L.w*.5f,L);c.update(DT,L);
        check("fatal first hit preserves death and pending hint",c.state==GameCore.OVER && !c.onboarding.briefing
                && (c.onboarding.savedPowers&Onboarding.DIVIDE_PENDING)!=0);
        GameCore loaded=new GameCore(c.store,1);loaded.startGame();loaded.boss.begin(Boss.SPLITTER,10,loaded.rnd);
        for(int i=0;i<600 && !loaded.onboarding.briefing;i++)loaded.update(DT,L);
        check("pending damage lesson survives restart",loaded.onboarding.speech==TutorialSpeech.DIVIDE_TAPS && loaded.onboarding.briefing);
        loaded.onboarding.skip(loaded);
        check("skipping retires only Divide strategy",loaded.onboarding.learned(TutorialSpeech.DIVIDE_TAPS));
        loaded.onboarding.reset(loaded);
        check("tutorial reset restores Divide strategy",!loaded.onboarding.learned(TutorialSpeech.DIVIDE_TAPS)
                && (loaded.onboarding.savedPowers&Onboarding.DIVIDE_PENDING)==0);
    }
    private static void basicLessonPickups(Layout L) {
        group("basic lesson pickup suppression");
        GameCore c=new GameCore(new Mem(),114);c.startGame();
        c.spawnTimer=9999;c.stageGap=0;c.powerTimer=0;
        c.update(DT,L);
        check("stage one never offers a random pickup even with tutorials learned",c.power==null && c.powerTimer==0);
        c.stage=2;c.update(DT,L);
        check("learned players receive pickups after stage one",c.power!=null);
        c.power=null;c.onboarding.reset(c);c.powerTimer=0;
        c.update(DT,L);
        check("reset basic lessons suppress pickups on a later opening stage",c.power==null && c.powerTimer==0);
        c.onboarding.learn(c,TutorialSpeech.MATCH);c.update(DT,L);
        check("learning one key still leaves sequence practice free of pickups",c.power==null && c.powerTimer==0);
        c.onboarding.learn(c,TutorialSpeech.WORD);c.update(DT,L);
        check("finishing basic lessons restores normal pickups",c.power!=null);
        c.power=null;c.onboarding.reset(c);c.powerTimer=0;
        c.onboarding.speech=TutorialSpeech.MATCH;c.onboarding.skip(c);c.update(DT,L);
        check("skipping basic lessons restores pickups after stage one",c.power!=null);
        c.power=null;c.onboarding.reset(c);c.stage=6;c.powerTimer=0;c.update(DT,L);
        check("unseen opening lessons do not suppress later-stage pickups",c.power!=null);
    }

    static void all(Layout L) {
        basicLessonPickups(L);
        divideDamageHint(L);
        divideStretchHint(L);
        titleKeyHint(L);
        starter(L);
        starterPreview(L);
        starterTitleTransition(L);
        starterNarration(L);
        starterWaves(L);
        Mem store=new Mem();GameCore c=fresh(L,store);
        check("fresh run starts stage one without an intro",c.onboarding.practice==null && !c.onboarding.briefing && c.time>0);
        c.onboarding.begin(c,Onboarding.CORE,L);
        float wordY=c.onboarding.word.y;
        for(int i=0;i<1200;i++)c.update(DT,L);
        check("companion explanation freezes practice without a timeout",c.onboarding.briefing
                && c.onboarding.age>19 && c.onboarding.word.y==wordY && c.onboarding.practice.time==0);
        touch(c,L,0,c.onboarding.practice.keyX(L,0),c.onboarding.practice.keyY(L,0));
        touch(c,L,1,c.onboarding.practice.keyX(L,0),c.onboarding.practice.keyY(L,0));
        check("keys cannot dismiss explanation or advance practice",c.onboarding.briefing && c.onboarding.word.pos==0);
        float spawn=c.spawnTimer;long town=c.townRunId;
        int writes=store.saves+store.collectedSaves+store.collectTotalSaves+store.townSaves;
        byte[] progress=store.progress==null?null:store.progress.clone();
        key(c,L,1);
        check("wrong key does not advance practice",c.onboarding.step==0);
        key(c,L,0);
        for(int i=0;i<60 && c.onboarding.step==0;i++)c.update(DT,L);
        check("real key advances to a multi-character word",c.onboarding.step==1);
        check("new word mechanic pauses with its own explanation",c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.WORD);
        key(c,L,1);key(c,L,4);key(c,L,0);finish(c,L);
        check("core completion persists independently",(store.tutorials&Onboarding.CORE)!=0 && c.onboarding.eligible(Onboarding.STEAMER));
        check("practice awards no score, lives, progress or collection",c.score==0 && c.hits==0 && c.lives==GameCore.START_LIVES
                && town==c.townRunId && writes==store.saves+store.collectedSaves+store.collectTotalSaves+store.townSaves
                && java.util.Arrays.equals(progress,store.progress));
        check("normal play resumes",c.onboarding.practice==null && c.spawnTimer<spawn);
        GameCore restart=new GameCore(store,115);restart.startGame();restart.update(DT,L);
        check("completed intro stays complete after restart",restart.onboarding.practice==null);

        for(int lesson:new int[]{Onboarding.STEAMER,Onboarding.CART,Onboarding.MINE,Onboarding.SLIME}) {
            c.onboarding.begin(c,lesson,L);
            GameCore q=c.onboarding.practice;
            int score=c.score,cart=store.cartTrack,mine=store.mineCarts;
            float hp=c.boss.hp,clock=c.clock;
            if(lesson==Onboarding.SLIME) {
                int at=q.boss.chainAt;
                key(c,L,q.boss.chainLetter());
                check("closed Slime rejects chain input",q.boss.chainAt==at && !q.boss.open());
            }
            for(int i=0;i<60*35 && c.onboarding.success==0;i++) {
                acknowledge(c,L);
                if(lesson==Onboarding.STEAMER) {
                    if(q.bonusSwipeReady()) {
                        float y=Screens.steamerLidY(q,L);
                        touch(c,L,0,L.w*.5f,y);touch(c,L,2,L.w*.5f,y-L.unit*3);touch(c,L,1,L.w*.5f,y-L.unit*3);
                    } else if(q.bonusMashing())key(c,L,q.steamer.wanted());
                } else if(lesson==Onboarding.MINE) {
                    if(q.mining.digging())key(c,L,q.mining.sequence[q.mining.pos]);
                    if(q.mining.swipeReady()) {
                        float x=q.mining.cartX*L.w,y=CaveMiningScreen.cartY(L);
                        touch(c,L,0,x,y);touch(c,L,2,x+L.w*.25f,y);touch(c,L,1,x+L.w*.25f,y);
                    }
                } else if(lesson==Onboarding.CART) {
                    float x=StarScreen.sliderLeft(L)+(q.cart.turn+1)*.5f*(StarScreen.sliderRight(L)-StarScreen.sliderLeft(L));
                    if(q.cart.input.pointer<0)touch(c,L,0,x,StarScreen.sliderY(L));
                    else touch(c,L,2,x,StarScreen.sliderY(L));
                } else if(q.boss.hasGlob()) {
                    for(int g=0;g<Boss.ELEMS;g++)if(q.boss.etype[g]==Boss.E_GLOB) {
                        float y=q.boss.ey[g];
                        touch(c,L,0,q.boss.ex[g],y);
                        touch(c,L,2,L.w*.5f,y);touch(c,L,2,-L.w*.2f,y);touch(c,L,1,-L.w*.2f,y);break;
                    }
                } else if(q.boss.open())key(c,L,q.boss.chainLetter());
                c.update(DT,L);
            }
            check("real interaction completes lesson "+lesson,c.onboarding.success>0);
            check("practice freezes waiting run and durable progress "+lesson,c.score==score && c.boss.hp==hp
                    && c.clock==clock && store.cartTrack==cart && store.mineCarts==mine && store.steamerOpens==0 && store.starWins==0);
            finish(c,L);
            check("encounter completion survives reload "+lesson,!new GameCore(store,4).onboarding.eligible(lesson));
        }
        scopedSkip(L);skipResetAndHints(L);
        encounters(L);
        briefingInput(L);
        learnedActions(L);
        companionHop();
        bossHelpPulse(L);
        speechReveal(L);
        speechPages(L);
        bossHelp(L);
        bossHelpPerRun(L);
        slimeHelpOnce(L);
        slimeVulnerableHelp(L);
        companionHelp(L);
        steamerTutorialWin(L);
        starTutorialRun(L);
        steamerSelection(L);
        steamerArrival(L);
        TestTutorialPresentation.all(L);
        collectionGuidance(L);
        titleGuidanceOrder(L);
        titleTour(L);
        enemyLessons(L);
        landGuidance(L);
        diagnostics(L);
        TestPowerTutorials.all(L);
    }
    private static void diagnostics(Layout L) {
        GameCore c=fresh(L,new Mem());
        java.util.ArrayList<String> events=new java.util.ArrayList<>();
        c.diagnostics=events::add;
        c.onboarding.begin(c,Onboarding.CORE,L);
        acknowledge(c,L);key(c,L,0);
        check("diagnostics capture lesson explanation and acknowledgement",!BuildFlags.DEVELOPER
                ?events.isEmpty():events.stream().anyMatch(s->s.startsWith("tutorial-explain") && s.contains("briefing=true"))
                && events.stream().anyMatch(s->s.startsWith("tutorial-acknowledge")));
        check("diagnostics record successful first enemy action",!BuildFlags.DEVELOPER
                ?events.isEmpty():events.stream().anyMatch(s->s.startsWith("tutorial-learn "+TutorialSpeech.MATCH+" ")));
        c.toTitle();
        check("title diagnostic retains pre-exit lesson and caller",!BuildFlags.DEVELOPER
                ?events.isEmpty():events.stream().anyMatch(s->s.startsWith("to-title") && s.contains("practice=true")
                && s.contains("TestOnboarding.diagnostics")));
        c.diagnostics=event->{throw new IllegalStateException("storage unavailable");};
        c.startGame();c.toTitle();
        check("unavailable diagnostics cannot interrupt navigation",c.state==GameCore.TITLE);
    }
    private static void steamerArrival(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;
        Interlude.enterBonus(c,L);c.update(DT,L);GameCore q=c.onboarding.practice;
        float timer=q.bonusTimer;int score=c.score;
        check("Steamer scene appears before any speech",c.onboarding.sceneWait>0 && !c.onboarding.briefing
                && ear.explanations==0);
        c.update(.4f,L);
        check("Steamer fades in without spending selection time",q.time>=.4f && q.bonusTimer==timer
                && c.score==score && !c.onboarding.briefing);
        touch(c,L,0,q.keyX(L,0),q.keyY(L,0));touch(c,L,1,q.keyX(L,0),q.keyY(L,0));
        check("arrival touches cannot start minigame",q.steamer.hits==0 && q.bonusTimer==timer);
        c.update(Onboarding.SCENE_REVEAL,L);
        check("scene reveal goes straight to the spinner without extra pages",!c.onboarding.briefing
                && q.bonusRolling() && ear.explanations==0 && q.bonusTimer==timer);
        reveal(c,L);
        check("first page teaches the settled keys",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.ALTERNATE && ear.explanations==1);
        for(int message:new int[]{TutorialSpeech.LEAN,TutorialSpeech.DIG})
            check("minigame narration names its game "+message,TutorialSpeech.spoken(message).startsWith(
                    message==TutorialSpeech.LEAN?"Cart Rush":"Dumpling Mine"));
    }
    private static void collectionGuidance(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;c.toTitle();
        c.update(2,L);c.update(DT,L);
        check("empty collection does not open title guidance",!c.onboarding.titleGuide);
        check("fresh Slime Hills scene needs no discovery or swipe lesson",LandPicker.visible(c)
                && c.landChoice==0 && c.landSeen==0 && LandDiscovery.next(c)<0 && !c.onboarding.briefing);
        c.collected=store.collected=1L<<3;c.collectTotal=store.collectTotal=2;c.time=2;c.update(DT,L);
        check("second squishy earn introduces display case on title",c.onboarding.titleGuide
                && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.DISPLAY_CASE);
        acknowledge(c,L);c.openCase();
        for(int i=0;i<90 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("case opening learns action and introduces owned dumpling story",c.onboarding.learned(TutorialSpeech.DISPLAY_CASE)
                && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.STORIES && c.caseIndex==3);
        acknowledge(c,L);c.openStory();c.update(DT,L);
        check("story opens normally and completes collection sequence",c.storyOpen() && ear.narrations==1
                && !c.onboarding.titleGuide && !c.onboarding.briefing
                && new GameCore(store,116).onboarding.learned(TutorialSpeech.STORIES));
        c.closeStory();c.closeCase();c.update(DT,L);
        check("completed collection sequence does not repeat",!c.onboarding.titleGuide);
        c.onboarding.reset(c);c.update(DT,L);
        check("reset makes collection guidance available without losing dumpling",c.onboarding.titleGuide
                && c.collected==(1L<<3));
        c.onboarding.skip(c);c.update(DT,L);
        check("Skip suppresses collection sequence",!c.onboarding.titleGuide);
        c=fresh(L,new Mem());c.collected=1;c.toTitle();c.openCase();c.openStory();c.closeStory();c.closeCase();
        c.update(2,L);c.update(DT,L);
        check("discovering case and story early skips their instructions",!c.onboarding.titleGuide
                && c.onboarding.learned(TutorialSpeech.DISPLAY_CASE) && c.onboarding.learned(TutorialSpeech.STORIES));
    }
    private static void titleGuidanceOrder(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;
        c.collected=store.collected=Collect.add(1L,Collect.BOSS_FIRST);c.collectTotal=store.collectTotal=2;c.landSeen=2;c.toTitle();
        c.time=2;c.update(DT,L);
        check("display case wins when both title lessons are ready",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.DISPLAY_CASE);
        acknowledge(c,L);int explanations=ear.explanations;
        c.collected=Collect.add(c.collected,Collect.BOSS_FIRST+1);c.update(2,L);
        check("active case action waits without new lesson or discovery",c.onboarding.titleGuide
                && c.onboarding.speech==TutorialSpeech.DISPLAY_CASE && !c.onboarding.briefing
                && c.landDiscovery<0 && ear.explanations==explanations);
        c.openCase();for(int i=0;i<90 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("opening case advances only to its story lesson",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.STORIES);
        acknowledge(c,L);explanations=ear.explanations;c.closeCase();c.update(1,L);c.update(DT,L);
        check("closing case cannot replace unfinished story with lands",c.onboarding.titleGuide
                && c.onboarding.speech==TutorialSpeech.STORIES && !c.onboarding.briefing
                && c.landDiscovery<0 && ear.explanations==explanations);
        c.openCase();c.update(1,L);c.openStory();c.update(DT,L);
        check("story action completes collection before lands",c.onboarding.learned(TutorialSpeech.STORIES)
                && !c.onboarding.titleGuide && !c.onboarding.learned(TutorialSpeech.LANDS));
        c.closeStory();c.closeCase();c.update(1,L);
        check("collection completion defers lands to another return",!c.onboarding.titleGuide);
        c.onboarding.newMenuVisit(c);
        for(int i=0;i<240 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("lands waits for collection and discovery to finish",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.LANDS && c.landDiscovery<0);
        acknowledge(c,L);explanations=ear.explanations;
        c.collected=Collect.add(c.collected,Collect.BOSS_FIRST+2);c.update(1,L);
        check("new discovery cannot interrupt active land practice",c.onboarding.titleGuide
                && c.onboarding.speech==TutorialSpeech.LANDS && c.landDiscovery<0
                && ear.explanations==explanations);
        c.openCase();c.update(1,L);c.update(DT,L);
        check("covered lands lesson stays active without replacing it",c.onboarding.titleGuide
                && c.onboarding.speech==TutorialSpeech.LANDS && !c.onboarding.speaking(c));
        c.closeCase();c.update(1,L);c.update(DT,L);
        check("returning to lands restores its unfinished action",c.onboarding.titleGuide
                && c.onboarding.speech==TutorialSpeech.LANDS && !c.onboarding.briefing
                && ear.explanations==explanations);
    }
    static GameCore titleTourFixture(Layout L,Mem store) {
        GameCore c=fresh(L,store);c.onboarding.clear();c.collected=store.collected=1;
        c.onboarding.learn(c,TutorialSpeech.STORIES);c.onboarding.learn(c,TutorialSpeech.LANDS);
        c.highScores.finish(c);c.toTitle();c.time=2;c.returnFade=c.homeT=0;
        c.update(DT,L);return c;
    }
    private static void titleTour(Layout L) {
        group("first-run title tour");
        Mem store=new Mem();GameCore c=titleTourFixture(L,store);
        check("zero-score first run introduces high scores",c.highScores.latest==1 && c.score==0
                && c.onboarding.speech==TutorialSpeech.SCORES && TitleTour.active(c)
                && !c.onboarding.briefing && c.modes.visible(c));
        check("tour leaves score entry touch available",HighScoreScreen.entryHit(c,L,L.w*.5f,HighScoreScreen.titleY(L))
                && !c.onboarding.wantsTouch(c,L,0,L.w*.5f,HighScoreScreen.titleY(L)));
        check("score lesson does not block another run",c.modes.allowStart(c));
        c.highScoreScreen.show(c);c.update(HighScoreScreen.ENTRY_TIME,L);
        check("opening scores introduces tapping a saved run",c.onboarding.speech==TutorialSpeech.SCORE_DETAILS
                && !c.onboarding.learned(TutorialSpeech.SCORE_DETAILS));
        check("details lesson leaves close button usable",!c.onboarding.wantsTouch(c,L,0,L.w*.89f,
                HighScoreScreen.top(L)+HighScoreScreen.size(L)*1.25f));
        c.highScoreScreen.back(c);c.update(HighScoreScreen.ENTRY_TIME,L);c.update(DT,L);
        check("closing without a row does not complete details lesson",c.onboarding.speech==TutorialSpeech.SCORES
                && !c.onboarding.learned(TutorialSpeech.SCORE_DETAILS));
        c.highScoreScreen.show(c);c.update(HighScoreScreen.ENTRY_TIME,L);
        SettingsInput input=new SettingsInput();float x=L.w*.5f,y=HighScoreScreen.listTop(L)+HighScoreScreen.rowHeight(c,L)*.5f;
        input.touch(c,L,0,7,x,y);input.touch(c,L,3,7,x,y);input.touch(c,L,1,7,x,y);
        check("cancelled row tap leaves details pending",!c.onboarding.learned(TutorialSpeech.SCORE_DETAILS));
        input.touch(c,L,0,7,x,y);input.touch(c,L,1,7,x,y);
        check("real row tap opens details and remembers lesson",c.highScoreScreen.selected==0
                && c.onboarding.learned(TutorialSpeech.SCORE_DETAILS)
                && new GameCore(store,114).onboarding.learned(TutorialSpeech.SCORE_DETAILS));
        c.update(1,L);
        check("mode tour waits while reading details",!TitleTour.active(c) && c.onboarding.companionTravel==0);
        c.highScoreScreen.back(c);c.highScoreScreen.back(c);c.update(HighScoreScreen.ENTRY_TIME,L);c.update(DT,L);
        check("closing records does not chain another topic",!TitleTour.active(c));
        c.collected=store.collected=Collect.add(c.collected,Collect.BOSS_FIRST);c.landSeen=0x7fffffff;
        c.onboarding.newMenuVisit(c);c.update(DT,L);
        check("later return introduces unlocked modes",c.onboarding.speech==TutorialSpeech.MODES && c.modes.visible(c));
        y=ModeSelector.y(L);
        c.modes.touch(c,L,0,7,x,y);c.modes.touch(c,L,1,7,x-L.w*.12f,y);
        check("short swipe keeps modes lesson",!c.onboarding.learned(TutorialSpeech.MODES));
        c.modes.update(c,ModeSelector.SWIPE_RETURN);
        c.modes.touch(c,L,0,7,x,y);c.modes.touch(c,L,1,7,x-L.w*.25f,y);
        check("mode swipe completes the unlocked modes topic",c.modes.selected==ModeSelector.SURVIVAL
                && c.onboarding.learned(TutorialSpeech.MODES) && c.modes.playable(c));
        c=new GameCore(store,114);c.landSeen=0x7fffffff;c.modes.restore(ModeSelector.ADVENTURE);c.time=2;c.update(DT,L);
        check("completed tour stays complete across app opens",!TitleTour.ready(c) && !TitleTour.active(c));
        c.onboarding.reset(c);c.update(DT,L);
        check("reset restores collection priority before new tour",c.onboarding.speech==TutorialSpeech.DISPLAY_CASE);
        c.onboarding.skip(c);c.update(DT,L);
        check("skipping collection keeps scores pending but deferred",!c.onboarding.collectionPending(c) && TitleTour.ready(c) && !TitleTour.active(c));
        GameCore reopened=new GameCore(c.store,114);reopened.landSeen=0x7fffffff;reopened.time=2;reopened.update(DT,L);
        check("app restart does not bypass menu topic limit",!reopened.onboarding.titleGuide);
        reopened.modes.restore(ModeSelector.ADVENTURE);reopened.startGame();reopened.highScores.finish(reopened);reopened.toTitle();reopened.time=2;reopened.returnFade=reopened.homeT=0;reopened.update(DT,L);
        check("a later recorded run releases the score lesson",reopened.onboarding.speech==TutorialSpeech.SCORES);
        c=titleTourFixture(L,new Mem());c.onboarding.clear();c.settingsOpen=true;c.update(DT,L);
        check("settings delays title tour",!TitleTour.active(c));
        c.settingsOpen=false;c.update(DT,L);
        touch(c,L,0,L.w*.84f,TitleTour.skipY(L));touch(c,L,1,L.w*.84f,TitleTour.skipY(L));
        c.update(DT,L);check("compact skip completes scores without retiring modes",!TitleTour.active(c)
                && c.onboarding.learned(TutorialSpeech.SCORE_DETAILS) && !c.onboarding.learned(TutorialSpeech.MODES));
        c=titleTourFixture(L,new Mem());c.onboarding.reset(c);c.onboarding.learn(c,TutorialSpeech.STORIES);
        c.collected=Collect.add(c.collected,Collect.BOSS_FIRST);c.update(DT,L);
        check("new land discovery precedes first-run tour",c.landDiscovery>=0 && !TitleTour.active(c));
        for(int i=0;i<240 && !c.onboarding.titleGuide;i++)c.update(DT,L);
        check("scores get priority once discovery finishes",c.onboarding.speech==TutorialSpeech.SCORES);
        c=new GameCore(new Mem(),114);c.collected=1;
        check("starter collectible alone cannot trigger post-run tour",!TitleTour.ready(c));
        for(int message=TutorialSpeech.SCORES;message<=TutorialSpeech.MODES;message++)
            check("compact tour narration fits one page "+message,TutorialSpeech.pageCount(message)==1);
    }
    static GameCore enemyFixture(Layout L,Mem store,int message) {
        store.powerTutorials=127;
        GameCore c=new GameCore(store,218);c.startGame();c.stage=21;c.stageBanner=0;c.spawnTimer=60;
        c.enemies.clear();c.onboarding.clear();
        GameCore.Enemy e=add(c,L,message==TutorialSpeech.RUSH || message==TutorialSpeech.LINKED
                ?new int[]{0}:new int[]{0,3,1},L.playTop+L.enemyR*3);
        e.swampKind=message==TutorialSpeech.FOG?SwampEnemies.FOG:message==TutorialSpeech.DIVEBOMB?SwampEnemies.DIVE:0;
        e.fastSingle=message==TutorialSpeech.RUSH;e.speed=80;
        if(message==TutorialSpeech.LINKED) {
            GameCore.Enemy b=add(c,L,new int[]{3},e.y);e.baseX=L.w*.36f;b.baseX=L.w*.64f;
            e.link=b;b.link=e;e.stageMate=b;b.stageMate=e;
        }
        return c;
    }
    private static void enemyLessons(Layout L) {
        group("first encounters with special enemies");
        for(int message=TutorialSpeech.FOG;message<=TutorialSpeech.LINKED;message++) {
            Mem store=new Mem();GameCore c=enemyFixture(L,store,message);Ear ear=new Ear();c.sound=ear;
            GameCore.Enemy e=c.enemies.get(0);float y=e.y;
            c.update(DT,L);
            check("first visible enemy pauses and narrates "+message,c.onboarding.enemyLesson==e
                    && c.onboarding.briefing && c.onboarding.speech==message && e.y==y && ear.explanations==1);
            c.survival.active=true;double seconds=c.survival.seconds;
            c.update(.5f,L);
            check("lesson freezes threats and Survival clock "+message,e.y==y && c.survival.seconds==seconds);
            awaitBubble(c,L);
            float x=L.w*.5f,button=EnemyTutorial.buttonY(L);
            touch(c,L,0,x,button);touch(c,L,2,x+L.unit*2,button);touch(c,L,1,x+L.unit*2,button);
            check("drag cannot dismiss enemy lesson "+message,c.onboarding.briefing && !c.onboarding.learned(message));
            touch(c,L,0,x,button);touch(c,L,1,x,button);
            check("acknowledgement saves and clears enemy lesson "+message,!c.onboarding.briefing
                    && c.onboarding.enemyLesson==null && new GameCore(store,218).onboarding.learned(message));
            c.survival.active=false;c.update(DT,L);
            check("same enemy resumes without repeat "+message,e.y>y && !c.onboarding.briefing && ear.explanations==1);
            check("enemy explanation is one short page "+message,TutorialSpeech.pageCount(message)==1);
            c.onboarding.reset(c);c.onboarding.learn(c,TutorialSpeech.RESCUE);c.onboarding.clear();EnemyTutorial.introduce(c,L);
            check("reset restores enemy lesson "+message,c.onboarding.enemyLesson==e);
            c.onboarding.skip(c);EnemyTutorial.introduce(c,L);
            check("Skip suppresses enemy lesson "+message,c.onboarding.enemyLesson==null);
        }
        GameCore c=enemyFixture(L,new Mem(),TutorialSpeech.FOG);GameCore.Enemy e=c.enemies.get(0);
        e.y=-L.enemyR;EnemyTutorial.introduce(c,L);
        check("offscreen spawn waits to be visible",c.onboarding.enemyLesson==null);
        e.y=L.playTop+L.enemyR*3;c.mode=Power.NINJA;c.modeLeft=2;
        EnemyTutorial.introduce(c,L);check("power controls defer enemy explanation",c.onboarding.enemyLesson==null);
        c.modeLeft=0;c.onboarding.briefing=true;c.onboarding.speech=TutorialSpeech.POWER_NINJA;
        EnemyTutorial.introduce(c,L);check("another lesson cannot be replaced",c.onboarding.enemyLesson==null
                && c.onboarding.speech==TutorialSpeech.POWER_NINJA);
        c.onboarding.clear();c.survival.active=true;EnemyTutorial.introduce(c,L);
        check("Survival first encounter also introduces enemy",c.onboarding.enemyLesson==e);
        c.enemies.clear();c.update(DT,L);
        check("missing enemy cancels without learning",c.onboarding.enemyLesson==null && !c.onboarding.learned(TutorialSpeech.FOG));
        c=enemyFixture(L,new Mem(),TutorialSpeech.RUSH);EnemyTutorial.introduce(c,L);c.toTitle();
        check("returning to title clears enemy reference",c.onboarding.enemyLesson==null);
    }
    private static void landGuidance(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;
        c.onboarding.learn(c,TutorialSpeech.STORIES);c.collected=store.collected=1;c.toTitle();
        c.update(2,L);c.update(DT,L);
        check("lands are not introduced before discovery",!c.onboarding.briefing);
        c.collected=store.collected=Collect.add(c.collected,Collect.BOSS_FIRST);
        c.update(DT,L);
        check("first land discovery runs before its tutorial",c.landDiscovery>=0 && !c.onboarding.briefing);
        for(int i=0;i<180 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("first discovered land opens one narrated page",c.landDiscovery<0 && c.onboarding.titleGuide
                && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.LANDS
                && TutorialSpeech.pageCount(TutorialSpeech.LANDS)==1
                && ear.explanation.equals(TutorialSpeech.spokenPage(TutorialSpeech.LANDS,0)));
        c.update(1,L);check("land intro waits for acknowledgement",c.onboarding.briefing
                && !c.onboarding.learned(TutorialSpeech.LANDS));
        acknowledge(c,L);c.update(DT,L);
        check("acknowledgement keeps land swipe practice active",c.onboarding.titleGuide
                && !c.onboarding.briefing && !new GameCore(store,139).onboarding.learned(TutorialSpeech.LANDS));
        float y=LandPicker.cardY(L),x=LandPicker.cardX(c,L,0);
        LandPicker.down(c,L,x,y);LandPicker.up(c,L,x,y);c.update(1,L);
        check("tapping another land does not complete swipe lesson",c.landChoice==0
                && !c.onboarding.learned(TutorialSpeech.LANDS));
        x=L.w*.5f;
        LandPicker.down(c,L,x,y);LandPicker.move(c,L,x-LandPicker.spacing(c,L)*.2f);LandPicker.up(c,L,x,y);
        check("short drags do not complete land lesson",!c.onboarding.learned(TutorialSpeech.LANDS));
        LandPicker.select(c,LandPicker.first(c));c.update(1,L);
        LandPicker.down(c,L,x,y);LandPicker.move(c,L,x+LandPicker.spacing(c,L));LandPicker.up(c,L,x,y);
        check("swiping past the end does not complete land lesson",!c.onboarding.learned(TutorialSpeech.LANDS));
        LandPicker.down(c,L,x,y);LandPicker.move(c,L,x-LandPicker.spacing(c,L));LandPicker.up(c,L,x,y);c.update(DT,L);
        check("changing lands with swipe completes and persists lesson",!c.onboarding.titleGuide
                && !c.onboarding.briefing && new GameCore(store,139).onboarding.learned(TutorialSpeech.LANDS));
        check("learning lands does not set first-companion pending",(c.onboarding.savedPowers&Starter.INTRO_PENDING)==0);
        c.collected=store.collected=Collect.add(c.collected,Collect.BOSS_FIRST+1);
        for(int i=0;i<360;i++)c.update(DT,L);
        check("later discoveries do not repeat land intro",!c.onboarding.briefing);
        c.onboarding.reset(c);c.onboarding.learn(c,TutorialSpeech.STORIES);c.settingsOpen=true;c.update(DT,L);
        check("land intro waits behind settings",!c.onboarding.briefing);
        c.settingsOpen=false;c.update(DT,L);
        check("reset reintroduces discovered lands",c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.LANDS);
        c.onboarding.skip(c);c.update(DT,L);
        check("skip suppresses land intro",!c.onboarding.titleGuide && !c.onboarding.briefing);
        c.onboarding.reset(c);c.onboarding.savedPowers=Starter.INTRO_PENDING;
        check("existing companion pending bit does not count as learned lands",!c.onboarding.learned(TutorialSpeech.LANDS));
        c.onboarding.learn(c,TutorialSpeech.LANDS);
        check("learning lands preserves companion pending",(c.onboarding.savedPowers&Starter.INTRO_PENDING)!=0);
        c.onboarding.reset(c);c.landSuppressed=LandPicker.stateMask();c.update(DT,L);
        check("hidden lands do not trigger land intro",c.onboarding.speech!=TutorialSpeech.LANDS);
    }
    private static void steamerSelection(Layout L) {
        GameCore c=fresh(L,new Mem());Ear ear=new Ear();c.sound=ear;
        c.onboarding.begin(c,Onboarding.STEAMER,L);GameCore q=c.onboarding.practice;
        c.update(Onboarding.SCENE_REVEAL,L);
        check("Steamer starts selection without an instruction page",!c.onboarding.briefing
                && q.bonusRolling() && ear.explanations==0 && !c.onboarding.speaking(c));
        check("Steamer practice connects existing audio without replaying setup",q.sound==ear
                && ear.starts==0 && ear.stageClears==0 && ear.musicCalls==0 && ear.squishes==0);
        float timer=q.bonusTimer;
        touch(c,L,0,q.keyX(L,q.steamer.wanted()),q.keyY(L,q.steamer.wanted()));
        touch(c,L,1,q.keyX(L,q.steamer.wanted()),q.keyY(L,q.steamer.wanted()));
        c.update(DT,L);
        check("selection runs while waiting and early taps cannot score",q.bonusTimer<timer
                && q.bonusRolling() && q.steamer.hits==0 && !c.onboarding.briefing);
        for(int i=0;i<300 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("Go cue waits for settled selection and pauses for reading",!q.bonusRolling()
                && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.ALTERNATE
                && ear.explanations==1
                && ear.explanation.equals(TutorialSpeech.spokenPage(TutorialSpeech.ALTERNATE,0)));
        check("tutorial random selection plays ordinary spinner effects",ear.squishes>0);
        timer=q.bonusTimer;c.update(2f,L);
        check("Go explanation does not consume tapping time",q.bonusTimer==timer);
        int squishes=ear.squishes;
        key(c,L,q.steamer.wanted());key(c,L,q.steamer.wanted());
        check("ready keys accept real alternating taps",q.steamer.hits==1);
        check("tutorial alternating taps each play their effect",ear.squishes==squishes+2);
        int wrongs=ear.wrongs;
        key(c,L,q.steamer.rightKey);
        check("tutorial wrong-key feedback uses ordinary audio",ear.wrongs==wrongs+1);
        ear.volumes(.5f,0f);key(c,L,q.steamer.wanted());
        check("tutorial effects retain the player's sound volume",ear.squishVolume==0f && ear.musicVolume==.5f);
        Pause.open(c);squishes=ear.squishes;c.update(1f,L);
        touch(c,L,0,q.keyX(L,q.steamer.wanted()),q.keyY(L,q.steamer.wanted()));
        check("pausing tutorial prevents gameplay effects",ear.squishes==squishes);
        Pause.resume(c);
        GameCore restarted=new GameCore(c.store,114);restarted.startGame();
        check("waiting step stays learned across restart",restarted.onboarding.learned(TutorialSpeech.WAIT));
        GameCore ready=fresh(L,new Mem());ready.onboarding.learn(ready,TutorialSpeech.WAIT);
        Interlude.enterBonus(ready,L);ready.bonusTimer=ready.bonusRollEnd;ready.update(DT,L);
        reveal(ready,L);
        check("returning to a learned selection does not spin a second time",ready.onboarding.briefing
                && ready.onboarding.speech==TutorialSpeech.ALTERNATE && ready.onboarding.practice.bonusMashing());
    }
    private static void steamerTutorialWin(Layout L) {
        Mem store=new Mem();store.steamerOpens=3;
        GameCore c=fresh(L,store);c.lives=1;
        Ear ear=new Ear();c.sound=ear;
        Interlude.enterBonus(c,L);c.update(DT,L);
        GameCore q=c.onboarding.practice;
        for(int i=0;i<600 && !q.bonusSwipeReady();i++) {
            acknowledge(c,L);
            if(q.bonusMashing())key(c,L,q.steamer.wanted());
            c.update(DT,L);
        }
        check("filling tutorial basket alone does not award a win",q.bonusSwipeReady()
                && c.collectTotal==0 && store.steamerOpens==3);
        acknowledge(c,L);
        float y=Screens.steamerLidY(q,L);
        touch(c,L,0,L.w*.5f,y);touch(c,L,2,L.w*.5f,y-L.unit*3);
        c.update(DT,L);
        check("tutorial lid swipe wins the actual Steamer immediately",c.onboarding.practice==null
                && c.bonusEscape() && c.prize>=0 && c.score>=GameCore.FREE_BONUS && c.lives==2);
        check("Steamer teaches exactly two pages with matching narration",ear.explanations==2
                && TutorialSpeech.pageCount(TutorialSpeech.ALTERNATE)==1
                && TutorialSpeech.pageCount(TutorialSpeech.LIFT)==1);
        check("win adds no encouragement popup or narration",!c.onboarding.briefing && !c.onboarding.speaking(c)
                && ear.explanation.equals(TutorialSpeech.spokenPage(TutorialSpeech.LIFT,0)));
        check("tutorial win plays the real celebration exactly once",ear.achievements==1);
        check("tutorial win persists real reward and existing difficulty",store.steamerOpens==4
                && store.collectTotal==1 && c.collectTotal==1 && c.starNext
                && !new GameCore(store,114).onboarding.eligible(Onboarding.STEAMER));
        touch(c,L,1,L.w*.5f,y-L.unit*3);
        check("winning tutorial consumes the rest of the swipe",!c.onboarding.ownsTouch);
        int score=c.score,prize=c.prize;
        for(int i=0;i<60;i++) { c.swipeBonus();c.update(DT,L); }
        check("tutorial handoff cannot pay twice",store.steamerOpens==4 && store.collectTotal==1
                && c.score==score && c.prize==prize && c.onboarding.practice==null);
        check("repeated winning gestures do not replay celebration",ear.achievements==1);
        int stage=c.stage;
        for(int i=0;i<1200 && c.stage==stage;i++)c.update(DT,L);
        check("tutorial win goes through celebration to next stage",c.stage==stage+1
                && c.state==GameCore.PLAY && c.onboarding.practice==null);
    }
    private static void starTutorialRun(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;c.lives=2;
        c.starNext=true;Interlude.enterBonus(c,L);
        float timer=c.stars.timer,x=c.stars.x;int score=c.score,stage=c.stage;
        c.update(.4f,L);
        check("Star Path course appears before speech",c.onboarding.starGuide && !c.onboarding.briefing
                && c.onboarding.sceneWait>0 && StarScreen.sceneFade(c)==1f && ear.explanations==0
                && !c.onboarding.companionAway(c) && c.stars.timer==timer && c.stars.x==x);
        check("Star Path arrival owns input",c.onboarding.wantsTouch(c,L,0,L.w*.8f,StarScreen.sliderY(L)));
        touch(c,L,0,L.w*.8f,StarScreen.sliderY(L));touch(c,L,1,L.w*.8f,StarScreen.sliderY(L));
        check("arrival touch cannot steer or learn",!c.stars.steered && c.stars.x==x
                && !c.onboarding.learned(TutorialSpeech.STARS));
        c.update(c.onboarding.sceneWait,L);
        check("Star Path explains the real paused course",c.onboarding.starGuide && c.onboarding.briefing
                && c.onboarding.practice==null && c.stars.timer==timer && c.stars.x==x && ear.explanations==1
                && StarScreen.sceneFade(c)==1f && c.time>=StarScreen.COMPANION_TRAVEL);
        check("Star Path has exactly two instruction pages",TutorialSpeech.pageCount(TutorialSpeech.STARS)==2);
        advancePage(c,L);
        check("second Star Path page still pauses the course",c.onboarding.briefing && c.onboarding.speechPage==1
                && c.stars.timer==timer && ear.explanations==2
                && ear.explanation.equals(TutorialSpeech.spokenPage(TutorialSpeech.STARS,1)));
        acknowledge(c,L);c.update(.5f,L);
        check("Star Path acknowledgement resumes course and returns flyer",c.stars.timer<timer
                && !c.onboarding.briefing && c.onboarding.practice==null && c.onboarding.companionTravel==0
                && !c.onboarding.learned(TutorialSpeech.STARS));
        c.stars.beginDrag();boolean continuous=true;int count=0;
        for(int frame=0;frame<1200 && c.state==GameCore.BONUS && !c.stars.won;frame++) {
            int target=0;while(target<c.stars.total() && (c.stars.collected&(1<<target))!=0)target++;
            if(target<c.stars.total())c.stars.dragTo(c.stars.starX(target,L),L);
            c.update(DT,L);
            continuous&=c.stars.count()>=count && c.onboarding.practice==null;
            count=c.stars.count();
        }
        check("Star Path tutorial proceeds continuously to real win",continuous && c.stars.won
                && c.stars.complete() && c.onboarding.learned(TutorialSpeech.STARS));
        // The final star uses the prize fanfare instead of another pickup cue.
        check("Star Path tutorial uses normal pickup and win audio",ear.courseStarts==1
                && ear.stars>0 && ear.lastStar==c.stars.total()-1 && ear.achievements==1);
        check("Star Path tutorial awards real score life prize and one saved win",c.score>=score+GameCore.FREE_BONUS
                && c.lives==3 && c.prize>=Collect.STAR_FIRST && store.starWins==1 && store.starWinSaves==1);
        for(int frame=0;frame<1200 && c.state==GameCore.BONUS;frame++)c.update(DT,L);
        check("Star Path win advances without replay or duplicate award",c.state==GameCore.PLAY && c.stage==stage+1
                && store.starWinSaves==1 && !c.onboarding.starGuide && c.onboarding.practice==null);
        check("Star Path successful steering persists lesson",new GameCore(store,115).onboarding.learned(TutorialSpeech.STARS)
                && (store.tutorials&Onboarding.STARS)!=0);
        c=fresh(L,new Mem());c.starNext=true;Interlude.enterBonus(c,L);c.update(DT,L);acknowledge(c,L);
        c.stars.timer=StarPath.REPORT;c.update(DT,L);c.update(DT,L);
        check("incomplete real course reports without restarting tutorial",!c.onboarding.starGuide
                && !c.onboarding.briefing && c.onboarding.practice==null && !c.onboarding.learned(TutorialSpeech.STARS));
    }
    private static void encounters(Layout L) {
        for(int lesson:new int[]{Onboarding.STEAMER,Onboarding.STARS,Onboarding.CART,Onboarding.MINE}) {
            Mem store=new Mem();store.tutorials=Onboarding.CORE;
            GameCore c=new GameCore(store,82);c.startGame();
            if(lesson==Onboarding.SLIME) {
                c.stage=5;c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;
            } else if(lesson==Onboarding.CART || lesson==Onboarding.MINE) {
                c.state=GameCore.BONUS;c.bonusTimer=1;
                if(lesson==Onboarding.CART)c.cart.begin(c);else c.mining.begin(c);
            } else { c.starNext=lesson==Onboarding.STARS;Interlude.enterBonus(c,L); }
            float timer=c.bonusTimer,hp=c.boss.hp;
            int expectedRandom=new java.util.Random(95).nextInt();
            c.rnd.setSeed(95);c.update(DT,L);
            check("first encounter starts correct practice "+lesson,c.onboarding.lesson==lesson);
            check("practice does not consume waiting RNG "+lesson,c.rnd.nextInt()==expectedRandom);
            c.onboarding.skip(c);c.update(0,L);
            check("skip preserves actual encounter "+lesson,c.bonusTimer==timer && c.boss.hp==hp
                    && c.onboarding.practice==null && c.onboarding.sceneWait==0 && c.score==0);
            c.update(DT,L);check("Skip prevents encounter restart "+lesson,c.onboarding.practice==null);
        }
    }
    private static void scopedSkip(Layout L) {
        Mem store=new Mem();GameCore c=titleTourFixture(L,store);
        c.onboarding.newMenuVisit(c);TitleTour.begin(c,TutorialSpeech.MODES);
        touch(c,L,0,L.w*.84f,TitleTour.skipY(L));touch(c,L,1,L.w*.84f,TitleTour.skipY(L));
        check("skipping mode topic preserves scores and other guidance",c.onboarding.learned(TutorialSpeech.MODES)
                && !c.onboarding.learned(TutorialSpeech.SCORE_DETAILS)
                && c.onboarding.eligible(Onboarding.STEAMER) && !c.onboarding.learned(TutorialSpeech.RESCUE)
                && !c.onboarding.learned(TutorialSpeech.POWER_NINJA));
        c=new GameCore(store,243);c.startGame();Interlude.enterBonus(c,L);
        for(int i=0;i<300 && !c.onboarding.briefing;i++)c.update(DT,L);
        check("Steamer still explains alternating keys after title skip and restart",c.onboarding.lesson==Onboarding.STEAMER
                && c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.ALTERNATE);
        for(int lesson:new int[]{Onboarding.STEAMER,Onboarding.MINE,Onboarding.CART}) {
            store=new Mem();c=fresh(L,store);c.onboarding.begin(c,lesson,L);c.onboarding.skip(c);
            GameCore loaded=new GameCore(store,243);
            check("skip persists only active minigame set "+lesson,!loaded.onboarding.eligible(lesson)
                    && loaded.onboarding.eligible(Onboarding.STARS) && !loaded.onboarding.learned(TutorialSpeech.RESCUE)
                    && !loaded.onboarding.learned(TutorialSpeech.POWER_FLURRY));
            check("all Steamer steps skip together "+lesson,lesson!=Onboarding.STEAMER
                    || loaded.onboarding.learned(TutorialSpeech.WAIT) && loaded.onboarding.learned(TutorialSpeech.ALTERNATE)
                    && loaded.onboarding.learned(TutorialSpeech.LIFT));
            check("all Mine steps skip together "+lesson,lesson!=Onboarding.MINE
                    || loaded.onboarding.learned(TutorialSpeech.DIG) && loaded.onboarding.learned(TutorialSpeech.CART));
        }
        c=fresh(L,new Mem());c.onboarding.rescue(c);c.onboarding.skip(c);
        check("rescue skip leaves minigames and other hints available",c.onboarding.learned(TutorialSpeech.RESCUE)
                && c.onboarding.eligible(Onboarding.STEAMER) && !c.onboarding.learned(TutorialSpeech.STACK));
    }

    private static void skipResetAndHints(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);
        c.onboarding.begin(c,Onboarding.CORE,L);
        GameCore q=c.onboarding.practice;
        Pause.open(c);float age=c.onboarding.age;c.update(20,L);
        check("pause freezes practice",age==c.onboarding.age);
        Pause.resume(c);
        touch(c,L,0,L.w*.84f,Onboarding.skipY(L));
        touch(c,L,1,L.w*.84f,Onboarding.skipY(L));
        check("skip consumes gesture and returns to normal play",c.onboarding.practice==null && !c.onboarding.ownsTouch && q!=null);
        GameCore loaded=new GameCore(store,4);loaded.startGame();loaded.update(DT,L);
        check("core skip persists without suppressing other encounters",loaded.onboarding.practice==null
                && loaded.onboarding.eligible(Onboarding.MINE) && loaded.onboarding.eligible(Onboarding.SLIME));
        loaded.lives=1;
        add(loaded,L,new int[]{0},Onboarding.rescueTriggerY(L));loaded.update(DT,L);
        check("core skip leaves rescue-swipe lesson available",loaded.onboarding.rescueGuide);
        store.best=721;store.collected=4;store.steamerOpens=3;store.starWins=4;store.cartTrack=8;store.mineCarts=2;
        loaded.preferences.kids=true;
        SettingsInput.action(loaded,L,1000+PlayerSettings.TUTORIALS);
        GameCore reset=new GameCore(store,9);
        check("reset clears all onboarding and swipe flags",store.tutorials==0 && !reset.onboarding.learned(TutorialSpeech.RESCUE)
                && reset.onboarding.eligible(Onboarding.CORE) && reset.onboarding.eligible(Onboarding.MINE));
        check("reset leaves non-tutorial progress and preferences alone",store.best==721 && store.collected==4
                && store.steamerOpens==3 && store.starWins==4 && store.cartTrack==8 && store.mineCarts==2 && loaded.preferences.kids);
        reset.startGame();reset.update(DT,L);check("reset does not restore removed intro",reset.onboarding.practice==null);
        Mem hintStore=new Mem();hintStore.tutorials=Onboarding.CORE;
        c=new GameCore(hintStore,55);c.startGame();
        add(c,L,new int[]{0},L.playTop+L.enemyR*3);c.update(DT,L);
        float y=c.enemies.get(0).y,clock=c.clock;
        check("first key waits with a finger on the actual deck",!c.onboarding.briefing
                && c.onboarding.waitingForKey() && c.onboarding.guidedKey()==0);
        for(int[] size:new int[][]{{390,844},{834,1862},{360,640}}) {
            Layout portrait=new Layout();portrait.compute(size[0],size[1],0,size[1]*.06f,0,size[1]*.04f);
            float s=TutorialSpeech.unit(portrait);
            for(float progress:new float[]{0,.5f,.9f}) {
                c.onboarding.keyWord.y=portrait.playTop+portrait.enemyR*3
                        +progress*(portrait.deckTop-portrait.playTop-portrait.enemyR*4);
                float top=TutorialSpeech.reminderTop(c,portrait),bottom=top+s*4,py=c.onboarding.keyWord.y;
                check("key lesson clears prompt and deck "+size[1]+" / "+progress,
                        (top>=py+portrait.enemyR*2 || bottom<=py-portrait.enemyR*2)
                        && bottom<portrait.deckTop);
            }
        }
        c.onboarding.keyWord.y=y;
        float spawn=c.spawnTimer,time=c.time;int lives=c.lives,misses=c.misses;
        for(int i=0;i<240;i++)c.update(DT,L);
        check("first key freezes field timers and damage but animates guidance",c.clock==clock && c.enemies.get(0).y==y
                && c.spawnTimer==spawn && c.time==time && c.lives==lives && c.onboarding.age>1);
        c.tapKey(1,L);c.update(DT,L);
        check("wrong first key cannot resume or explain sequence reset",c.onboarding.waitingForKey()
                && !c.onboarding.briefing && c.misses==misses+1);
        check("waiting remains eligible after restart",!new GameCore(c.store,4).onboarding.learned(TutorialSpeech.MATCH));
        c.tapKey(0,L);c.update(DT,L);
        check("first matching key resumes play and persists",c.clock>clock
                && new GameCore(c.store,4).onboarding.learned(TutorialSpeech.MATCH));
        c.enemies.clear();add(c,L,new int[]{0,1},L.playTop+L.enemyR*3);c.update(DT,L);
        c.tapKey(0,L);
        check("finger follows the next prompt",c.onboarding.guidedKey()==1);
        misses=c.misses;c.tapKey(0,L);
        check("first mid-sequence mistake resets once and opens explanation",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.RETRY && c.enemies.get(0).pos==0 && c.misses==misses+1);
        clock=c.clock;y=c.enemies.get(0).y;
        for(int i=0;i<120;i++)c.update(DT,L);
        c.tapKey(0,L);
        check("reset popup freezes gameplay and blocks key presses",c.clock==clock && c.enemies.get(0).y==y
                && c.enemies.get(0).pos==0 && c.misses==misses+1);
        acknowledge(c,L);
        check("dismissal points back to the first key and persists explanation",!c.onboarding.briefing
                && c.onboarding.guidedKey()==0 && new GameCore(c.store,4).onboarding.learned(TutorialSpeech.RETRY));
        c.tapKey(0,L);c.tapKey(0,L);
        check("later mistakes do not repeat the popup",!c.onboarding.briefing && c.enemies.get(0).pos==0);
        c.tapKey(0,L);c.tapKey(1,L);
        c.enemies.clear();add(c,L,new int[]{0},new int[]{2},L.playTop+L.enemyR*3);c.update(DT,L);
        check("stack hint pauses contextually",c.onboarding.hintKind==Onboarding.STACK_HINT);
        acknowledge(c,L);
        c.tapKey(0,L);c.tapKey(0,L);
        check("stack hint completion persists",!new GameCore(c.store,4).onboarding.eligible(Onboarding.STACK_HINT));
    }
    private static void briefingInput(Layout L) {
        GameCore c=fresh(L,new Mem());float x=L.w*.5f,y=TutorialSpeech.buttonY(L);
        c.onboarding.begin(c,Onboarding.CORE,L);
        awaitBubble(c,L);
        touch(c,L,0,x,y);Pause.open(c);Pause.resume(c);touch(c,L,1,x,y);
        check("pause cancels pending continue press",c.onboarding.briefing);
        touch(c,L,0,x,y);touch(c,L,2,0,0);touch(c,L,1,x,y);
        check("dragging out cancels continue",c.onboarding.briefing);
        touch(c,L,0,x,y);c.onboarding.touch(c,L,5,99,x,y);touch(c,L,1,x,y);
        check("second finger cancels continue",c.onboarding.briefing);
        touch(c,L,0,x,y);touch(c,L,2,x,y+L.unit*3);touch(c,L,1,x,y);
        check("swiping within the play area does not advance",c.onboarding.briefing);
        touch(c,L,0,c.keyX(L,0),c.keyY(L,0));touch(c,L,1,c.keyX(L,0),c.keyY(L,0));
        check("keyboard taps do not advance the explanation",c.onboarding.briefing);
        acknowledge(c,L);
        check("continue consumes gesture without typing",!c.onboarding.briefing && !c.onboarding.ownsTouch && c.onboarding.word.pos==0);
        for(float[] point:new float[][]{{L.playLeft+L.unit,L.playTop+L.unit},
                {L.playRight-L.unit,L.deckTop-L.unit},{L.w*.5f,(L.playTop+L.deckTop)*.5f}}) {
            c.onboarding.begin(c,Onboarding.CORE,L);awaitBubble(c,L);
            touch(c,L,0,point[0],point[1]);touch(c,L,1,point[0],point[1]);
            check("tap anywhere in play area acknowledges without learning",!c.onboarding.briefing
                    && !c.onboarding.ownsTouch && c.onboarding.word.pos==0 && !c.onboarding.learned(TutorialSpeech.MATCH));
        }
        for(int lesson:new int[]{Onboarding.STEAMER,Onboarding.CART,Onboarding.MINE,Onboarding.SLIME}) {
            c.onboarding.begin(c,lesson,L);GameCore q=c.onboarding.practice;
            reveal(c,L);float presentationTime=q.time;
            float timer=q.bonusTimer,phase=q.boss.phase,ready=q.cart.ready,mine=q.mining.left;
            for(int i=0;i<300;i++)c.update(DT,L);
            check("new mechanic freezes every gameplay clock "+lesson,c.onboarding.briefing && q.time==presentationTime
                    && q.bonusTimer==timer && q.boss.phase==phase && q.cart.ready==ready && q.mining.left==mine);
            if(lesson==Onboarding.STEAMER) {
                acknowledge(c,L);q.bonusTimer=q.bonusRollEnd;
                for(int i=0;i<q.steamer.goal()*2;i++)q.tapBonus(q.steamer.wanted());
                c.update(DT,L);
                check("lifting lid is introduced before drag can proceed",c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.LIFT);
            }
        }
        check("speech uses the selected run companion",TutorialSpeech.speaker(c)==c.runWho);
        for(int[] size:new int[][]{{320,568},{360,640},{393,852},{1080,2400},{768,1024}}) {
            Layout p=new Layout();p.compute(size[0],size[1],0,size[1]*.06f,0,size[1]*.04f);
            check("speech and companion stay above controls "+size[0],TutorialSpeech.top(p)>p.topSafe
                    && TutorialSpeech.top(p)+TutorialSpeech.unit(p)*14.2f<p.deckTop);
        }
    }
    private static void speechPages(Layout L) {
        for(int skin=0;skin<Skins.COUNT;skin++)for(int message=TutorialSpeech.MATCH;message<=TutorialSpeech.ALLIGATOR;message++) {
            StringBuilder displayed=new StringBuilder();boolean fits=true;
            for(int page=0;page<TutorialSpeech.pageCount(message,skin);page++) {
                String[] lines=TutorialSpeech.pageLines(message,page,skin);
                fits&=lines.length>0 && lines.length<=3;
                for(String line:lines)fits&=!line.isEmpty() && line.length()<=22;
                String spoken=TutorialSpeech.spokenPage(message,page,skin);
                check("page ends on a complete sentence "+message+"/"+page,spoken.matches(".*[.!?]$"));
                check("page narration equals displayed words "+message+"/"+page,spoken.equals(String.join(" ",lines)));
                if(displayed.length()>0)displayed.append(' ');
                displayed.append(spoken);
            }
            check("every spoken word appears in readable bubbles "+message,fits && displayed.toString().equals(TutorialSpeech.spoken(message,skin)));
        }
        GameCore c=TestPowerTutorials.fresh(L,new Mem());Ear ear=new Ear();c.sound=ear;
        c.onboarding.rescue(c);c.update(DT,L);
        int message=TutorialSpeech.RESCUE,pages=TutorialSpeech.pageCount(message);
        float left=c.modeLeft,clock=c.clock;
        check("rescue has only instruction and once-per-stage bubbles",pages==2);
        for(int page=0;page<pages;page++) {
            check("new page speaks only its own displayed text "+page,c.onboarding.speechPage==page
                    && ear.explanation.equals(TutorialSpeech.spokenPage(message,page)));
            advancePage(c,L);
            check("reading pages does not run or learn mechanic "+page,c.modeLeft==left && c.clock==clock
                    && !c.onboarding.learned(message) && c.onboarding.briefing==(page<pages-1));
            if(page<pages-1)check("next page animates from stationary companion",c.onboarding.companionTravel==1
                    && c.onboarding.bubbleProgress()==0);
        }
        check("one narration per page",ear.explanations==pages);
        c.onboarding.clear();check("clear resets page state",c.onboarding.speechPage==0);
    }
    private static void speechReveal(Layout L) {
        GameCore c=fresh(L,new Mem());c.onboarding.begin(c,Onboarding.CORE,L);
        Onboarding o=c.onboarding;float x=L.w*.5f,y=TutorialSpeech.buttonY(L),wordY=o.word.y;
        check("speech starts hidden at home",o.bubbleProgress()==0);
        c.update(.2f,L);
        touch(c,L,0,x,y);touch(c,L,1,x,y);
        check("travel hides speech and consumes invisible continue taps",o.bubbleProgress()==0 && o.briefing && !o.ownsTouch);
        c.update(.25f,L);
        check("bubble waits until companion lands",o.companionTravel==1 && o.bubbleProgress()<.001f);
        c.update(Onboarding.BUBBLE_OPEN*.5f,L);
        check("speech expands quickly after landing",o.bubbleProgress()>.49f && o.bubbleProgress()<.51f);
        touch(c,L,0,x,y);c.update(Onboarding.BUBBLE_OPEN,L);touch(c,L,1,x,y);
        check("press started during reveal cannot acknowledge",o.briefing && o.bubbleProgress()==1);
        check("arrival and bubble animation keep game frozen",o.word.y==wordY && o.practice.time==0);
        touch(c,L,0,x,y);touch(c,L,1,x,y);
        check("visible continue works and reminder stays open",!o.briefing && o.bubbleProgress()==1);
        o.begin(c,Onboarding.CART,L);
        check("new explanation restarts bubble even when companion is already there",o.briefing && o.bubbleProgress()==0);
        c.update(Onboarding.BUBBLE_OPEN,L);
        check("stationary companion opens new bubble without another travel delay",o.bubbleProgress()==1);
        o.clear();
        check("clearing guidance clears bubble animation",o.bubbleProgress()==0);
    }
    private static void companionHop() {
        check("hop holds horizontal position through the in-place bounce",TutorialSpeech.hopProgress(0)==0
                && TutorialSpeech.hopProgress(.1f)==0 && TutorialSpeech.hopProgress(.2f)==0);
        check("hop reaches the exact help position",TutorialSpeech.hopProgress(1)==1);
        for(int[] size:new int[][]{{320,568},{360,640},{393,852},{1080,2400},{768,1024}}) {
            Layout L=new Layout();L.compute(size[0],size[1],0,size[1]*.06f,0,size[1]*.04f);
            float s=TutorialSpeech.unit(L),home=RunCompanion.y(L),target=L.topSafe+s*4.9f;
            check("hop endpoints have no lift "+size[0],TutorialSpeech.hopLift(0,home,target,s)==0
                    && TutorialSpeech.hopLift(.2f,home,target,s)==0 && TutorialSpeech.hopLift(1,home,target,s)==0);
            check("companion bounces up before leaving home "+size[0],TutorialSpeech.hopLift(.1f,home,target,s)>s*.8f);
            check("flight curves above the straight path "+size[0],TutorialSpeech.hopLift(.6f,home,target,s)>s*2);
            boolean visible=true,landsDownward=false;
            for(int i=0;i<=100;i++) {
                float t=i/100f,u=TutorialSpeech.hopProgress(t);
                float y=home+(target-home)*u-TutorialSpeech.hopLift(t,home,target,s);
                visible&=y-s*1.6f>=L.topSafe && y+s*1.6f<L.h;
                if(t>.8f && y<target)landsDownward=true;
            }
            check("hop stays onscreen and descends into help position "+size[0],visible && landsDownward);
        }
    }
    private static void learnedActions(Layout L) {
        Mem store=new Mem();GameCore c=fresh(L,store);
        add(c,L,new int[]{0,1},new int[]{2,1},L.playTop);
        c.tapKey(0,L);c.tapKey(0,L);c.tapKey(1,L);
        check("successful normal play retires individual hints",c.onboarding.learned(TutorialSpeech.DANGER)
                && !c.onboarding.learned(TutorialSpeech.RETRY) && c.onboarding.learned(TutorialSpeech.STACK));
        GameCore loaded=new GameCore(store,114);
        check("learned actions survive restart without suppressing new mechanics",loaded.onboarding.learned(TutorialSpeech.STACK)
                && !loaded.onboarding.learned(TutorialSpeech.ALTERNATE));
        c.onboarding.learn(c,TutorialSpeech.MINIGAMES);
        Interlude.enterBonus(c,L);c.bonusTimer=c.bonusRollEnd;
        c.tapBonus(c.steamer.wanted());c.tapBonus(c.steamer.wanted());c.update(DT,L);
        check("successful alternation before lesson skips it",c.onboarding.practice==null && c.onboarding.learned(TutorialSpeech.ALTERNATE));
        for(int i=0;i<40 && !c.bonusSwipeReady();i++)c.tapBonus(c.steamer.wanted());
        c.update(DT,L);
        reveal(c,L);
        check("learned alternation jumps directly to unlearned lid action",c.onboarding.briefing
                && c.onboarding.speech==TutorialSpeech.LIFT && c.onboarding.practice.bonusSwipeReady());
        c.update(.2f,L);float outward=c.onboarding.companionTravel;
        check("companion animates out instead of teleporting",outward>0 && outward<1);
        c.update(.3f,L);acknowledge(c,L);c.update(.1f,L);
        check("companion remains beside unfinished action",c.onboarding.companionTravel==1);
        GameCore q=c.onboarding.practice;q.swipeBonus();c.update(.2f,L);
        check("win ends companion guidance immediately",!c.onboarding.speaking(c));
        c.update(.2f,L);
        check("companion animates home after the win",c.onboarding.companionTravel<1 && c.onboarding.companionTravel>0);
        c.update(.3f,L);check("companion reaches home",c.onboarding.companionTravel==0);
        c.onboarding.reset(c);
        check("reset makes learned steps eligible again",!c.onboarding.learned(TutorialSpeech.ALTERNATE));
        GameCore stars=fresh(L,new Mem());stars.onboarding.saved=Onboarding.STARS;
        stars.starNext=true;Interlude.enterBonus(stars,L);
        for(int attempt=0;attempt<2;attempt++) {
            stars.stars.collected=0;stars.stars.timer=StarPath.FLY+StarPath.EXIT+StarPath.REPORT;
            if(attempt==1) { stars.stars.hold(0,true);stars.stars.hold(0,false); }
            for(int i=0;i<600 && stars.stars.count()==0;i++) {
                stars.stars.x=stars.stars.starX(0,L);stars.update(DT,L);
            }
            check("star lesson needs a pickup after player steering "+attempt,stars.stars.count()>0
                    && stars.onboarding.learned(TutorialSpeech.STARS)==(attempt==1));
        }
    }
    private static void bossHelp(Layout L) {
        for(int kind=0;kind<Boss.COUNT;kind++) {
            GameCore c=fresh(L,new Mem());Ear ear=new Ear();c.sound=ear;
            c.stage=(kind+1)*5;c.boss.begin(kind,c.stage,c.rnd);c.boss.intro=0;
            c.update(DT,L);
            check("boss offers help without interrupting "+kind,c.onboarding.offersBossHelp(c) && !c.onboarding.briefing);
            float x=TutorialSpeech.helpX(L),y=TutorialSpeech.helpY(L);
            touch(c,L,0,x,y);touch(c,L,2,0,0);touch(c,L,1,x,y);
            check("dragged help press does not open "+kind,!c.onboarding.briefing);
            touch(c,L,0,x,y);touch(c,L,3,x,y);
            check("cancel releases boss help gesture "+kind,!c.onboarding.ownsTouch && c.onboarding.helpPointer<0);
            touch(c,L,0,x,y);touch(c,L,1,x,y);
            float phase=c.boss.phase,time=c.time,hp=c.boss.hp;
            for(int i=0;i<60;i++)c.update(DT,L);
            check("boss help freezes fight and narrates once "+kind,c.onboarding.briefing && c.boss.phase==phase
                    && c.time==time && c.boss.hp==hp && ear.explanations==1 && ear.explanation.length()>10);
            int guard=0;while(c.onboarding.briefing && guard++<5)acknowledge(c,L);
            check("boss explanation resumes same fight "+kind,!c.onboarding.briefing && c.onboarding.practice==null
                    && c.boss.hp==hp && ear.hushes>0);
            c.boss.hp-=1;c.onboarding.bossDamaged(c);c.update(DT,L);
            check("damaged boss retires help "+kind,!c.onboarding.offersBossHelp(c));
        }
    }
    private static void bossHelpPerRun(Layout L) {
        for(int kind=0;kind<Boss.COUNT;kind++)for(int used=0;used<2;used++) {
            Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;
            for(int message:new int[]{TutorialSpeech.CLOSED,TutorialSpeech.CHAIN,TutorialSpeech.GLOB,
                    TutorialSpeech.PINCH,TutorialSpeech.DEFEND,TutorialSpeech.TEAR,TutorialSpeech.SHAKE})
                c.onboarding.learn(c,message);
            c.stage=(kind+1)*5;c.boss.begin(kind,c.stage,c.rnd);c.update(DT,L);
            check("learned boss offers help during stage arrival "+kind+"/"+used,c.boss.intro>0
                    && c.onboarding.offersBossHelp(c));
            float x=TutorialSpeech.helpX(L),y=TutorialSpeech.helpY(L);
            touch(c,L,0,x,y);touch(c,L,3,x,y);
            check("cancelled boss help stays available "+kind+"/"+used,c.onboarding.offersBossHelp(c));
            if(used==0) {
                touch(c,L,0,x,y);touch(c,L,1,x,y);
                float intro=c.boss.intro;c.update(.5f,L);
                check("opening help pauses boss arrival "+kind,c.onboarding.briefing && c.boss.intro==intro);
                int guard=0;while(c.onboarding.briefing && guard++<5)acknowledge(c,L);
                check("requested help repeats every learned introductory page "+kind,
                        ear.explanations==(kind==Boss.RAINBOW_CAT?TutorialSpeech.pageCount(TutorialSpeech.CAT_RUSH)+TutorialSpeech.pageCount(TutorialSpeech.CAT_TAPS)+TutorialSpeech.pageCount(TutorialSpeech.CAT_PROMPT):kind==Boss.SLIME?TutorialSpeech.pageCount(TutorialSpeech.CLOSED):
                                kind==Boss.OCTOPUS?TutorialSpeech.pageCount(TutorialSpeech.DEFEND)+TutorialSpeech.pageCount(TutorialSpeech.TEAR):
                                TutorialSpeech.pageCount(kind==Boss.SPLITTER?TutorialSpeech.PINCH:
                                        kind==Boss.ALLIGATOR?TutorialSpeech.ALLIGATOR:TutorialSpeech.SHAKE)));
            } else {
                touch(c,L,0,x,y);c.boss.hp--;c.onboarding.bossDamaged(c);touch(c,L,1,x,y);
                check("damage cancels pending help activation "+kind,!c.onboarding.briefing);
            }
            c.onboarding.clear();c.onboarding.companionTravel=0;
            c.boss.begin(kind,c.stage,c.rnd);
            check("used or damaged boss stays dismissed for run "+kind+"/"+used,!c.onboarding.offersBossHelp(c));
            int other=(kind+1)%Boss.COUNT;c.boss.begin(other,(other+1)*5,c.rnd);
            check("one boss does not dismiss another boss help "+kind+"/"+used,c.onboarding.offersBossHelp(c));
            c.startGame();c.stage=(kind+1)*5;c.boss.begin(kind,c.stage,c.rnd);
            check("new run restores boss help "+kind+"/"+used,c.onboarding.offersBossHelp(c));
            GameCore loaded=new GameCore(store,115);loaded.startGame();loaded.stage=(kind+1)*5;
            loaded.boss.begin(kind,loaded.stage,loaded.rnd);
            check("saved learning does not suppress new launch boss help "+kind+"/"+used,loaded.onboarding.offersBossHelp(loaded));
            touch(loaded,L,0,x,y);touch(loaded,L,1,x,y);loaded.onboarding.skip(loaded);
            check("skipping requested boss help dismisses only this boss "+kind+"/"+used,
                    !loaded.onboarding.offersBossHelp(loaded) && loaded.onboarding.eligible(Onboarding.STEAMER));
        }
    }
    private static void slimeHelpOnce(Layout L) {
        for(int skin=0;skin<Skins.COUNT;skin++) {
            GameCore c=fresh(L,new Mem());c.preferences.skin=skin;Ear ear=new Ear();c.sound=ear;
            c.stage=5;c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.update(DT,L);
            float x=TutorialSpeech.helpX(L),y=TutorialSpeech.helpY(L),phase=c.boss.phase;
            touch(c,L,0,x,y);touch(c,L,1,x,y);
            check("Slime help has one introductory explanation "+skin,!c.onboarding.moreBossHelp(c));
            acknowledge(c,L);
            check("Slime first explanation resumes fight without duplicate matching lesson "+skin,
                    !c.onboarding.briefing && c.boss.phase==phase
                    && ear.explanations==TutorialSpeech.pageCount(TutorialSpeech.CLOSED,skin)
                    && (c.onboarding.introduced&(1L<<TutorialSpeech.CHAIN))==0);
            int spoken=ear.explanations;
            touch(c,L,0,x,y);touch(c,L,1,x,y);c.update(.2f,L);
            check("dismissed Slime introduction cannot replay in the same fight "+skin,
                    !c.onboarding.briefing && !c.onboarding.offersBossHelp(c) && ear.explanations==spoken);
        }
    }
    private static void bossHelpPulse(Layout L) {
        float small=TutorialSpeech.helpScale(1.125f),large=TutorialSpeech.helpScale(.375f);
        check("boss help gently grows and shrinks",small<1 && large>1 && large<1.35f);
        check("boss help cycles its opaque border color",TutorialSpeech.helpBorder(.375f)!=TutorialSpeech.helpBorder(1.125f)
                && (TutorialSpeech.helpBorder(.375f)>>>24)==255);
        check("boss help animation loops deterministically",Math.abs(TutorialSpeech.helpScale(.375f)-TutorialSpeech.helpScale(1.875f))<.0001f);
        check("largest boss bubble fits its stationary tap target",TutorialSpeech.helpHit(L,
                TutorialSpeech.helpX(L)+L.unit*large,TutorialSpeech.helpY(L)+L.unit*large));
    }
    private static void companionHelp(Layout L) {
        GameCore c=fresh(L,new Mem());Ear ear=new Ear();c.sound=ear;
        c.stage=5;c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.update(DT,L);
        float x=RunCompanion.x(L),y=RunCompanion.y(L);
        check("companion is a help target when question is offered",c.onboarding.wantsTouch(c,L,0,x,y));
        touch(c,L,0,x,y);touch(c,L,2,0,0);touch(c,L,1,x,y);
        check("leaving companion cancels help press",!c.onboarding.briefing);
        touch(c,L,0,x,y);c.onboarding.touch(c,L,5,9,x,y);touch(c,L,1,x,y);
        check("second finger cancels companion help press",!c.onboarding.briefing);
        touch(c,L,0,x,y);touch(c,L,2,x+L.unit*.1f,y);touch(c,L,1,x,y);
        check("small motion inside companion still opens narrated help",c.onboarding.briefing && ear.explanations==1);
        float phase=c.boss.phase;c.update(.5f,L);
        check("companion help freezes same fight and moves companion",c.boss.phase==phase && c.onboarding.companionTravel>0);
        c.onboarding.clear();c.onboarding.companionTravel=0;c.boss.hp--;
        check("companion no longer opens help when question is unavailable",!c.onboarding.wantsTouch(c,L,0,x,y)
                && c.tapCompanion(x,y,L) && !c.onboarding.briefing);
    }
    static int makeSlimeVulnerable(GameCore c,Layout L) {
        for(int i=0;i<90 && c.boss.slimeOpening();i++)c.boss.update(DT,L,c.rnd);
        for(int i=0;i<Boss.SPLIT_HITS;i++) {
            c.boss.phase=1.35f;c.tapKey(c.boss.chainLetter(),L);
        }
        for(int i=0;i<Boss.ELEMS;i++)if(c.boss.etype[i]==Boss.E_GLOB)return i;
        throw new AssertionError("Slime did not become vulnerable");
    }
    private static void slimeVulnerableHelp(Layout L) {
        for(int help=0;help<2;help++) {
            Mem store=new Mem();GameCore c=fresh(L,store);Ear ear=new Ear();c.sound=ear;
            c.stage=5;c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.update(DT,L);
            if(help==1) {
                touch(c,L,0,TutorialSpeech.helpX(L),TutorialSpeech.helpY(L));
                touch(c,L,1,TutorialSpeech.helpX(L),TutorialSpeech.helpY(L));
                acknowledge(c,L);
                check("Slime initial help ends before red-area step",!c.onboarding.briefing
                        && (c.onboarding.introduced&(1<<TutorialSpeech.GLOB))==0);
            }
            int g=makeSlimeVulnerable(c,L);int spoken=ear.explanations;
            c.update(.5f,L);
            check("Slime remains playable during vulnerability grace period "+help,!c.onboarding.briefing
                    && ear.explanations==spoken && c.boss.elife[g]<Boss.GLOB_TIME);
            float waiting=c.onboarding.slimeHintAge;Pause.open(c);c.update(2f,L);Pause.resume(c);
            check("pause does not spend Slime tutorial delay "+help,c.onboarding.slimeHintAge==waiting);
            c.update(.99f,L);
            check("Slime drag lesson waits the full 1.5 seconds "+help,!c.onboarding.briefing);
            float life=c.boss.elife[g],hp=c.boss.hp,time=c.time;c.update(.02f,L);
            check("vulnerable Slime introduces separate paused drag step "+help,c.onboarding.briefing
                    && c.onboarding.bossGuide && c.onboarding.speech==TutorialSpeech.GLOB
                    && c.onboarding.practice==null && ear.explanations==spoken+1
                    && c.boss.elife[g]==life && c.boss.hp==hp && c.time==time);
            acknowledge(c,L);c.update(DT,L);
            check("red-area acknowledgement resumes without relearning or reopening "+help,!c.onboarding.briefing
                    && !c.onboarding.learned(TutorialSpeech.GLOB) && c.boss.elife[g]<life);
            c.grabBoss(c.boss.ex[g],c.boss.ey[g]);
            c.dragBoss(L.w*.5f,c.boss.ey[g],L);c.dragBoss(-L.w*.2f,c.boss.ey[g],L);c.update(DT,L);
            check("real red-area drag learns step and returns companion "+help,c.boss.hp<hp
                    && !c.onboarding.bossGuide && new GameCore(store,114).onboarding.learned(TutorialSpeech.GLOB));
            c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;
            makeSlimeVulnerable(c,L);c.update(DT,L);
            check("learned red-area step stays skipped "+help,!c.onboarding.briefing);
        }
        GameCore c=fresh(L,new Mem());c.stage=5;c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.update(DT,L);
        c.onboarding.skip(c);makeSlimeVulnerable(c,L);c.update(DT,L);
        check("skip suppresses contextual Slime drag step",!c.onboarding.briefing);
        c.onboarding.reset(c);c.update(Onboarding.SLIME_HINT_DELAY+.01f,L);acknowledge(c,L);
        for(int i=0;i<Boss.ELEMS;i++)if(c.boss.etype[i]==Boss.E_GLOB)c.boss.elife[i]=.001f;
        c.update(DT,L);c.update(DT,L);
        check("expired red area clears reminder without learning",!c.onboarding.bossGuide
                && !c.onboarding.learned(TutorialSpeech.GLOB));
        c.onboarding.reset(c);c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.boss.update(0,L,c.rnd);
        int g=makeSlimeVulnerable(c,L);c.update(.75f,L);c.grabBoss(c.boss.ex[g],c.boss.ey[g]);
        c.dragBoss(L.w*.5f,c.boss.ey[g],L);c.dragBoss(-L.w*.2f,c.boss.ey[g],L);c.update(DT,L);
        c.update(2f,L);
        check("successful drag before prompt learns without interrupting",c.onboarding.learned(TutorialSpeech.GLOB)
                && !c.onboarding.briefing && c.onboarding.slimeHintAge==0
                && new GameCore(c.store,114).onboarding.learned(TutorialSpeech.GLOB));
        c.onboarding.reset(c);c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;
        g=makeSlimeVulnerable(c,L);c.update(.8f,L);c.boss.elife[g]=.001f;c.update(DT,L);c.update(DT,L);
        check("expired vulnerability cancels pending tutorial delay",c.onboarding.slimeHintAge==0 && !c.onboarding.briefing);
        c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;makeSlimeVulnerable(c,L);c.update(.8f,L);
        check("new vulnerability receives a fresh delay",!c.onboarding.briefing && c.onboarding.slimeHintAge<1);
        c.toTitle();
        check("leaving run clears pending Slime delay",c.onboarding.slimeHintAge==0);
    }
}
