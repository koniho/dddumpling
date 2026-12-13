package com.dddumpling.game;

import java.util.Random;

/** A bounded player. Even traces, two-finger spreads and rescue swipes use the human validators. */
final class DuelBot {
    private static final int FINGER=1,THUMB=2,GUARD=3;
    private final Random random=new Random();
    private int level,number,dir;
    private float delay,motion,duration,previousShot,blockAt,throwDelay;

    void reset(long seed,int difficulty) {
        level=difficulty;random.setSeed(seed^0x534c494d45L);
        cancel();
    }
    void cancel() {number=-1;motion=previousShot=blockAt=0;throwDelay=thinkTime();}

    private float pace() {return level==1?1.055f:level==2?.68f:.48f;}
    private float thinkTime() {return level==1?2.3f:level==2?1.15f:.55f;}
    private float jitter() {return .8f+random.nextFloat()*.44f;}
    void update(GameCore c,float dt) {play(c,c.duel.hand[1],dt);}

    void play(GameCore c,DuelHand p,float dt) {
        DuelBoard b=c.duel.board;
        if(p.incoming>previousShot) {
            // React in real seconds. A short window can close while the CPU is busy.
            float reaction=.16f+(.10f+pace())*(.84f+3.55f*random.nextFloat());
            blockAt=p.shotTime()-reaction;
        }
        previousShot=p.incoming;
        if(p.incoming>0 && p.incoming<=blockAt) {
            p.down(c,GUARD,b.splatX(),b.splatY());
            p.move(c,GUARD,b.splatX(),b.h*.32f);
            p.up(GUARD);delay+=.36f;blockAt=0;
            return;
        }
        if(!c.duel.lastPull && p.charged() && p.incoming<=0 && (throwDelay-=dt)<=0
                && p.drag<0 && p.first<0) {
            p.down(c,GUARD,b.splatX(),b.splatY());p.up(GUARD);
            throwDelay=thinkTime()*jitter();delay+=.28f;
            return;
        }
        if(p.transition>0 || p.wrong>0)return;
        if(number!=p.number) {
            number=p.number;motion=0;
            // Reading the next prompt and switching from keys to a gesture both take time.
            delay=(.30f+pace()*(p.keys()?1.4f:1.86f))*jitter();
        }
        if((delay-=dt)>0)return;
        if(p.keys()) {
            int glyph=p.wanted();
            if(p.first<0 && random.nextFloat()<(level==1?.16f:level==2?.085f:.025f))
                glyph=p.glyph(random.nextInt(p.count));
            p.key(c,glyph);
            delay=p.kind==DuelHand.PAIR && p.first>=0?.11f:pace()*jitter();
            return;
        }
        if(p.kind==DuelHand.TAP) {
            p.down(c,FINGER,b.cx,b.cy);p.up(FINGER);
            delay=pace()*.67f*jitter();return;
        }
        if(motion==0) {
            dir=p.direction;
            duration=(.17f+pace()*.8f)*jitter();
            float x=b.cx,y=b.cy;
            switch(p.kind) {
                case DuelHand.CUT:x=b.edge(-1);break;
                case DuelHand.SPLIT:x-=b.span*.087f;break;
                case DuelHand.CATCH:y=b.railY();break;
                case DuelHand.TRACE:
                    x+=p.trace.coordinate(0,0)*b.traceR();y+=p.trace.coordinate(0,1)*b.traceR();
                    duration*=2.5f;break;
                case DuelHand.SHAKE:duration*=2;break;
            }
            p.down(c,FINGER,x,y);
            if(p.kind==DuelHand.SPLIT)p.down(c,THUMB,b.cx+b.span*.087f,b.cy);
        }
        motion=Math.min(duration,motion+dt);
        float f=motion/duration,dx=0,dy=0;
        switch(p.kind) {
            case DuelHand.CUT:dx=(f-.5f)*b.span*.69f;break;
            case DuelHand.DRAG:dx=f*b.span*.402f*dir;break;
            case DuelHand.SHAKE:dx=(float)Math.sin(f*2.5*Math.PI)*b.span*.26f*dir;break;
            case DuelHand.SPLIT:
                dx=-(.087f+f*.17f)*b.span;
                p.move(c,THUMB,b.cx-dx,b.cy);break;
            case DuelHand.STEAM:dy=-f*b.h*.205f;break;
            case DuelHand.CATCH:dx=dir*b.span*.31f*f;dy=b.railY()-b.cy;break;
            case DuelHand.TRACE:
                dx=p.trace.coordinate(p.trace.length*f,0)*b.traceR();
                dy=p.trace.coordinate(p.trace.length*f,1)*b.traceR();break;
        }
        p.move(c,FINGER,b.cx+dx,b.cy+dy);
        if(motion>=duration || p.drag<0) {
            p.up(FINGER);p.up(THUMB);motion=0;delay=pace();
        }
    }
}
