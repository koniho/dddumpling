package com.dddumpling.game;

import static com.dddumpling.game.DuelHand.*;
import static com.dddumpling.game.DuelScreen.*;

/** A single large, direct action above the keys. Keep help where the gesture actually starts. */
final class DuelPrompts extends Draw {
    private DuelPrompts() {}
    private static final String[] HINT={"MATCH THE KEYS","TAP THE BAO!","SLICE THE SLIME!","PULL THE RED GLOB",
            "SHAKE SIDE TO SIDE","SPREAD TWO FINGERS","TRACE THE LOOP","BOTH KEYS AT ONCE","ALTERNATE KEYS","SLIDE THE BASKET"};
    static void draw(Painter p,GameCore c,DuelHand a,float t) {
        Duel d=c.duel;
        DuelBoard b=d.board;
        float u=b.unit,h=b.h,w=b.w;
        boolean lid=a.kind==STEAM && a.step==a.goal;
        String hint=lid?"SWIPE THE LID UP":a.kind==PAIR && a.count==2?"TAP BOTH KEYS":HINT[a.kind];
        if(d.lastPull)hint="TAP TO WIN!";
        if(a.wrong>0)hint="TRY AGAIN!";
        boolean bonus=!d.lastPull && a.combo>=4;
        boolean compact=bonus && a.count==6;
        if(a.transition==0) {
            switch(a.kind) {
                case MATCH:case PAIR:word(p,b,a,t);break;
                case TAP:bao(p,b,a,t);break;
                case CUT:cut(p,b,a,t);break;
                case DRAG:case SHAKE:case SPLIT:slime(p,b,a,t);break;
                case TRACE:trace(p,b,a,t);break;
                case STEAM:steamer(p,b,a,t,lid);break;
                case CATCH:catchBao(p,b,a,t);break;
            }
        }
        // Keys, instructions and the award always read above flying droplets and ribbons.
        a.fx.draw(p,c,b);
        float line=h*.695f;
        p.line(b.cx-b.span*.427f,line,b.cx+b.span*.427f,line,0x99202138,u*.013f);
        float left=1-a.progress();
        if(left>0)p.line(b.cx-b.span*.427f,line,b.cx+b.span*.427f*(2*left-1),line,
                left<.24f?ROSE:color(a.side),u*.009f);
        boolean active=a.keys() && a.transition==0;
        Painter deck=active?p:new OpacityPainter(p,.32f);
        for(int i=0;i<a.count;i++) {
            int g=a.glyph(i);
            float x=b.keyX(a.count,i),y=b.keyY(a.count,i),r=b.keyR(a.count);
            boolean wanted=active && (a.kind==PAIR && a.first<0 && (g==a.word[0] || g==a.word[1]) || g==a.wanted());
            boolean help=wanted && (a.count==2 || a.kind==STEAM || a.kind==PAIR || a.time>2.3f);
            float press=a.flashes[g];
            int tint=Skins.keyColor(deck,g);
            if(press>.02f)tint=Glyph.mix(tint,a.wrong>0?ROSE:Glyph.cycle(t*9+g*.13f),press*.9f);
            r*=1-.05f*press;
            if(help)deck.strokePoly(Glyph.hex(x,y,r*1.13f),fadeBy(INK,.83f+.17f*(float)Math.sin(t*8)),r*.085f);
            Renderer.keyPlate(deck,x,y,r,tint,press,1,false);
            if(a.slimed>0)DuelSplat.coat(deck,a,x,y+r*.54f,r*.78f,g,t,press);
            Renderer.keyFriend(deck,g,x,y,r,tint,press);
        }
        if(a.transition>0)pop(p,d,a,t);
        else callout(p,hint,b.cx-(compact?w*.066f:0),h*.244f,u*.043f,b.span*(compact?.76f:.91f),a.wrong>0?ROSE:INK);
        if(compact)literal(p,"X"+a.multiplier(),w*.91f,h*.244f,u*.045f,w*.135f,GOLD);
        if(a.count!=6) {
            float mid=w*.5f;
            if(bonus) {
                literal(p,"X"+a.multiplier(),mid,h*.837f,u*.045f,w*.13f,GOLD);
                label(p,"COMBO",mid,h*.907f,u*.025f,w*.135f,INK);
            } else Trinket.drawReacting(p,a.who,mid,h*.862f,u*.061f,t,1,a.pop>0?5:8,0);
        }
        if(d.robot(a.side))label(p,"CPU",w*.5f,h*.966f,u*.029f,w*.21f,INK_DIM);
    }

