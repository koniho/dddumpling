package com.dddumpling.game;

/** Decorative run companion: event reactions never consume input or gameplay randomness. */
final class RunCompanion extends Draw {
    static final int IDLE=0, WORD=1, POWER_END=2, POWER=3, BOSS=4, DANGER=5, BOSS_HIT=6,
            STAGE_CLEAR=7, VICTORY=8, DAMAGE=9, CRY=10, TOUCH=11;
    static final float RESCUE_HOLD=.5f,RESCUE_RETURN=.42f,
            RESCUE_TIME=GameCore.PUSH_TIME+RESCUE_HOLD+RESCUE_RETURN;
    private static final int HOME_NODES=20;
    private static final float[] HOME_SHAPE=roundedHex();
    int who=-1, reaction;
    float clock, left, age, strength, rescueT;
    final SteamerCompanion steamer=new SteamerCompanion();
    final Softbody home=new Softbody(HOME_NODES,118);
    private boolean bossSeen, wonSeen, threatSeen, powered;

    void begin(int selection) { clear();who=selection; }
    void clear() {
        steamer.clear();
        who=-1;reaction=IDLE;clock=left=age=strength=rescueT=0f;
        bossSeen=wonSeen=threatSeen=powered=false;
        home.reset(0,0,1f,1.25f);
    }
    void react(int event,float amount) {
        if(who<0 || (left>0f && event<reaction && reaction!=TOUCH)) return;
        if(event==DAMAGE || event==CRY) rescueT=0f;
        // Repeated clears strengthen this beat instead of restarting it indefinitely.
        if(left>0f && event==reaction) { strength=Math.min(1f,strength+.12f);return; }
        reaction=event;age=0f;strength=Math.max(.3f,Math.min(1f,amount));
        left=event==DAMAGE? GameCore.DAMAGE_HOLD:event==VICTORY?Boss.LEAVE:event==STAGE_CLEAR?1.6f
                :event==BOSS_HIT?.95f:event==WORD?.6f:.8f;
        home.squash((event==DAMAGE?.7f:.4f)*strength);
        home.impulse(event==DAMAGE?-.7f:.7f,-.6f,.18f*strength);
    }
    void update(GameCore c,float dt) {
        boolean play=c.state==GameCore.PLAY,over=c.state==GameCore.OVER;
        if((!play && !over && c.state!=GameCore.BONUS) || c.paused || c.settingsOpen || who<0) return;
        steamer.update(c,dt);
        clock+=dt;age+=dt;rescueT=Math.max(0f,rescueT-dt);
        if(!over) {
            left=Math.max(0f,left-dt);
            if(left==0f) reaction=IDLE;
        }
        boolean boss=play && c.boss.active(),won=boss && c.boss.beaten;
        boolean threat=play && c.boss.fighting() && (c.boss.boltCount()>0 || c.boss.hasGlob()
                || c.boss.mushroomCharge>0f || c.boss.octoLock);
        if(boss && !bossSeen) react(BOSS,.7f);
        if(threat && !threatSeen) react(DANGER,.8f);
        if(won && !wonSeen) react(VICTORY,1f);
        bossSeen=boss;wonSeen=won;threatSeen=threat;powered=play && c.powerActive();
        home.pull(.15f*(float)Math.sin(clock*1.7f),.8f,.14f);
        home.update(dt);
    }
    int mood() {
        if(reaction==CRY) return 5;
        if(reaction==DAMAGE) return 3;
        if(reaction==DANGER || reaction==BOSS) return 2;
        if(reaction==BOSS_HIT) return 8;
        if(reaction==STAGE_CLEAR) return 9;
        if(reaction==VICTORY || reaction==POWER) return 4;
        if(reaction==WORD || reaction==POWER_END || powered) return 1;
        return 0;
    }
    int displayMood(GameCore c) {
        if(reaction==DAMAGE || reaction==CRY) return mood();
        if(rescuePowered()) return 6;
        if(c.pushUsed && reaction==IDLE) return 7;
        return mood();
    }
    static float x(Layout L) { return (L.keyX[2]+L.keyX[3])*.5f; }
    static float y(Layout L) { return L.keyY[2]-L.keyR*1.54f; }
    static float halfWidth(Layout L) { return L.keyR*.736f; }
    static float halfHeight(Layout L) { return halfWidth(L)*.90f; }
    static float radius(Layout L) { return L.keyR*.55f*.84f; }
    static float radius(GameCore c,Layout L) { return LandPicker.travelerRadius(c,L)*.84f; }
    float beat() { return left>0f?(float)Math.sin(Math.min(1f,age/.48f)*Math.PI)*strength:0f; }
    float bubblePulse() { return reaction==WORD || reaction==BOSS_HIT ? beat() : 0f; }
    static int flurryRing(float clock,int band) {
        return Glyph.cycle(clock*.85f+band*.16f);
    }
    float victoryRock() { return reaction==VICTORY?(float)Math.sin(age*9f)*strength:0f; }
    float touchRock() {
        return reaction==TOUCH?(float)Math.sin(age*36f)*beat():0f;
    }
    float squash() { return 1f+beat()*(reaction==DAMAGE?.20f:-.16f); }
    float damagePush(Layout L) { return reaction==DAMAGE?halfHeight(L)*1.5f*beat():0f; }
    void rescue() { rescueT=RESCUE_TIME; }
    float rescueAge() { return RESCUE_TIME-rescueT; }
    float rescueLift(Layout L) {
        if(rescueT<=0f) return 0f;
        float age=rescueAge();
        float amount;
        if(age<GameCore.PUSH_TIME) amount=age/GameCore.PUSH_TIME;
        else if(age<GameCore.PUSH_TIME+RESCUE_HOLD) amount=1f;
        else if(age<GameCore.PUSH_TIME+RESCUE_HOLD+RESCUE_RETURN)
            amount=1f-(age-GameCore.PUSH_TIME-RESCUE_HOLD)/RESCUE_RETURN;
        else return 0f;
        amount=Math.max(0f,Math.min(1f,amount));
        amount=amount*amount*(3f-2f*amount);
        return -(L.dangerY-L.playTop)*GameCore.PUSH_LIFT*amount;
    }
    boolean rescuePowered() {
        return rescueT>RESCUE_RETURN;
    }
    float rescueBarFade() {
        if(!rescuePowered()) return 0f;
        float left=rescueT-RESCUE_RETURN;
        return Math.min(1f,left/.18f);
    }
    /** A playful local reaction; it never consumes gameplay randomness or changes run state. */
    void touch(float side) {
        home.squash(.55f);
        home.impulse(side<0f?.85f:-.85f,-.45f,.20f);
        // Do not replace damage, danger or other gameplay feedback with a decorative poke.
        if(left>0f && reaction!=IDLE && reaction!=TOUCH) return;
        reaction=TOUCH;age=0f;strength=.8f;left=.55f;
    }
    static boolean hit(GameCore c,Layout L,float px,float py) {
        if(c.companion.who<0 || !c.buddy.out()) return false;
        float cx=x(L),cy=y(L)+c.companion.rescueLift(L)+c.companion.damagePush(L);
        float dx=(px-cx)/(halfWidth(L)*1.12f),dy=(py-cy)/(halfHeight(L)*1.12f);
        return dx*dx+dy*dy<=1f;
    }
    float[] outline(Layout L) {
        float[] ring=home.outline(),out=new float[ring.length];
        int points=ring.length/2;
        // A rounded six-sided rest path keeps the home distinct from its oval shadow. The live
        // ring only supplies displacement, so the home retains its soft-body wobble and impacts.
        for(int i=0;i<ring.length;i+=2) {
            int point=i/2;
            float angle=Softbody.TAU*point/points;
            float dx=ring[i]/1.25f-(float)Math.cos(angle);
            float dy=ring[i+1]-(float)Math.sin(angle);
            out[i]=x(L)+Math.max(-1.12f,Math.min(1.12f,HOME_SHAPE[i]+dx*.55f))*halfWidth(L);
            out[i+1]=y(L)+Math.max(-1.12f,Math.min(1.12f,HOME_SHAPE[i+1]+dy*.55f))*halfHeight(L);
        }
        return out;
    }
    private static float[] roundedHex() {
        float[] out=new float[HOME_NODES*Softbody.SMOOTH*2];
        for(int point=0;point<out.length/2;point++) {
            float path=point*6f/(out.length/2);
            int side=(int)path,next=(side+1)%6,after=(next+1)%6;
            float t=path-side;
            float ax=(float)Math.cos(side*Softbody.TAU/6f),ay=(float)Math.sin(side*Softbody.TAU/6f);
            float bx=(float)Math.cos(next*Softbody.TAU/6f),by=(float)Math.sin(next*Softbody.TAU/6f);
            float cx=(float)Math.cos(after*Softbody.TAU/6f),cy=(float)Math.sin(after*Softbody.TAU/6f);
            float round=.28f;
            float sx=ax+(bx-ax)*round,sy=ay+(by-ay)*round;
            float ex=bx+(ax-bx)*round,ey=by+(ay-by)*round;
            float ox=bx+(cx-bx)*round,oy=by+(cy-by)*round;
            if(t<.5f) {
                float u=t*2f;
                out[point*2]=sx+(ex-sx)*u;out[point*2+1]=sy+(ey-sy)*u;
            } else {
                float u=(t-.5f)*2f,v=1f-u;
                out[point*2]=v*v*ex+2*v*u*bx+u*u*ox;
                out[point*2+1]=v*v*ey+2*v*u*by+u*u*oy;
            }
        }
        return out;
    }
    static void drawHomeOnly(Painter p,GameCore c,Layout L,float fade) {
        if(fade<=0f || c.companion.who<0) return;
        drawHomeOnly(p,c,L,c.companion.who,fade);
    }
    static void drawHomeOnly(Painter p,GameCore c,Layout L,int who,float fade) {
        if(fade<=0f || who<0) return;
        float x=x(L),y=y(L),w=halfWidth(L),h=halfHeight(L);
        int body=Collect.BODY[who];
        float[] skin=c.companion.outline(L);
        p.fillEllipse(x,y+h*.95f,w*.8f,h*.12f,fadeBy(0x44302050,fade));
        p.fillPoly(skin,fadeBy(Glyph.mix(0xFF352D52,body,.16f),fade));
        p.strokePoly(skin,fadeBy(Glyph.withAlpha(Glyph.mix(body,INK,.4f),180),fade),
                Math.max(1f,L.unit*.065f));
        p.polyline(new float[]{x-w*.42f,y-h*.22f,x-w*.24f,y-h*.52f,x+w*.02f,y-h*.62f},
                fadeBy(0x55FFFFFF,fade),L.unit*.07f);
    }
    static void draw(Painter p,GameCore c,Layout L) {
        RunCompanion a=c.companion;
        boolean steamer=c.state==GameCore.BONUS && !c.starBonus && !c.bossReward
                && !CaveInterlude.active(c);
        boolean over=c.state==GameCore.OVER;
        if((c.state!=GameCore.PLAY && !steamer && !over) || a.who<0 || !c.buddy.out()) return;
        if(SteamerCompanion.travel(c)>0) {drawHomeOnly(p,c,L,1);return;}
        float x=x(L),y=y(L),w=halfWidth(L),h=halfHeight(L),r=radius(c,L);
        float rescueLift=a.rescueLift(L),damagePush=a.damagePush(L);
        p.save();p.translate(0,rescueLift+damagePush);
        float beat=a.beat();
        boolean rescuePowered=a.rescuePowered();
        int body=Collect.BODY[a.who];
        int tint=a.reaction==DAMAGE?Glyph.mix(body,ROSE,.25f+.75f*beat)
                :rescuePowered?GOLD:(a.reaction==VICTORY || a.reaction==BOSS_HIT)?GOLD:body;
        float[] skin=a.outline(L);
        // A scored clear lands in the companion's home as well as in the counter. Keep the
        // character at its usual size while its shell briefly swells, brightens and throws a
        // soft halo. Boss damage uses the same beat so both kinds of progress feel related.
        float bubblePulse=a.bubblePulse();
        if(bubblePulse>0f) {
            float scale=1f+.14f*bubblePulse;
            for(int i=0;i<skin.length;i+=2) {
                skin[i]=x+(skin[i]-x)*scale;
                skin[i+1]=y+(skin[i+1]-y)*scale;
            }
            float[] halo=skin.clone();
            for(int i=0;i<halo.length;i+=2) {
                halo[i]=x+(halo[i]-x)*1.10f;
                halo[i+1]=y+(halo[i+1]-y)*1.10f;
            }
            int glow=Glyph.mix(GOLD,0xFFFFFFFF,.45f);
            p.fillPoly(halo,Glyph.withAlpha(glow,(int)(72*bubblePulse)));
            p.strokePoly(skin,Glyph.withAlpha(glow,(int)(190*bubblePulse)),
                    Math.max(1f,L.unit*(.10f+.10f*bubblePulse)));
            tint=Glyph.mix(tint,glow,.78f*bubblePulse);
        }
        float stageGlow=a.reaction==STAGE_CLEAR
                ?(float)Math.sin(Math.min(1f,a.age/1.25f)*Math.PI)*a.strength:0f;
        if(stageGlow>0f) {
            float[] halo=skin.clone();
            for(int i=0;i<halo.length;i+=2) {
                halo[i]=x+(halo[i]-x)*1.12f;
                halo[i+1]=y+(halo[i+1]-y)*1.12f;
            }
            p.fillPoly(halo,Glyph.withAlpha(GOLD,(int)(105*stageGlow)));
            p.strokePoly(skin,Glyph.withAlpha(GOLD,(int)(105*stageGlow)),Math.max(1f,L.unit*.42f));
            p.strokePoly(skin,Glyph.withAlpha(0xFFFFFFFF,(int)(210*stageGlow)),Math.max(1f,L.unit*.16f));
            for(int k=0;k<4;k++) {
                float a0=k*Softbody.TAU/4f+a.clock*.32f;
                float sx=x+(float)Math.cos(a0)*w*1.18f,sy=y+(float)Math.sin(a0)*h*1.28f;
                p.fillPoly(star(sx,sy,r*(.08f+.06f*stageGlow),r*.035f,4,a0),
                        Glyph.withAlpha(GOLD,(int)(230*stageGlow)));
            }
        }
        float barFade=a.rescueBarFade();
        if(barFade>0f) {
            float u=Math.min(1f,a.rescueAge()/GameCore.PUSH_TIME);
            float spread=w+(L.w*.62f-w)*(u*u*(3f-2f*u));
            float pulse=.78f+.22f*(float)Math.sin(a.clock*24f);
            p.fillPoly(pill(x,y,spread,h*.24f,10),Glyph.withAlpha(GOLD,(int)(42*pulse*barFade)));
            p.fillPoly(pill(x,y,spread,h*.10f,10),
                    Glyph.withAlpha(0xFFFFFFFF,(int)(155*pulse*barFade)));
            for(int k=0;k<12;k++) {
                float angle=k*Softbody.TAU/12f+a.clock*.8f;
                float inner=r*(1.15f+.08f*(float)Math.sin(a.clock*18f+k));
                float outer=inner+r*(.46f+.18f*(k%2));
                p.line(x+(float)Math.cos(angle)*inner,y+(float)Math.sin(angle)*inner,
                        x+(float)Math.cos(angle)*outer,y+(float)Math.sin(angle)*outer,
                        Glyph.withAlpha(GOLD,180),r*.07f);
            }
        }
        p.fillEllipse(x,y+h*.95f,w*.8f,h*.12f,0x44302050);
        p.fillPoly(skin,Glyph.mix(0xFF352D52,tint,.16f));
        if(c.flurry()) {
            // The pickup announces FLURRY with a cycling rainbow halo. Carry that same sweep into
            // the companion's home: three breathing outlines sit behind the crisp inner rim, each
            // offset in hue so the bubble reads as rainbow even in a still frame.
            for(int band=3;band>=1;band--) {
                float shimmer=.5f+.5f*(float)Math.sin(c.clock*5f+band*1.7f);
                float scale=1f+band*.032f+shimmer*.014f;
                float[] ring=skin.clone();
                for(int i=0;i<ring.length;i+=2) {
                    ring[i]=x+(ring[i]-x)*scale;
                    ring[i+1]=y+(ring[i+1]-y)*scale;
                }
                p.strokePoly(ring,Glyph.withAlpha(flurryRing(c.clock,band),
                        (int)(48+42*shimmer)),Math.max(1f,L.unit*(.075f+band*.018f)));
            }
        }
        int rim=c.flurry()?flurryRing(c.clock,0):Glyph.mix(tint,INK,.4f);
        p.strokePoly(skin,Glyph.withAlpha(rim,c.flurry()?235:180),Math.max(1f,L.unit*.065f));
        if(a.reaction==DAMAGE && beat>0f)
            p.strokePoly(skin,Glyph.withAlpha(ROSE,(int)(210*beat)),Math.max(1f,L.unit*(.07f+.08f*beat)));
        p.polyline(new float[]{x-w*.42f,y-h*.22f,x-w*.24f,y-h*.52f,x+w*.02f,y-h*.62f},
                0x55FFFFFF,L.unit*.07f);
        float hop=(a.reaction==WORD || a.reaction==POWER || a.reaction==VICTORY
                || a.reaction==BOSS_HIT)?beat:0f;
        float cx=x+w*.10f*(float)Math.sin(a.clock*1.6f);
        float cy=y+r*.10f+r*.055f*(float)Math.sin(a.clock*2.3f)
                -r*(a.reaction==BOSS_HIT?.78f:.42f)*hop;
        float victoryRock=a.victoryRock();
        cx+=r*.48f*victoryRock;
        cy-=r*.24f*Math.abs(victoryRock);
        float touchRock=a.touchRock();
        cx+=r*.24f*touchRock;
        cy-=r*.12f*Math.abs(touchRock);
        if(a.reaction==DAMAGE) cx+=r*.12f*(float)Math.sin(a.age*55f)*beat;
        p.fillEllipse(x,y+r*.85f,r*.7f,r*.13f,0x55302045);
        if(!c.onboarding.companionAway(c) && !c.boss.alligator.guard.carries(c) && !c.boss.cat.carries(c)) {
            Painter sprite=new Squash(p,cx,cy,a.squash());
            Trinket.drawReacting(sprite,a.who,cx,cy,r,a.clock,1f,a.displayMood(c),
                    .10f*(float)Math.sin(a.clock*.9f)+.18f*touchRock,c.ninja());
            drawProps(sprite,c,L,cx,cy,r);
            if(c.state==GameCore.PLAY && c.boss.kind==Boss.RAINBOW_CAT && (c.boss.fighting() || (c.boss.cat.doubleFlurry && c.boss.cat.escapeSequence))
                    && !c.timeAttack.versus.active(c))
                TutorialSpeech.companionFeedback(p,L,cx,cy,r,c.boss.cat.companionHint(),
                        .5f,Collect.ACCENT[a.who]);
            if(c.state==GameCore.PLAY && c.boss.kind==Boss.OCTOPUS && c.boss.fighting()
                    && c.boss.octoTaunt>0)
                TutorialSpeech.companionFeedback(p,L,cx,cy,r,c.boss.octoFeedbackText(),
                        c.boss.octoTaunt,Collect.ACCENT[a.who]);
        }
        p.restore();
    }

