package com.dddumpling.game;

import static com.dddumpling.game.DuelScreen.*;

/** One blob travels from a hand, down the opponent's lane and onto the keys. */
final class DuelSplat extends Draw {
    private static final int SHADE=0xFF355C3A, LIME=0xFF8EE936;
    private DuelSplat() {}

    // Use the hills' soft outline for the airborne jelly and the puddles it leaves.
    private static void jelly(Painter p,DuelHand a,float x,float y,float rx,float ry,float phase,int tint,float fade) {
        float[] contour=a.fx.jelly[0];
        SlimeHills.jelly(p,contour,x,y+ry*.07f,rx,ry,phase,fadeBy(Glyph.mix(tint,SHADE,.68f),fade));
        SlimeHills.jelly(p,contour,x,y-ry*.04f,rx*.97f,ry*.93f,phase,fadeBy(tint,fade));
        p.fillEllipse(x-rx*.32f,y-ry*.54f,rx*.24f,ry*.13f,fadeBy(0xB6FFFFFF,fade));
        p.fillEllipse(x+rx*.26f,y+ry*.52f,rx*.39f,ry*.16f,fadeBy(0x46FFFFFF,fade));
    }

    static void puddle(Painter p,DuelHand a,float x,float y,float r,int tint,float phase) {
        jelly(p,a,x,y,r*.86f,r*.26f,phase,tint,.89f);
        p.fillEllipse(x+r*.78f,y-r*.28f,r*.127f,r*.083f,fadeBy(tint,.74f));
    }

    static void coat(Painter p,DuelHand a,float x,float y,float r,int seed,float t,float press) {
        float age=a.slimeTime()-a.slimed;
        float drip=t==0?.41f:age/a.slimeTime();
        float spread=t==0?1:panelTravel((age-.018f*(seed%4))/.14f);
        if(spread<=0)return;
        float phase=seed*2.3f+t*3,fade=1-panelTravel((drip-.76f)/.24f);
        int tint=Glyph.mix(LIME,GOLD,press);
        r*=spread;y+=r*.19f*drip*drip;
        for(int i=-1;i<=1;i+=2) {
            float dx=x+r*(i*.49f+.13f*(float)Math.cos(seed+i));
            float depth=r*(.32f+.22f*hash(seed+i+8)+.24f*drip+.055f*(float)Math.sin(phase+i));
            float w=r*(i<0?.129f:.097f);
            p.line(dx,y,dx,y+depth,fadeBy(tint,fade),w*1.65f);
            p.fillEllipse(dx,y+depth,w,w*1.36f,fadeBy(tint,fade));
            p.fillEllipse(dx-w*.22f,y+depth-w*.32f,w*.34f,w*.41f,fadeBy(0xADFFFFFF,fade));
        }
        jelly(p,a,x,y,r,r*(.385f-.09f*drip),phase,tint,fade);
    }

    private static void glob(Painter p,DuelHand a,float x,float y,float r,float t,float squash,boolean back) {
        float rx=r*squash,ry=r/squash;
        if(back)SlimeHills.jelly(p,a.fx.jelly[0],x,y,rx*1.14f,ry*1.14f,t*6,GOLD);
        jelly(p,a,x,y,rx,ry,t*6,SLIME,1);
        Kawaii.draw(p,Kawaii.BLOB,x,y+r*.02f,r*.80f,SLIME,squash,.75f);
    }

    // Draw the crossing behind both players' prompts and clocks. A return starts at the save.
    static void flight(Painter p,Duel d,Layout L,float t) {
        DuelBoard b=d.board;
        for(DuelHand a:d.hand)if(a.incoming>a.shotTime()) {
            float f=Math.min(1,(a.incoming-a.shotTime())/DuelHand.FLIGHT);
            // Leave the thumb sideways, skim the rope between the scores, then drop into the lane.
            float arc=4*f*(1-f),height=panelTravel(panelTravel(f));
            float x=b.splatX()+(b.w-2*b.splatX())*(f+.18f*arc*(1-2*f));
            float y=L.h*.5f+b.laneY(0)*(1-height)-b.laneY(a.launchPoint)*height;
            float r=b.unit*(.052f-.016f*arc);
            p.save();
            if(a.side==1)p.halfTurn(L.w,L.h);
            glob(p,a,x,y,r,t,.97f+.15f*arc-.27f*arc*arc*arc,a.rebound);
            p.restore();
        }
    }

