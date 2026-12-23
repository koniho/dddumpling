package com.dddumpling.game;

import java.util.Random;

/** One player's deck, current squish and incoming slime. Positions use their own end's coordinates. */
final class DuelHand {
    static final int MATCH=0,TAP=1,CUT=2,DRAG=3,SHAKE=4,SPLIT=5,TRACE=6,PAIR=7,STEAM=8,CATCH=9;
    static final int STANDARD=0,LITTLE=1,SPICY=2;
    static final String[] LEVELS={"EVEN","LITTLE HANDS","EXTRA SPICY"};
    static final float POP=.31f, FLIGHT=.38f;
    static final float FIRST_SPLAT=4, COOLDOWN=11;
    final int side;
    int who;
    final Softbody slime;
    final DuelEffects fx=new DuelEffects();
    final TraceGesture trace=new TraceGesture();
    final Random cards=new Random(),letters=new Random();
    final int[] bag=new int[CATCH],word=new int[5];
    final float[] flashes=new float[Glyph.COUNT];
    int level,wins,count,score,earned,hits,blocks,combo,best,clears;
    int kind,step,goal,number,first,cutMask,direction;
    boolean ready,missed;
    float time,limit,transition,wrong,chord,hitFlash,parryFlash,selectPulse,pop;
    float incoming,cooldown,slimed,launchPoint;
    private float returnPoint;
    private float rechargeCredit;
    boolean rebound,returned,guardReady,firing,returning;
    int buttonId=-1,button,drag=-1,second=-1,guard=-1;
    float buttonX,buttonY,guardY,downX,downY,x,y,x2,y2,startDistance,basket;

    DuelHand(int side) {
        this.side=side;who=side==0?0:Collect.bossPrize(Boss.SLIME);
        slime=new Softbody(Softbody.NODES,1719+side);
    }

    void choose(long collected,int direction) {
        // A new family can play immediately. Each companion they collect joins the lineup.
        for(int i=0;i<Collect.COUNT;i++) {
            who=(who+direction+Collect.COUNT)%Collect.COUNT;
            if(Collect.has(collected,who) || who==Collect.bossPrize(Boss.SLIME))return;
            for(int starter:Starter.CHOICES)if(who==starter)return;
        }
    }

    void reset(long seed,DuelBoard b,boolean cpu) {
        cancel();ready=false;
        count=cpu?4:level==LITTLE?2:level==SPICY?6:4;
        score=earned=hits=blocks=combo=best=clears=number=0;
        clearSplat();cooldown=FIRST_SPLAT;
        wrong=pop=selectPulse=0;
        fx.reset(seed^side);
        java.util.Arrays.fill(flashes,0);
        cards.setSeed(seed);letters.setSeed(seed^0x43484546L);
        deal(b,MATCH);
    }

    int glyph(int index) {return count==2?(index==0?Kawaii.DUMPLING:Kawaii.SQUISHY):Roster.at(count==6,index);}
    boolean keys() {return kind==MATCH || kind==PAIR || kind==STEAM && step<goal;}
    int wanted() {return kind==PAIR && first>=0?word[1-first]:word[Math.min(step,word.length-1)];}
    float progress() {return Math.min(1,time/limit);}
    float wordY(DuelBoard b) {return b.h*(.452f+.14f*progress());}
    float shotTime() {return count==2?2.2f:count==6?1.25f:1.6f;}
    float laneProgress() {return Math.max(0,1-incoming/shotTime());}
    float slimeTime() {return count==2?1.5f:2f;}
    boolean charged() {return cooldown<=0 && !firing;}

    void clearSplat() {
        guard=-1;
        incoming=cooldown=rechargeCredit=slimed=hitFlash=parryFlash=0;
        launchPoint=returnPoint=1;
        returned=rebound=guardReady=firing=returning=false;
    }

    void lastPull(DuelBoard b) {
        cancel();clearSplat();deal(b,TAP);number++;
        goal=count==2?3:count==6?7:5;
        limit=Duel.OVERTIME;
    }

    private int special(int index) {
        int slot=index%bag.length;
        if(slot==0) {
            for(int i=0;i<bag.length;i++)bag[i]=i+1;
            for(int i=bag.length-1;i>0;i--) {
                int j=cards.nextInt(i+1),t=bag[i];bag[i]=bag[j];bag[j]=t;
            }
            // Give both players an easy physical action before the multi-touch challenges.
            if(index==0) {
                int j=0;while(bag[j]>DRAG)j++;
                int t=bag[j];bag[j]=bag[0];bag[0]=t;
            }
        }
        int action=bag[slot];
        if(count==2 && (action==SPLIT || action==TRACE))return action==SPLIT?TAP:CUT;
        return action;
    }