    /** Reaction props travel and grow with the character, not its home bubble. */
    static void drawProps(Painter p,GameCore c,Layout L,float x,float y,float r) {
        RunCompanion a=c.companion;
        float scale=r/radius(c,L),w=halfWidth(L)*scale,h=halfHeight(L)*scale,beat=a.beat();
        if(a.reaction==CRY) {
            float keyFace=L.keyR*.60f*scale;
            Kawaii.cryTears(p,x,y,r*.36f,keyFace*1.10f,keyFace/1.10f,a.clock*4.8f,1f);
        }
        if(a.reaction==BOSS_HIT) foamRod(p,x+r*.9f,y+r*.45f,r*1.2f,a.clock,beat);
        if(a.reaction==POWER || a.reaction==VICTORY) {
            for(int i=0;i<2;i++) {
                float sx=x+(i==0?-1:1)*w*1.15f,sy=y-h*.72f;
                p.fillPoly(star(sx,sy,r*(.36f+.39f*beat),r*.18f,4,a.clock),GOLD);
            }
        } else if(a.reaction==DANGER || a.reaction==BOSS) {
            p.line(x+w*.85f,y-h*1.5f,x+w*.85f,y-h*.3f,GOLD,r*.3f);
            p.fillCircle(x+w*.85f,y+h*.3f,r*.21f,GOLD);
        }
    }

