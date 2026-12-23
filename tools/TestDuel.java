package com.dddumpling.game;

import java.util.Arrays;
import static com.dddumpling.game.DuelHand.*;

final class TestDuel extends Check {
    private static GameCore setup() {
        GameCore c=TestModeSelector.title();
        c.modes.restore(ModeSelector.HEAD_TO_HEAD);c.modes.start(c);
        return c;
    }
    private static GameCore play(Layout L) {
        GameCore c=setup();
        c.duel.start(c,L);
        advance(c,L,TimeAttackVersus.DURATION+.1f);
        return c;
    }
    // Use physical phone coordinates, including the opposite seat's reversed x axis.
    private static void touch(GameCore c,Layout L,int side,int action,int id,float x,float y) {
        c.duel.touch(c,L,action,id,side==0?x:L.w-x,L.h*.5f+(side==0?y:-y));
    }
    private static void tap(GameCore c,Layout L,int side,float x,float y) {
        touch(c,L,side,0,11,x,y);touch(c,L,side,1,11,x,y);
    }
    private static void button(GameCore c,Layout L,int side,float x,float y) {
        c.duel.board.size(L,c.duel.lastPull);
        tap(c,L,side,L.w*x,c.duel.board.h*y);
    }
    private static int index(DuelHand p) {
        for(int i=0;i<p.count;i++)if(p.glyph(i)==p.wanted())return i;
        throw new AssertionError("deal requested a missing key");
    }
    private static void match(GameCore c,Layout L,int side) {
        DuelHand p=c.duel.hand[side];DuelBoard b=c.duel.board;
        for(int i=0;i<p.goal;i++) {
            int k=index(p);
            tap(c,L,side,b.keyX(p.count,k),b.keyY(p.count,k));
        }
    }
    private static void menus(Layout L) {
        for(int saved:new int[]{0,Starter.INTRO_PENDING}) {
            Mem mem=new Mem();mem.tutorials=0;mem.powerTutorials=saved;
            GameCore c=new GameCore(mem,4812);
            check("first lesson starts on the invitation "+saved,TitleStart.visible(c));
            TestModeSelector.tap(c,L,-1);
            advance(c,L,.4f);
            check("Head to Head is one mode left even before solo play",!TitleStart.visible(c)
                    && c.modes.headToHead() && !c.starting() && c.duel==null);
            TestModeSelector.tap(c,L,0);
            check("title opens head to head before choosing a friend",c.duel!=null && c.state==GameCore.DUEL);
            if(c.duel==null)continue;
            button(c,L,1,.18f,.85f);
            check("leaving setup returns to the duel selection",c.modes.headToHead() && c.duel==null);
            TestModeSelector.tap(c,L,1);
            check("leave restores first lesson",c.state==GameCore.TITLE && c.duel==null
                    && mem.powerTutorials==saved && mem.tutorials==0 && TitleStart.visible(c));
        }
        Mem mem=new Mem();GameCore c=new GameCore(mem,847,true),control=new GameCore(new Mem(),847,true);
        c.modes.restore(ModeSelector.TIME_ATTACK);
        TestModeSelector.tap(c,L,1);
        byte[] initial=mem.loadProgress();Ear ear=new Ear();c.sound=ear;
        c.screenKey(1);Duel d=c.duel;
        check("a title key starts Head to Head after Time Attack",d!=null && d.phase==Duel.SETUP && !c.starting());
        if(d==null)return;
        int original=d.hand[0].who,far=d.hand[1].who;
        d.board.size(L,false);float cy=d.board.h*.5f;
        touch(c,L,0,0,2,L.w*.2f,cy);touch(c,L,1,5,5,L.w*.2f,cy);
        touch(c,L,0,6,2,L.w*.2f,cy);touch(c,L,1,1,5,L.w*.2f,cy);
        check("each seat can pick a friend at the same time",d.hand[0].who!=original && d.hand[1].who!=far);
        button(c,L,1,.07f,.5f);
        check("browsing backwards returns to the original friend",d.hand[1].who==far);
        button(c,L,0,.65f,.85f);button(c,L,1,.90f,.11f);
        check("one game has no rule picker and both seats must opt in",d.hand[0].ready && d.phase==Duel.SETUP);
        button(c,L,1,.67f,.55f);
        check("changing difficulty revokes old ready",!d.hand[0].ready && d.hand[1].level==LITTLE);
        float x=L.w*.67f,y=d.board.h*.55f;
        touch(c,L,0,0,7,x,y);touch(c,L,1,5,8,x,y);
        touch(c,L,0,6,7,x,y);touch(c,L,1,1,8,x,y);
        button(c,L,0,.65f,.85f);button(c,L,1,.65f,.85f);
        DuelHand a=d.hand[0],b=d.hand[1];
        check("both can adjust their own keys at once",a.count==2 && b.count==6
                && a.limit>b.limit && a.goal<b.goal && a.shotTime()>b.shotTime());
        check("both ready start VS, input stays locked",d.phase==Duel.VERSUS && ear.versusMusicCalls==1 && !c.tapKey(a.wanted(),L));
        advance(c,L,Duel.SNAP-.1f);
        check("the flex precedes the rope impact",ear.linkedThuds==0 && d.phase==Duel.VERSUS);
        advance(c,L,.2f);
        check("both grips land on the same beat",ear.linkedThuds==1 && ear.courseStarts==0);
        advance(c,L,TimeAttackVersus.DURATION-Duel.SNAP+.05f);
        check("both seats share one voice and one music handoff",d.phase==Duel.PLAY && ear.swishes==2
                && ear.linkedThuds==1 && ear.explanations==1 && ear.courseStarts==1 && ear.bossMusic);
        match(c,L,0);match(c,L,1);
        check("rotated inputs pull without auto-firing",a.score==30 && b.score==30 && a.incoming==0 && b.incoming==0);
        button(c,L,1,.93f,.12f);float left=d.remaining;
        advance(c,L,1);
        check("either pause freezes both hands",c.paused && d.remaining==left && !c.tapKey(0,L));
        button(c,L,0,.5f,.6f);advance(c,L,.5f);
        check("play resumes with same deal",!c.paused && d.remaining<left && a.kind==b.kind && a.kind!=MATCH);
        Pause.back(c);button(c,L,1,.5f,.805f);
        check("end match goes to setup without awarding a win",!c.paused && d.phase==Duel.SETUP && a.wins+b.wins==0);
        button(c,L,0,.67f,.38f);button(c,L,0,.65f,.85f);
        check("CPU is ready automatically and has its own standard deck",d.cpu==1 && b.count==4 && d.phase==Duel.VERSUS);
        advance(c,L,TimeAttackVersus.DURATION+.1f);match(c,L,1);
        check("a hand on the CPU end cannot operate it",b.step==0 && b.clears==0);
        advance(c,L,7);
        check("CPU plays under time pressure",b.clears>0);
        d.leave(c);
        check("saved progress and solo RNG untouched",c.state==GameCore.TITLE && !ear.bossMusic
                && c.modes.headToHead() && Arrays.equals(mem.loadProgress(),initial)
                && c.rnd.nextLong()==control.rnd.nextLong() && mem.saves==0);
    }

