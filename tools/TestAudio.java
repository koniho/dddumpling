package com.dddumpling.game;

/** Effect normalisation and which sound fires on which event. */
final class TestAudio extends Check {

    private static void survivalMilestoneSound(Layout L) {
        group("Survival milestone sound");
        GameCore c=TestSurvival.start(TestSurvival.store(),235);Ear ear=new Ear();c.sound=ear;
        c.spawnTimer=100;c.survival.update(c,29.875f);
        check("cheer waits for the milestone",ear.survivalCheers==0);
        Pause.open(c);c.update(1,1,L);Pause.resume(c);
        check("paused milestone makes no cheer",ear.survivalCheers==0);
        c.slowdown=1;c.update(.01f,.25f,L);
        check("cheer starts with the active-time visual",ear.survivalCheers==1 && c.survival.cheer.visible(c));
        c.survival.update(c,.25f);
        Pause.open(c);c.update(1,1,L);Pause.resume(c);
        PlayerSettings.open(c);c.update(1,1,L);c.closeSettings();
        check("frames and resume do not replay the cheer",ear.survivalCheers==1);
        c.survival.update(c,29.75f);
        check("next milestone cheers once",ear.survivalCheers==2);
        c.survival.update(c,65);
        check("stale skipped milestones are silent",ear.survivalCheers==2);
        c.toTitle();c.startGame();c.survival.update(c,30.125f);
        check("restart restores the first cheer",ear.survivalCheers==3);
        c.lives=1;c.takeHit(L.w*.5f,L);c.survival.update(c,30);
        check("death cannot trigger a milestone sound",ear.survivalCheers==3);
        short[] pcm=Sfx.build(Sfx.SURVIVAL_CHEER);
        check("recorded cheer is short with clean edges",pcm.length>Sfx.RATE && pcm.length<Sfx.RATE*2
                && pcm[0]==0 && pcm[pcm.length-1]==0);
        check("cheer is a distinct appended sound",Sfx.SURVIVAL_CHEER==Sfx.accessoryId(Accessories.SLOTS-1,true)+1
                && !Sfx.isCatMeow(Sfx.SURVIVAL_CHEER));
    }

    private static void survivalEndingSound(Layout L) {
        group("Survival rainbow sound");
        short[] pcm=Sfx.build(Sfx.SURVIVAL_OVER);
        check("rainbow cue fits its transition",Math.abs(pcm.length/(float)Sfx.RATE-2.8f)<.001f
                && pcm.length/(float)Sfx.RATE<SurvivalEnd.DURATION*(1-SurvivalEnd.SOUND_START));
        check("rainbow cue starts and ends softly",pcm[0]==0 && Math.abs(pcm[pcm.length-1])<5);
        GameCore c=TestSurvival.start(TestSurvival.store(),158);
        Ear ear=new Ear();c.sound=ear;c.lives=1;c.takeHit(L.w*.5f,L);
        check("fatal hit does not stack the rainbow cue on damage",ear.survivalGameOvers==0 && ear.gameOvers==0);
        float onset=c.deathDuration()*SurvivalEnd.SOUND_START;
        c.update(onset*.5f,L);
        c.openSettings();c.update(5,5,L);c.closeSettings();
        check("settings pause the cue with the transition",ear.survivalGameOvers==0);
        c.update(onset*.6f,L);
        check("rainbow expansion sounds once",ear.survivalGameOvers==1 && ear.gameOvers==0);
        c.update(5,5,L);c.dismissGameOver();c.update(GameCore.PARADE_TIME,L);c.update(5,5,L);
        check("reveal parade and summary do not repeat or layer game-over cues",ear.survivalGameOvers==1 && ear.gameOvers==0);
        c.toTitle();c.startGame();c.lives=1;c.takeHit(L.w*.5f,L);c.update(5,5,L);
        check("next run and a skipped animation frame still fire exactly once",ear.survivalGameOvers==2 && ear.gameOvers==0);
        GameCore restored=new GameCore(c.store,159);Ear recovered=new Ear();restored.sound=recovered;
        restored.update(5,5,L);
        check("restored collectible does not replay the transition sound",recovered.survivalGameOvers==0);
    }

    private static void runNameAnnouncement(Layout L) {
        group("run name announcement");
        for(boolean selected:new boolean[]{true,false}) {
            GameCore c=new GameCore(new Mem(),112L);Ear ear=new Ear();c.sound=ear;
            c.collected=(1L<<4)|(1L<<11);c.caseIndex=selected?11:0;c.beginStart();
            while(c.pickerT>0f) c.update(DT,L);
            check("shuffle never speaks candidate names",ear.nameCalls==0);
            int chosen=c.launchWho;
            c.update(Launch.NAME_START*.5f,L);
            check("voice waits for the first name letters",ear.nameCalls==0);
            advance(c,L,Launch.NAME_START);
            check("visible name gets one call",ear.nameCalls==1 && ear.announcedName==chosen && ear.narrations==0);
            c.caseIndex=4;advance(c,L,.25f);
            check("animation frames never repeat or change the name",ear.nameCalls==1 && ear.announcedName==chosen);
            int hush=ear.hushes;
            c.cancelStart();
            check("cancelling stops active or queued name speech",ear.hushes==hush+1);
            c.beginStart();advance(c,L,Launch.TIME+.1f);
            check("another run announces again and stops at gameplay",c.state==GameCore.PLAY && ear.nameCalls==2
                    && ear.hushes==hush+2);
        }
        GameCore early=new GameCore(new Mem(),113L);Ear ear=new Ear();early.sound=ear;
        early.beginStart();early.cancelStart();advance(early,L,2f);
        check("cancelled picker cannot announce later",ear.nameCalls==0);
        boolean names=true;
        for(int i=0;i<Collect.COUNT;i++) names &= Narration.name(i).equals(Collect.NAME[i].toLowerCase(java.util.Locale.US)+"!");
        check("announcer speaks only the whole name with emphasis",names);
        boolean matchups=true;
        for(int entry=0;entry<Collect.COUNT;entry++)for(int boss=0;boss<Boss.COUNT;boss++)
            matchups &= Narration.versus(entry,boss).equals((Collect.NAME[entry]+"... versus "+Skins.bossName(Skins.DEFAULT,boss)+"!")
                    .toLowerCase(java.util.Locale.US));
        check("versus announcement keeps names and pause in one emphatic phrase",matchups);
        check("versus announcer is lower and measured",Narration.VERSUS_PITCH<Narration.NAME_PITCH
                && Narration.VERSUS_PITCH>1 && Narration.VERSUS_RATE>=.9f && Narration.VERSUS_RATE<=1);
        check("run name is higher than the display-case voice",Narration.NAME_PITCH>Narration.PITCH
                && Narration.NAME_RATE==Narration.rate(0));
        check("name and voice wait until the slide has settled",Launch.NAME_START>Launch.CENTER_TIME
                && Launch.slide(0f)==0f && Launch.slide(Launch.NAME_START)==1f);
    }

    private static void ninjaComboSound(Layout L) {
        GameCore c=new GameCore(new Mem(),413L);Ear ear=new Ear();c.sound=ear;
        c.startGame();c.enemies.clear();c.startFrenzy(Power.NINJA,L);
        int cheers=ear.achievements,clears=ear.clears;
        float y=L.playTop+300f;
        add(c,L,new int[]{1},y);add(c,L,new int[]{2},y);
        c.beginStroke(L.playLeft-L.enemyR*2f,y);
        c.sliceTo(L.playRight+L.enemyR*2f,y,L);
        check("multi-word Ninja slice keeps combo visuals and swish",
                c.strokeKills==2 && c.callKills==2 && c.slowdown>0 && c.sliceCall>0 && ear.swishes==1);
        check("multi-word Ninja slice rings no chime",
                ear.ninjaChimes==0 && ear.achievements==cheers && ear.clears==clears);
        add(c,L,new int[]{3},y);
        c.sliceTo(L.playLeft-L.enemyR*2f,y,L);
        check("third cleared word starts the combo chimes",
                c.strokeKills==3 && c.callKills==3 && ear.ninjaChimes==1 && ear.achievements==cheers && ear.clears==clears);
        add(c,L,new int[]{4},y);c.sliceTo(L.playRight+L.enemyR*2f,y,L);
        check("fourth cleared word rings again",c.strokeKills==4 && ear.ninjaChimes==2 && ear.clears==clears);
        add(c,L,new int[]{5},y);c.sliceTo(L.playLeft-L.enemyR*2f,y,L);
        check("fifth cleared word rings again",c.strokeKills==5 && ear.ninjaChimes==3);
        c.sliceTo(L.playRight+L.enemyR*2f,y,L);
        check("empty swipe movement never repeats combo chimes",ear.ninjaChimes==3);
        c.endStroke();
        for(int i=0;i<6;i++)add(c,L,new int[]{i},y);
        c.beginStroke(L.playLeft-L.enemyR*2f,y);c.sliceTo(L.playRight+L.enemyR*2f,y,L);
        check("new swipe counts every eligible word in one movement",c.strokeKills==6 && ear.ninjaChimes==7);
        c.endStroke();
        add(c,L,new int[]{1,2,3,4},y);
        c.beginStroke(L.playLeft-L.enemyR*2f,y);c.sliceTo(L.playRight+L.enemyR*2f,y,L);
        check("four letters in one word do not count as four combo clears",c.strokeKills==1 && ear.ninjaChimes==7);
        c.endStroke();
        short[] chime=Sfx.build(Sfx.NINJA_COMBO);
        check("Ninja combo chime is short with soft edges",chime.length<=Sfx.RATE*.13f
                && chime[0]==0 && Math.abs(chime[chime.length-1])<100);
        int peak=0,gap=(int)(Sfx.RATE*Blade.SWISH_GAP);
        for(int variant=0;variant<3;variant++)for(int delay=0;delay<gap;delay+=Sfx.RATE/1000) {
            float[] mix=new float[Sfx.RATE/2];
            for(int take=0;take<3;take++) {
                short[] swish=Sfx.build(Sfx.ninjaSwishId((variant+take)%3));
                for(int i=0;i<swish.length;i++)mix[gap*take+i]+=swish[i];
            }
            for(int i=0;i<chime.length;i++)mix[gap+delay+i]+=chime[i]*Sfx.NINJA_COMBO_GAIN;
            for(float sample:mix)peak=Math.max(peak,(int)Math.abs(sample));
        }
        check("combo chime leaves headroom over rapid rotating swishes",peak<32767);
    }

