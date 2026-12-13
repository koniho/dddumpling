package com.dddumpling.game;

/** Local y runs from the shared rope toward this player's thumbs. Both ends get equal space. */
final class DuelBoard {
    static final int FRIEND_PREV=1,FRIEND_NEXT=2,OPPONENT=3,LEVEL=4,READY=5,EXIT=6,PAUSE=7,SETUP=8,RESUME=9;
    final Layout half=new Layout();
    float w,h,unit,cx,cy,span;

    void size(Layout L,boolean lastPull) {
        // UIKit normally reserves a 44pt toolbar. Our two embedded pause targets replace it.
        float top=L.nativePause?Math.max(0,L.padT-44):L.padT;
        float inset=Math.max(Math.max(top,L.padB),L.h*.042f);
        w=L.w;h=L.h*.5f-inset;unit=Math.min(w,h*1.1f);
        cx=w*(lastPull?.5f:.576f);cy=h*.478f;
        span=Math.min(unit,w*(lastPull?.96f:.78f));
        if(half.w!=w || half.h!=h)half.compute(w,h,0,0,0,0);
    }
    static float x(Layout L,int side,float x) {return side==0?x:L.w-x;}
    static float y(Layout L,int side,float y) {return side==0?y-L.h*.5f:L.h*.5f-y;}

    float keyR(int count) {return Math.min(h*.12f,w*(count==6?.082f:count==4?.105f:.141f));}
    float keyX(int count,int index) {
        if(count==2)return w*(index==0?.26f:.74f);
        if(count==4)return w*(index<2?.134f+index*.19f:.676f+(index-2)*.19f);
        return w*(index<3?.111f+index*.148f:.593f+(index-3)*.148f);
    }
    float keyY(int count,int index) {
        boolean high=count==4 && (index==1 || index==2) || count==6 && index%3==1;
        return h*(high?.816f:.881f);
    }
    int keyAt(int count,float x,float y) {
        if(y<h*.71f || y>h+unit*.04f)return -1;
        float nearest=Float.MAX_VALUE;
        int result=-1;
        for(int i=0;i<count;i++) {
            float dx=x-keyX(count,i),dy=y-keyY(count,i),d=dx*dx+dy*dy;
            if(d<nearest && Math.abs(dx)<=Math.max(w*.5f/count,keyR(count)*1.15f)) {
                nearest=d;result=i;
            }
        }
        return result;
    }

    float traceR() {return Math.min(h*.148f,span*.184f);}
    float cutX(int i) {return cx+(i-1)*span*.224f;}
    float edge(int direction) {return cx+span*.345f*direction;}
    float railY() {return h*.59f;}
    float basketX(float offset) {return cx+span*.31f*offset;}
    float splatX() {return w*.093f;}
    float splatY() {return h*.565f;}
    float laneY(float progress) {return h*.296f+(splatY()-h*.296f)*progress;}
    boolean inGuard(float x,float y) {return x>=0 && x<w*.18f && y>=h*.22f && y<h*.71f;}

    int button(Duel d,boolean paused,float x,float y) {
        if(x<0 || x>w || y<0 || y>h+unit*.025f)return 0;
        if(paused) {
            if(Math.abs(x-w*.5f)>w*.345f)return 0;
            if(Math.abs(y-h*.6f)<h*.085f)return RESUME;
            if(Math.abs(y-h*.805f)<h*.085f)return SETUP;
        } else if(d.phase==Duel.PLAY || d.phase==Duel.VERSUS) {
            if(x>w*.84f && y<h*.215f)return PAUSE;
        } else if(d.phase==Duel.SETUP) {
            if(x<w*.365f && y>h*.32f && y<h*.746f)return x<w*.132f?FRIEND_PREV:FRIEND_NEXT;
            if(x>w*.365f && y>=h*.285f && y<h*.47f)return OPPONENT;
            if(x>w*.365f && y>=h*.47f && y<h*.718f)return LEVEL;
            if(y>h*.75f && y<h*.96f)return x<w*.32f?EXIT:READY;
        } else if(d.phase==Duel.RESULT && d.age>.48f && y>h*.75f && y<h*.96f) {
            return x<w*.34f?SETUP:READY;
        }
        return 0;
    }
}