    void deal(DuelBoard b,int action) {
        releaseDrag();
        kind=action;step=cutMask=0;first=-1;
        missed=false;time=transition=chord=wrong=pop=basket=0;
        direction=letters.nextBoolean()?1:-1;
        letters.nextInt(3); // Keep both decks on the original seeded sequence after retiring the other traces.
        limit=(count==2?7f:count==6?4.3f:5.3f)+((kind==TRACE || kind==STEAM)?1.5f:0);
        goal=1;
        if(kind==MATCH) {
            goal=count==2?2:2+Math.min(1,number/4)+(count==6?1:0);
            for(int i=0;i<goal;i++) {
                int pick=letters.nextInt(count);
                if(i>0 && glyph(pick)==word[i-1])pick=(pick+1)%count;
                word[i]=glyph(pick);
            }
        } else if(kind==PAIR || kind==STEAM) {
            goal=kind==PAIR || count==2?2:4;
            word[0]=glyph(letters.nextInt(count/2));
            word[1]=glyph(count/2+letters.nextInt(count/2));
            word[2]=word[0];word[3]=word[1];
        } else if(kind==TAP || kind==SHAKE)goal=count==2?2:3;
        else if(kind==CUT)goal=3;
        slime.reset(b.cx,b.cy,Math.min(b.span*.145f,b.h*.135f),1.30f);
        slime.jiggle=1.55f;
    }

    void animate(DuelBoard b,float dt) {
        fx.update(b,dt);
        for(int i=0;i<flashes.length;i++)flashes[i]=Math.max(0,flashes[i]-dt*5f);
        pop=Math.max(0,pop-dt*4);wrong=Math.max(0,wrong-dt);
        hitFlash=Math.max(0,hitFlash-dt);parryFlash=Math.max(0,parryFlash-dt);
    }

    void update(GameCore c,float dt) {
        DuelBoard b=c.duel.board;
        // The victim recharges twice as fast while coated, including a partial last frame.
        cooldown=Math.max(0,cooldown-dt-Math.min(dt,slimed));
        slimed=Math.max(0,slimed-dt);
        if(incoming>0) {
            incoming=Math.max(0,incoming-dt);
            if(guardReady && incoming<=shotTime())block(c);
            else if(incoming==0) {
                c.duel.hand[1-side].hits++;
                slimed=slimeTime();hitFlash=.60f;fx.thump=1;
                fx.spray(b,b.splatX(),b.splatY(),1,.4f,false);
                c.duel.splatSound(c,Duel.SPLASH);
                c.duel.feedback=2;clearGuard();
            }
        }
        if(transition>0) {
            transition=Math.max(0,transition-dt);
            if(transition==0) {
                number++;
                deal(b,number%2==0?MATCH:special(number/2));
            }
            return;
        }
        time+=dt;
        if(kind==DRAG || kind==SPLIT)slime.update(dt);
        if(time>=limit) {
            missed=true;transition=POP;combo=0;first=-1;releaseDrag();
            if(wrong<=0 && c.sound!=null && !c.duel.robot(side))c.sound.wrong();
        } else if(first>=0 && (chord-=dt)<=0) {
            first=-1;step=0;miss(c);
        }
    }

    private void miss(GameCore c) {
        combo=0;wrong=.18f;
        if(c.sound!=null && !c.duel.robot(side))c.sound.wrong();
    }

    boolean key(GameCore c,int glyph) {
        if(!keys() || transition>0 || wrong>0)return false;
        int index=0;while(index<count && glyph(index)!=glyph)index++;
        if(index==count)return false;
        flashes[glyph]=1;
        if(kind==PAIR && first<0 && (glyph==word[0] || glyph==word[1])) {
            first=glyph==word[0]?0:1;
            chord=count==2?limit:LinkedPairs.WINDOW;
        } else if(glyph!=wanted()) {
            first=-1;step=0;chord=0;
            miss(c);return false;
        }
        fx.press(c.duel.board,this,index,glyph);
        step++;pop=1;c.duel.tick(side);
        if(c.sound!=null && !c.duel.robot(side))c.sound.squish(glyph,1);
        if(step==goal && kind!=STEAM)finish(c);
        return true;
    }