    /** What the two frenzy squish sounds are, and that they are the right shape for the job. */
    static void frenzySounds(Layout L) {
        survivalMilestoneSound(L);
        survivalEndingSound(L);
        ninjaComboSound(L);
        runNameAnnouncement(L);
        group("frenzy sounds");
        check("mining cheer is a short voiced phrase",Sfx.build(Sfx.MINING_CHEER).length<Sfx.RATE*.6f && crossRate(Sfx.build(Sfx.MINING_CHEER))<3000);
        for(int id=Sfx.CAVE_RUMBLE;id<=Sfx.CAVE_SINK;id++){
            short[] effect=Sfx.build(id);int head=0,tail=0;
            for(int i=0;i<effect.length/2;i++)head=Math.max(head,Math.abs(effect[i]));
            for(int i=effect.length*3/4;i<effect.length;i++)tail=Math.max(tail,Math.abs(effect[i]));
            check("cave cue fits between impacts "+id,effect.length<Sfx.RATE*(id==Sfx.CAVE_RUMBLE ? CaveTraps.FALL : CaveTraps.GAP) && head>1000);
            check("cave cue fades before next impact "+id,tail<head/4);
        }
        for(int id=Sfx.CAVE_RUMBLE;id<=Sfx.CART_TUMBLE;id++){
            if(id==Sfx.MINING_CHEER)continue;
            short[] effect=Sfx.build(id);
            double total=0,lowEnergy=0,phoneEnergy=0,lo=0,hi=0;
            int peak=0;
            for(short value:effect){
                lo+=.025*(value-lo);hi+=.16*(value-hi);
                total+=(double)value*value;lowEnergy+=lo*lo;phoneEnergy+=(hi-lo)*(hi-lo);
                peak=Math.max(peak,Math.abs(value));
            }
            System.out.printf("    cave audio %d: %.0f ms, low %.2f, phone %.2f%n",id,
                    effect.length*1000f/Sfx.RATE,lowEnergy/total,phoneEnergy/total);
            check("cave sound has low body "+id,lowEnergy/total>.12);
            check("cave sound survives small speakers "+id,phoneEnergy/total>.075);
            check("cave sound leaves mixing headroom "+id,peak<30000);
            check("ride cue finishes before repeat "+id,id<Sfx.CART_ROLL || (id==Sfx.CART_ROLL ? effect.length==Math.round(Sfx.RATE*CartRecording.DURATION) : effect.length<=Sfx.RATE*.35f));
        }
        for(int id=Sfx.CAVE_RUMBLE;id<=Sfx.CAVE_CRASH;id++){
            short[] rock=Sfx.build(id);
            check("recorded rock endpoints are click-free "+id,rock[0]==0 && rock[rock.length-1]==0);
        }
        short[] rolling=Sfx.build(Sfx.CART_ROLL);
        check("recorded cart has click-free endpoints",rolling[0]==0 && rolling[rolling.length-1]==0);
        check("recorded cart survives shared cache",rolling==Sfx.build(Sfx.CART_ROLL));
        short[] bloop=Sfx.build(Sfx.UI_BLOOP);
        check("UI bloop stays brief",bloop.length>Sfx.RATE*.07f && bloop.length<Sfx.RATE*.15f);
        check("UI bloop is tonal",crossRate(bloop)>300f && crossRate(bloop)<1200f);
        int bloopHead=0,bloopTail=0;
        for(int i=0;i<bloop.length/2;i++) bloopHead=Math.max(bloopHead,Math.abs(bloop[i]));
        for(int i=bloop.length*3/4;i<bloop.length;i++) bloopTail=Math.max(bloopTail,Math.abs(bloop[i]));
        check("UI bloop fades softly",bloopTail<bloopHead/4);
        short[] resetConfirm=Sfx.build(Sfx.SCORE_RESET_CONFIRM);
        short[] resetBrush=Sfx.build(Sfx.SCORE_RESET_BRUSH);
        check("score reset confirmation is distinct from navigation",resetConfirm!=bloop
                && resetConfirm.length>bloop.length);
        check("board brush fits inside one wipe",resetBrush.length<Sfx.RATE*ScoreReset.STROKE_TIME);
        check("board brush is textured rather than tonal",crossRate(resetBrush)>crossRate(resetConfirm)*1.5f);

        for (int variant=0;variant<NinjaSwishRecording.COUNT;variant++) {
            int id=Sfx.ninjaSwishId(variant);
            short[] swish=Sfx.build(id);
            int peak=0,tail=0;
            for(short sample:swish) peak=Math.max(peak,Math.abs(sample));
            for(int i=swish.length-Sfx.RATE/200;i<swish.length;i++)
                tail=Math.max(tail,Math.abs(swish[i]));
            check("airy swish is much louder with headroom "+variant,peak>.55f*32767 && peak<.70f*32767);
            check("airy swish finishes before its next rotation "+variant,
                    swish.length<=Sfx.RATE*NinjaSwishRecording.DURATION+1
                    && swish.length<Sfx.RATE*Blade.SWISH_GAP*3);
            check("airy swish has click-free edges "+variant,swish[0]==0 && swish[swish.length-1]==0
                    && tail<peak/5);
            check("recorded swish stays cached "+variant,swish==Sfx.build(id));
            if(variant>0)check("swish takes are distinct "+variant,
                    !java.util.Arrays.equals(swish,Sfx.build(Sfx.ninjaSwishId(variant-1))));
        }

        short[] bolt = Sfx.build(Sfx.BOLT_POP);
        check("the bolt explosion stays compact",
                bolt.length >= Sfx.RATE * 0.18f && bolt.length <= Sfx.RATE * 0.25f);
        check("the bolt explosion has brighter debris than a rounded squish",
                crossRate(bolt) > crossRate(Sfx.build(Sfx.SQUISH_0)));

        // The chain crack: it has to hit hard and immediately, which is the whole difference
        // between a bolt and a fizz.
        short[] zap = Sfx.build(Sfx.ZAP);
        int peakAt = 0, peak = 0;
        for (int i = 0; i < zap.length; i++) {
            if (Math.abs(zap[i]) > peak) {
                peak = Math.abs(zap[i]);
                peakAt = i;
            }
        }
        float toPeak = 1000f * peakAt / Sfx.RATE;
        System.out.printf("    zap is %.0fms, peaks at %.1fms, %.0f crossings/s%n",
                1000f * zap.length / Sfx.RATE, toPeak, crossRate(zap));
        check("the zap hits immediately", toPeak < 12f);
        check("it has low-end punch, not just crackle", crossRate(zap) < 3000f);
        int zTail = 0;
        for (int i = zap.length * 3 / 4; i < zap.length; i++) {
            zTail = Math.max(zTail, Math.abs(zap[i]));
        }
        check("and it decays", zTail < peak / 6);

        // MULTI: one crack per hop, climbing, and never a squish.
        GameCore m = new GameCore(new Mem(), 417L);
        Ear earM = new Ear();
        m.sound = earM;
        m.startGame();
        m.enemies.clear();
        m.target = null;
        m.startFrenzy(Power.MULTI, L);
        add(m, L, new int[] {1, 1}, L.playTop + 200f);
        add(m, L, new int[] {1, 1}, L.playTop + 320f);
        m.tapKey(1, L);
        check("the chain took four", m.chainLen == 4);
        check("silent until it plays back", earM.zaps == 0);
        advance(m, L, GameCore.CHAIN_TIME);
        check("one crack per hop", earM.zaps == 4);
        check("the last one is the highest", earM.lastZapHop == 4);
        check("no squishes in a chain", earM.squishes == 0);

        // NINJA: simultaneous cuts share one swish; single words have no fanfare.
        GameCore c = new GameCore(new Mem(), 411L);
        Ear ear = new Ear();
        c.sound = ear;
        c.startGame();
        c.enemies.clear();
        c.target = null;
        c.startFrenzy(Power.NINJA, L);
        GameCore.Enemy e = add(c, L, new int[] {1, 2, 3, 4}, L.playTop + 300f);
        int swishes = ear.swishes, cheers = ear.achievements;
        c.beginStroke(c.tileX(e, 0, L) - L.enemyR * 2f, e.y);
        int cut = c.sliceTo(c.tileX(e, 3, L) + L.enemyR * 2f, e.y, L);
        check("the blade cut the word", cut == 4);
        check("one swish for a multi-letter cut", ear.swishes - swishes == 1 && ear.lastSwish==0);
        check("and no fanfare for a single word", ear.achievements == cheers);
        // The swish already covers the word's destruction.
        check("a word cut by the blade rings no clear tone", ear.clears == 0);
        c.endStroke();

        for(int i=0;i<5;i++) {
            if(i>0)c.update(Blade.SWISH_GAP+.001f,L);
            c.enemies.clear();
            GameCore.Enemy next=add(c,L,new int[]{1},L.playTop+300f);
            float x=c.tileX(next,0,L);
            c.beginStroke(x-L.enemyR*2f,next.y);
            c.sliceTo(x+L.enemyR*2f,next.y,L);c.endStroke();
            check("rapid cuts still destroy their targets "+i,next.destroyed);
            check("swishes rotate only after the real-time gap "+i,
                    ear.swishes==swishes+1+i && ear.lastSwish==i%3);
        }
        int played=ear.swishes;
        Pause.open(c);c.update(1f,L);
        check("pause neither drains cooldown nor queues audio",ear.swishes==played && c.ninjaSwishWait>0);
        Pause.resume(c);c.update(Blade.SWISH_GAP+.001f,L);
        check("waiting does not replay skipped swishes",ear.swishes==played);
        c.modeLeft=.001f;c.update(DT,L);
        check("power completion clears swish state",c.ninjaSwishWait==0 && c.ninjaSwishNext==0);
        c.startFrenzy(Power.NINJA,L);c.ninjaSwishWait=.1f;c.ninjaSwishNext=2;
        c.lives=1;c.takeHit(L.w*.5f,L);
        check("death clears swish state",c.ninjaSwishWait==0 && c.ninjaSwishNext==0);
        c.ninjaSwishWait=.1f;c.ninjaSwishNext=2;c.startGame();
        check("restart clears swish state",c.ninjaSwishWait==0 && c.ninjaSwishNext==0);

        // Typed, it still does — the tone is what tells you a word is finished when there is no
        // swish to say so.
        GameCore t2 = new GameCore(new Mem(), 415L);
        Ear ear3 = new Ear();
        t2.sound = ear3;
        t2.startGame();
        t2.enemies.clear();
        GameCore.Enemy typed = add(t2, L, new int[] {1, 2}, L.playTop + 200f);
        t2.tapKey(1, L);
        t2.tapKey(2, L);
        advance(t2, L, 0.4f);
        check("a typed word still rings", typed.destroyed && ear3.clears == 1);
        check("and rang no swish", ear3.swishes == 0);

        // TEAM SQUISH: a squish per word, not the achievement flourish — it fires far too often
        // for that, which is what it used to do.
        Mem store = new Mem();
        store.collected = (1L << 7) | (1L << 18);
        GameCore d = new GameCore(store, 413L);
        Ear ear2 = new Ear();
        d.sound = ear2;
        d.startGame();
        d.enemies.clear();
        d.target = null;
        d.playtestMode(Power.TEAM, L);
        d.buddy.update(d, Buddy.ENTRY_TIME, L);
        GameCore.Enemy prey = add(d, L, new int[] {2, 2}, d.buddy.y);
        prey.baseX = d.buddy.x;
        int sq = ear2.squishes, fan = ear2.achievements;
        d.update(DT, L);
        check("the squishy took the word", prey.destroyed);
        check("it squishes", ear2.squishes == sq + 1);
        check("and does not blow the achievement fanfare", ear2.achievements == fan);
        check("the squish is pitched by its size", ear2.lastDepth >= 1);
        check("on a letter of the word it took", ear2.lastGlyph == 2);

        // Bigger squishy, deeper squish: depth climbs, and depth is what lowers the pitch.
        d.buddy.squishes = 8;
        GameCore.Enemy again = add(d, L, new int[] {5, 5}, d.buddy.y);
        again.baseX = d.buddy.x;
        int wasDepth = ear2.lastDepth;
        d.update(DT, L);
        check("a grown squishy sounds deeper", ear2.lastDepth > wasDepth);
    }

