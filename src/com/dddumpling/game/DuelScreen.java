package com.dddumpling.game;

/** Two views of one table, each readable right side up. */
final class DuelScreen extends Draw {
    private DuelScreen() {}
    private static final int PEACH=0xFFFFAC86,MINT=0xFF78F2C8,DEEP=0xFF17152E;
    private static final int SLIME=0xFFA2EA52;
    private static final String[] HELP={"4 keys","2 keys + hints","6 keys + longer words"};
    private static final int[] SKY={0xFF172F44,BG,0xFF38213F};
    private static final float[] STOPS={0,.5f,1};
    static int color(int side) {return side==0?PEACH:MINT;}

    static void preview(Painter p,GameCore c,Layout L,float fade) {
        if(fade<=0)return;
        if(fade<1)p=new OpacityPainter(p,fade);
        float w=L.w,x=w*.5f,y=LandPicker.cardY(L)+L.unit*1.3f,t=c.cloudUi.reduceMotion?0:c.clock;
        float r=Math.min(w*.095f,L.h*.048f);
        for(int i=0;i<2;i++) {
            float ax=x+(i==0?-1:1)*w*.194f,hop=Math.max(0,(float)Math.sin(t*3+i*3.14f));
            Trinket.drawReacting(p,i==0?0:Collect.bossPrize(Boss.SLIME),ax,y-r*.15f*hop,r,t,1,8,i==0?.12f:-.12f);
        }
        TimeAttackVersus.letters(p,x,y,r*.79f,t,1,1,c.cloudUi.reduceMotion);
    }

    static void draw(Painter p,GameCore c,Layout L) {
        Duel d=c.duel;DuelBoard b=d.board;
        b.size(L,d.lastPull);
        float t=c.cloudUi.reduceMotion?0:d.clock;
        boolean live=d.phase==Duel.PLAY || d.phase==Duel.SETTLE;
        p.verticalGradient(0,0,L.w,L.h,SKY,STOPS);
        SlimeHills.scenery(p,c,L,live?.45f:.56f);
        if(c.paused)p.fillRect(0,0,L.w,L.h,0xEA171329);
        if(!c.paused && (live || d.phase==Duel.VERSUS))d.rope.draw(p,d,L,c.cloudUi.reduceMotion);
        for(int side=0;side<2;side++) {
            p.save();
            if(side==1)p.halfTurn(L.w,L.h);
            p.translate(0,L.h*.5f);p.clipRect(0,0,L.w,L.h*.5f);
            DuelHand a=d.hand[side],r=d.hand[1-side];
            if(c.paused)paused(p,d,a);
            else if(d.phase==Duel.SETUP)lobby(p,d,a,t);
            else if(d.phase==Duel.RESULT)result(p,d,a,r,t);
            else {
                // The first visible key must already accept touches from either end.
                if(live) {
                    float show=d.phase==Duel.PLAY && t>0?.4f+.6f*panelTravel(d.age/.12f):1;
                    play(show<1?new OpacityPainter(p,show):p,c,a,r,t);
                } else DuelRope.introduction(p,d,a,c.cloudUi.reduceMotion,1-d.versus.exit());
                if(!d.robot(side) && d.phase!=Duel.SETTLE)pauseIcon(p,b);
            }
            p.restore();
        }
        if(d.phase==Duel.PLAY && !c.paused)
            for(DuelHand a:d.hand)if(a.incoming>0)glob(p,d,L,a,t);
    }

    private static void glob(Painter p,Duel d,Layout L,DuelHand a,float t) {
        DuelBoard b=d.board;
        float f=1-a.incoming/a.shotTime();
        float w=b.w,x=b.splatX(),y=b.splatY()*f;
        if(f<0) {
            if(t==0)return;
            float travel=Math.min(1,-f*a.shotTime()/DuelHand.FLIGHT);
            x+=(w-2*x)*travel*travel;
            y=-travel*b.splatY();
        }
        p.save();
        if(a.side==1)p.halfTurn(L.w,L.h);
        y+=L.h*.5f;
        float r=b.unit*.052f;
        if(a.rebound)Renderer.rainbowRing(p,x,y,r*1.69f,r*.104f,1);
        SlimeFightScreen.glob(p,x,y,r,SLIME);
        Kawaii.draw(p,Kawaii.BLOB,x,y,r*.68f,SLIME,1+.1f*(float)Math.sin(t*13),.55f);
        p.restore();
    }