    private static void actions(Layout L) {
        GameCore c=play(L);Duel d=c.duel;DuelBoard b=d.board;
        DuelHand a=d.hand[0],r=d.hand[1];
        check("both see an identical opening deal",Arrays.equals(a.word,r.word));
        c.tapKey(a.wanted(),L);
        int wrong=a.glyph((index(a)+1)%a.count);
        check("a mismatch restarts the full word",a.step==1 && !c.tapKey(wrong,L) && a.wrong>0
                && a.step==0 && a.wanted()==a.word[0] && a.score==0);
        advance(c,L,.25f);
        match(c,L,0);match(c,L,1);
        check("quick sequences score once",a.score==30 && r.score==30 && !c.tapKey(a.wanted(),L));
        advance(c,L,.4f);
        check("opening special is approachable and mirrored",a.kind>0 && a.kind<=DRAG && a.kind==r.kind);
        a.deal(b,TAP);r.deal(b,CUT);
        touch(c,L,1,0,7,b.edge(-1),b.cy);
        for(int i=0;i<a.goal;i++)tap(c,L,0,b.cx,b.cy);
        touch(c,L,1,1,7,b.edge(1),b.cy);
        check("rapid squishes do not steal a concurrent far swipe",a.score==70 && r.score==70 && r.cutMask==7);
        a.deal(b,DRAG);r.deal(b,DRAG);
        touch(c,L,0,0,21,b.cx,b.cy);touch(c,L,1,5,22,b.cx,b.cy);
        touch(c,L,0,2,21,b.cx,-b.cy);
        check("crossing center never transfers a pointer",a.drag==21 && r.drag==22 && r.x==b.cx);
        d.touch(c,L,3,0,0,0);
        check("cancel releases both slime grips",a.drag<0 && r.drag<0 && !a.slime.pulled() && !r.slime.pulled());
        touch(c,L,0,0,23,b.cx,b.cy);touch(c,L,0,1,23,b.edge(1),b.cy);
        check("stretching slime scores",a.clears==3);
        a.deal(b,SHAKE);
        touch(c,L,0,0,3,b.cx,b.cy);
        for(int i=0;i<3;i++)touch(c,L,0,2,3,b.edge(a.direction),b.cy);
        check("the fourth clear doubles the speed bonus",a.clears==4 && a.multiplier()==2 && a.score==160);
        a.deal(b,SPLIT);r.deal(b,SPLIT);
        for(int side=0;side<2;side++) {
            touch(c,L,side,5,4*side+1,b.cx-b.span*.08f,b.cy);
            touch(c,L,side,5,4*side+2,b.cx+b.span*.08f,b.cy);
        }
        for(int side=0;side<2;side++)touch(c,L,side,2,4*side+1,b.edge(-1),b.cy);
        check("two simultaneous spreads resolve once each",a.clears==5 && r.clears==3 && a.drag<0 && r.second<0);
        a.deal(b,TRACE);
        check("the only duel trace starts on the right of a circle",Math.abs(a.trace.length-Softbody.TAU)<.02f
                && Math.abs(a.trace.coordinate(0,0)-1)<.001f && Math.abs(a.trace.coordinate(0,1))<.001f);
        for(int i=0;i<=60;i++) {
            float at=a.trace.length*i/60;
            touch(c,L,0,i==0?0:2,18,b.cx+a.trace.coordinate(at,0)*b.traceR(),b.cy+a.trace.coordinate(at,1)*b.traceR());
        }
        check("ordered trace completes",a.clears==6 && !a.trace.active);
        a.deal(b,PAIR);
        c.tapKey(a.word[1],L);advance(c,L,LinkedPairs.WINDOW+.06f);
        check("late linked key resets combo",a.first<0 && a.combo==0 && a.step==0);
        advance(c,L,.2f);c.tapKey(a.word[1],L);c.tapKey(a.word[0],L);
        check("linked keys can be tapped in either order",a.clears==7);
        a.deal(b,STEAM);
        for(int i=0;i<3;i++)c.tapKey(a.wanted(),L);
        c.tapKey(a.word[0],L);
        check("a late mistake restarts all four steamer keys",a.step==0 && a.wrong>0);
        advance(c,L,.20f);match(c,L,0);
        check("alternating keys free the lid and await a swipe",a.step==a.goal && a.clears==7);
        touch(c,L,0,0,8,b.cx,b.cy);touch(c,L,0,1,8,b.cx,b.cy-b.h*.19f);
        check("swipe opens the steamer",a.clears==8);
        a.deal(b,CATCH);touch(c,L,0,0,4,b.cx,b.railY());touch(c,L,0,1,4,b.basketX(a.direction),b.railY());
        check("dragging a basket to the falling bao scores",a.clears==9);
        a.level=LITTLE;a.reset(45,b,false);
        a.deal(b,PAIR);c.tapKey(a.word[0],L);advance(c,L,1);c.tapKey(a.word[1],L);
        check("little hands can tap a pair sequentially",a.clears==1);
        Ear ear=new Ear();c.sound=ear;
        a.deal(b,PAIR);a.key(c,a.word[0]);
        a.chord=.001f;a.time=a.limit-.001f;c.update(DT,L);
        check("a pair timing out at the bell sounds one miss",a.missed && ear.wrongs==1);
    }