    /** Zero crossings per second, as a rough stand-in for how tonal a buffer is. */
    private static float crossRate(short[] pcm) {
        int crossings = 0;
        for (int i = 1; i < pcm.length; i++) {
            if ((pcm[i - 1] < 0) != (pcm[i] < 0)) crossings++;
        }
        return crossings * (float) Sfx.RATE / pcm.length;
    }

    static void musicChoice(Layout L) {
        group("automatic music");
        GameCore c = new GameCore(new Mem(),301L);
        Ear ear = new Ear(); c.sound=ear;
        check("music waits for backend attachment",ear.musicCalls==0);
        c.startMusic();
        check("title automatically uses MOOG SWING",ear.music==Music.SWING_STYLE && ear.musicCalls==1);
        new GameCore(new Mem(),302L).startMusic();
        c.state=GameCore.PLAY; enterCave(c,21,L);
        check("cave entry selects LOFI DRIFT",ear.music==Music.DRIFT);
        c.preferences.music=.35f;c.preferences.musicMuted=true;c.preferences.save(c);
        enterCave(c,24,L);c.startMusic();
        check("cave resume preserves mute and automatic track",ear.music==Music.DRIFT && ear.musicVolume==0f);
        c.preferences.musicMuted=false;c.preferences.save(c);
        check("unmute restores volume without restarting music",ear.musicVolume==.35f && ear.music==Music.DRIFT);
        c.jumpToStage(19,L);
        check("leaving caves restores MOOG SWING",ear.music==Music.SWING_STYLE);
        c.jumpToStage(20,L);check("ordinary bosses retain boss music",ear.bossMusic);
        enterCave(c,21,L);
        check("boss to cave switches to LOFI DRIFT",!ear.bossMusic && ear.music==Music.DRIFT);
        c.toTitle();check("title restores MOOG SWING",ear.music==Music.SWING_STYLE);
        c.allLandsEnabled=true;c.landChoice=Cave.LAND;c.startGame();
        check("stale cave choice uses ordinary music",ear.music==Music.SWING_STYLE);
    }

    private static void versusTitleFade(Layout L) {
        GameCore c=TestTimeAttack.start(Boss.SLIME);c.toTitle();c.returnFade=0;
        Ear ear=new Ear();c.sound=ear;c.preferences.music=.7f;c.preferences.effects=.4f;c.preferences.apply(c);
        c.beginStart();c.update(.25f,.25f,L);
        check("title music eases halfway down during versus departure",
                Math.abs(ear.musicVolume-.35f)<.001f && ear.effectsVolume==.4f);
        c.update(.25f,.25f,L);
        check("title music fades to silence before the versus cue",ear.musicVolume==0 && ear.versusMusicCalls==0);
        c.update(.49f,.49f,L);
        check("the title-to-versus handoff stays silent for half a second",c.state==GameCore.TITLE && ear.musicVolume==0);
        c.startMusic();int titleCalls=ear.musicCalls;
        check("reattaching audio during the gap stays silent",ear.musicVolume==0);
        c.update(.02f,.02f,L);
        check("versus restores selected volume without restarting title music",
                c.state==GameCore.PLAY && ear.versusMusicCalls==1 && ear.musicVolume==.7f
                && ear.musicCalls==titleCalls && c.preferences.music==.7f);
        c.toTitle();c.beginStart();c.update(.6f,.6f,L);Pause.back(c);
        check("canceling a faded start restores title volume",!c.starting() && ear.musicVolume==.7f);
        c.preferences.musicMuted=true;c.preferences.apply(c);c.beginStart();
        c.update(1.01f,1.01f,L);
        check("muted music remains muted after the silent handoff",ear.musicVolume==0 && ear.effectsVolume==.4f);
        c.toTitle();c.preferences.musicMuted=false;c.modes.selected=ModeSelector.ADVENTURE;
        c.preferences.apply(c);c.beginStart();c.update(.2f,.2f,L);
        check("ordinary adventure launch retains its music",ear.musicVolume==.7f);
    }