    static void label(Painter p,String text,float x,float y,float size,float width,int color) {
        String value=Localization.text(text);
        float fit=Localization.fit(value,size,width);
        p.literalText(value,x,y+fit*.36f,fit,color,Painter.CENTER,true);
    }
    static void literal(Painter p,String value,float x,float y,float size,float width,int color) {
        float fit=Localization.fit(value,size,width);
        p.literalText(value,x,y+fit*.36f,fit,color,Painter.CENTER,true);
    }
    static void arrow(Painter p,float x,float y,float dx,float dy,float r,int color) {
        p.polyline(new float[]{x-r*(dx+dy),y-r*(dy-dx),x,y,x-r*(dx-dy),y-r*(dy+dx)},color,r*.42f);
    }
    private static void button(Painter p,float x,float y,float rx,float ry,String text,int tint,boolean cycle) {
        int base=tint==0?0xFF393455:tint;
        float[] shape=pill(x,y,rx,ry,18);
        p.fillPoly(pill(x,y+ry*.15f,rx,ry,18),Glyph.mix(base,DEEP,.57f));
        p.fillPoly(shape,base);
        p.strokePoly(shape,tint==0?0x806E699E:0x88FFFFFF,ry*.055f);
        int ink=tint==0?INK:DEEP;
        if(cycle)arrow(p,x+rx-ry*.68f,y,1,0,ry*.25f,ink);
        label(p,text,x-(cycle?ry*.21f:0),y,ry*(cycle?.63f:.7f),2*rx-ry*(cycle?1.9f:1.05f),ink);
    }
    private static void lobby(Painter p,Duel d,DuelHand a,float t) {
        DuelBoard b=d.board;
        float w=b.w,h=b.h,u=b.unit,mid=w*.5f;
        int side=a.side,col=color(side);
        label(p,"HEAD TO HEAD",mid,h*.088f,u*.069f,w*.83f,INK);
        label(p,"Pull the bao to your basket!",mid,h*.176f,u*.039f,w*.92f,GOLD);
        boolean tapGuard=a.level==DuelHand.LITTLE && !d.robot(side);
        label(p,tapGuard?"Tap SPLAT to throw or block!":"Tap SPLAT. Swipe up to block!",mid,h*.245f,u*.034f,w*.92f,SLIME);
        float cx=w*.199f,cy=h*.507f,r=Math.min(w*.123f,h*.127f);
        p.fillEllipse(cx,cy+r*.88f,r*.95f,r*.14f,0x5506001C);
        p.fillCircle(cx,cy,r*1.24f,fadeBy(col,.11f));
        p.strokeCircle(cx,cy,r*1.23f,fadeBy(col,.38f),u*.005f);
        float bounce=t==0?0:(float)Math.sin(Math.PI*a.selectPulse/.25f);
        Trinket.drawReacting(p,a.who,cx,cy-r*(.07f*(float)Math.sin(t*3)+.17f*bounce),r*(1+.11f*bounce),t,1,a.ready?5:8,0);
        if(!d.robot(side))for(int i=-1;i<=1;i+=2)
            arrow(p,cx+i*w*.155f,cy,i,0,u*.0135f,col);
        p.fillPoly(pill(cx,h*.352f,u*.073f,u*.032f,12),col);
        label(p,d.player(side),cx,h*.352f,u*.039f,u*.116f,DEEP);
        Collect.name(p,a.who,cx,h*.716f,Localization.fit(Collect.NAME[a.who],u*.039f,w*.31f),INK,Painter.CENTER,true);
        if(d.robot(side)) {
            label(p,Duel.OPPONENTS[d.cpu],w*.666f,h*.448f,u*.054f,w*.54f,INK);
            label(p,"READY!",w*.666f,h*.589f,u*.06f,w*.51f,col);
            return;
        }
        button(p,w*.668f,h*.380f,w*.276f,h*.066f,Duel.OPPONENTS[d.cpu],0,true);
        button(p,w*.668f,h*.552f,w*.276f,h*.066f,DuelHand.LEVELS[a.level],col,true);
        label(p,HELP[a.level],w*.668f,h*.685f,u*.034f,w*.56f,INK);
        button(p,w*.184f,h*.85f,w*.132f,h*.071f,"EXIT",0,false);
        button(p,w*.644f,h*.85f,w*.303f,h*.079f,a.ready?"WAITING...":"READY!",a.ready?col:GOLD,false);
    }

