package com.dddumpling.game;

import static com.dddumpling.game.DuelScreen.*;

/** One rope in phone coordinates. Both friends walk in and grip it from their own end. */
final class DuelRope extends Draw {
    private static final int LINKS=24;
    private final float[] line=new float[2*(LINKS+1)];
    private final Pose[] player={new Pose(),new Pose()};

    private static final class Pose {
        final float[] arm=new float[18];
        float x,y,r,stride,flex,grip,pulse,power;
        void place(DuelHand a,DuelBoard b,float mid,float age,float snap,float small,boolean still) {
            pulse=still?0:a.fx.scorePulse;
            power=.46f+.54f*a.fx.force;
            float effort=pulse*power,walk=still?1:panelTravel(age/VersusMusic.KICKS[2]);
            stride=walk==1?0:(float)Math.sin(Softbody.TAU*2*walk);
            flex=still?0:panelTravel((age-VersusMusic.KICKS[2])/.32f)*(1-panelTravel((age-Duel.SNAP+.45f)/.34f));
            grip=still?1:panelTravel((age-Duel.SNAP+.23f)/.23f);
            float brace=effort+snap,hit=still?0:a.fx.thump;
            r=b.unit*(.132f-.063f*small+.012f*flex+.010f*brace-.009f*hit);
            x=b.w*(.43f-.173f*walk-.034f*small)-r*(.41f*brace+.10f*stride-.12f*hit);
            y=mid+b.h*(1.20f*(1-walk)+.074f*(1-small))
                    +r*(.12f*brace-.17f*Math.abs(stride)-.05f*flex);
        }
        float holdX() {return x+r*1.38f;}
        float holdY() {return y+r*.35f;}
        float handX(int i) {
            float raised=x+i*r*(1.03f+.02f*flex);
            return raised+(holdX()-(i<0?r*.51f:0)-raised)*grip;
        }
        float handY(int i) {
            float raised=y+r*(.31f-.95f*flex+i*.27f*stride);
            return raised+(holdY()-raised)*grip;
        }
        void arm(Painter p,int i,int body) {
            float ax=x+r*(i*.58f+(i<0?grip:0)),ay=y+r*.18f;
            float hx=handX(i),hy=handY(i);
            float ex=(ax+hx)*.5f+i*r*.57f*flex;
            float ey=ay+r*(.18f+.20f*flex+.24f*grip);
            for(int k=0;k<=8;k++) {
                float v=k/8f,u=1-v;
                arm[k*2]=ax*u*u*u+3*u*v*ex+hx*v*v*v;
                arm[k*2+1]=ay*u*u*u+3*u*v*ey+hy*v*v*v;
            }
            p.polyline(arm,0xFF512D4D,r*.32f);
            int skin=Glyph.mix(body,INK,.12f);
            p.polyline(arm,skin,r*.25f);
            if(flex>0) {
                float cx=arm[4],cy=arm[5];
                p.fillEllipse(cx,cy,r*.29f*flex,r*.21f*flex,skin);
                p.arc(cx,cy,r*.19f*flex,r*.14f*flex,206,102,fadeBy(INK,.5f*flex),r*.044f);
            }
        }
    }

    void draw(Painter p,Duel d,Layout L,boolean still) {
        boolean intro=d.phase==Duel.VERSUS;
        float t=still?0:d.clock;
        float mid=L.h*.5f,age=intro?d.versus.time:TimeAttackVersus.DURATION;
        float small=still?1:panelTravel((age-TimeAttackVersus.READY)/(TimeAttackVersus.DURATION-TimeAttackVersus.READY));
        float snap=still || !intro || age<Duel.SNAP?0:(float)Math.exp(-8*(age-Duel.SNAP));
        float reveal=still?1:panelTravel((age-Duel.SNAP+.25f)/.25f);
        for(int i=0;i<2;i++)player[i].place(d.hand[i],d.board,mid,age,snap,small,still);
        if(d.rule==Duel.TUG && small>0)baskets(p,d.board,L,small);
        if(reveal>0)cord(p,d,L,t,reveal,snap);
        for(int i=0;i<2;i++) {
            p.save();
            if(i==1)p.halfTurn(L.w,L.h);
            fighter(p,d.hand[i],player[i],t,1-small,snap);
            p.restore();
        }
    }