    private static void versusMusic(Layout L) {
        short[] pcm=VersusMusic.clip();int peak=0;double energy=0,tail=0;
        for(int i=0;i<pcm.length;i++) {
            peak=Math.max(peak,Math.abs(pcm[i]));energy+=(double)pcm[i]*pcm[i];
            if(i>pcm.length-Sfx.RATE/5)tail+=(double)pcm[i]*pcm[i];
        }
        check("versus fanfare is cached and fits the complete face-off",pcm==VersusMusic.clip()
                && Math.abs(pcm.length/(float)Sfx.RATE-TimeAttackVersus.DURATION)<.001f);
        check("versus fanfare has headroom and clean endpoints",peak<=19000 && peak>15000
                && pcm[0]==0 && pcm[pcm.length-1]==0 && Math.sqrt(energy/pcm.length)>4300 && Math.sqrt(energy/pcm.length)<4800);
        check("versus synth remains present under the announcer",Math.sqrt(energy/pcm.length)*VersusMusic.ANNOUNCER_GAIN>2700);
        boolean descending=true;float previous=VersusMusic.finalMidi(VersusMusic.GLIDE_START);
        for(float t=VersusMusic.GLIDE_START+.05f;t<VersusMusic.DURATION;t+=.05f) {
            float pitch=VersusMusic.finalMidi(t);descending &= pitch<previous;previous=pitch;
        }
        check("last synth note keeps descending audibly to the end",descending
                && previous<57 && Math.sqrt(tail/(Sfx.RATE/5))>250);
        check("fanfare lands on E to lead into the boss A minor opening",
                VersusMusic.finalMidi(VersusMusic.GLIDE_START)==71
                && VersusMusic.finalMidi(VersusMusic.DURATION)==52);
        check("selected 250 BPM cue preserves the beatbox spacing",
                VersusMusic.BPM==250f
                && Math.abs(VersusMusic.KICKS[8]/4.080f-VersusMusic.SNAPS[5]/3.215f)<.00001f
                && Math.abs(VersusMusic.DURATION-4.3f*206f/250f)<.00001f);
        boolean spaced=true;
        for(int phrase=0;phrase<3;phrase++) {
            float[] hits={VersusMusic.KICKS[phrase*2],VersusMusic.SNAPS[phrase*2],
                    VersusMusic.KICKS[phrase*2+1],VersusMusic.SNAPS[phrase*2+1],VersusMusic.KICKS[phrase*2+2]};
            for(int i=0;i<4;i++) {
                float gap=hits[i+1]-hits[i],length=VersusMusic.noteDuration(gap);
                spaced &= length>=.06f && gap-length>=.045f && length<=gap*.6f;
            }
        }
        check("short vocal notes leave audible gaps throughout the beatbox phrases",spaced);
        check("beatbox arrangement has only its nine thumps and six snaps",
                VersusMusic.KICKS.length==9 && VersusMusic.SNAPS.length==6);
        check("gliss covers the three final kick-only beats",
                VersusMusic.GLIDE_START==VersusMusic.KICKS[6]
                && VersusMusic.SNAPS[5]+.1f<VersusMusic.GLIDE_START
                && VersusMusic.KICKS[8]<VersusMusic.DURATION
                && VersusMusic.finalMidi(VersusMusic.SNAPS[5])==71);
        GameCore c=TestTimeAttack.start(Boss.SLIME);c.toTitle();Ear ear=new Ear();c.sound=ear;c.startGame();
        check("time attack starts with its own fanfare",ear.versusMusicCalls==1 && !ear.bossMusic);
        for(float t=0;t<TimeAttackVersus.DURATION-.1f;t+=DT)c.update(DT,L);
        check("boss music waits through versus",ear.bossMusicCalls==0);
        for(int i=0;i<20;i++)c.update(DT,L);
        check("normal boss music takes over exactly once",ear.bossMusicCalls==1 && ear.bossMusic);
        c.toTitle();c.startGame();int calls=ear.bossMusicCalls;c.boss.intro=0;c.update(DT,L);
        check("skipping intro cannot leave fanfare in the fight",ear.bossMusicCalls==calls+1);
        c.toTitle();check("leaving restores title music",ear.music==Music.SWING_STYLE);
    }