    private static void tile(Painter p,int glyph,float x,float y,float r,boolean head,boolean done,float t) {
        int tint=Skins.keyColor(p,glyph);
        float[] shape=Glyph.hex(x,y,r);
        p.fillPoly(shape,Glyph.withAlpha(tint,done?26:head?52:30));
        p.strokePoly(shape,Glyph.withAlpha(tint,done?58:head?165:88),r*.075f);
        float wobble=(float)Math.sin(t*3.1f+glyph*.7f);
        Kawaii.draw(p,glyph,x,y,r*.60f*(1+.045f*wobble),done?Glyph.withAlpha(Glyph.mix(tint,INK_DIM,.42f),180):tint,
                1-.05f*wobble,done?1:head?.4f:.1f);
        if(head && !done) {
            p.strokePoly(shape,fadeBy(INK,.66f+.18f*(float)Math.sin(t*7)),r*.12f);
            caret(p,x,y,r,Glyph.withAlpha(INK,225));
        }
    }
    private static void word(Painter p,DuelBoard b,DuelHand a,float t) {
        boolean pair=a.kind==PAIR;
        float y=pair?b.cy:a.wordY(b),r=Math.min(b.h*.083f,b.span*.089f);
        float step=pair?b.span*.395f:r*2.48f;
        float left=b.cx-step*(a.goal-1)*.5f;
        if(pair) {
            int g=a.word[0],other=a.word[1];
            LinkedPairArt.clasp(p,g,other,Skins.keyColor(p,g),Skins.keyColor(p,other),
                    left+r,y,left+step-r,y,r,a.first<0?0:.65f,t);
        }
        for(int i=0;i<a.goal;i++) {
            float x=left+step*i;
            boolean done=pair?i==a.first:i<a.step,head=pair || i==a.step;
            tile(p,a.word[i],x,y,r*(done?.70f:head?1f:.85f),head,done,t);
        }
    }

    private static void pips(Painter p,DuelBoard b,DuelHand a) {
        for(int i=0;i<a.goal;i++)
            p.fillCircle(b.cx+(i-(a.goal-1)*.5f)*b.unit*.046f,b.h*.648f,b.unit*.013f,
                    i<a.step?GOLD:0x668F8AB1);
    }
    private static void bao(Painter p,DuelBoard b,DuelHand a,float t) {
        float x=b.cx,y=b.cy,r=Math.min(b.span*.131f,b.h*.135f);
        p.fillEllipse(x,y+r*.84f,r,r*.158f,0x68130D26);
        p.strokeCircle(x,y,r*1.17f,fadeBy(GOLD,.55f),r*.05f);
        Kawaii.draw(p,0,x,y,r,Glyph.COLOR[0],1+.32f*a.pop,.55f+a.pop*.43f);
        if(a.time>1.1f)Renderer.touchHint(p,x+r*.63f,y+r*.33f,r*.36f,-.67f,.89f,t);
        pips(p,b,a);
    }
    private static void cut(Painter p,DuelBoard b,DuelHand a,float t) {
        float y=b.cy,r=Math.min(b.span*.079f,b.h*.094f);
        p.line(b.edge(-1),y,b.edge(1),y,0x77FFEF97,r*.087f);
        for(int i=0;i<3;i++) {
            int col=Glyph.COLOR[i==0?4:i==1?5:1];
            if((a.cutMask&(1<<i))==0) {
                SlimeFightScreen.glob(p,b.cutX(i),y,r,col);
                Kawaii.draw(p,Kawaii.SQUISHY,b.cutX(i),y,r*.625f,col,1,.8f);
            } else DuelSplat.puddle(p,a,b.cutX(i),y+r*.31f,r,col,t*4+i);
        }
        for(int i=-1;i<=1;i+=2)arrow(p,b.edge(i),y,i,0,r*.36f,GOLD);
        if(a.drag>=0) {
            Renderer.blade(p,a.downX,a.downY,a.x,a.y,r*.58f,a.step,t,1);
        } else {
            float slide=t==0?1:(float)Math.cos(a.time*Math.PI/1.25f);
            Renderer.touchHint(p,b.cx-slide*b.span*.315f,y,r*.5f,-.3f,.77f,t);
        }
    }
    private static void slime(Painter p,DuelBoard b,DuelHand a,float t) {
        int tint=a.kind==SPLIT?0xFFB895FF:0xFF68E1AD;
        float r=Math.min(b.span*.061f,b.h*.07f),y=b.cy;
        if(a.kind==SHAKE) {
            float x=a.drag<0?b.cx:Math.max(b.cx-b.span*.26f,Math.min(b.cx+b.span*.26f,a.x));
            float size=Math.min(b.span*.146f,b.h*.14f);
            Trinket.drawReacting(p,Collect.bossPrize(Boss.MUSHROOM),x,y,size*(1+.1f*a.pop),t,1,
                    a.drag<0?8:Trinket.WORKING,a.direction*.15f);
        } else Slime.draw(p,a.slime,t,tint,a.kind==DRAG?-1:Kawaii.DUMPLING,.8f,1);
        if(a.kind==DRAG) {
            float x=a.drag>=0?a.x:b.cx,gy=a.drag>=0?Math.min(b.h*.64f,Math.max(b.h*.33f,a.y)):y;
            SlimeFightScreen.glob(p,x,gy,r,0xFFFF4663);
            p.fillCircle(x-r*.28f,gy-r*.35f,r*.137f,INK);
        }
        for(int i=-1;i<=1;i+=2) {
            float x=b.edge(i);
            if(a.kind!=SHAKE || i==a.direction) {
                arrow(p,x,y,i,0,r*.44f,GOLD);
                arrow(p,x-r*.64f*i,y,i,0,r*.44f,fadeBy(GOLD,.55f));
            }
            if(a.kind==SPLIT) {
                float cycle=t==0?.45f:a.time%1.38f;
                float fade=a.second>=0?1:panelTravel(cycle/.13f)*(1-panelTravel((cycle-1.12f)/.24f));
                float hx=a.second<0?b.cx+i*b.span*(.098f+.127f*panelTravel((cycle-.2f)/.83f)):i<0?a.x:a.x2;
                float hy=a.second<0?y:i<0?a.y:a.y2;
                p.strokeCircle(hx,hy,r*.56f,fadeBy(INK,fade),r*.105f);
                if(a.second<0)Renderer.touchHint(p,hx,hy,r*.47f,-i*.45f,.86f*fade,t);
            }
        }
        if(a.kind==SHAKE)pips(p,b,a);
    }

