package com.dddumpling.game;

/** Two views of one table, each readable right side up. */
final class DuelScreen extends Draw {
    private DuelScreen() {}
    private static final int PEACH=0xFFFFAC86,MINT=0xFF78F2C8,DEEP=0xFF17152E;
    private static final String[] GOALS={"Most points in 45s wins.","Land 5 splats. Swipe up to block!","Pull the bao to your basket!"};
    private static final String[] TIPS={"Keep your combo for 2x and 3x points.",
            "Match, then squish to launch slime.","A match pulls 1. A squish pulls 2."};
    private static final String[] DETAILS={"A miss breaks the combo.","Swipe up early to send it back!","Get 8 pulls ahead to win!"};
    private static final String[] HELP={"4 keys","2 keys + hints","6 keys + longer words"};
    private static final int[] SKY={0xFF172F44,BG,0xFF38213F};
    private static final float[] STOPS={0,.5f,1};
    static int color(int side) {return side==0?PEACH:MINT;}

    static float entryY(Layout L) {return Math.min(L.h*.903f,L.h-L.padB-L.w*.092f);}
    static boolean available(GameCore c) {
        return (c.modes.visible(c) || TitleStart.visible(c)) && !c.starter.open && !c.updatePrompt.open
                && !c.wardrobe.screen.open && !c.onboarding.titleGuide && !c.cloudUi.open
                && c.landTravelFrom<0;
    }
    static boolean entryHit(GameCore c,Layout L,float x,float y) {
        return available(c) && Math.abs(x-L.w*.5f)<L.w*.366f && Math.abs(y-entryY(L))<L.w*.075f;
    }
    static void entry(Painter p,GameCore c,Layout L) {
        if(!available(c))return;
        float w=L.w,x=w*.5f,y=entryY(L),t=c.cloudUi.reduceMotion?0:c.clock;
        float[] shape=pill(x,y,w*.353f,w*.065f,18);
        p.fillPoly(pill(x,y+w*.009f,w*.353f,w*.065f,18),0xFF15102B);
        p.fillPoly(shape,0xFF3D2D60);
        p.strokePoly(shape,0xFF967BC1,w*.004f);
        for(int i=0;i<2;i++) {
            float ax=x+(i==0?-1:1)*w*.283f,hop=Math.max(0,(float)Math.sin(t*3+i*3.14f));
            p.fillCircle(ax,y,w*.052f,fadeBy(color(i),.22f));
            Trinket.drawReacting(p,i==0?0:Collect.bossPrize(Boss.SLIME),ax,y-w*.008f*hop,w*.047f,t,1,8,.4f);
        }
        label(p,"HEAD TO HEAD",x,y-w*.014f,w*.046f,w*.42f,INK);
        label(p,"2 PLAYERS OR CPU",x,y+w*.030f,w*.028f,w*.43f,GOLD);
    }

    static void draw(Painter p,GameCore c,Layout L) {
        Duel d=c.duel;DuelBoard b=d.board;
        b.size(L,d.rule);
        float t=c.cloudUi.reduceMotion?0:d.clock;
        boolean live=d.phase==Duel.PLAY || d.phase==Duel.SETTLE;
        p.verticalGradient(0,0,L.w,L.h,SKY,STOPS);
        SlimeHills.scenery(p,c,L,live?.45f:.56f);
        if(c.paused)p.fillRect(0,0,L.w,L.h,0xEA171329);
        if(live && !c.paused)arena(p,d,L,t);
        for(int side=0;side<2;side++) {
            p.save();
            if(side==1)p.halfTurn(L.w,L.h);
            p.translate(0,L.h*.5f);p.clipRect(0,0,L.w,L.h*.5f);
            DuelHand a=d.hand[side],r=d.hand[1-side];
            if(c.paused)paused(p,d,a);
            else if(d.phase==Duel.SETUP)lobby(p,d,a,t);
            else if(d.phase==Duel.RESULT)result(p,d,a,r,t);
            else {
                if(live || d.age>TimeAttackVersus.EXIT)play(p,c,a,r,t);
                if(d.phase==Duel.VERSUS)d.versus.matchup(p,c,b.half,L.h*.5f,a.who,r.who,d.player(side),d.player(1-side));
                if(!d.robot(side) && d.phase!=Duel.SETTLE)pauseIcon(p,b);
            }
            p.restore();
        }
        if(live && d.rule==Duel.SPLAT && !c.paused)
            for(DuelHand a:d.hand)if(a.incoming>0)glob(p,d,L,a,t);
    }

