package com.dddumpling.game;

/** A local set. No run, reward, leaderboard or Adventure RNG is involved. */
final class Duel {
    static final int SETUP=0,VERSUS=1,PLAY=2,RESULT=3,SETTLE=4;
    static final float ROUND=45f, LANDING=.52f, OVERTIME=6;
    static final float SNAP=VersusMusic.KICKS[5];
    static final int PULL=200;
    static final int THROW=1, SPLASH=2, BOUNCE=4, SAVE=8;
    static final String[] OPPONENTS={"2 PLAYERS","CPU EASY","CPU MEDIUM","CPU HARD"};
    final DuelHand[] hand={new DuelHand(0),new DuelHand(1)};
    final DuelBoard board=new DuelBoard();
    final DuelRope rope=new DuelRope();
    final DuelBot bot=new DuelBot();
    final TimeAttackVersus versus=new TimeAttackVersus();
    int phase,cpu,winner=-1,feedback;
    private int heard;
    boolean lastPull;
    float clock,age,remaining,tug,tugVelocity,swish;

    static void open(GameCore c) {
        if(!BuildFlags.DEVELOPER || !c.modes.visible(c) || c.updatePrompt.open || c.wardrobe.screen.open
                || c.onboarding.titleGuide || c.cloudUi.open || c.landTravelFrom>=0)return;
        Pause.release(c);
        c.duel=new Duel();
        if(Collect.has(c.collected,c.caseIndex))c.duel.hand[0].who=c.caseIndex;
        c.state=GameCore.DUEL;
        if(c.sound!=null) {c.sound.hush();c.sound.uiBloop();}
    }

    void leave(GameCore c) {
        cancel();
        c.duel=null;
        c.state=GameCore.TITLE;
        Pause.resume(c);
        if(c.sound!=null) {c.sound.hush();c.sound.bossMusic(false);c.startMusic();}
    }

    void music(GameCore c) {
        if(c.sound==null)return;
        if(phase==VERSUS)c.sound.versusMusic();
        else if(phase==PLAY)c.sound.bossMusic(true);
        else c.sound.selectMusic(Music.SWING_STYLE);
    }

    boolean robot(int side) {return side==1 && cpu!=0;}
    String player(int side) {return robot(side)?"CPU":side==0?"P1":"P2";}
    void cancel() {
        for(DuelHand p:hand)p.cancel();
        bot.cancel();
        feedback=heard=0;
    }
    void pause(GameCore c) {
        if(c.paused || phase!=PLAY && phase!=VERSUS)return;
        cancel();c.paused=true;
        if(c.sound!=null) {
            c.sound.hush();
            if(phase==VERSUS)c.sound.bossMusic(false);
        }
    }
    void back(GameCore c) {
        if(c.paused) {
            cancel();Pause.resume(c);
            if(phase==VERSUS) {age=0;versus.beginMatchup(hand[0].who);music(c);}
        }
        else if(phase==SETUP)leave(c);
        else if(phase==RESULT)setup(c);
        else pause(c);
    }
    private void setup(GameCore c) {
        cancel();Pause.resume(c);phase=SETUP;age=0;
        for(DuelHand p:hand) {p.ready=false;p.wins=0;p.clearSplat();}
        if(c.sound!=null) {c.sound.hush();c.sound.bossMusic(false);music(c);}
    }

    void start(GameCore c,Layout L) {
        cancel();board.size(L,false);
        phase=VERSUS;age=tug=tugVelocity=swish=0;winner=-1;remaining=ROUND;lastPull=false;
        long seed=c.duelSeeds.nextLong();
        for(DuelHand p:hand)p.reset(seed,board,robot(p.side));
        bot.reset(seed,cpu);
        versus.beginMatchup(hand[0].who);
        music(c);
    }

    private void press(GameCore c,Layout L,DuelHand p,int button) {
        if(c.sound!=null)c.sound.uiBloop();
        p.selectPulse=.25f;
        switch(button) {
            case DuelBoard.EXIT:leave(c);return;
            case DuelBoard.PAUSE:pause(c);return;
            case DuelBoard.RESUME:back(c);return;
            case DuelBoard.SETUP:setup(c);return;
            case DuelBoard.OPPONENT:cpu=(cpu+1)%OPPONENTS.length;break;
            case DuelBoard.LEVEL:p.level=(p.level+1)%DuelHand.LEVELS.length;break;
            case DuelBoard.FRIEND_PREV:case DuelBoard.FRIEND_NEXT:
                p.choose(c.collected,button==DuelBoard.FRIEND_PREV?-1:1);break;
            case DuelBoard.READY:
                p.ready=!p.ready;
                if(hand[0].ready && (cpu!=0 || hand[1].ready))start(c,L);
                return;
            default:return;
        }
        // Keep a simultaneous personal choice, but revoke ready after any setup change.
        for(DuelHand seat:hand) {
            seat.ready=false;
            if(!personal(button) || !personal(seat.button))seat.buttonId=-1;
        }
    }

    private static boolean personal(int button) {
        return button==DuelBoard.LEVEL || button==DuelBoard.FRIEND_PREV || button==DuelBoard.FRIEND_NEXT;
    }