    private static void foamRod(Painter p,float x,float y,float r,float clock,float beat) {
        int segments=12;
        float[] spine=new float[(segments+1)*2];spine[0]=x;spine[1]=y;
        // The grip leads; the tip lags and bends through each reversal. Segment length stays fixed.
        for(int i=1;i<=segments;i++) {
            float u=(i-.5f)/segments;
            float angle=.45f*(float)Math.sin(clock*10f)+.85f*u*(float)Math.sin(clock*10f-u*1.5f)+.08f*beat;
            spine[i*2]=spine[(i-1)*2]+r*2.5f/segments*(float)Math.sin(angle);
            spine[i*2+1]=spine[(i-1)*2+1]-r*2.5f/segments*(float)Math.cos(angle);
        }
        p.polyline(spine,Glyph.mix(ROSE,INK,.58f),r*.64f);
        p.polyline(spine,ROSE,r*.54f);
        // Offset highlights follow the curved surface, including the rounded end caps.
        p.polyline(rodStripe(spine,-r*.045f),Glyph.mix(ROSE,0xFFFFFFFF,.24f),r*.38f);
        p.polyline(rodStripe(spine,-r*.095f),Glyph.mix(ROSE,0xFFFFFFFF,.53f),r*.20f);
        p.polyline(rodStripe(spine,-r*.12f),Glyph.mix(ROSE,0xFFFFFFFF,.80f),r*.065f);
        for(int i=1;i<=2;i++) {
            float dx=spine[(i+1)*2]-spine[(i-1)*2],dy=spine[(i+1)*2+1]-spine[(i-1)*2+1];
            float length=(float)Math.hypot(dx,dy),nx=-dy/length,ny=dx/length;
            p.line(spine[i*2]-nx*r*.23f,spine[i*2+1]-ny*r*.23f,
                    spine[i*2]+nx*r*.23f,spine[i*2+1]+ny*r*.23f,GOLD,r*.06f);
        }
    }
    private static float[] rodStripe(float[] spine,float offset) {
        float[] out=new float[spine.length];
        for(int i=0;i<spine.length;i+=2) {
            int before=Math.max(0,i-2),after=Math.min(spine.length-2,i+2);
            float dx=spine[after]-spine[before],dy=spine[after+1]-spine[before+1];
            float length=(float)Math.hypot(dx,dy);
            out[i]=spine[i]-dy/length*offset;
            out[i+1]=spine[i+1]+dx/length*offset;
        }
        return out;
    }

