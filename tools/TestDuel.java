package com.dddumpling.game;

import java.util.Arrays;
import static com.dddumpling.game.DuelHand.*;

final class TestDuel extends Check {
    private static GameCore setup() {
        GameCore c=TestModeSelector.title();
        c.modes.restore(ModeSelector.HEAD_TO_HEAD);c.modes.start(c);
        return c;
    }
    private static GameCore play(Layout L,int rule) {
        GameCore c=setup();
        c.duel.rule=rule;c.duel.start(c,L);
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
        c.duel.board.size(L,c.duel.rule);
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
        d.board.size(L,d.rule);float cy=d.board.h*.5f;
        touch(c,L,0,0,2,L.w*.2f,cy);touch(c,L,1,5,5,L.w*.2f,cy);
        touch(c,L,0,6,2,L.w*.2f,cy);touch(c,L,1,1,5,L.w*.2f,cy);
        check("each seat can pick a friend at the same time",d.hand[0].who!=original && d.hand[1].who!=far);
        button(c,L,1,.07f,.5f);
        check("browsing backwards returns to the original friend",d.hand[1].who==far);
        button(c,L,1,.90f,.11f);button(c,L,0,.65f,.85f);
        check("far seat advances shared rules and both have to opt in",d.rule==Duel.SPLAT && d.hand[0].ready && d.phase==Duel.SETUP);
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
        check("rotated inputs charge both hands separately",a.clears==1 && b.clears==1 && a.incoming==0 && b.incoming==0);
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
        GameCore c=play(L,Duel.RUSH);Duel d=c.duel;DuelBoard b=d.board;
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
        check("shake reversals cross the combo threshold",a.clears==4 && a.multiplier()==2 && a.score==190);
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
    }

    private static void swipe(GameCore c,Layout L,int side,float x) {
        DuelBoard b=c.duel.board;
        touch(c,L,side,0,41,x,b.h*.61f);touch(c,L,side,1,41,x,b.h*.32f);
    }
    private static void speed(Layout L) {
        for(int rule:new int[]{Duel.RUSH,Duel.TUG,Duel.SPLAT}) {
            GameCore c=play(L,rule);Duel d=c.duel;DuelHand quick=d.hand[0],slow=d.hand[1];
            slow.time=.94f*slow.limit;
            match(c,L,0);match(c,L,1);
            if(rule==Duel.SPLAT) {
                for(DuelHand p:d.hand) {
                    p.deal(d.board,TAP);p.time=p.side==0?0:.9f*p.limit;
                    for(int i=0;i<p.goal;i++)tap(c,L,p.side,d.board.cx,d.board.cy);
                }
                check("quick charges shorten flight without shrinking the block window",
                        slow.flight()<quick.flight() && slow.shotTime()==quick.shotTime() && quick.hits+slow.hits==0);
                advance(c,L,slow.flight()+slow.shotTime()+.04f);
                check("the faster splat scores first and carries its pull",quick.hits==1 && slow.hits==0
                        && quick.fx.force==1 && d.tug>0);
            } else {
                c.update(DT,L);
                check("faster clears earn a stronger pull "+rule,d.value(quick)>d.value(slow)
                        && quick.fx.force>slow.fx.force && d.tug>0);
                check("the speed reward is added once "+rule,rule==Duel.RUSH?
                        quick.score==30 && slow.score==20:quick.pull==2 && slow.pull==1);
                if(rule==Duel.TUG) {
                    c.cloudUi.reduceMotion=true;c.update(DT,L);
                    check("reduce motion places the bao without recoil",d.tug==1 && d.tugVelocity==0);
                    slow.pull++;c.update(DT,L);
                    check("a tie returns the bao to center",d.tug==0 && d.tugVelocity==0);
                }
            }
        }
    }
    private static void splats(Layout L) {
        GameCore c=play(L,Duel.SPLAT);Duel d=c.duel;DuelBoard b=d.board;
        DuelHand a=d.hand[0],r=d.hand[1];float x=b.w*.093f;
        advance(c,L,a.limit+.5f);
        check("a missed word cannot charge a throw",a.kind==MATCH && a.number==0 && a.incoming==0);
        match(c,L,0);advance(c,L,.38f);
        check("the word charges without scoring a hit",a.kind!=MATCH && a.hits==0 && r.incoming==0);
        a.deal(b,TAP);
        for(int i=0;i<a.goal;i++)tap(c,L,0,b.cx,b.cy);
        check("special launches across the phone",r.incoming>r.shotTime());
        swipe(c,L,1,x);advance(c,L,FLIGHT+.04f);
        check("early far swipe reflects incoming slime at the crossing",r.blocks==1 && r.returned && a.incoming>0 && a.rebound);
        swipe(c,L,0,x);advance(c,L,FLIGHT+.04f);
        check("a return can be blocked but cannot loop",a.blocks==1 && !a.returned && a.incoming==0 && r.incoming==0);
        r.incoming=r.shotTime()*.35f;
        swipe(c,L,1,b.cx);
        check("swiping elsewhere does not block",r.incoming>0);
        swipe(c,L,1,x);
        check("a late guard saves the hit without a return",r.blocks==2 && !r.returned && r.incoming==0 && a.incoming==0);
        for(int throwIndex=0;throwIndex<3;throwIndex++) {
            a.deal(b,TAP);for(int i=0;i<a.goal;i++)tap(c,L,0,b.cx,b.cy);
        }
        check("rapid throws preserve the entire queue",r.incoming>0 && r.queued.size()==2);
        advance(c,L,r.shotTime()+FLIGHT+.1f);
        check("unblocked splat scores only on impact",a.hits==1 && r.hits==0 && r.hitFlash>0 && r.queued.size()==1);
        a.hits=Duel.TARGET-1;r.incoming=.001f;c.update(DT,L);
        check("fifth impact closes input before the result",d.phase==Duel.SETTLE && !c.tapKey(0,L) && d.winner==0 && a.wins==1);
        advance(c,L,Duel.LANDING+.6f);
        check("result holds the last score",d.phase==Duel.RESULT && a.hits==5 && r.hits==0 && !a.ready && !r.ready);
        button(c,L,1,.65f,.856f);button(c,L,0,.65f,.856f);
        check("rematch keeps wins and resets both hands",d.phase==Duel.VERSUS && a.hits==0 && r.incoming==0
                && r.queued.isEmpty() && a.wins==1 && a.combo==0 && a.kind==MATCH && r.kind==MATCH);
        advance(c,L,TimeAttackVersus.DURATION+.1f);
        a.hits=r.hits=Duel.TARGET-1;a.incoming=r.incoming=.001f;c.update(DT,L);
        check("simultaneous fifth hits draw regardless of seat order",d.winner==-1 && d.phase==Duel.SETTLE && a.wins==1 && r.wins==0);
        c=play(L,Duel.SPLAT);d=c.duel;a=d.hand[0];r=d.hand[1];
        a.level=LITTLE;a.reset(60,d.board,false);a.incoming=1.4f;
        tap(c,L,0,x,b.h*.57f);
        check("little hands can tap the guard to send slime back",a.blocks==1 && a.returned && r.rebound);
    }
    private static void results(Layout L) {
        GameCore c=play(L,Duel.TUG);Duel d=c.duel;
        DuelHand a=d.hand[0],r=d.hand[1];
        a.pull=7;r.pull=14;
        match(c,L,1);c.update(DT,L);
        check("a lead of eight pulls wins at the far end",d.phase==Duel.SETTLE && d.winner==1 && d.tug<0);
        advance(c,L,.44f);
        check("the bao lands before the winner screen",d.phase==Duel.SETTLE && Math.abs(d.tug+Duel.PULL)<.1f);
        c=play(L,Duel.TUG);d=c.duel;
        match(c,L,0);match(c,L,1);d.remaining=.001f;c.update(DT,L);
        check("a tied tug opens one last bao tap race",d.lastPull && d.remaining==Duel.OVERTIME
                && d.hand[0].kind==TAP && d.hand[1].kind==TAP);
        for(int i=0;i<d.hand[0].goal;i++)tap(c,L,0,d.board.cx,d.board.cy);
        c.update(DT,L);
        check("first to squish wins the tiebreak",d.winner==0 && d.phase==Duel.SETTLE);
        c=play(L,Duel.RUSH);d=c.duel;
        d.remaining=.001f;match(c,L,0);c.update(DT,L);
        check("at the horn the high score wins",d.phase==Duel.SETTLE && d.winner==0 && d.remaining==0);
        advance(c,L,1.3f);button(c,L,0,.19f,.86f);
        check("return to setup clears set wins",d.phase==Duel.SETUP && d.hand[0].wins==0);
        d.start(c,L);advance(c,L,TimeAttackVersus.DURATION+.1f);
        d.remaining=.001f;c.update(DT,L);
        check("score ties are draws",d.phase==Duel.SETTLE && d.winner<0);
    }