    private static void swipe(GameCore c,Layout L,int side,float x) {
        DuelBoard b=c.duel.board;
        touch(c,L,side,0,41,x,b.h*.61f);touch(c,L,side,1,41,x,b.h*.32f);
    }
    private static void speed(Layout L) {
        GameCore c=play(L);Duel d=c.duel;DuelHand quick=d.hand[0],slow=d.hand[1];
        slow.time=.94f*slow.limit;
        match(c,L,0);match(c,L,1);c.update(DT,L);
        check("faster clears earn stronger pulls",quick.score==30 && slow.score==20
                && quick.fx.force>slow.fx.force && d.tug>0);
        check("losing ground cuts more time off the Splat cooldown",slow.cooldown<quick.cooldown);
        c.cloudUi.reduceMotion=true;c.update(DT,L);
        check("reduce motion places the bao without recoil",d.tug==10 && d.tugVelocity==0);
        slow.score=quick.score;c.update(DT,L);
        check("a tie returns the bao to center",d.tug==0 && d.tugVelocity==0);
        quick.deal(d.board,MATCH);quick.combo=6;match(c,L,0);
        check("the seventh clear triples only the speed bonus",quick.earned==50);
    }

    private static void splat(GameCore c,Layout L,int side) {
        DuelBoard b=c.duel.board;
        tap(c,L,side,b.splatX(),b.splatY());
    }
    private static void splats(Layout L) {
        for(int level:new int[]{STANDARD,LITTLE,SPICY}) {
            GameCore game=play(L);
            DuelHand hand=game.duel.hand[0];
            hand.level=level;hand.reset(60,game.duel.board,false);
            hand.incoming=DT;game.update(DT,L);
            float duration=level==LITTLE?1.5f:2f;
            advance(game,L,duration-.05f);
            boolean coated=hand.slimed>0;
            advance(game,L,.1f);
            check("slime wears off after "+duration+" seconds on "+LEVELS[level],coated && hand.slimed==0);
        }
        for(float start:new float[]{0,.3f}) {
            GameCore game=play(L);
            DuelHand near=game.duel.hand[0],far=game.duel.hand[1];
            near.cooldown=far.cooldown=start;
            // The same frame delivers one throw before the two pulls and one after.
            splat(game,L,0);match(game,L,0);match(game,L,1);splat(game,L,1);game.update(DT,L);
            if(start==0)check("a simultaneous pull boosts both new cooldowns regardless of touch order",
                    near.cooldown==far.cooldown && Math.abs(near.cooldown-(COOLDOWN-DT-.6f))<.001f);
            else check("both players see the charge before a newly earned Splat can fire",
                    near.charged() && far.charged() && near.incoming==0 && far.incoming==0);
        }

        GameCore c=play(L);Duel d=c.duel;DuelBoard b=d.board;
        DuelHand a=d.hand[0],r=d.hand[1];
        splat(c,L,0);c.update(DT,L);
        check("charging cannot fire or touch the deal",!a.firing && r.incoming==0 && a.step==0);
        advance(c,L,FIRST_SPLAT);
        check("both hands charge without a prompt clear",a.charged() && r.charged());
        a.deal(b,DRAG);touch(c,L,0,0,24,b.cx,b.cy);
        splat(c,L,0);splat(c,L,0);c.update(DT,L);
        check("one throw from another finger preserves a drag",a.drag==24 && a.cooldown==COOLDOWN-DT
                && r.incoming>r.shotTime() && a.score==0);
        touch(c,L,0,1,24,b.edge(1),b.cy);
        float left=r.incoming;
        splat(c,L,0);advance(c,L,.2f);
        check("repeated taps cannot reset a throw",a.clears==1 && r.incoming<left && !a.firing);
        swipe(c,L,1,b.splatX());d.pause(c);d.back(c);advance(c,L,FLIGHT);
        check("early swipe returns slime without spending a charge",r.blocks==1 && r.returned && r.charged()
                && a.incoming>0 && a.rebound && a.hits+r.hits==0);
        swipe(c,L,0,b.splatX());advance(c,L,FLIGHT);
        check("a return stops after one bounce",a.blocks==1 && !a.returned && r.incoming==0 && a.incoming==0);
        splat(c,L,1);advance(c,L,FLIGHT+a.shotTime()*.78f);
        swipe(c,L,0,b.splatX());c.update(DT,L);
        check("a late block prevents a hit without returning it",a.blocks==2 && r.incoming==0 && a.slimed==0);

        c=play(L);d=c.duel;b=d.board;a=d.hand[0];r=d.hand[1];
        a.cooldown=r.cooldown=0;
        Ear ear=new Ear();c.sound=ear;
        splat(c,L,1);splat(c,L,0);c.update(DT,L);
        check("simultaneous attacks cross regardless of input order",a.incoming>0 && a.incoming==r.incoming);
        check("both throws share a single launch sound",ear.slimeVulnerables==1);
        float flight=a.incoming,charge=r.cooldown;
        d.pause(c);advance(c,L,1);
        check("pause freezes flight and charge",a.incoming==flight && r.cooldown==charge);
        d.back(c);advance(c,L,flight+.05f);
        check("hits coat both players without awarding points",a.hits==1 && r.hits==1 && a.hitFlash>0
                && r.slimed>0 && a.score+r.score==0);
        check("two incoming hits sound once",ear.slimeSquishCounts[5]==1);
        float start=a.cooldown,stick=a.slimed;
        advance(c,L,.5f);
        check("slimed hands recharge at double speed",Math.abs(start-a.cooldown-2*(stick-a.slimed))<.001f);
        d.pause(c);start=a.cooldown;stick=a.slimed;advance(c,L,.6f);
        check("pause preserves the remaining debuff",a.cooldown==start && a.slimed==stick);
        d.back(c);
        a.deal(b,MATCH);a.slimed=.025f;match(c,L,0);advance(c,L,.08f);
        check("slime halves the pull and the popup retains the exact award",a.earned==15 && a.score==15 && a.slimed==0);
        a.deal(b,MATCH);match(c,L,0);
        check("strength recovers without losing the next prompt",a.earned==30 && a.score==45);
        advance(c,L,COOLDOWN);
        check("the control recharges and stays ready until used",a.charged() && r.charged() && a.hits+r.hits==2);
        a.level=LITTLE;a.reset(60,b,false);a.incoming=1.4f;
        float contact=a.laneProgress();
        splat(c,L,0);c.update(DT,L);
        check("the returned glob launches from the point of contact",r.launchPoint==contact && contact>0 && contact<1);
        check("little hands can tap to return and take a shorter debuff",a.blocks==1 && a.returned
                && r.rebound && a.slimeTime()<r.slimeTime());
        a.cooldown=0;splat(c,L,0);c.update(DT,L);
        check("an attack behind a free return starts its cooldown immediately",a.firing && !a.charged()
                && a.cooldown>0 && r.rebound);
        swipe(c,L,1,b.splatX());advance(c,L,FLIGHT+.1f);
        check("the waiting attack follows once the return resolves",!a.firing && !r.rebound
                && r.incoming>0 && a.cooldown<COOLDOWN-FLIGHT);
    }