    private static void baskets(Painter p,DuelBoard b,Layout L,float scale) {
        float x=L.w*.5f,y=L.h*.5f+b.h*.137f,u=b.unit*scale;
        for(int i=0;i<2;i++) {
            p.save();
            if(i==1)p.halfTurn(L.w,L.h);
            Basket.back(p,x,y,y+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,0,1);
            Basket.front(p,x,y,y+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,0,1);
            p.restore();
        }
    }

    // A half-second pulse runs from the scoring player's grip to the other hand.
    private static float wave(Pose a,float f) {
        if(a.pulse<=0)return 0;
        float phase=(f-(1-a.pulse)*1.24f+.12f)*3.5f;
        if(Math.abs(phase)>=1)return 0;
        return (float)Math.sin(Math.PI*phase)*(1-phase*phase)*a.power;
    }

    private void cord(Painter p,Duel d,Layout L,float t,float reveal,float snap) {
        Pose a=player[0],b=player[1];
        float w=L.w,u=d.board.unit,mid=L.h*.5f;
        float lead=Math.max(-1,Math.min(1,d.tug/Duel.PULL));
        boolean bao=d.rule==Duel.TUG;
        float markerX=w*.5f-lead*w*(bao?.045f*(1-Math.abs(lead)):.083f);
        float markerY=mid+lead*d.board.h*(bao?.132f:.054f);
        float left=a.holdX(),right=w-b.holdX(),top=a.holdY(),bottom=L.h-b.holdY();
        float thickness=u*(.015f+.006f*(1-reveal+snap));
        for(int i=0;i<=LINKS;i++) {
            float f=(float)i/LINKS,bow=4*f*(1-f);
            float surge=(wave(a,f)-wave(b,1-f))*u*.045f;
            float x=left+(right-left)*f+bow*(markerX-(left+right)*.5f);
            float y=top+(bottom-top)*f+bow*(markerY-(top+bottom)*.5f+surge);
            if(snap>0)y+=u*.043f*snap*(float)Math.sin(f*Softbody.TAU*2);
            line[2*i]=w*.5f+(x-w*.5f)*reveal;
            line[2*i+1]=mid+(y-mid)*reveal;
        }
        p.polyline(line,0xFF502C44,thickness*1.55f);
        p.polyline(line,BAMBOO_DARK,thickness);
        for(int i=0;i<LINKS;i++) {
            float f=(i+.5f)/LINKS;
            float flash=Math.max(Math.abs(wave(a,f)),Math.abs(wave(b,1-f)));
            int braid=Glyph.mix(i%2==0?BAMBOO:0xFFFFDEA3,INK,Math.max(snap,flash));
            int j=i*2;
            p.line(line[j],line[j+1]+thickness*.19f,line[j+2],line[j+3]-thickness*.19f,braid,thickness*.66f);
            if(flash>.08f)p.fillCircle(line[j],line[j+1],thickness*(.7f+flash),fadeBy(GOLD,.68f*flash));
        }
        float x=line[LINKS],y=line[LINKS+1],r=u*.046f*reveal*(1+.28f*snap);
        if(bao) {
            p.save();
            // A settling spring may cross zero several times after a tie.
            if(d.hand[1].pull>d.hand[0].pull) {p.halfTurn(w,L.h);x=w-x;y=L.h-y;}
            float squash=t==0?1:1+Math.min(.27f,Math.abs(d.tugVelocity)*.012f);
            p.fillCircle(x,y,r*1.27f,0x56FFCE4A);
            Kawaii.draw(p,0,x,y,r,Glyph.COLOR[0],squash,.85f);
            p.restore();
        } else if(d.rule==Duel.SPLAT)SlimeFightScreen.glob(p,x,y,r*.67f,0xFF78F2C8);
        else {
            p.fillCircle(x,y,r*.88f,0xFF503248);
            p.fillPoly(star(x,y,r*.87f,r*.44f,5,-1.57f),GOLD);
        }
    }