    private static void bounded(Layout L) {
        GameCore c=setup();
        Duel d=c.duel;DuelHand p=d.hand[0],q=d.hand[1];DuelBot rival=new DuelBot();
        int cleared=0;
        int[] pace=new int[Duel.OPPONENTS.length];
        for(int rule=0;rule<Duel.RULES.length;rule++)for(int cpu=1;cpu<Duel.OPPONENTS.length;cpu++) {
            d.rule=rule;d.cpu=cpu;
            for(int k=0;k<6;k++) {
                long seed=5129+rule*13+cpu*7+k;
                c.duelSeeds.setSeed(seed);p.level=k%3;d.start(c,L);rival.reset(seed,2);
                float dt=k<3?.05f:1f/60;
                int wins=p.wins+q.wins;
                for(int f=0;f*dt<60 && d.phase!=Duel.RESULT;f++) {
                    if(d.phase==Duel.PLAY)rival.play(c,p,dt);
                    int before=q.clears;
                    c.update(dt,L);
                    if(q.clears>before)cleared|=1<<q.kind;
                }
                int diff=d.value(p)-d.value(q);
                if(rule==Duel.RUSH)pace[cpu]+=q.clears;
                check("bounded match "+rule+"/"+cpu+"/"+k,d.phase==Duel.RESULT && Float.isFinite(d.tug)
                        && p.clears>0 && q.clears>0 && d.winner==(diff==0?-1:diff>0?0:1)
                        && p.wins+q.wins==wins+(diff==0?0:1));
            }
        }
        check("CPU finishes every kind of deal through normal inputs",cleared==(1<<(CATCH+1))-1);
        check("four-key Medium sits between Easy and Hard and averages under 17 clears",
                pace[1]<pace[2] && pace[2]<pace[3] && pace[2]<17*6);
    }

    static void all(Layout L) {
        menus(L);actions(L);speed(L);splats(L);results(L);bounded(L);
    }
}