    private static void results(Layout L) {
        GameCore c=play(L);Duel d=c.duel;
        DuelHand a=d.hand[0],r=d.hand[1];
        r.score=Duel.PULL-30;a.incoming=.5f;r.cooldown=5;
        match(c,L,1);c.update(DT,L);
        check("a full lead wins at the far end and cancels attacks",d.phase==Duel.SETTLE && d.winner==1
                && d.tug<0 && a.incoming==0 && r.cooldown==0 && !c.tapKey(0,L));
        advance(c,L,.44f);
        check("the bao lands before the winner screen",d.phase==Duel.SETTLE && Math.abs(d.tug+Duel.PULL)<3);
        advance(c,L,.8f);
        button(c,L,1,.65f,.856f);button(c,L,0,.65f,.856f);
        check("rematch keeps wins and resets both hands",d.phase==Duel.VERSUS && r.wins==1
                && a.cooldown==FIRST_SPLAT && r.cooldown==FIRST_SPLAT && a.slimed==0 && r.score==0
                && r.combo==0 && a.kind==MATCH && r.kind==MATCH);
        advance(c,L,TimeAttackVersus.DURATION+.1f);
        match(c,L,0);match(c,L,1);a.incoming=.3f;r.slimed=2;d.remaining=.001f;c.update(DT,L);
        check("a tie opens a clean last tap race",d.lastPull && d.remaining==Duel.OVERTIME
                && a.kind==TAP && r.kind==TAP && a.incoming==0 && r.slimed==0);
        splat(c,L,1);c.update(DT,L);
        check("tiebreak disables both splats",!r.firing && a.incoming==0);
        for(int i=0;i<a.goal;i++)tap(c,L,0,d.board.cx,d.board.cy);
        c.update(DT,L);
        check("first to squish wins the tiebreak",d.winner==0 && d.phase==Duel.SETTLE && a.score==r.score+1);
        c=play(L);d=c.duel;
        d.remaining=.001f;match(c,L,0);c.update(DT,L);
        check("at the horn the high score wins",d.phase==Duel.SETTLE && d.winner==0 && d.remaining==0);
        advance(c,L,1.3f);button(c,L,0,.19f,.86f);
        check("return to setup clears set wins",d.phase==Duel.SETUP && d.hand[0].wins==0);
        d.start(c,L);advance(c,L,TimeAttackVersus.DURATION+.1f);
        d.remaining=.001f;c.update(DT,L);
        check("a scoreless round draws",d.phase==Duel.SETTLE && d.winner<0);
    }