    private static void pauseIcon(Painter p,DuelBoard b) {
        float x=b.w*.929f,y=b.h*.123f,r=b.unit*.045f;
        p.fillCircle(x,y,r,BG_HI);
        for(int i=-1;i<=1;i+=2)p.line(x+i*r*.221f,y-r*.353f,x+i*r*.221f,y+r*.353f,GOLD,r*.24f);
    }

    private static void paused(Painter p,Duel d,DuelHand a) {
        DuelBoard b=d.board;
        float w=b.w,h=b.h;
        label(p,"PAUSED",w*.5f,h*.12f,b.unit*.083f,w*.79f,INK);
        label(p,d.lastPull?"TAP TO WIN!":"Lead by 200 or win at the bell!",w*.5f,h*.232f,b.unit*.042f,w*.92f,color(a.side));
        label(p,"Quick combos pull harder!",w*.5f,h*.309f,b.unit*.037f,w*.92f,INK);
        if(!d.lastPull) {
            label(p,a.count==2?"Tap early to send it back!":"Swipe up early to send it back!",w*.5f,h*.382f,b.unit*.036f,w*.92f,INK);
            label(p,"Slimed? Half pulls, double recharge!",w*.5f,h*.454f,b.unit*.036f,w*.94f,SLIME);
        }
        if(d.robot(a.side))return;
        button(p,w*.5f,h*.6f,w*.32f,h*.076f,"RESUME",GOLD,false);
        button(p,w*.5f,h*.805f,w*.32f,h*.07f,"END MATCH",0,false);
    }

    private static void result(Painter p,Duel d,DuelHand a,DuelHand rival,float t) {
        DuelBoard b=d.board;
        float w=b.w,h=b.h,u=b.unit,cx=w*.5f;
        boolean won=d.winner==a.side,tie=d.winner<0;
        int col=color(a.side);
        if(won && t>0) {
            BossVictory.confetti(p,cx,h*.34f,u*.168f,t*7,1,Boss.SLIME,false);
            FastEnemies.rainbowBurst(p,cx,h*.34f,u*.051f,1,d.age/.86f);
        }
        String message=tie?"DRAW!":won?(d.robot(a.side)?"CPU WINS!":"YOU WIN!"):"GOOD GAME!";
        label(p,message,cx,h*.132f,u*.081f,w*.87f,won?GOLD:INK);
        float pop=t==0?0:(float)Math.sin(Math.min(1,d.age/.45f)*Math.PI);
        Trinket.drawReacting(p,a.who,cx,h*.348f-u*.018f*pop,h*(.124f+.018f*pop),t,1,won?5:8,0);
        if(won && t>0)BossVictory.confetti(p,cx,h*.35f,u*.14f,t*7,.72f,Boss.SLIME,true);
        label(p,"HEAD TO HEAD",cx,h*.521f,u*.039f,w*.74f,col);
        literal(p,a.score+"  -  "+rival.score,cx,h*.610f,u*.071f,w*.75f,INK);
        literal(p,Localization.format("WINS {0} - {1}",a.wins,rival.wins),cx,h*.708f,u*.034f,w*.75f,GOLD);
        if(d.robot(a.side))return;
        button(p,w*.19f,h*.856f,w*.145f,h*.069f,"SETUP",0,false);
        button(p,w*.655f,h*.856f,w*.298f,h*.078f,a.ready?"WAITING...":"REMATCH",a.ready?col:GOLD,false);
    }