    static void audio(Layout L) {
        group("Combat sound ownership");
        short[] bloop = Sfx.bubble();
        check("charge bloop is bounded to two seconds", bloop.length == Sfx.RATE * 2);
        check("charge bloop has soft endpoints", bloop[0] == 0 && Math.abs(bloop[bloop.length-1]) < 30);
        for (int exit = 0; exit < 6; exit++) {
            GameCore c = TestBoss.enterBoss(L, Boss.SLIME, 912L);
            Ear ear = new Ear(); c.sound = ear;
            ear.bossCharge(1); ear.rocket(1);
            if (exit == 0) { c.lives = 1; c.takeHit(L.w*.5f, L); }
            else if (exit == 1) c.toTitle();
            else if (exit == 2) BossPlay.endBoss(c, L);
            else if (exit == 3) Pause.open(c);
            else if (exit == 4) c.openSettings();
            else c.startGame();
            check("combat sounds stop immediately on exit " + exit,
                    ear.bossCharge == 0 && ear.rocketThrust == 0);
        }
        group("Accessory foley and squishy cheers");
        java.util.HashSet<Integer> hashes=new java.util.HashSet<>();
        for(int slot=0;slot<Accessories.SLOTS;slot++)for(boolean off:new boolean[]{false,true}) {
            int id=Sfx.accessoryId(slot,off);short[] pcm=Sfx.build(id);
            check("accessory effect is not a cat voice",!Sfx.isCatMeow(id));
            check("each don/doff cue is distinct",hashes.add(java.util.Arrays.hashCode(pcm)));
            check("accessory cue has short soft edges",pcm[0]==0 && pcm[pcm.length-1]==0 && pcm.length<Sfx.RATE);
            long first=0,cheer=0;
            for(int i=0;i<pcm.length;i++) {
                if(i<Sfx.RATE*.32f)first+=Math.abs(pcm[i]);
                if(i>=Sfx.RATE*AccessorySound.CHEER_START)cheer+=Math.abs(pcm[i]);
            }
            check("foley and delayed cheer both audible",first>100000 && cheer>100000);
            check("cheer follows flash at dance onset",AccessorySound.CHEER_START==WardrobeScreen.FLASH);
        }

        versusTitleFade(L);
        versusMusic(L);
        group("Cat chromatic descent and whole-tone flurry");
        for(int note=1;note<RainbowCatTaunt.NOTES;note++)check("taunt falls one semitone "+note,
                Math.abs(RainbowCatTaunt.pitch(note)/RainbowCatTaunt.pitch(note-1)-(float)Math.pow(2,-1/12.0))<.00001f);
        int priorLength=0;
        for(int note=0;note<12;note++) {
            short[] meow=Sfx.build(Sfx.catFlurryId(note,12));
            check("flurry meow rises and fades cleanly "+note,meow[0]==0 && meow[meow.length-1]==0
                    && (note==0 || meow.length<priorLength));
            if(note>0)check("whole tone between flurry shots "+note,
                    Math.abs(Sfx.catFlurryPitch(note)/Sfx.catFlurryPitch(note-1)-(float)Math.pow(2,2/12.0))<.00001f);
            priorLength=meow.length;
        }
        for(int count:new int[]{4,6,8,12}) {
            float[] mix=new float[Sfx.RATE*4];
            for(int note=0;note<count;note++) {
                short[] pcm=Sfx.build(Sfx.catFlurryId(note,count));
                int start=(int)(Sfx.RATE*(note*RainbowCat.SWEEP_STEP+(count>6?(note/2)*RainbowCat.DOUBLE_PAIR_GAP:0)));
                for(int i=0;i<pcm.length;i++)mix[start+i]+=pcm[i]*Sfx.CAT_FLURRY_GAIN;
            }
            float peak=0;for(float sample:mix)peak=Math.max(peak,Math.abs(sample));
            check("overlapping flurry meows retain headroom "+count,peak<32767*.9f);
        }
        short[] taunt=Sfx.build(Sfx.bossTauntId(Boss.RAINBOW_CAT));
        check("taunt fits the loss animation with silent edges",taunt[0]==0 && taunt[taunt.length-1]==0
                && taunt.length<Sfx.RATE*RainbowCatTaunt.DURATION && taunt.length>Sfx.RATE*3.5f);
        group("Soft cat laser");
        short[] laser=Sfx.build(Sfx.CAT_LASER);int firstCross=0,lastCross=0;
        for(int i=1;i<laser.length;i++)if(laser[i]>=0 && laser[i-1]<0) {
            if(i<laser.length/3)firstCross++;if(i>=laser.length*2/3)lastCross++;
        }
        check("laser is a short descending tone",laser.length<Sfx.RATE*.16f && firstCross>lastCross*1.5f);
        check("laser starts and ends softly",laser[0]==0 && laser[laser.length-1]==0 && peakAt(laser)>Sfx.RATE*.004f);
        check("laser is independent of recorded meow bank",!Sfx.isCatMeow(Sfx.CAT_LASER) && Sfx.CAT_LASER_GAIN<=.6f);
        group("Recorded cat bank");
        java.util.HashSet<Integer> catHashes=new java.util.HashSet<>();
        for(int variant=0;variant<CatMeowRecording.COUNT;variant++) {
            int id=Sfx.catMeowId(variant);short[] pcm=Sfx.build(id);
            long energy=0;for(short v:pcm)energy+=(long)v*v;
            check("cat take has audio and correct duration "+variant,energy>1000000
                    && Math.abs(pcm.length/(float)Sfx.RATE-CatMeowRecording.duration(variant))<.001f);
            check("cat take fades to silence "+variant,pcm[0]==0 && pcm[pcm.length-1]==0);
            if(variant==CatMeowRecording.DEFEAT) {
                int peak=0;for(short v:pcm)peak=Math.max(peak,Math.abs((int)v));
                check("long low defeat meow uses common effect peak",Math.abs(peak-Sfx.PEAK*32767)<2);
            }
            catHashes.add(java.util.Arrays.hashCode(pcm));
        }
        check("all recorded meows are distinct",catHashes.size()==CatMeowRecording.COUNT);
        group("Soft character keys");
        java.util.HashSet<Integer> keyHashes=new java.util.HashSet<>();
        double minKeyRms=Double.MAX_VALUE,maxKeyRms=0;
        for(int key=0;key<Glyph.COUNT;key++) {
            short[] pcm=Sfx.build(Sfx.squishId(key));long energy=0;int maxJump=0;
            for(int i=0;i<pcm.length;i++) {
                energy+=(long)pcm[i]*pcm[i];
                if(i>0)maxJump=Math.max(maxJump,Math.abs(pcm[i]-pcm[i-1]));
            }
            double rms=Math.sqrt(energy/(double)pcm.length);
            minKeyRms=Math.min(minKeyRms,rms);maxKeyRms=Math.max(maxKeyRms,rms);
            keyHashes.add(java.util.Arrays.hashCode(pcm));
            check("key is brief and click-free "+key,pcm.length>=Sfx.RATE*.06f && pcm.length<=Sfx.RATE*.10f
                    && pcm[0]==0 && pcm[pcm.length-1]==0 && maxJump<4000);
        }
        check("all key characters have distinct sounds",keyHashes.size()==Glyph.COUNT);
        check("key energy is reasonably matched",maxKeyRms/minKeyRms<1.4 && minKeyRms>500);
        group("audio");
        int peak = (int) (Sfx.PEAK * 32767f);
        boolean allNormalised = true, allClean = true, allSane = true;
        for (int id = 0; id < Sfx.COUNT; id++) {
            short[] pcm = Sfx.build(id);
            int max = 0;
            for (int i = 0; i < pcm.length; i++) max = Math.max(max, Math.abs(pcm[i]));
            // Recorded Ninja swishes and Slime squishes retain their relative levels.
            if (!Sfx.isCatMeow(id) && !Sfx.isNinjaSwish(id) && !(id>=Sfx.SLIME_SQUISH_0 && id<Sfx.SLIME_SQUISH_0+6) && (Sfx.isKey(id)?max>peak*Sfx.KEY_GAIN+2:Math.abs(max-peak)>2)) allNormalised = false;
            if (max >= 32767) allClean = false;
            // Roulette ticks intentionally fit between fast icon changes.
            int minimum = id == Sfx.SHUFFLE_BLIP ? Sfx.RATE / 40 : Sfx.RATE / 20;
            // Survival's one-shot cue spans its full rainbow transition.
            float maximum = id==Sfx.bossTauntId(Boss.RAINBOW_CAT)?RainbowCatTaunt.DURATION:id==Sfx.catMeowId(CatMeowRecording.DEFEAT) ? 4f : Sfx.isCatMeow(id) ? 3f : id == Sfx.SURVIVAL_OVER ? SurvivalEnd.DURATION : id == Sfx.GATOR_SPLASH ? 2.3f : 2f;
            if (pcm.length < minimum || pcm.length > Sfx.RATE * maximum) allSane = false;
        }
        check("other effects retain their common peak", allNormalised);
        check("no effect clips", allClean);
        check("effect lengths are sane", allSane);

        short[] arm = Sfx.build(Sfx.OCTO_DAMAGE);
        int armHead = 0, armTail = 0;
        for (int i = 0; i < arm.length / 2; i++) armHead = Math.max(armHead, Math.abs(arm[i]));
        for (int i = arm.length * 3 / 4; i < arm.length; i++) armTail = Math.max(armTail, Math.abs(arm[i]));
        check("arm boing snap finishes before the next attack", arm.length < Sfx.RATE * .4f);
        check("arm snap leaves a tonal spring rather than a hiss", crossRate(arm) < 2000);
        check("arm spring decays cleanly", armTail < armHead / 4 && Math.abs(arm[arm.length-1]) < 10);
        check("arm damage is distinct from the attack recording", arm != Sfx.build(Sfx.OCTO_WAVE));

        for(int variant=0;variant<3;variant++) {
            short[] prompt=Sfx.build(Sfx.gatorPromptId(variant));
            check("Gator prompt keeps a single trimmed take "+variant,prompt.length>Sfx.RATE*.2f && prompt.length<Sfx.RATE*.27f);
            check("Gator prompt cut edges avoid clicks "+variant,prompt[0]==0 && prompt[prompt.length-1]==0);
            for(int other=0;other<variant;other++)check("Gator prompt takes are distinct "+variant+"/"+other,
                    !java.util.Arrays.equals(prompt,Sfx.build(Sfx.gatorPromptId(other))));
        }
        short[] splash=Sfx.build(Sfx.GATOR_SPLASH);
        check("splash retains its natural tail",splash.length>Sfx.RATE*2.1f && splash.length<Sfx.RATE*2.3f);
        check("splash edges avoid clicks",splash[0]==0 && splash[splash.length-1]==0);
        check("entry splash is lower and finishes within arrival",Sfx.GATOR_ENTRY_RATE<1
                && splash.length/(Sfx.RATE*Sfx.GATOR_ENTRY_RATE)<Boss.INTRO*3);
        for(int variant=0;variant<6;variant++) {
            short[] growl=Sfx.build(Sfx.gatorTauntId(variant));
            check("growl is individually trimmed "+variant,growl.length>Sfx.RATE*.2f && growl.length<Sfx.RATE*.7f);
            check("growl cut fades avoid clicks "+variant,growl[0]==0 && growl[growl.length-1]==0);
            if(variant>0)check("growl retains its own performance "+variant,
                    !java.util.Arrays.equals(growl,Sfx.build(Sfx.gatorTauntId(variant-1))));
        }
        short[] dragBoip=Sfx.build(Sfx.SLIME_DRAG_BOIP);
        check("drag boip sustains longer than the short boips",Math.abs(dragBoip.length/(float)Sfx.RATE-.92f)<.001f);
        check("drag boip has soft edges",dragBoip[0]==0 && dragBoip[dragBoip.length-1]==0);
        int dragAttack=0,dragTail=0;
        for(int i=0;i<dragBoip.length;i++) {
            int level=Math.abs((int)dragBoip[i]);
            if(i<Sfx.RATE*.03f)dragAttack=Math.max(dragAttack,level);
            if(i>Sfx.RATE*.50f && i<Sfx.RATE*.70f)dragTail=Math.max(dragTail,level);
        }
        check("drag boip starts on impact and has an audible decaying tail",dragAttack>1000 && dragTail>1000 && dragTail<dragAttack*.5f);
        short[] ready=Sfx.build(Sfx.SLIME_VULNERABLE);
        int firstBoip=0,secondBoip=0,gap=0;
        for(int i=0;i<ready.length;i++) {
            int level=Math.abs((int)ready[i]);
            if(i<Sfx.RATE*.11f)firstBoip=Math.max(firstBoip,level);
            else if(i<Sfx.RATE*.14f)gap=Math.max(gap,level);
            else secondBoip=Math.max(secondBoip,level);
        }
        check("Slime vulnerability has two distinct audible boips",firstBoip>1000 && secondBoip>1000 && gap==0);
        float[] slimeDurations={.247f,.240f,.320f,.414f,.174f,.120f};
        int[] slimePeaks=new int[6];
        for(int variant=0;variant<6;variant++) {
            short[] squish=Sfx.build(Sfx.slimeSquishId(variant));
            for(short sample:squish)slimePeaks[variant]=Math.max(slimePeaks[variant],Math.abs((int)sample));
            check("Slime recording retains its shortened cartoon duration "+variant,
                    Math.abs(squish.length/(float)Sfx.RATE-slimeDurations[variant])<.003f);
            check("Slime recording is audible with headroom "+variant,slimePeaks[variant]>1000 && slimePeaks[variant]<30000);
            int attackPeak=0;double attackEnergy=0;int attackSamples=Sfx.RATE*30/1000;
            for(int i=0;i<attackSamples;i++) {
                attackPeak=Math.max(attackPeak,Math.abs((int)squish[i]));
                attackEnergy+=(double)squish[i]*squish[i];
            }
            check("Slime squish is audible at impact, without recorded preparation "+variant,
                    attackPeak>slimePeaks[variant]*.25f && Math.sqrt(attackEnergy/attackSamples)>1000);
            check("Slime recording edges are click-free "+variant,squish[0]==0 && squish[squish.length-1]==0);
            if(variant>0)check("Slime takes remain distinct "+variant,
                    !java.util.Arrays.equals(squish,Sfx.build(Sfx.slimeSquishId(variant-1))));
        }
        check("strong Slime takes preserve their greater intensity",slimePeaks[4]>slimePeaks[0]*1.25f && slimePeaks[5]>slimePeaks[1]*1.3f);
        check("Slime variant lookup stays in range",Sfx.slimeSquishId(-1)==Sfx.SLIME_SQUISH_0 && Sfx.slimeSquishId(99)==Sfx.SLIME_SQUISH_0+5);
        short[] thud = Sfx.build(Sfx.GATOR_PARRY);
        check("recorded parry is a short impact without recording silence",
                thud.length>Sfx.RATE*.3f && thud.length<Sfx.RATE*.36f);
        check("recorded parry edges avoid clicks",thud[0]==0 && thud[thud.length-1]==0);
        check("Gator parry does not replace projectile interception",thud!=Sfx.build(Sfx.BOLT_POP));
        short[] wave = Sfx.build(Sfx.OCTO_WAVE);
        check("recorded wave keeps both sounds within two seconds",
                wave.length > Sfx.RATE * 1.9f && wave.length <= Sfx.RATE * 2);
        check("recorded wave fades at both cut edges", wave[0] == 0 && wave[wave.length-1] == 0);
        check("wave and later strike use different buffers", wave != Sfx.build(Sfx.OCTO_CUE));

        short[] divideHit = Sfx.build(Sfx.DIVIDE_DAMAGE);
        short[] divideSplit = Sfx.build(Sfx.DIVIDE_SPLIT);
        check("Dark Divide damage is shorter than an ordinary boss hit",
                divideHit.length < Sfx.build(Sfx.BOSS_DAMAGE).length);
        check("its split is the larger, lingering event",
                divideSplit.length > Sfx.build(Sfx.BOSS_SPLIT).length
                        && divideSplit.length > divideHit.length * 2);
        check("its damage bloop responds immediately",
                peakAt(divideHit) < Sfx.RATE / 100);

        check("damage is tonal rather than static", crossRate(divideHit) < 1000f);
        short[] deactivate = Sfx.build(Sfx.DIVIDE_DEACTIVATE);
        check("disabling a cube is a brief, distinct bubble", deactivate.length > divideHit.length
                && deactivate.length < Sfx.RATE / 2 && crossRate(deactivate) < 1000f);
        for (short[] cue : new short[][] {divideHit, deactivate}) {
            int head = 0, tail = 0;
            for (int i = 0; i < cue.length / 2; i++) head = Math.max(head, Math.abs(cue[i]));
            for (int i = cue.length * 3 / 4; i < cue.length; i++) tail = Math.max(tail, Math.abs(cue[i]));
            check("divide bubbles fade before the next action", tail < head / 4);
        }

        short[] nova = Sfx.build(Sfx.DIVIDE_SUPERNOVA);
        check("the supernova fills the explosion without spilling into the next stage",
                nova.length > Sfx.RATE && nova.length < Sfx.RATE * (Boss.LEAVE - DivideDeath.BURST_AT));
        check("the supernova stays tonal", crossRate(nova) > 600f && crossRate(nova) < 4500f);
        int novaHead = 0, novaTail = 0;
        for (int i = 0; i < nova.length / 2; i++) novaHead = Math.max(novaHead, Math.abs(nova[i]));
        for (int i = nova.length * 9 / 10; i < nova.length; i++) novaTail = Math.max(novaTail, Math.abs(nova[i]));
        check("the supernova bleeps and bloops finish with a soft tail", novaTail < novaHead / 10);

        short[] heavyBoing = Sfx.build(Sfx.DIVIDE_BOING_HEAVY);
        short[] mediumBoing = Sfx.build(Sfx.DIVIDE_BOING_MEDIUM);
        short[] lightBoing = Sfx.build(Sfx.DIVIDE_BOING_LIGHT);
        check("Dark Divide has three collision voices",
                heavyBoing != mediumBoing && mediumBoing != lightBoing);
        check("large pieces have a longer, heavier boing",
                heavyBoing.length > mediumBoing.length && mediumBoing.length > lightBoing.length);
        check("small pieces have the springiest, highest boing",
                crossings(lightBoing) > crossings(mediumBoing)
                        && crossings(mediumBoing) > crossings(heavyBoing));

        short[] loop = Music.loop(Music.SWING_STYLE);
        check("music loop is the expected length", loop.length == Music.loopFrames(Music.SWING_STYLE));
        check("music loop is several seconds", loop.length > Sfx.RATE * 5);
        int lmax = 0;
        for (int i = 0; i < loop.length; i++) lmax = Math.max(lmax, Math.abs(loop[i]));
        check("music sits below the effects", lmax < peak);
        check("music is audible", lmax > peak / 4);

        short[] bossLoop = Music.bossLoop(Music.SWING_STYLE);
        int bossMax = 0;
        for (int i = 0; i < bossLoop.length; i++)
            bossMax = Math.max(bossMax, Math.abs(bossLoop[i]));
        for(int style=0;style<Music.NAMES.length;style++) {
            if(!Music.isSynth(style)) continue;
            short[] normal=Music.loop(style,false), battle=Music.bossLoop(style);
            double normalEnergy=0,bossEnergy=0;
            for(short sample:normal) normalEnergy+=(double)sample*sample;
            int maxBoss=0;
            for(short sample:battle) {bossEnergy+=(double)sample*sample;maxBoss=Math.max(maxBoss,Math.abs(sample));}
            double ratio=Math.sqrt(bossEnergy/battle.length/(normalEnergy/normal.length))*Music.BOSS_GAIN;
            check("boss music sits slightly above stage music " + style,ratio>1.13 && ratio<1.17);
            check("boss mix retains effect headroom " + style,maxBoss*Music.BOSS_GAIN+peak*0.72f<32767);
        }
        check("boss progression spans thirty-two bars", Music.bossBars() == 32);
        check("boss melody is quantized to eighth notes", Music.bossMelodyOnEighths());
        check("boss loop is at least eight old four-bar loops",
                bossLoop.length > Sfx.RATE * 37);
        check("and keeps the same audible instrument bed", bossMax > peak / 4);
        check("boss music leaves mix headroom for a peak effect",
                bossMax * Music.BOSS_GAIN + peak * 0.72f < 32767f);
        check("the boss loop joins without a click",
                Math.abs(bossLoop[0] - bossLoop[bossLoop.length - 1]) < peak / 5);

        // Effects must fire on the right events.
        Ear ear = new Ear();
        GameCore c = new GameCore(new Mem(), 71L);
        c.sound = ear;
        c.startGame();
        c.enemies.clear();
        c.target = null;
        GameCore.Enemy e = add(c, L, new int[] {3, 1}, new int[] {2, 1}, L.playTop + 80);

        c.tapKey(3, L);
        check("a correct press squishes", ear.squishes == 1);
        check("the squish knows the letter", ear.lastGlyph == 3);
        check("the squish knows the stack depth", ear.lastDepth == 2);
        c.tapKey(0, L);
        check("a wrong press thunks", ear.wrongs == 1);
        check("a wrong press does not squish", ear.squishes == 1);

        c.tapKey(3, L);
        c.tapKey(3, L);
        c.tapKey(1, L);
        check("no clear sound before the shot lands", ear.clears == 0);
        advance(c, L, 0.3f);
        check("clearing a word plays the clear sound", ear.clears == 1);

        c.enemies.clear();
        add(c, L, new int[] {0}, L.dangerY - L.enemyR + 1);
        advance(c, L, GameCore.ATTACK_TIME + 2 * DT);
        check("taking damage plays the drip", ear.damages == 1);

        Ear ear2 = new Ear();
        GameCore g = new GameCore(new Mem(), 72L);
        g.sound = ear2;
        g.startGame();
        g.spawnedThisStage = g.stageQuota();
        g.enemies.clear();
        g.shots.clear();
        g.update(DT, L);
        advancePastBonus(g, L);
        check("a flawless wave plays the achievement", ear2.achievements == 1);

        Ear ear3 = new Ear();
        GameCore m = new GameCore(new Mem(), 73L);
        m.sound = ear3;
        m.startGame();
        m.enemies.clear();
        m.tapKey(0, L);                      // a miss forfeits the reward
        m.spawnedThisStage = m.stageQuota();
        m.enemies.clear();
        m.shots.clear();
        m.update(DT, L);
        check("a flawed wave plays no achievement", ear3.achievements == 0);

        check("a null sound seam is safe", silentRunSurvives(L));
    }