    private static void bounded(Layout L) {
        GameCore c=setup();
        Duel d=c.duel;DuelHand p=d.hand[0],q=d.hand[1];DuelBot rival=new DuelBot();
        int cleared=0;
        int[] pace=new int[Duel.OPPONENTS.length],attacks=new int[pace.length];
        for(int cpu=1;cpu<Duel.OPPONENTS.length;cpu++) {
            d.cpu=cpu;
            for(int k=0;k<18;k++) {
                long seed=5129+cpu*7+k;
                c.duelSeeds.setSeed(seed);p.level=k%3;d.start(c,L);rival.reset(seed,2);
                float dt=k<9?.05f:1f/60;
                int wins=p.wins+q.wins;
                for(int f=0;f*dt<60 && d.phase!=Duel.RESULT;f++) {
                    if(d.phase==Duel.PLAY)rival.play(c,p,dt);
                    int before=q.clears;
                    c.update(dt,L);
                    if(q.clears>before)cleared|=1<<q.kind;
                }
                int diff=p.score-q.score;
                pace[cpu]+=q.clears;attacks[cpu]+=q.hits+p.blocks;
                check("bounded match "+cpu+"/"+k,d.phase==Duel.RESULT && Float.isFinite(d.tug)
                        && p.clears>0 && q.clears>0 && d.winner==(diff==0?-1:diff>0?0:1)
                        && p.wins+q.wins==wins+(diff==0?0:1));
            }
            check("every CPU level uses Splat "+cpu,attacks[cpu]>0);
        }
        check("CPU finishes every kind of deal through normal inputs",cleared==(1<<(CATCH+1))-1);
        check("four-key Medium sits between Easy and Hard and averages under 17 clears",
                pace[1]<pace[2] && pace[2]<pace[3] && pace[2]<17*18);
    }

    static void all(Layout L) {
        menus(L);actions(L);speed(L);splats(L);results(L);bounded(L);
    }
}