    boolean owns(int id) {return id==buttonId || id==drag || id==second || id==guard;}
    private void releaseDrag() {
        drag=second=-1;
        if(slime.pulled())slime.letGo();
        trace.clear();
    }
    void cancel() {
        // An early block is already earned, even if an interruption cancels its finger.
        releaseDrag();guard=buttonId=-1;
        if(first>=0 && transition<=0) {first=-1;step=0;}
    }
    void up(int id) {
        if(id==guard)guard=-1;
        if(id==drag || id==second)releaseDrag();
    }

    void down(GameCore c,int id,float px,float py) {
        DuelBoard b=c.duel.board;
        if(!c.duel.lastPull && b.inGuard(px,py)) {
            if(incoming>0) {
                if(!guardReady && guard<0) {
                    guard=id;guardY=py;
                    if(count==2)guard(c);
                }
            } else if(charged()) {
                // Spend once, even if a free return is still crossing the table.
                firing=true;cooldown=COOLDOWN;
                c.duel.tick(side);
            }
            return;
        }
        if(transition>0 || wrong>0)return;
        int key=b.keyAt(count,px,py);
        if(key>=0) {key(c,glyph(key));return;}
        if(py<b.h*.235f || py>=b.h*.71f || keys())return;
        if(kind==TAP) {
            if(Math.hypot(px-b.cx,py-b.cy)<b.span*.17f) {
                fx.burst(b,b.cx,b.cy,Glyph.COLOR[0],12);
                step++;pop=1;c.duel.tick(side);
                if(c.sound!=null && !c.duel.robot(side))c.sound.slimeSquish(step-1);
                if(step>=goal)finish(c);
            }
            return;
        }
        float distance=(float)Math.hypot(px-b.cx,py-b.cy);
        if(kind==SPLIT && drag>=0 && second<0 && id!=drag && distance<b.span*.255f) {
            float apart=(float)Math.hypot(px-x,py-y);
            if(apart<b.span*.065f)return;
            second=id;x2=px;y2=py;startDistance=apart;return;
        }
        if(drag>=0)return;
        if((kind==DRAG || kind==SHAKE || kind==SPLIT) && distance>b.span*.235f)return;
        if(kind==STEAM && Math.abs(px-b.cx)>b.span*.29f)return;
        if(kind==TRACE && !trace.begin((px-b.cx)/b.traceR(),(py-b.cy)/b.traceR()))return;
        if(kind==CATCH && Math.hypot(px-b.basketX(basket),py-b.railY())>b.span*.16f)return;
        drag=id;downX=x=px;downY=y=py;
        if(kind==DRAG || kind==SHAKE)c.duel.tick(side);
        if(kind==DRAG && c.sound!=null && !c.duel.robot(side))c.sound.slimeDragBoip();
    }

    void move(GameCore c,int id,float px,float py) {
        DuelBoard b=c.duel.board;
        if(id==guard) {
            if(incoming>0 && guardY-py>b.h*.105f && guardY-py>Math.abs(px-b.splatX())*.6f)guard(c);
            return;
        }
        if(transition>0 || id!=drag && id!=second)return;
        float fromX=x,fromY=y;
        if(id==drag) {x=px;y=py;}else {x2=px;y2=py;}
        switch(kind) {
            case CUT:
                int before=step;
                for(int i=0;i<3;i++)if((cutMask&(1<<i))==0 &&
                        Blade.segDist2(b.cutX(i),b.cy,fromX,fromY,x,y)<b.span*b.span*.011f
                        && Math.hypot(x-downX,y-downY)>b.span*.025f) {
                    cutMask|=1<<i;step++;pop=1;c.duel.tick(side);
                    fx.spray(b,b.cutX(i),b.cy,x-fromX,y-fromY,false);
                }
                if(step>before) {
                    fx.slashes.emit(downX,downY,x,y,step);
                    if(c.sound!=null && c.duel.swish<=0 && !c.duel.robot(side)) {
                        c.sound.ninjaSwish(before);c.duel.swish=Blade.SWISH_GAP;
                    }
                }
                if(step==goal)finish(c);
                break;
            case DRAG:
                slime.pull(Math.max(0,Math.min(b.w,x)),Math.max(b.cy-b.h*.12f,Math.min(b.cy+b.h*.12f,y)),
                        Boss.PULL_K,b.span*.06f);
                if(Math.abs(x-b.cx)>b.span*.325f && Math.abs(x-downX)>b.span*.21f)finish(c);
                break;
            case SHAKE:
                if((x-b.cx)*direction>=b.span*Boss.MUSHROOM_SHAKE_WIDTH*.5f) {
                    direction=-direction;step++;pop=1;c.duel.tick(side);
                    fx.burst(b,x,b.cy,DuelScreen.color(side),12);
                    if(c.sound!=null && !c.duel.robot(side))c.sound.mushroomShake();
                    if(step==goal)finish(c);
                }
                break;
            case SPLIT:
                if(second>=0) {
                    slime.encompass(x,y,x2,y2);
                    if(Math.hypot(x-x2,y-y2)>=Math.max(startDistance*Boss.DIVIDE_SCALE,startDistance+b.span*.16f))finish(c);
                }
                break;
            case TRACE:
                if(trace.move((x-b.cx)/b.traceR(),(y-b.cy)/b.traceR()))finish(c);
                else if(!trace.active) {releaseDrag();miss(c);}
                break;
            case STEAM:
                if(downY-y>b.h*.15f && downY-y>Math.abs(x-downX))finish(c);
                break;
            case CATCH:
                basket=Math.max(-1,Math.min(1,(x-b.cx)/(b.span*.31f)));
                if(basket*direction>.83f)finish(c);
                break;
        }
    }