    /** Down chooses the seat. Only an owned pointer can move or lift, even across the seam. */
    void touch(GameCore c,Layout L,int action,int id,float screenX,float screenY) {
        if(action==3) {cancel();return;}
        if(!Float.isFinite(screenX) || !Float.isFinite(screenY))return;
        board.size(L,lastPull);
        boolean down=action==0 || action==5,up=action==1 || action==6;
        int side=screenY>=L.h*.5f?0:1;
        if(!down) {
            if(hand[0].owns(id))side=0;
            else if(hand[1].owns(id))side=1;
            else return;
        }
        if(robot(side))return;
        DuelHand p=hand[side];
        float x=DuelBoard.x(L,side,screenX),y=DuelBoard.y(L,side,screenY);
        if(down) {
            int button=board.button(this,c.paused,x,y);
            if(button!=0) {
                if(p.buttonId<0) {
                    p.buttonId=id;p.button=button;p.buttonX=x;p.buttonY=y;
                }
            } else if(!c.paused && phase==PLAY)p.down(c,id,x,y);
        } else if(id==p.buttonId) {
            if(Math.hypot(x-p.buttonX,y-p.buttonY)>board.unit*.045f)p.button=0;
            if(up) {
                int button=p.button;p.buttonId=-1;
                if(button!=0 && button==board.button(this,c.paused,x,y)) {
                    press(c,L,p,button);feedback=1;
                }
            }
        } else if(!c.paused && phase==PLAY) {
            p.move(c,id,x,Math.max(0,y));
            if(up)p.up(id);
        }
    }

    boolean key(GameCore c,int glyph,Layout L) {
        if(c.paused || phase!=PLAY)return false;
        board.size(L,lastPull);
        return hand[0].key(c,glyph);
    }

    void update(GameCore c,float elapsed,Layout L) {
        if(c.paused || !Float.isFinite(elapsed) || elapsed<=0)return;
        board.size(L,lastPull);
        float dt=Math.min(.1f,elapsed),before=age;
        clock+=dt;age+=dt;swish=Math.max(0,swish-dt);
        if(!c.cloudUi.reduceMotion) {c.clock+=dt;c.skyClock+=dt;}
        for(DuelHand p:hand) {
            p.selectPulse=Math.max(0,p.selectPulse-dt);
            if(phase==PLAY || phase==SETTLE)p.animate(board,dt);
        }
        if(phase==VERSUS) {
            if(!versus.advance(c,dt,hand[1].who)) {cancel();phase=PLAY;age=0;}
            else if(before<SNAP && age>=SNAP)feedback=2;
            return;
        }
        if(phase==SETTLE) {
            // Hold the verdict while the last impact lands. No more input or scoring.
            moveRope(dt,c.cloudUi.reduceMotion);
            if(age>=LANDING) {
                phase=RESULT;age=0;feedback=2;
                if(c.sound!=null) {
                    c.sound.bossMusic(false);
                    if(winner>=0)c.sound.rosterJoin();else c.sound.stageClear();
                }
            }
            return;
        }
        if(phase!=PLAY)return;
        int seconds=(int)Math.ceil(remaining);
        remaining=Math.max(0,remaining-dt);
        if(remaining>0 && remaining<=5 && seconds!=(int)Math.ceil(remaining)) {
            feedback=Math.max(feedback,1);
            if(c.sound!=null)c.sound.tally(6-seconds);
        }
        for(DuelHand p:hand)p.update(c,dt);
        if(cpu!=0 && remaining>0)bot.update(c,dt);
        int diff=hand[0].score-hand[1].score;
        moveRope(dt,c.cloudUi.reduceMotion);
        if(remaining<=0 && !lastPull && diff==0 && hand[0].score>0) {
            lastPull=true;remaining=OVERTIME;feedback=2;
            board.size(L,true);
            for(DuelHand p:hand)p.lastPull(board);
            if(c.sound!=null)c.sound.courseStart();
            return;
        }
        // Resolve both seats together, including simultaneous final taps.
        if(remaining<=0 || (lastPull?hand[0].transition>0 || hand[1].transition>0:Math.abs(diff)>=PULL)) {
            cancel();phase=SETTLE;age=0;feedback=2;
            winner=diff==0?-1:diff>0?0:1;
            if(winner>=0)hand[winner].wins++;
            for(DuelHand p:hand) {p.ready=false;p.clearSplat();}
            if(c.sound!=null)c.sound.courseFinish();
        } else if(!lastPull)for(DuelHand p:hand)p.resolveSplat(c);
        heard=0;
    }

    private void moveRope(float dt,boolean still) {
        float target=hand[0].score-hand[1].score;
        if(phase==SETTLE)target=winner<0?0:winner==0?PULL:-PULL;
        if(still) {tug=target;tugVelocity=0;return;}
        for(float left=dt;left>0;left-=1f/120) {
            float step=Math.min(left,1f/120);
            tugVelocity+=((target-tug)*248-20*tugVelocity)*step;
            tug+=tugVelocity*step;
        }
    }

    // A pair of simultaneous globs should play one cue on the shared speaker.
    void splatSound(GameCore c,int cue) {
        if(c.sound==null || (heard&cue)!=0)return;
        heard|=cue;
        switch(cue) {
            case THROW:c.sound.slimeVulnerable();break;
            case SPLASH:c.sound.slimeSquish(5);break;
            case BOUNCE:c.sound.shieldBounce();break;
            case SAVE:c.sound.gatorParry();break;
        }
    }
    void tick(int side) {if(!robot(side))feedback=Math.max(1,feedback);}
    int takeFeedback() {int result=feedback;feedback=0;return result;}
}