    private static void defend(Painter p,DuelBoard b,DuelHand a,float t,float r) {
        float h=b.h,x=b.splatX(),y=b.splatY(),u=b.unit;
        float[] lane=pageShape(x-r,h*.232f,x+r,h*.632f,r);
        p.fillPoly(lane,0xC943223F);
        p.strokePoly(lane,a.guardReady?GOLD:ROSE,u*.006f);
        if(a.count==2) {
            float show=t==0?1:1-panelTravel((a.laneProgress()-.46f)/.28f);
            Renderer.touchHint(p,x,y,u*.042f,-.68f,.96f*show,t);
        }
        else for(int i=0;i<4;i++) {
            float f=(i*.25f+t*.6f+.125f)%1;
            float fade=Math.min(1,Math.min(f,1-f)*7);
            arrow(p,x,h*(.557f-.266f*f),0,-1,u*.023f,fadeBy(INK,fade));
        }
        if(a.incoming<=a.shotTime() || t==0) {
            float f=a.laneProgress(),gy=b.laneY(t==0?0:f);
            glob(p,a,x,gy,u*.052f,t,t==0?1:.97f-.065f*f,a.rebound);
            if(t==0)p.arc(x,gy,r,r,-90,360*(1-f),GOLD,r*.10f);
        }
        callout(p,a.count==2?"TAP!":"BLOCK!",x,h*.66f,u*.034f,b.w*.17f,INK);
        if(a.parryFlash>0 || a.slimed>0)
            callout(p,a.parryFlash>0?(a.returned?"BACK!":"SAVE!"):"SLIMED!",x,h*.207f,u*.034f,b.w*.17f,
                    a.parryFlash>0?GOLD:SLIME);
    }

    static void control(Painter p,DuelBoard b,DuelHand a,float t) {
        float x=b.splatX(),y=b.splatY(),h=b.h,u=b.unit,r=u*.064f;
        boolean ready=a.charged(),sticky=a.slimed>0;
        if(a.incoming>0) {defend(p,b,a,t,r);return;}
        float hit=t==0?0:a.hitFlash/.60f;
        if(hit>0) {
            float spread=panelTravel((1-hit)*4);
            jelly(p,a,x+r*.41f*spread,y,r*(1+.68f*spread),r*(1-.25f*spread),t*4,LIME,hit);
        }
        if(ready) {
            glob(p,a,x,y,r,t,1+.068f*(float)Math.sin(t*8),false);
        } else {
            p.fillCircle(x,y,r*1.11f,DEEP);
            p.strokeCircle(x,y,r,0x78555C77,r*.12f);
            p.arc(x,y,r,r,-90,360*(1-a.cooldown/DuelHand.COOLDOWN),sticky?GOLD:SLIME,r*.13f);
            literal(p,Integer.toString((int)Math.ceil(a.cooldown)),x,sticky?y-r*.22f:y,u*(sticky?.044f:.055f),r*1.5f,INK);
            if(sticky)literal(p,"2X",x,y+r*.48f,u*.030f,r*1.4f,GOLD);
        }
        callout(p,"SPLAT!",x,h*.66f,u*.034f,b.w*.166f,ready?SLIME:INK_DIM);
        if(a.parryFlash>0)callout(p,a.returned?"BACK!":"SAVE!",x,h*.402f,u*.04f,b.w*.17f,GOLD);
        else if(sticky) {
            callout(p,"SLIMED!",x,h*.318f,u*.035f,b.w*.172f,SLIME);
            literal(p,"1/2",x,h*.388f,u*.046f,b.w*.15f,INK);
            p.line(x-r,h*.44f,x+r,h*.44f,DEEP,u*.013f);
            p.line(x-r,h*.44f,x-r+2*r*a.slimed/a.slimeTime(),h*.44f,SLIME,u*.009f);
        } else if(ready)Renderer.touchHint(p,x+r*.16f,y-r*1.20f,u*.037f,-1.38f,.9f,t);
    }
}