    private void finish(GameCore c) {
        Duel d=c.duel;
        transition=POP;pop=1;combo++;clears++;best=Math.max(best,combo);
        // Lock the displayed award at the moment of the clear, even if the slime wears off.
        int bonus=2*Math.round(5*speed())*multiplier();
        earned=d.lastPull?1:((kind==MATCH?20:30)+bonus)/(slimed>0?2:1);
        score+=earned;
        d.hand[1-side].rechargeCredit+=earned*.02f;
        DuelBoard b=d.board;
        if(kind==DRAG || kind==SPLIT)fx.spray(b,b.cx,b.cy,kind==DRAG?x-b.cx:0,-.1f,true);
        else fx.burst(b,b.cx,b.cy,DuelScreen.color(side),10*Fx.CLEAR_INTENSITY);
        fx.scored(slimed>0?speed()*.35f:speed());
        releaseDrag();
        if(c.sound!=null) {
            if(d.robot(side))c.sound.slimeDragBoip();
            else if(comboTier(d))c.sound.achievement();
            else if(kind==DRAG || kind==SPLIT)c.sound.bossSplit();
            else if(kind==STEAM || kind==CATCH)c.sound.collect(1);
            else if(kind==CUT)c.sound.ninjaCombo();
            else c.sound.clearWord();
        }
        d.tick(side);
    }
    int multiplier() {return 1+Math.min(2,(combo-1)/3);}
    boolean comboTier(Duel d) {return !d.lastPull && (combo==4 || combo==7);}
    // Use the hand's own time budget so Little Hands gets the same chance at a quick clear.
    float speed() {return Math.min(1,Math.max(0,(.75f-progress())*2));}

    // Settle pulls and throws together so same-frame touch order can't change the recharge.
    void resolveSplat(GameCore c) {
        cooldown=Math.max(0,cooldown-rechargeCredit);
        rechargeCredit=0;
        if(!firing)return;
        DuelHand other=c.duel.hand[1-side];
        if(other.incoming>0)return;
        other.incoming=other.shotTime()+FLIGHT;other.rebound=returning;
        other.launchPoint=returning?returnPoint:1;
        if(!returning)c.duel.splatSound(c,Duel.THROW);
        firing=returning=false;
    }
    private void clearGuard() {
        guard=-1;incoming=0;rebound=guardReady=false;
    }
    private void guard(GameCore c) {
        if(incoming>shotTime())guardReady=true;
        else block(c);
    }
    private void block(GameCore c) {
        blocks++;parryFlash=.55f;
        returned=!rebound && incoming>shotTime()*(count==2?.30f:count==6?.64f:.48f);
        float contact=laneProgress();
        if(returned) {firing=returning=true;returnPoint=contact;}
        DuelBoard b=c.duel.board;
        fx.burst(b,b.splatX(),b.laneY(contact),Draw.GOLD,16);
        clearGuard();
        c.duel.splatSound(c,returned?Duel.BOUNCE:Duel.SAVE);
        c.duel.tick(side);
    }
}
