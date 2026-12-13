package com.dddumpling.game;

import java.util.ArrayList;
import java.util.Random;

/** Normal play effects in seat-local coordinates, with a purely cosmetic RNG. */
final class DuelEffects {
    private final ArrayList<GameCore.Particle> particles=new ArrayList<>();
    private final ArrayList<GameCore.Shot> shots=new ArrayList<>();
    private final Random random=new Random();
    final NinjaSlashes slashes=new NinjaSlashes();
    final float[][] jelly={new float[66],new float[66]};
    float scorePulse,force,thump;

    void scored(float speed) {scorePulse=1;force=speed;}

    void reset(long seed) {
        random.setSeed(seed);particles.clear();shots.clear();
        slashes.clear();scorePulse=force=thump=0;
    }
    void update(DuelBoard b,float dt) {
        scorePulse=Math.max(0,scorePulse-dt*2);
        thump=Math.max(0,thump-dt*3.6f);
        slashes.update(dt);Fx.updateParticles(particles,dt);
        for(int i=shots.size()-1;i>=0;i--) {
            GameCore.Shot s=shots.get(i);
            s.t+=dt/s.dur;
            if(s.t>=1) {
                Fx.explode(particles,random,s.tx,s.ty,b.half.enemyR,12,Glyph.COLOR[s.glyph],1.3f);
                shots.remove(i);
            }
        }
    }
    void burst(DuelBoard b,float x,float y,int color,int count) {
        Fx.explode(particles,random,x,y,b.unit*.066f,count,color,Fx.CLEAR_SPREAD);
    }
    void spray(DuelBoard b,float x,float y,float dx,float dy,boolean big) {
        SlimeSpray.emit(particles,random,x,y,dx,dy,b.unit*.036f,big);
    }
    void press(DuelBoard b,DuelHand a,int index,int glyph) {
        GameCore.Shot s=new GameCore.Shot();
        s.sx=b.keyX(a.count,index);s.sy=b.keyY(a.count,index);s.glyph=glyph;
        s.tx=b.cx;s.ty=b.cy;s.dur=GameCore.SHOT_TIME;
        if(a.kind==DuelHand.MATCH) {
            s.tx+=(a.step-(a.goal-1)*.5f)*Math.min(b.h*.083f,b.span*.089f)*2.48f;
            s.ty=a.wordY(b);
        } else if(a.kind==DuelHand.PAIR || a.kind==DuelHand.STEAM) {
            int side=glyph==a.word[0]?-1:1;
            if(a.kind==DuelHand.PAIR)s.tx+=side*b.span*.1975f;
            else {s.tx+=side*Math.min(b.h*.151f,b.span*.155f)*.78f;s.ty=b.h*.414f;}
        }
        shots.add(s);burst(b,s.sx,s.sy,Glyph.COLOR[glyph],7);
    }
    void draw(Painter p,GameCore c,DuelBoard b) {
        if(c.cloudUi.reduceMotion)return;
        slashes.draw(p,b.half);
        for(GameCore.Shot s:shots)Renderer.bullet(p,c,b.half,s.sx,s.sy,s.tx,s.ty,s.t,s.glyph,1);
        Renderer.particles(p,particles);
        for(GameCore.Particle q:particles)if(q.slime!=null)SlimeSpray.draw(p,q);
    }
}
