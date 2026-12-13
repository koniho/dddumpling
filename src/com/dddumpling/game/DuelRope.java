package com.dddumpling.game;

import static com.dddumpling.game.DuelScreen.*;

/** One rope in phone coordinates. Both friends walk in and grip it from their own end. */
final class DuelRope extends Draw {
    private static final int LINKS=24;
    private final float[] line=new float[2*(LINKS+1)];
    private final Pose[] player={new Pose(),new Pose()};

    private static final class Pose {
        final float[] arm=new float[22];
        float x,y,r,stride,flex,grip,pulse,power,brace,reel,big,reach;

        void place(DuelHand a,DuelHand rival,DuelBoard b,float mid,float age,float snap,float small,boolean still) {
            pulse=still?0:a.fx.scorePulse;
            power=.46f+.54f*a.fx.force;
            big=1-small;
            float march=still?1:Math.min(1,age/VersusMusic.KICKS[2]);
            float walk=panelTravel(march);
            stride=march==1?0:(float)Math.sin(Softbody.TAU*2*march);
            float raise=panelTravel((age-VersusMusic.KICKS[2])/.28f);
            flex=still?0:raise*(1-panelTravel((age-Duel.SNAP+.55f)/.35f));
            grip=still?1:panelTravel((age-Duel.SNAP+.34f)/.34f);
            // Sprinkle Paws carries its head in front of its pastry body.
            reach=a.who==Collect.RAINBOW_CAT_FRIEND?.17f*grip:0;
            // Pull into the elbows, then let the other player feel the wave as it arrives.
            brace=power*panelTravel((1-pulse)/.17f)*panelTravel(pulse/.66f)+snap;
            reel=still?0:panelTravel((.48f-rival.fx.scorePulse)/.23f)*panelTravel(rival.fx.scorePulse/.23f)
                    *(.44f+.56f*rival.fx.force);
            float hit=still?0:a.fx.thump;
            float lift=(float)Math.sin(Math.PI*raise)*flex;
            r=b.unit*(.075f+.054f*big+.011f*flex+.008f*lift+.009f*brace-.007f*hit);
            x=b.w*(.435f-.164f*walk-.052f*grip)-r*(.38f*brace+.085f*stride-.16f*reel-.10f*hit);
            y=mid+b.h*(1.20f*(1-walk)+.073f*big)
                    +r*(.21f*brace-.145f*Math.abs(stride)-.10f*lift-.15f*reel);
        }