    private static void fighter(Painter p,DuelHand a,Pose f,float t,float big,float snap) {
        float x=f.x,y=f.y,r=f.r,grip=f.grip,flash=Math.max(snap,f.pulse);
        int body=Collect.BODY[a.who],col=color(a.side);
        if(big>0) {
            p.fillEllipse(x,y+r*1.04f,r,r*.16f,fadeBy(0x6630264C,big));
            for(int i=0;i<3;i++)p.strokeCircle(x,y,r*(1.13f+i*.125f),fadeBy(col,(.26f-.055f*i)*big),r*.075f);
        }
        if(flash>0) {
            Renderer.rainbowRing(p,x,y,r*(1.04f+(1-flash)*1.27f),r*.105f,flash);
            FastEnemies.starBurst(p,x,y,r*(.50f+.22f*f.power),col,a.clears,1-flash);
        }
        if(big>0)for(int i=-1;i<=1;i+=2) {
            float step=f.stride*i,fx=x+i*r*.38f,fy=y+r*(.81f+.18f*step);
            p.line(fx,y+.38f*r,fx,fy,body,r*.21f*big);
            p.fillEllipse(fx,fy,r*.23f*big,r*.15f*big,Glyph.mix(body,INK,.28f));
        }
        f.arm(p,-1,body);f.arm(p,1,body);
        int mood=snap>.12f || a.fx.scorePulse>.12f?Trinket.WORKING:f.flex>0 || f.stride!=0?Trinket.FIGHT:8;
        Trinket.drawReacting(p,a.who,x,y,r,t,1,mood,.14f);
        if(grip>.02f)p.line(f.holdX()-r*.57f,f.holdY(),f.holdX(),f.holdY(),fadeBy(BAMBOO,grip),r*.16f);
        for(int i=-1;i<=1;i+=2)LinkedPairArt.hand(p,f.handX(i),f.handY(i),r*(.79f+.12f*flash),
                grip>.5f?1:i,Glyph.mix(col,INK,flash*.68f),false);
    }

    static void introduction(Painter p,Duel d,DuelHand a,boolean still,float fade) {
        float age=d.versus.time,w=d.board.w,h=d.board.h,u=d.board.unit;
        float show=fade*(still?1:panelTravel((age-.72f)/.43f));
        if(show<=0)return;
        int col=color(a.side);
        float impact=Math.max(0,age-TimeAttackVersus.CLASH);
        float pop=still?0:(float)Math.exp(-impact*5);
        TimeAttackVersus.letters(p,w*.5f,h*.32f,u*.096f*(1+.5f*pop),age,impact,show,still);
        label(p,d.player(a.side),w*.5f,h*.449f,u*.05f,w*.3f,fadeBy(col,show));
        float size=Localization.fit(Collect.NAME[a.who],u*.08f,w*.83f);
        float start=a.side==0?d.versus.leftShimmer:d.versus.rightShimmer;
        // The first name is announced while that squishy is still walking in.
        float elapsed=Math.max(0,age-Math.max(start,VersusMusic.KICKS[2]));
        float glow=still || start<0?0:Math.max(0,1-elapsed/TimeAttackVersus.SHIMMER);
        Collect.name(p,a.who,w*.5f,h*.584f,size,fadeBy(Glyph.mix(INK,col,glow),show),Painter.CENTER,true);
        label(p,Duel.RULES[d.rule],w*.5f,h*.69f,u*.043f,w*.77f,fadeBy(col,show));
        if(age>=TimeAttackVersus.READY)
            label(p,"LET'S SQUISH!",w*.5f,h*.804f,u*.058f,w*.82f,fadeBy(GOLD,fade));
    }
}