    /**
     * The haul's flight home: one chime per dumpling, as it is taken into the case.
     *
     * The flight is drawn from {@link RoundEnd#arrival}, and the sounds are fired off the same
     * function, so this suite is really asserting that the two halves cannot drift: every landing
     * announced exactly once, in order, and all of them inside the flight.
     */
    static void haulLanding(Layout L) {
        group("shelving the haul");

        // Arrivals have to be spread out, or the chimes stack into one chord. They used to.
        for (int count = 1; count <= 8; count++) {
            boolean rising = true, inside = true;
            for (int n = 0; n < count; n++) {
                float a = RoundEnd.arrival(n, count);
                if (n > 0 && a <= RoundEnd.arrival(n - 1, count)) rising = false;
                if (a <= 0f || a > 1.0001f) inside = false;
                if (RoundEnd.trip(a, n, count) < 0.999f) inside = false;
            }
            check("a haul of " + count + " lands one at a time", rising);
            check("a haul of " + count + " lands inside the flight", inside);
        }
        check("the last one lands as the flight ends",
                Math.abs(RoundEnd.arrival(4, 5) - 1f) < 1e-4f);
        System.out.printf("    a haul of 5 lands at %.0f, %.0f, %.0f, %.0f, %.0fms%n",
                RoundEnd.arrival(0, 5) * GameCore.HOME_TIME * 1000f,
                RoundEnd.arrival(1, 5) * GameCore.HOME_TIME * 1000f,
                RoundEnd.arrival(2, 5) * GameCore.HOME_TIME * 1000f,
                RoundEnd.arrival(3, 5) * GameCore.HOME_TIME * 1000f,
                RoundEnd.arrival(4, 5) * GameCore.HOME_TIME * 1000f);

        // A run that ended with three freed dumplings, sent to the title screen.
        Mem store = new Mem();
        GameCore c = new GameCore(store, 811L);
        Ear ear = new Ear();
        c.sound = ear;
        c.startGame();
        c.state = GameCore.OVER;
        c.roundPrizes = Collect.add(Collect.add(Collect.add(0L, 2), 9), 21);
        c.toTitle();
        check("the flight is on", c.homing() && RoundEnd.hauled(c) == 3);
        check("and nothing has been shelved yet", ear.collects == 0 && c.homeLanded == 0);

        // Nothing may land early, and the first one must land before the flight is over.
        advance(c, L, GameCore.HOME_TIME * RoundEnd.lead(0, 3) + DT);
        check("no chime while they are still in the air", ear.collects == 0);
        advance(c, L, GameCore.HOME_TIME);
        check("every one of them is announced", ear.collects == 3);
        check("once each, in the order they fly",
                ear.shelved.equals(java.util.Arrays.asList(0, 1, 2)));
        check("and the flight is over", !c.homing());
        advance(c, L, 2f);
        check("nothing chimes again afterwards", ear.collects == 3);

        // An empty-handed run has nothing to shelve and no flight to do it in.
        Ear quiet = new Ear();
        GameCore d = new GameCore(store, 813L);
        d.sound = quiet;
        d.startGame();
        d.state = GameCore.OVER;
        d.toTitle();
        advance(d, L, GameCore.HOME_TIME + 0.5f);
        check("an empty-handed run shelves nothing", quiet.collects == 0 && !d.homing());

        // Short and decaying, like the crack: several land a tenth of a second apart
        // and Audio gives every effect one track, so a tail would smear into the next landing.
        short[] chime = Sfx.build(Sfx.COLLECT);
        float len = (float) chime.length / Sfx.RATE;
        int head = 0, tail = 0;
        for (int i = 0; i < chime.length / 4; i++) head = Math.max(head, Math.abs(chime[i]));
        for (int i = chime.length * 3 / 4; i < chime.length; i++) {
            tail = Math.max(tail, Math.abs(chime[i]));
        }
        System.out.printf("    collect is %.0fms, crossings %.0f/s, tail %d%% of head%n",
                len * 1000f, crossRate(chime), tail * 100 / Math.max(1, head));
        check("the chime is short enough to repeat", len < 0.20f);
        check("and shorter than the gap between two landings",
                len < GameCore.HOME_TIME * (RoundEnd.arrival(1, 5) - RoundEnd.arrival(0, 5)) * 2f);
        check("the chime dies away", tail < head / 4);
        // Tone, not noise: it must ring like glass rather than tick like a click.
        check("it has a tone in it", crossRate(chime) > 1200f && crossRate(chime) < 6000f);
    }