        float holdX() {return x+r*(1.66f-.19f*big-.16f*brace+.13f*reel+reach);}
        float holdY() {return y+r*(.19f+.06f*brace);}
        float handX(int i) {
            float raised=x+i*r*(1.06f-.03f*flex);
            return raised+(holdX()-(i<0?r*.63f:0)-raised)*grip;
        }
        float handY(int i) {
            float raised=y+r*(.33f-1.07f*flex+i*.30f*stride);
            float sweep=i<0?2.56f*grip*(1-grip):0;
            return raised+(holdY()+(i<0?r*.17f:0)-raised)*grip+r*sweep;
        }
        void arm(Painter p,int i,int body) {
            float ax=x+r*(i*.52f+(i<0?.86f*grip:0)),ay=y+r*.24f;
            float hx=handX(i),hy=handY(i);
            float ex=x+i*r*(1.04f+.51f*flex);
            ex+=(x+r*(i<0?.62f:1.05f)-ex)*grip;
            float ey=y+r*(.54f-.16f*flex+.15f*grip+.09f*brace);
            // A rounded bend keeps the forearm connected as each fist sweeps into its grip.
            for(int k=0;k<=10;k++) {
                float v=k*.1f,u=1-v;
                arm[k*2]=ax*u*u*u+3*u*v*ex+hx*v*v*v;
                arm[k*2+1]=ay*u*u*u+3*u*v*ey+hy*v*v*v;
            }
            int skin=Glyph.mix(body,INK,.13f);
            p.polyline(arm,Glyph.mix(body,BG,.56f),r*.325f);
            p.polyline(arm,skin,r*.243f);
            if(flex>.01f) {
                float cx=arm[6],cy=arm[7]-r*.045f*flex;
                p.fillEllipse(cx,cy,r*.31f*flex,r*.224f*flex,skin);
                p.arc(cx,cy,r*.235f*flex,r*.158f*flex,209,88,fadeBy(INK,.65f*flex),r*.044f);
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
        float recoil=snap*panelTravel((age-Duel.SNAP)/.082f)*1.66f;
        for(int i=0;i<2;i++)player[i].place(d.hand[i],d.hand[1-i],d.board,mid,age,recoil,small,still);
        if(small>0)baskets(p,d,L,small,false);
        if(reveal>0)cord(p,d,L,t,reveal,snap);
        if(small>0)baskets(p,d,L,small,true);
        for(int i=0;i<2;i++) {
            p.save();
            if(i==1)p.halfTurn(L.w,L.h);
            fighter(p,d.hand[i],player[i],t,snap);
            p.restore();
        }
    }

    private static void baskets(Painter p,Duel d,Layout L,float scale,boolean front) {
        float x=L.w*.5f,y=L.h*.5f+d.board.h*.137f,u=d.board.unit*scale;
        for(int i=0;i<2;i++) {
            p.save();
            if(i==1)p.halfTurn(L.w,L.h);
            float flash=d.phase==Duel.SETTLE && d.winner==i?panelTravel((d.age-.07f)/.16f):0;
            if(front)Basket.front(p,x,y,y+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,flash,scale);
            else Basket.back(p,x,y,y+u*.037f,u*.069f,u*.017f,u*.061f,BAMBOO,flash,scale);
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
        float markerX=w*.5f-lead*w*.045f*(1-Math.abs(lead));
        float markerY=mid+lead*d.board.h*.112f;
        float left=a.handX(1),right=w-b.handX(1),top=a.handY(1),bottom=L.h-b.handY(1);
        float thickness=u*(.0175f+.005f*(1-reveal+snap))*reveal;
        for(int i=0;i<=LINKS;i++) {
            float f=(float)i/LINKS,bow=4*f*(1-f);
            float surge=(wave(a,f)-wave(b,1-f))*u*.042f*(1-Math.abs(lead)*.64f);
            float x=left+(right-left)*f+bow*(markerX-(left+right)*.5f);
            float y=top+(bottom-top)*f+bow*(markerY-(top+bottom)*.5f+surge);
            // Take up the slack between the palms without detaching either end.
            if(reveal<1 || snap>0)y+=u*(.078f*(1-reveal)-.035f*snap)*(float)Math.sin(f*Softbody.TAU);
            line[2*i]=x;line[2*i+1]=y;
        }
        p.polyline(line,0xFF502C44,thickness*1.42f);
        p.polyline(line,BAMBOO_DARK,thickness);
        for(int i=0;i<LINKS;i++) {
            float f=(i+.5f)/LINKS;
            float flash=Math.max(Math.abs(wave(a,f)),Math.abs(wave(b,1-f)));
            int braid=Glyph.mix(i%2==0?BAMBOO:0xFFFFDEA3,INK,Math.max(snap,flash));
            int j=i*2;
            float dx=line[j+2]-line[j],dy=line[j+3]-line[j+1];
            float twist=thickness*.17f/Math.max(.001f,(float)Math.hypot(dx,dy));
            if(flash>.08f)p.fillCircle(line[j],line[j+1],thickness*(.63f+flash),fadeBy(GOLD,.52f*flash));
            p.line(line[j]-dy*twist,line[j+1]+dx*twist,line[j+2]+dy*twist,line[j+3]-dx*twist,
                    braid,thickness*.66f);
        }
        float x=line[LINKS],y=line[LINKS+1],r=u*.051f*reveal*(1+.21f*snap);
        p.save();
        // A settling spring may cross zero several times after a tie.
        if(d.hand[1].score>d.hand[0].score) {p.halfTurn(w,L.h);x=w-x;y=L.h-y;}
        float squash=t==0?1:1+Math.min(.27f,Math.abs(d.tugVelocity)*.096f/Duel.PULL);
        p.fillEllipse(x,y+r*.55f,r*.96f,r*.42f,0x60402E43);
        Kawaii.draw(p,0,x,y,r,Glyph.COLOR[0],squash,.85f);
        p.restore();
    }

    private static void fighter(Painter p,DuelHand a,Pose f,float t,float snap) {
        float x=f.x,y=f.y,r=f.r,grip=f.grip,flash=Math.max(snap,f.pulse*f.power);
        int body=Collect.BODY[a.who],col=color(a.side);
        float ground=y+r*(.94f+.145f*Math.abs(f.stride));
        p.fillEllipse(x,ground,r*(.84f-.12f*Math.abs(f.stride)),r*.15f,0x6330264C);
        if(flash>0) {
            float span=Math.min(x*.91f,r*(1.08f+.58f*(1-flash)));
            SlimeHills.jelly(p,a.fx.jelly[0],x,y,span,span*.88f,t*4,fadeBy(col,.26f*flash));
            SlimeHills.ripple(p,a.fx.jelly,x,y,span,span*.88f,t*4,fadeBy(col,.77f*flash),.09f);
        }
        boolean feet=Collect.FAMILY[a.who]!=Collect.DUCKS && a.who!=Collect.ALLIGATOR_FRIEND
                && a.who!=Collect.RAINBOW_CAT_FRIEND && a.who!=Collect.bossPrize(Boss.OCTOPUS);
        if(feet)for(int i=-1;i<=1;i+=2) {
            float step=f.stride*i,fx=x+r*(i*(.39f+.12f*f.flex)+.11f*f.brace);
            float fy=ground-r*(.11f+.29f*Math.max(0,step));
            p.line(fx,y+.39f*r,fx,fy,body,r*.19f);
            p.fillEllipse(fx,fy,r*(.175f+.067f*f.big),r*.135f,Glyph.mix(body,INK,.24f));
        }
        f.arm(p,-1,body);f.arm(p,1,body);
        int mood=snap>.12f || a.fx.scorePulse>.12f || a.slimed>0?Trinket.WORKING:
                f.reel>.1f?6:f.big>0?Trinket.FIGHT:8;
        Trinket.drawReacting(p,a.who,x-r*f.reach,y-r*f.reach*.48f,r,t,1,mood,.14f);
        if(grip>.86f)p.line(f.handX(-1),f.handY(-1),f.handX(1),f.handY(1),
                fadeBy(BAMBOO,panelTravel((grip-.86f)/.14f)),r*.18f);
        for(int i=-1;i<=1;i+=2) {
            float hx=f.handX(i),hy=f.handY(i),size=r*(.79f+.13f*grip+.055f*flash);
            float dir=grip>.65f?1:i;
            LinkedPairArt.hand(p,hx,hy+r*.035f,size*1.09f,dir,Glyph.mix(col,BG,.53f),false);
            LinkedPairArt.hand(p,hx,hy,size,dir,Glyph.mix(col,INK,flash*.53f),false);
            if(f.flex>.5f)Skits.spark(p,hx+r*.26f,hy-r*.32f,r*.185f,GOLD,
                    (int)(210*(2*f.flex-1)*(.72f+.28f*(float)Math.sin(t*13+i))));
        }
        if(flash>0) {
            float shine=4*flash*(1-flash);
            Skits.spark(p,f.holdX()+r*.17f,f.holdY()-r*(.42f+.22f*shine),r*.31f*shine,INK,245);
            Skits.spark(p,x-r*.97f,y-r*.62f,r*.23f*shine,GOLD,220);
        }
        if(a.slimed>0)DuelSplat.coat(p,a,f.holdX()-r*.21f,f.holdY()+r*.22f,r*.51f,a.side,t,0);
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
        label(p,"HEAD TO HEAD",w*.5f,h*.69f,u*.043f,w*.77f,fadeBy(col,show));
        if(age>=TimeAttackVersus.READY)
            label(p,"LET'S SQUISH!",w*.5f,h*.804f,u*.058f,w*.82f,fadeBy(GOLD,fade));
    }
}