    /** Shared objects are placed once in phone coordinates. Each player reads their own numbers. */
    private static void arena(Painter p,Duel d,Layout L,float t) {
        DuelBoard b=d.board;
        float x=L.w*.5f,y=L.h*.5f,u=b.unit,r=Math.min(u*.095f,b.h*.105f);
        for(DuelHand a:d.hand) {
            p.save();
            if(a.side==1)p.halfTurn(L.w,L.h);
            float cx=b.w*.26f,pulse=t==0?0:a.fx.scorePulse;
            float hit=t==0?0:a.fx.thump;
            float radius=u*(.054f+.016f*pulse-.012f*hit);
            if(pulse>0)Renderer.rainbowRing(p,cx,y,radius*(1+1.2f*(1-pulse)),u*.007f,pulse);
            Trinket.drawReacting(p,a.who,cx,y+hit*u*.014f,radius,t,1,pulse>0?5:8,.5f);
            if(d.rule==Duel.TUG) {
                float by=y+b.h*.137f;
                Basket.back(p,x,by,by+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,0,1);
                Basket.front(p,x,by,by+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,0,1);
            }
            p.restore();
        }
        if(d.rule==Duel.TUG) {
            float pull=Math.max(-1,Math.min(1,d.tug/Duel.PULL));
            float py=y+b.h*.132f*pull;
            p.save();
            if(pull<0) {p.halfTurn(L.w,L.h);py=L.h-py;}
            float squash=t==0?1:1+Math.min(.27f,Math.abs(d.tugVelocity)*.012f);
            p.fillCircle(x,py,r*.70f,0x56FFCE4A);
            Kawaii.draw(p,0,x,py,r*.54f,Glyph.COLOR[0],squash,.85f);
            p.restore();
        } else {
            int tint=d.remaining<=5?ROSE:GOLD;
            p.fillCircle(x,y,r,DEEP);
            p.strokeCircle(x,y,r,0x65645B83,r*.08f);
            p.arc(x,y,r,r,-90,360*d.remaining/Duel.ROUND,tint,r*.08f);
        }
    }

    private static void glob(Painter p,Duel d,Layout L,DuelHand a,float t) {
        DuelBoard b=d.board;
        float f=1-a.incoming/a.shotTime();
        float w=b.w,h=b.h,x=w*.093f,y=h*.62f*f;
        if(f<0) {
            float travel=Math.min(1,-f*a.shotTime()/DuelHand.FLIGHT);
            x+=((a.rebound?.907f*w:w-b.cx)-x)*travel*travel;
            y=-travel*h*(a.rebound?.35f:.48f);
        }
        p.save();
        if(a.side==1)p.halfTurn(L.w,L.h);
        y+=L.h*.5f;
        float r=b.unit*.052f;
        if(a.rebound)Renderer.rainbowRing(p,x,y,r*1.69f,r*.104f,1);
        int tint=color(1-a.side);
        SlimeFightScreen.glob(p,x,y,r,tint);
        Kawaii.draw(p,Kawaii.BLOB,x,y,r*.68f,tint,1+.1f*(float)Math.sin(t*13),.55f);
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
        label(p,Duel.RULES[d.rule],mid,h*.111f,u*.071f,w*.72f,INK);
        if(!d.robot(side))for(int i=-1;i<=1;i+=2) {
            float x=mid+i*w*.408f;
            p.fillCircle(x,h*.111f,u*.051f,0x4615122E);
            arrow(p,x+i*u*.011f,h*.111f,i,0,u*.018f,col);
        }
        boolean tapGuard=d.rule==Duel.SPLAT && a.level==DuelHand.LITTLE && !d.robot(side);
        label(p,tapGuard?"Land 5 splats. Tap to block!":GOALS[d.rule],mid,h*.208f,u*.038f,w*.92f,GOLD);
        for(int i=0;i<3;i++)p.fillCircle(w*(.462f+i*.038f),h*.267f,u*(i==d.rule?.010f:.006f),i==d.rule?col:INK_DIM);
        float cx=w*.199f,cy=h*.507f,r=Math.min(w*.123f,h*.127f);
        p.fillEllipse(cx,cy+r*.88f,r*.95f,r*.14f,0x5506001C);
        p.fillCircle(cx,cy,r*1.24f,fadeBy(col,.11f));
        p.strokeCircle(cx,cy,r*1.23f,fadeBy(col,.38f),u*.005f);
        float bounce=t==0?0:(float)Math.sin(Math.PI*a.selectPulse/.25f);
        Trinket.drawReacting(p,a.who,cx,cy-r*(.07f*(float)Math.sin(t*3)+.17f*bounce),r*(1+.11f*bounce),t,1,a.ready?5:8,.6f);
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
        label(p,tapGuard?"2 keys + tap to block":HELP[a.level],w*.668f,h*.685f,u*.034f,w*.56f,INK);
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
        label(p,Duel.RULES[d.rule],w*.5f,h*.24f,b.unit*.048f,w*.8f,color(a.side));
        label(p,TIPS[d.rule],w*.5f,h*.347f,b.unit*.037f,w*.92f,INK);
        boolean tap=d.rule==Duel.SPLAT && a.count==2;
        label(p,d.lastPull?"TAP TO WIN!":tap?"Tap early to send it back!":DETAILS[d.rule],w*.5f,h*.423f,b.unit*.037f,w*.92f,INK);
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
        Trinket.drawReacting(p,a.who,cx,h*.348f-u*.018f*pop,h*(.124f+.018f*pop),t,1,won?5:8,.85f);
        if(won && t>0)BossVictory.confetti(p,cx,h*.35f,u*.14f,t*7,.72f,Boss.SLIME,true);
        label(p,Duel.RULES[d.rule],cx,h*.521f,u*.039f,w*.74f,col);
        literal(p,d.value(a)+"  -  "+d.value(rival),cx,h*.610f,u*.071f,w*.75f,INK);
        literal(p,Localization.format("WINS {0} - {1}",a.wins,rival.wins),cx,h*.708f,u*.034f,w*.75f,GOLD);
        if(d.robot(a.side))return;
        button(p,w*.19f,h*.856f,w*.145f,h*.069f,"SETUP",0,false);
        button(p,w*.655f,h*.856f,w*.298f,h*.078f,a.ready?"WAITING...":"REMATCH",a.ready?col:GOLD,false);
    }