    private static void play(Painter p,GameCore c,DuelHand a,DuelHand rival,float t) {
        Duel d=c.duel;DuelBoard b=d.board;
        float w=b.w,h=b.h,u=b.unit;
        DuelPrompts.draw(p,c,a,t);
        if(!d.lastPull && d.phase==Duel.PLAY)attack(p,b,a,t);
        for(int i=0;i<2;i++) {
            DuelHand seat=i==0?a:rival;
            float bounce=t==0?0:seat.fx.scorePulse;
            literal(p,Integer.toString(seat.score),w*(i==0?.251f:.749f),h*.134f,u*(.053f+.013f*bounce),w*.184f,color(seat.side));
        }
        int seconds=(int)Math.ceil(d.remaining);
        float beat=seconds<=5 && t>0?1-(seconds-d.remaining):0;
        float x=w*.088f,y=h*.115f,r=u*.054f;
        int tint=seconds<=5?ROSE:GOLD;
        p.fillCircle(x,y,r,DEEP);
        p.strokeCircle(x,y,r,0x65645B83,r*.08f);
        p.arc(x,y,r,r,-90,360*d.remaining/(d.lastPull?Duel.OVERTIME:Duel.ROUND),tint,r*.08f);
        literal(p,Integer.toString(seconds),x,y,u*(.05f+.01f*beat),w*.09f,tint);
    }

    private static void attack(Painter p,DuelBoard b,DuelHand a,float t) {
        float x=b.splatX(),y=b.splatY(),h=b.h,u=b.unit,r=u*.064f;
        boolean danger=a.incoming>0,ready=a.charged(),sticky=a.slimed>0;
        if(danger) {
            float[] lane=pageShape(x-r,h*.242f,x+r,h*.628f,r);
            p.fillPoly(lane,0x9A6D274F);
            p.strokePoly(lane,a.guardReady?GOLD:ROSE,u*.006f);
            if(a.count==2)Renderer.touchHint(p,x,y,u*.042f,-.68f,.96f,t);
            else for(int i=0;i<3;i++)
                arrow(p,x,h*(.405f+.072f*i-.068f*(t*2%1)),0,-1,u*.023f,INK);
            label(p,a.count==2?"TAP!":"BLOCK!",x,h*.66f,u*.034f,b.w*.17f,INK);
            return;
        }
        if(a.hitFlash>0 && t>0)SlimeFightScreen.splat(p,x,y,r*1.55f,SLIME,a.hitFlash/.6f,a.hits+8);
        p.fillCircle(x,y,r*1.11f,DEEP);
        p.strokeCircle(x,y,r,0x78555C77,r*.12f);
        if(ready) {
            SlimeFightScreen.glob(p,x,y,r,SLIME);
            Kawaii.draw(p,Kawaii.BLOB,x,y,r*.76f,SLIME,1+.07f*(float)Math.sin(t*9),.8f);
        } else {
            p.arc(x,y,r,r,-90,360*(1-a.cooldown/DuelHand.COOLDOWN),sticky?GOLD:SLIME,r*.13f);
            literal(p,Integer.toString((int)Math.ceil(a.cooldown)),x,sticky?y-r*.22f:y,u*(sticky?.044f:.055f),r*1.5f,INK);
            if(sticky)literal(p,"2X",x,y+r*.48f,u*.027f,r*1.4f,GOLD);
        }
        label(p,"SPLAT!",x,h*.66f,u*.034f,b.w*.166f,ready?SLIME:INK_DIM);
        if(a.parryFlash>0)label(p,a.returned?"BACK!":"SAVE!",x,h*.402f,u*.04f,b.w*.17f,GOLD);
        else if(sticky) {
            label(p,"SLIMED!",x,h*.318f,u*.035f,b.w*.172f,SLIME);
            literal(p,"1/2",x,h*.388f,u*.046f,b.w*.15f,INK);
            p.line(x-r,h*.44f,x+r,h*.44f,DEEP,u*.013f);
            p.line(x-r,h*.44f,x-r+2*r*a.slimed/a.slimeTime(),h*.44f,SLIME,u*.009f);
        } else if(ready)Renderer.touchHint(p,x+r*.16f,y-r*.88f,u*.037f,-1.38f,.9f,t);
    }
}