    /** Scale the existing collectible artwork without changing its body or accessories. */
    static final class Squash implements Painter {
        public int skin() { return p.skin(); }
        public int accessory(int who,int slot) {return p.accessory(who,slot);}
        public float accessorySize(float r) {return p.accessorySize(r*Math.max(sx,sy));}
    public DuckBodies ducks() { return p.ducks(); }
        public GatorCompanion gator() { return p.gator(); }
        final Painter p;final float cx,cy,sx,sy;
        Squash(Painter p,float x,float y,float squash) { this.p=p;cx=x;cy=y;sx=squash;sy=1f/squash; }
        float x(float x) { return cx+(x-cx)*sx; }
        float y(float y) { return cy+(y-cy)*sy; }
        float[] points(float[] a) { float[] b=a.clone();for(int i=0;i<b.length;i+=2){b[i]=x(b[i]);b[i+1]=y(b[i+1]);}return b; }
        public void fillPoly(float[] a,int c){p.fillPoly(points(a),c);}
        public void fillContours(float[][] a,int c){float[][] b=new float[a.length][];for(int i=0;i<a.length;i++)b[i]=points(a[i]);p.fillContours(b,c);}
        public void strokePoly(float[] a,int c,float w){p.strokePoly(points(a),c,w);}
        public void polyline(float[] a,int c,float w){p.polyline(points(a),c,w);}
        public void fillCircle(float x,float y,float r,int c){fillEllipse(x,y,r,r,c);}
        public void strokeCircle(float x,float y,float r,int c,float w){arc(x,y,r,r,0,360,c,w);}
        public void fillEllipse(float x,float y,float rx,float ry,int c){p.fillEllipse(x(x),y(y),rx*sx,ry*sy,c);}
        public void arc(float x,float y,float rx,float ry,float a,float sweep,int c,float w){p.arc(x(x),y(y),rx*sx,ry*sy,a,sweep,c,w);}
        public void fillRect(float l,float t,float r,float b,int c){p.fillRect(x(l),y(t),x(r),y(b),c);}
        public void line(float a,float b,float c,float d,int ink,float w){p.line(x(a),y(b),x(c),y(d),ink,w);}
        public void text(String s,float x,float y,float size,int c,int align,boolean bold){p.text(s,x(x),y(y),size,c,align,bold);}
    public void literalText(String s,float x,float y,float size,int c,int align,boolean bold){p.literalText(s,x(x),y(y),size,c,align,bold);}
        public void clipRect(float l,float t,float r,float b){p.clipRect(x(l),y(t),x(r),y(b));}
        public void clipOutCircle(float x,float y,float r){p.clipOutCircle(x(x),y(y),r*Math.max(sx,sy));}
        public void save(){p.save();} public void restore(){p.restore();}
        public void translate(float x,float y){p.translate(x*sx,y*sy);}
    }
}