    private static void trace(Painter p,DuelBoard b,DuelHand a,float t) {
        float r=b.traceR();
        TraceGesture path=a.trace;
        RainbowCatArt.traceGuide(p,path,0,b.cx,b.cy,r,r*.53f,t,0,path.start,path.travel);
        Trinket.drawReacting(p,a.who,b.cx,b.cy,r*.425f,t,1,8,0);
    }

    private static void basket(Painter p,float x,float y,float r,float flash) {
        Basket.back(p,x,y,y+r*.56f,r,r*.21f,r*.94f,BAMBOO,flash,1);
        Basket.front(p,x,y,y+r*.56f,r,r*.21f,r*.94f,BAMBOO,flash,1);
    }
    private static void steamer(Painter p,DuelBoard b,DuelHand a,float t,boolean lid) {
        float x=b.cx,h=b.h,r=Math.min(h*.151f,b.span*.155f),y=h*.556f;
        float steam=t>0?(float)a.step/a.goal:0;
        Basket.steam(p,x,y,r,r*1.04f,t,steam,a.pop,1,false);
        basket(p,x,y,r,a.pop);
        float lift=lid?r*.16f*(1+(float)Math.sin(t*8)):0;
        if(lid && a.drag>=0)lift=Math.max(0,a.downY-a.y);
        Basket.lid(p,x,y-lift,r,r*.21f,BAMBOO,1);
        Basket.steam(p,x,y,r,r*.81f,t,steam,a.pop,.84f,true);
        if(lid) {
            for(int i=0;i<2;i++)arrow(p,x,y-r*(.99f+.34f*i),0,-1,r*.21f,GOLD);
        } else {
            for(int i=0;i<2;i++)tile(p,a.word[i],x+(i==0?-1:1)*r*.78f,h*.414f,r*.415f,i==a.step%2,false,t);
            pips(p,b,a);
        }
    }
    private static void catchBao(Painter p,DuelBoard b,DuelHand a,float t) {
        float x=b.basketX(a.direction),y=b.railY(),r=b.span*.113f;
        p.line(b.basketX(-1),y,b.basketX(1),y,0x669ADCCD,r*.14f);
        p.strokeCircle(x,y,r*.40f,GOLD,r*.08f);
        float fall=a.progress();
        Trinket.drawReacting(p,0,x,b.h*(.382f+.154f*fall),r*.72f,t,1,8,0);
        arrow(p,b.cx+a.direction*b.span*.19f,y,a.direction,0,r*.225f,GOLD);
        basket(p,b.basketX(a.basket),y,r,0);
    }

    private static void pop(Painter p,Duel d,DuelHand a,float t) {
        DuelBoard b=d.board;
        float f=Math.max(0,a.transition-(d.phase==Duel.SETTLE?d.age:0))/POP,u=b.unit,x=b.cx,y=b.cy;
        if(f<=0)return;
        boolean tier=!a.missed && a.comboTier(d);
        if(t>0) {
            y-=u*.043f*(1-f);
            if(tier)FastEnemies.rainbowBurst(p,x,y,u*.033f,a.number,1-f);
        }
        String msg=a.missed?"OOPS!":"+"+a.earned;
        float size=u*(.068f+(t>0?.018f*f:0)+(tier?.01f:0));
        callout(p,msg,x,y,size,b.span*.76f,a.missed?ROSE:GOLD);
    }
}