    /**
     * The star pickup: the most repeated effect in the game, and one note of a ladder.
     *
     * Held to the same three properties as the shelving chime — short, decaying, and
     * tonal — plus the one that is specific to it: twenty of these go off inside a five-second
     * course, the last of them a fifth of a second apart, so it has to be shorter than that gap.
     */
    static void starPickup(Layout L) {
        group("star pickup sound");

        short[] ting = Sfx.build(Sfx.STAR);
        float len = (float) ting.length / Sfx.RATE;
        int head = 0, tail = 0;
        for (int i = 0; i < ting.length / 4; i++) head = Math.max(head, Math.abs(ting[i]));
        for (int i = ting.length * 3 / 4; i < ting.length; i++) {
            tail = Math.max(tail, Math.abs(ting[i]));
        }
        System.out.printf("    star is %.0fms, crossings %.0f/s, tail %d%% of head%n",
                len * 1000f, crossRate(ting), tail * 100 / Math.max(1, head));
        check("the ting is short enough to repeat", len < 0.13f);
        check("and shorter than the shelving chime", ting.length < Sfx.build(Sfx.COLLECT).length);
        // The gap between the last two stars of a course, which is the tightest it ever has to fit.
        float gap = StarPath.encounterTime(StarPath.MAX_COUNT - 1, StarPath.MAX_COUNT)
                - StarPath.encounterTime(StarPath.MAX_COUNT - 2, StarPath.MAX_COUNT);
        System.out.printf("    the last two stars are %.0fms apart%n", gap * 1000f);
        check("and shorter than the gap between the last two stars", len < gap);
        check("the ting dies away", tail < head / 4);
        check("it is a note, not a click", crossRate(ting) > 1800f && crossRate(ting) < 7000f);

        // One note per star, climbing, and the twentieth deliberately silent: the tableau's fanfare
        // is what that one sounds like, and a note under it would be lost anyway.
        GameCore c = new GameCore(new Mem(), 331L);
        Ear ear = new Ear();
        c.sound = ear;
        c.startGame();
        c.state = GameCore.BONUS;
        c.starBonus = true;
        c.stars.make(new java.util.Random(331L));
        c.stars.begin(-1, L);
        int last = StarPath.COUNT - 1;
        c.stars.collected = (1 << last) - 1;
        c.stars.timer = StarPath.FLY + StarPath.EXIT + StarPath.REPORT - 0.5f;
        check("nineteen already taken makes no sound", ear.stars == 0);
        for (int i = 0; i < 60 * 6 && !c.stars.won; i++) {
            c.stars.x = c.stars.starX(last, L);
            c.update(DT, L);
        }
        check("the course completed", c.stars.won);
        check("the last star rings the fanfare instead of a note",
                ear.stars == 0 && ear.achievements == 1);

        // And a course flown from the start announces every star it takes, with the count.
        GameCore d = new GameCore(new Mem(), 332L);
        Ear ear2 = new Ear();
        d.sound = ear2;
        d.startGame();
        d.state = GameCore.BONUS;
        d.starBonus = true;
        d.stars.make(new java.util.Random(332L));
        d.stars.begin(-1, L);
        for (int i = 0; i < 60 * 12 && d.state == GameCore.BONUS; i++) d.update(DT, L);
        System.out.printf("    a drifting course took %d and announced %d%n",
                d.stars.count(), ear2.stars);
        check("every star taken is announced once", ear2.stars == d.stars.count());
        check("and the note climbs with the count", ear2.lastStar == d.stars.count());
    }