    private static void play(Painter p,GameCore c,DuelHand a,DuelHand rival,float t) {
        Duel d=c.duel;DuelBoard b=d.board;
        float w=b.w,h=b.h,u=b.unit;
        DuelPrompts.draw(p,c,a,t);
        if(d.rule==Duel.SPLAT)attack(p,d,a,t);
        for(int i=0;i<2;i++) {
            DuelHand seat=i==0?a:rival;
            float bounce=t==0?0:seat.fx.scorePulse;
            int value=d.value(seat);
            String text=d.rule==Duel.SPLAT?value+"/"+Duel.TARGET:Integer.toString(value);
            literal(p,text,w*(i==0?.26f:.74f),h*.115f,u*(.053f+.017f*bounce),w*.184f,color(seat.side));
        }
        int seconds=(int)Math.ceil(d.remaining);
        boolean tug=d.rule==Duel.TUG;
        float beat=seconds<=5 && t>0?1-(seconds-d.remaining):0;
        literal(p,Integer.toString(seconds),w*(tug?.088f:.5f),h*(tug?.115f:.044f),
                u*(.05f+.01f*beat),w*.124f,seconds<=5?ROSE:GOLD);
    }

    private static void attack(Painter p,Duel d,DuelHand a,float t) {
        DuelBoard b=d.board;
        float x=b.w*.093f,h=b.h,u=b.unit,r=b.w*.066f;
        boolean danger=a.incoming>0;
        int tint=a.guardReady?GOLD:danger?ROSE:color(a.side);
        float[] lane=pageShape(x-r,h*.25f,x+r,h*.68f,r);
        p.fillPoly(lane,danger?0x996D274F:0x55100D2B);
        p.strokePoly(lane,fadeBy(tint,danger?.96f:.38f),u*.005f);
        if(a.count==2)Renderer.touchHint(p,x,h*.48f,u*.04f,-.68f,danger?.96f:.48f,t);
        else for(int i=0;i<3;i++) {
            float y=h*(.412f+.068f*i-.07f*(t*2%1));
            arrow(p,x,y,0,-1,u*.026f,fadeBy(INK,danger?.94f:.32f));
        }
        if(!a.queued.isEmpty())SlimeFightScreen.glob(p,x,h*.20f,u*.021f,color(1-a.side));
        if(a.parryFlash>0)label(p,a.returned?"BACK!":"SAVE!",x,h*.572f,u*.04f,b.w*.18f,GOLD);
        if(a.hitFlash>0) {
            float f=a.hitFlash/.6f;
            SlimeFightScreen.splat(p,x,h*.59f,u*.095f,color(1-a.side),f,a.hits+8);
            label(p,"SPLAT!",x,h*.583f,u*.04f,b.w*.18f,fadeBy(INK,f));
        }
    }
}