    /**
     * The four effects added for the moments that used to pass in silence: a course leaving, a
     * count being read out at the end of one nobody won, the new collectible joining the parade,
     * and the end of a run.
     */
    static void interludeSounds(Layout L) {
        group("interlude and cut-scene sounds");

        short[] blast = Sfx.build(Sfx.BLAST_OFF);
        check("blast-off ends before the climb-out", blast.length < Sfx.RATE * StarPath.EXIT);
        int blastHead = 0, blastTail = 0;
        for (int i = 0; i < blast.length / 2; i++) blastHead = Math.max(blastHead, Math.abs(blast[i]));
        for (int i = blast.length * 3 / 4; i < blast.length; i++) blastTail = Math.max(blastTail, Math.abs(blast[i]));
        check("blast-off exhaust fades away", blastTail < blastHead / 4);
        short[] go = Sfx.build(Sfx.COURSE);
        int firstQuarter = 0, back = 0;
        for (int i = 0; i < go.length / 4; i++) firstQuarter = Math.max(firstQuarter,
                Math.abs(go[i]));
        for (int i = go.length / 2; i < go.length; i++) back = Math.max(back, Math.abs(go[i]));
        System.out.printf("    the course whoosh is %.0fms, opening quarter %d%% of the back half%n",
                1000f * go.length / Sfx.RATE, firstQuarter * 100 / Math.max(1, back));
        // The one effect here that grows. Everything else in this file decays, and a whoosh that
        // decays reads as something stopping rather than as something leaving.
        check("the course whoosh swells rather than decaying", firstQuarter < back / 2);
        // And it is over before the first checkpoints arrive, or it plays under their notes.
        check("and is done before the course is up to pace",
                (float) go.length / Sfx.RATE <= StarPath.EASE_IN * 0.75f);

        short[] tally = Sfx.build(Sfx.TALLY);
        short[] fanfare = Sfx.build(Sfx.ACHIEVEMENT);
        System.out.printf("    the tally is %.0fms against the fanfare's %.0fms, crossings %.0f/s%n",
                1000f * tally.length / Sfx.RATE, 1000f * fanfare.length / Sfx.RATE,
                crossRate(tally));
        // Plainly the smaller of the two: this is a number arriving, not a prize.
        check("the tally is smaller than the fanfare it is not", tally.length < fanfare.length / 2);
        check("and it is a note, not a click",
                crossRate(tally) > 900f && crossRate(tally) < 4000f);
        // It has to fit inside the report it announces, both games' worth.
        check("and fits inside the report window",
                (float) tally.length / Sfx.RATE < Math.min(StarPath.REPORT, GameCore.BONUS_STATUS));

        short[] join = Sfx.build(Sfx.JOIN);
        // Long enough to be a chord and short enough to be inside the beat it marks: the join runs
        // from Parade.IN_END to JOIN_END of a PARADE_TIME parade.
        float joinBeat = GameCore.PARADE_TIME * (Parade.JOIN_END - Parade.IN_END);
        System.out.printf("    the join chord is %.0fms inside a %.0fms beat%n",
                1000f * join.length / Sfx.RATE, joinBeat * 1000f);
        check("the join chord fits the beat it lands on",
                (float) join.length / Sfx.RATE < joinBeat);

        short[] over = Sfx.build(Sfx.OVER);
        // Descending, which nothing else here is: the first note's pitch has to be above the last.
        float head = crossRate(java.util.Arrays.copyOfRange(over, 0, over.length / 4));
        float tail = crossRate(java.util.Arrays.copyOfRange(over,
                over.length / 2, over.length * 3 / 4));
        System.out.printf("    the game-over sting is %.0fms, %.0f/s falling to %.0f/s%n",
                1000f * over.length / Sfx.RATE, head, tail);
        check("the game-over sting falls", tail < head * 0.85f);
        boolean descending = true;
        int chromaticSteps = 0;
        for (int i = 1; i < Sfx.OVER_NOTES.length; i++) {
            float ratio = Sfx.OVER_NOTES[i - 1] / Sfx.OVER_NOTES[i];
            if (ratio <= 1f) descending = false;
            if (ratio < 1.07f) chromaticSteps++;
        }
        check("its melody descends on every note", descending);
        check("most of that melody falls by chromatic-sized steps", chromaticSteps >= 6);
        check("and it is the longest thing here, but not longer than the swirl and the summary",
                over.length > join.length
                        && (float) over.length / Sfx.RATE < GameCore.DEATH_TIME + 1f);

        // Every one of them fires exactly once, where it should. A star course flown by nobody:
        // it launches, it reports, and it never rings the fanfare.
        GameCore c = new GameCore(new Mem(), 515L);
        Ear ear = new Ear();
        c.sound = ear;
        c.startGame();
        c.state = GameCore.BONUS;
        c.starBonus = true;
        c.stars.make(new java.util.Random(515L));
        c.stars.begin(-1, L);
        c.bonusTimer = c.stars.timer;
        int launchesInLesson = 0;
        boolean silentFinish = true;
        for (int i = 0; i < 60 * 12 && c.state == GameCore.BONUS; i++) {
            if (c.stars.ready()) launchesInLesson = ear.courseStarts;
            c.update(DT, L);
            if (c.stars.exiting() || c.stars.reporting())
                silentFinish &= ear.rocketThrust == 0f && ear.courseFinishes == 1;
        }
        check("climb-out stops the loop and blasts off exactly once", silentFinish && ear.courseFinishes == 1);
        System.out.printf("    a lost course: %d launches, %d tallies at %d stars, %d fanfares%n",
                ear.courseStarts, ear.tallies, ear.lastTally, ear.achievements);
        check("a course announces its launch once", ear.courseStarts == 1);
        check("and not before the lesson is over", launchesInLesson == 0);
        check("a lost course reads its count out once", ear.tallies == 1);
        check("with the count it actually took", ear.lastTally == c.stars.count());
        check("and it does not ring the prize fanfare", ear.achievements == 0);
        check("the light rocket runs through the flight",
                ear.rocketCalls > 0 && ear.firstRocket > 0f);
        check("rocket thrust rises with course progress", ear.maxRocket > ear.firstRocket * 2f);
        check("the rocket stops outside the flight", ear.rocketStops > 0 && ear.rocketThrust == 0f);

        // And a won one: the fanfare, no tally, and one join chord in the parade after it.
        GameCore w = new GameCore(new Mem(), 517L);
        Ear won = new Ear();
        w.sound = won;
        w.startGame();
        w.state = GameCore.BONUS;
        w.starBonus = true;
        w.starNext = true;
        w.stars.begin(-1, L);
        w.stars.collected = (1 << (StarPath.COUNT - 1)) - 1;
        w.stars.timer = StarPath.FLY + StarPath.EXIT + StarPath.REPORT - 0.5f;
        int last = StarPath.COUNT - 1;
        boolean silentWin = true;
        for (int i = 0; i < 60 * 25 && w.state == GameCore.BONUS; i++) {
            if (!w.stars.won) w.stars.x = w.stars.starX(last, L);
            w.update(DT, L);
            if (w.stars.winning()) silentWin &= won.rocketThrust == 0f && won.courseFinishes == 1;
        }
        check("victory stops the loop and blasts off exactly once", silentWin && won.courseFinishes == 1);
        System.out.printf("    a won course: %d fanfares, %d tallies, %d join chords%n",
                won.achievements, won.tallies, won.joins);
        check("a won course rings the fanfare and no tally",
                won.achievements >= 1 && won.tallies == 0);
        check("and the parade's new arrival is announced once", won.joins == 1);

        // The run's full stop, at the end of the swirl rather than on the fatal breach.
        GameCore d = new GameCore(new Mem(), 519L);
        Ear died = new Ear();
        d.sound = died;
        d.startGame();
        d.lives = 1;
        d.state = GameCore.PLAY;
        int guard = 0;
        for (; guard < 60 * 200 && d.state != GameCore.OVER; guard++) d.update(DT, L);
        boolean quietAtDeath = died.gameOvers == 0;
        for (int i = 0; i < 60 * 4; i++) d.update(DT, L);
        System.out.printf("    the run ended: %d stings, held for %.1fs first%n",
                died.gameOvers, GameCore.DEATH_TIME);
        check("a run gets one full stop", died.gameOvers == 1);
        check("and it waits for the swirl rather than landing on the drip", quietAtDeath);
    }

    private static int peakAt(short[] pcm) {
        int at = 0, peak = 0;
        for (int i = 0; i < pcm.length; i++) {
            int v = Math.abs(pcm[i]);
            if (v > peak) { peak = v; at = i; }
        }
        return at;
    }

    /** Positive-going zero crossings in the shared opening window: a robust pitch ordering test. */
    private static int crossings(short[] pcm) {
        int n = Math.min(pcm.length, Sfx.RATE / 8), count = 0;
        for (int i = 1; i < n; i++) if (pcm[i - 1] <= 0 && pcm[i] > 0) count++;
        return count;
    }

    static boolean silentRunSurvives(Layout L) {
        GameCore c = new GameCore(new Mem(), 74L);
        c.sound = null;
        c.startGame();
        for (int i = 0; i < 600; i++) {
            c.update(DT, L);
            c.tapKey(i % Glyph.COUNT, L);
        }
        return true;
    }

}
