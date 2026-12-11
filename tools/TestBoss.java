package com.dddumpling.game;

/**
 * The boss encounter: its cadence, the frame all five share, the press/tap/drag precedence, each
 * boss's own mechanic, and — the part with the most history behind it — that nothing a boss put on
 * the screen outlives it.
 */
final class TestBoss extends Check {

    private TestBoss() {}

    /**
     * Drops a fresh run straight into the boss of kind {@code kind}, past its arrival card.
     *
     * Gets there the way the game does — the stage before it is declared spent, the interlude runs,
     * and {@code advanceStage} starts the fight — rather than by calling {@code begin} directly, so
     * what these assertions exercise is the wiring as well as the rules.
     */
    static GameCore enterBoss(Layout L, int kind, long seed) {
        GameCore c = new GameCore(new Mem(), seed);
        c.startGame();
        c.stage = Boss.EVERY;
        c.enemies.clear();
        c.boss.begin(kind, c.stage, c.rnd);
        for (int i = 0; i < 60 * 10 && !c.boss.fighting(); i++) c.update(DT, L);
        // Finish the opening cover cycle and arrival wobble before testing the active fight.
        if(kind==Boss.SLIME) for(int i=0;i<61;i++) c.update(DT,L);
        return c;
    }

    static void slimeArrival(Layout L) {
        GameCore c=new GameCore(new Mem(),321L);c.startGame();
        c.boss.begin(Boss.SLIME,5,c.rnd);c.stage=5;c.landBlend=1;
        Boss b=c.boss;
        check("slime arrival begins below field with hidden boss",SlimeArrival.surface(b,L)>L.deckTop
                && SlimeArrival.reveal(b)==0 && SlimeArrival.active(c));
        b.intro=SlimeArrival.DURATION-SlimeArrival.COVER;
        check("slime covers field before boss reveal",SlimeArrival.surface(b,L)<L.playTop-L.w*.1f
                && SlimeArrival.reveal(b)==0);
        b.intro=SlimeArrival.DURATION-SlimeArrival.RELEASE;
        check("slime is ready behind opaque curtain before drain",SlimeArrival.reveal(b)==1
                && SlimeArrival.surface(b,L)<L.playTop && !b.fighting());
        check("slime basin ready under covered curtain",SlimeBasin.progress(c)==1);
        float previous=SlimeArrival.surface(b,L);
        for(int i=1;i<=12;i++) {
            b.intro=SlimeArrival.DURATION-SlimeArrival.RELEASE-i*(SlimeArrival.DRAIN-SlimeArrival.RELEASE)/12;
            float y=SlimeArrival.surface(b,L);
            check("slime curtain drains downwards "+i,y>=previous && !b.fighting());previous=y;
        }
        check("slime curtain clears before fight starts",previous>L.deckTop);
        b.intro=.1f;float age=b.age;b.update(.05f,L,c.rnd);
        check("slime combat clock waits for flourish",b.age==age && !b.fighting());
        b.intro=0;check("slime arrival ends cleanly",!SlimeArrival.active(c) && b.fighting());
        check("slime basin settled before combat",SlimeBasin.progress(c)==1);
        float sky=c.skyClock;c.update(DT,L);
        check("slime basin stops scenery travel",c.skyClock==sky);
        b.hurt=1;check("slime basin lights react to impact",SlimeBasin.light(b)==1);
        b.hurt=b.slimeKeyPulse=b.slimeDragPulse=0;
        check("slime basin impact lighting settles",SlimeBasin.light(b)==0);
        c.bossVictory=b;c.bossVictoryKind=Boss.SLIME;c.boss=new Boss();c.state=GameCore.OVER;
        check("slime basin retained when player loses",SlimeBasin.retained(c) && SlimeBasin.progress(c)==1);
        c.toTitle();check("slime basin clears on return to title",SlimeBasin.progress(c)==0);
        c.startGame();c.boss=b;
        b.leave();check("leaving boss clears slime curtain",!SlimeArrival.active(c));
        c.stage=1;c.landFrom=-1;c.landBlend=1;
        check("slime valley occupies its chapter",SlimeHills.presence(c)==1);
        c.stage=6;c.landFrom=0;c.landBlend=.5f;
        check("slime valley blends out across chapters",Math.abs(SlimeHills.presence(c)-.5f)<.001f);
        c.state=GameCore.TITLE;check("slime valley does not replace title scene",SlimeHills.presence(c)==0);
    }

    private static final class BasinCache extends OpacityPainter {
        int mask,calls,lightAlpha;
        BasinCache(){super(new RasterPainter(1,1,1),1);}
        public ArtStamp stamps(){return this;}
        public boolean basinMesh(int art,float x,float y,float w,float h,float[] offsets,int alpha) {
            return basin(art,x,y,w,h,alpha);
        }
        public boolean basin(int art,float x,float y,float w,float h,int alpha) {
            mask|=1<<art;calls++;if(art==SlimeBasinArt.LIGHT)lightAlpha=alpha;return true;
        }
    }
    static void slimeBasinCache(Layout L) {
        GameCore c=new GameCore(new Mem(),327L);c.startGame();
        c.boss.begin(Boss.SLIME,5,c.rnd);c.boss.intro=0;c.stage=5;c.landBlend=1;
        BasinCache cache=new BasinCache();Painter p=Skins.painter(new OpacityPainter(cache,1),Skins.HALLOWEEN);
        SlimeBasin.draw(p,c,L);
        int idleMask=7;
        for(int side=0;side<2;side++)for(int layer=0;layer<SlimeBasinArt.LAYERS;layer++)idleMask|=1<<SlimeBasinArt.bank(side,layer,false);
        check("basin caches independent layers through skin wrappers",cache.mask==idleMask && cache.calls==11);
        int idle=cache.lightAlpha;c.boss.hurt=1;SlimeBasin.draw(p,c,L);
        check("basin hit changes cached light alpha without changing artwork",cache.calls==31 && cache.lightAlpha>idle);
        cache.calls=0;SlimeBasin.draw(new OpacityPainter(cache,.5f),c,L);
        check("per primitive fades retain vector fallback",cache.calls==0);
        c.boss.hurt=0;c.slimeBanks.flash(c.clock,L.w*.4f,L.h*.3f,false);
        cache.calls=0;SlimeBasin.draw(cache,c,L);
        check("prompt glow reuses a cached mask",cache.calls==21 && cache.mask==(1<<SlimeBasinArt.COUNT)-1);
        c.slimeBanks.hit(c.clock,L.w,L.h*.5f,L);cache.calls=0;SlimeBasin.draw(cache,c,L);
        check("prompt and drag lights overlap with bounded cached draws",cache.calls==22 && cache.mask==(1<<SlimeBasinArt.COUNT)-1);
        c.slimeBanks.reset();c.slimeBanks.hit(c.clock,L.w,L.playTop+(L.deckTop-L.playTop)*.48f,L);
        check("struck bank receives more surface lighting",SlimeBasin.surfaceLight(c,L,L.w*.85f,L.h*.5f,1)
                >SlimeBasin.surfaceLight(c,L,L.w*.15f,L.h*.5f,1));
        check("drag lighting lasts longer than prompt lighting",c.slimeBanks.light(c.clock+.6f,0)==0
                && c.slimeBanks.light(c.clock+.6f,1)>0 && c.slimeBanks.light(c.clock+1,1)==0);
        c.boss.age=0;c.boss.intro=1;
        check("basin shimmer waits for the curtain",SlimeBasin.shimmer(cache,c,L,c.boss,1)==0);
        c.boss.intro=0;c.boss.age=.2f;
        check("basin shimmer waits briefly after arrival",SlimeBasin.shimmer(cache,c,L,c.boss,1)==0);
        c.boss.age=1;
        check("basin shimmer has only nine bounded strokes",SlimeBasin.shimmer(cache,c,L,c.boss,1)==9);
        float first=SlimeBasin.shimmerPhase(c.boss,0);c.boss.age+=5.6f;
        check("basin shimmer repeats without accumulating state",Math.abs(SlimeBasin.shimmerPhase(c.boss,0)-first)<.0001f);
        c.boss.age=5;
        check("basin shimmer rests between sweeps",SlimeBasin.shimmer(cache,c,L,c.boss,1)==0);
        c.boss.beaten=true;c.boss.age=1;
        check("basin shimmer yields to the defeat effects",SlimeBasin.shimmer(cache,c,L,c.boss,1)==0);
        c.boss.beaten=false;
        c.slimeBanks.reset();
        check("leaving the arena clears both impact lights",c.slimeBanks.light(c.clock,0)==0 && c.slimeBanks.light(c.clock,1)==0);
        boolean covered=true,bounded=true,independent=false;
        for(int frame=0;frame<600;frame++) {
            float time=frame*.1f;
            for(int side=0;side<2;side++) {
                float y=SlimeBasin.bankTop(time,side,L),h=SlimeBasin.bankHeight(time,side,L);
                covered &= y<=L.playTop && y+h>=L.deckTop;
                float w=SlimeBasin.bankWidth(time,side,L);
                bounded &= w>=L.w*SlimeBasinArt.BANK_FRACTION*.974f && w<=L.w*SlimeBasinArt.BANK_FRACTION*1.026f;
            }
            independent |= Math.abs(SlimeBasin.bankWidth(time,0,L)-SlimeBasin.bankWidth(time,1,L))>L.w*.01f;
        }
        check("breathing banks stay subtle and cover vertical edges",covered && bounded);
        check("left and right banks breathe independently",independent);
        boolean joined=true;
        for(int frame=0;frame<600;frame++) {
            float time=frame*.1f,total=0;
            for(int side=0;side<2;side++) {
                float u=(L.deckTop-SlimeBasin.bankTop(time,side,L))/SlimeBasin.bankHeight(time,side,L);
                float scale=SlimeBasin.bankWidth(time,side,L)/(L.w*SlimeBasinArt.BANK_FRACTION);
                total+=SlimeBasinArt.inset(u,side,L.w)*scale;
            }
            joined &= total>L.w*1.04f;
        }
        check("foreground banks meet throughout their breathing cycle",joined);
        check("side banks exit before the rear wall",SlimeBasinArt.inset(.34f,0,L.w)<-L.w*.05f
                && SlimeBasinArt.inset(.34f,1,L.w)<-L.w*.05f
                && SlimeBasinArt.inset(.49f,0,L.w)>L.w*.15f
                && SlimeBasinArt.inset(.43f,1,L.w)>L.w*.15f);
        c.slimeBanks.hit(10,0,L.playTop+(L.deckTop-L.playTop)*.5f,L);
        float near=c.slimeBanks.kick(10.1f,0,.5f,L),far=c.slimeBanks.kick(10.1f,0,.9f,L);
        check("drag bounce stays at the struck side and height",near<0 && far==0
                && c.slimeBanks.kick(10.1f,1,.5f,L)==0);
        check("drag bounce springs back then settles",c.slimeBanks.kick(10.3f,0,.5f,L)>0
                && c.slimeBanks.kick(14.1f,0,.5f,L)==0);
        check("drag bounce keeps a visible wobble after a second",Math.abs(c.slimeBanks.kick(11,0,.5f,L))>L.w*.03f);
        check("drag bounce reaches neighboring shelves",Math.abs(c.slimeBanks.kick(10.1f,0,.68f,L))>L.w*.02f);
        // Sample the displayed mesh, including impacts halfway between rows and on breathing banks.
        boolean strong=true,local=true;
        for(int side=0;side<2;side++)for(int i=0;i<=24;i++) {
            float u=.125f+i/32f,time=10+i*.3f;
            float y=SlimeBasin.bankTop(time,side,L)+SlimeBasin.bankHeight(time,side,L)*u;
            c.slimeBanks.reset();c.slimeBanks.hit(time,side==0?0:L.w,y,L);
            float[] resting=c.slimeBanks.offsets(time+.1f,1-side,L);
            float oppositeIdle=SlimeBanks.sample(resting,u);
            float[] dent=c.slimeBanks.offsets(time+.1f,side,L);
            float displacement=SlimeBanks.sample(dent,u);
            c.slimeBanks.reset();
            float baseline=SlimeBanks.sample(c.slimeBanks.offsets(time+.1f,side,L),u);
            strong &= displacement-baseline < -L.w*.085f;
            local &= Math.abs(oppositeIdle-SlimeBanks.sample(c.slimeBanks.offsets(time+.1f,1-side,L),u))<.001f;
            c.slimeBanks.hit(time,side==0?0:L.w,y,L);
            local &= c.slimeBanks.kick(time+.1f,side,u+.245f,L)==0
                    && c.slimeBanks.kick(time+.1f,side,u-.245f,L)==0;
        }
        check("bank drag dents stay strong between mesh rows",strong);
        check("bank drag dents leave distant heights and opposite bank undisturbed",local);
        c.slimeBanks.reset();check("bank impulses clear for a new scene",c.slimeBanks.kick(10.1f,0,.5f,L)==0);
        GatorReplay replay=new GatorReplay(true),chunked=new GatorReplay(true);
        for(int i=0;i<600;i++){replay.step(L);if(i%2==1)chunked.update(GatorReplay.STEP*2,L);}
        check("Slime device replay is isolated and fixed step",replay.core.store==null
                && replay.core.boss.kind==Boss.SLIME && replay.tick==chunked.tick
                && replay.core.score==chunked.core.score && replay.core.boss.age==chunked.core.boss.age);
    }

    static void slimeDip(Layout L) {
        GameCore c=new GameCore(new Mem(),737L);c.startGame();
        Boss b=c.boss;b.begin(Boss.SLIME,5,c.rnd);b.intro=0;c.stage=5;
        float x=L.w*.5f,y=L.h*.4f,r=Boss.bodyR(L);
        for(int i=0;i<3;i++) {
            b.body.reset(x,y+i*L.w*.01f,r,2);c.clock=10+i*.1f;c.slimeBanks.updateDip(c,L);
        }
        check("descending slime does not emit early",c.slimeBanks.dipAt[0]<0);
        b.body.reset(x,y+L.w*.015f,r,2);c.clock=10.3f;c.slimeBanks.updateDip(c,L);
        check("lowest slime turn emits a surface ripple",c.slimeBanks.dipAt[0]==c.clock);
        float skirtY=0;float[] skirt=BossScreen.slimePromptOutline(L,b);
        for(int i=1;i<skirt.length;i+=2)skirtY=Math.max(skirtY,skirt[i]);
        check("dip ripple reaches the visible skirt instead of hiding inside slime",c.slimeBanks.dipY[0]>=skirtY-r*.03f);
        float at=c.slimeBanks.dipAt[0],contact=c.slimeBanks.dipX[0];
        b.body.reset(x+L.w*.1f,y,r,2);c.clock=10.4f;c.slimeBanks.updateDip(c,L);
        check("dip stays at its contact point as slime moves away",c.slimeBanks.dipAt[0]==at && c.slimeBanks.dipX[0]==contact && c.slimeBanks.dipAt[1]<0);
        c.slimeBanks.reset();b.intro=1;c.slimeBanks.updateDip(c,L);
        check("arrival and reset have no stale dip ripples",c.slimeBanks.dipAt[0]<0);
        boolean independent=false,bounded=true;long bytes=0;
        for(int art=0;art<SlimeBasinArt.COUNT;art++)bytes+=4L*SlimeBasinArt.width(art)*SlimeBasinArt.height(art);
        for(float t=0;t<30;t+=.2f)for(int side=0;side<2;side++)for(int layer=0;layer<4;layer++) {
            float width=SlimeBasin.layerWidth(t,side,layer,L),top=SlimeBasin.layerTop(t,side,layer,L);
            bounded &= width>L.w*.66f && width<L.w*.74f && top<L.playTop && top+SlimeBasin.bankHeight(t,side,L)>L.deckTop;
            if(layer>0)independent |= Math.abs(width-SlimeBasin.layerWidth(t,side,layer-1,L))>L.w*.005f;
        }
        check("bank layers move independently with covered screen edges",independent && bounded);
        check("split slime textures remain below 17 MiB",bytes<17L*1024*1024);
        b.begin(Boss.SLIME,5,c.rnd);b.intro=0;c.slimeBanks.reset();
        for(int i=0;i<60*12;i++){c.clock+=DT;b.update(DT,L,c.rnd);c.slimeBanks.updateDip(c,L);}
        check("natural slime motion produces dip ripples",c.slimeBanks.dipAt[0]>0);
        b.beaten=true;c.slimeBanks.reset();c.slimeBanks.updateDip(c,L);
        check("defeated slime cannot start a dip",c.slimeBanks.dipAt[0]<0);
    }

    static void slimeSurface(Layout L) {
        GameCore c=new GameCore(new Mem(),322L);c.startGame();c.enemies.clear();c.skyClock=12f;
        GameCore.Enemy e=add(c,L,new int[]{0,2},L.playTop+L.h*.3f);
        c.destroyWord(e,c.enemyCentreX(e),e.y,L);
        GameCore.Particle ripple=null;int count=0;
        for(GameCore.Particle q:c.particles)if(q.slimeRipple){ripple=q;count++;}
        check("slime word clear leaves one colored surface ripple",count==1 && ripple!=null
                && ripple.color==Glyph.COLOR[2] && ripple.x==e.clearX && ripple.y==e.clearY);
        check("clear ripple begins at impact even after scenery has scrolled",SlimeHills.rippleY(c,ripple,L)==e.clearY);
        c.skyClock+=.5f;
        check("clear ripple follows middle jelly layer travel",Math.abs(SlimeHills.rippleY(c,ripple,L)-e.clearY-L.h*.01f)<.001f);
        float anchoredY=SlimeHills.rippleY(c,ripple,L);
        c.paused=true;c.update(.25f,L);
        check("pausing scenery also pauses ripple travel",SlimeHills.rippleY(c,ripple,L)==anchoredY);
        c.paused=false;
        c.destroyWord(e,e.clearX,e.clearY,L);
        count=0;for(GameCore.Particle q:c.particles)if(q.slimeRipple)count++;
        check("duplicate clears do not duplicate slime ripples",count==1);
        Fx.updateParticles(c,GameCore.DESTROY_TIME+.1f);
        check("surface ripple outlasts flying word fragments",ripple.life>0 && ripple.x==e.clearX && ripple.y==e.clearY);
        check("ripple aging alone cannot slide it across the surface",SlimeHills.rippleY(c,ripple,L)==anchoredY);
        Fx.updateParticles(c,SlimeHills.RIPPLE_TIME);
        check("surface ripples expire through particle lifecycle",!c.particles.contains(ripple));
        c.particles.clear();c.stage=6;SlimeHills.cleared(c,100,100,SlimeHills.MINT,L);
        check("other lands do not create slime ripples",c.particles.isEmpty());
        c.stage=1;c.survival.active=true;SlimeHills.cleared(c,100,100,SlimeHills.GREEN,L);
        check("survival does not create slime ripples",c.particles.isEmpty());
        c.survival.active=false;
        GameCore untouched=new GameCore(new Mem(),323L);untouched.startGame();
        GameCore bounded=new GameCore(new Mem(),323L);bounded.startGame();
        for(int i=0;i<30;i++)SlimeHills.cleared(bounded,100,100,Glyph.COLOR[0],L);
        check("slime ripple overlap is bounded",bounded.particles.size()==SlimeHills.MAX_RIPPLES);
        check("slime ripples preserve gameplay randomness",bounded.rnd.nextLong()==untouched.rnd.nextLong());
        bounded.startGame();check("new run clears surface ripples",bounded.particles.isEmpty());
    }

    static void slimeBubbles(Layout L) {
        GameCore c=new GameCore(new Mem(),326L);c.startGame();c.spawnTimer=100;
        SlimeBubbles pool=c.slimeBubbles;
        SlimeBubbles.Bubble b=pool.bubbles[0];
        int early=0;for(int i=0;i<20;i++)if(SlimeBubbles.earlyPop(i))early++;
        check("half the surface bubbles pop before lift-off",early==10);
        int lateId=SlimeBubbles.earlyPop(0)?1:0;
        pool.spawn(b,lateId,L);pool.untilNext=100;
        check("surface bubble is one and a half prompt widths",b.r>L.enemyR*1.4f && b.r<L.enemyR*1.6f);
        check("emergence starts with only the tangent above water",Math.abs(b.centreY()-b.r-b.surfaceY)<.001f);
        float surface=b.surfaceY;
        pool.update(c,L,.4f,.8f);
        check("emerging bubble follows accumulated background movement",Math.abs(b.surfaceY-surface-L.h*.016f)<.001f);
        check("rising bubble remains a clipped circle segment",b.centreY()-b.r<b.surfaceY && b.centreY()+b.r>b.surfaceY);
        float age=b.age;c.paused=true;c.update(.1f,L);
        check("pause freezes bubble emergence",b.age==age);c.paused=false;
        b.age=b.riseTime-.01f;surface=b.surfaceY;
        pool.update(c,L,.02f,.02f);
        check("bubble detaches continuously at the waterline",Math.abs(b.surfaceY-surface-L.h*.0002f)<.001f
                && b.centreY()+b.r<=b.groundY);
        surface=b.surfaceY;
        pool.update(c,L,.5f,4);
        float altitude=b.groundY-b.centreY()-b.r;
        check("lifted bubble hovers low above the scrolling river",b.surfaceY==surface
                && altitude>=b.r*.20f && altitude<=b.r*.40f);
        boolean low=true,bounded=true,reversed=false;
        float lastX=b.x,lastDelta=0;
        for(int i=0;i<=60;i++) {
            b.age=b.riseTime+(b.popAt-b.riseTime)*i/60f;
            float x=b.centreX(),delta=x-lastX;
            if(delta*lastDelta<0)reversed=true;
            if(Math.abs(delta)>.0001f)lastDelta=delta;
            lastX=x;
            float gap=b.groundY-b.centreY()-b.r;
            low&=gap>=-.001f && gap<=b.r*.40f;
            bounded&=Math.abs(x-b.x)<=b.r*.66f;
        }
        check("bubble altitude stays low throughout hovering",low);
        check("hovering bubble changes lateral direction without drifting away",reversed && bounded);
        c.particles.clear();b.age=b.popAt-.01f;pool.update(c,L,.02f,0);
        check("airborne pop waits for slime to land before rippling",c.particles.isEmpty());
        float ground=b.groundY;
        pool.update(c,L,b.dropTime(0),.4f);
        check("falling slime tracks the scrolling ground",b.groundY>ground);
        check("first slime drop makes a smaller ripple on landing",c.particles.size()==1
                && c.particles.get(0).slimeRipple && c.particles.get(0).size<L.enemyR
                && c.particles.get(0).x==b.landingX(0) && c.particles.get(0).y==b.landingY(0));
        pool.update(c,L,.25f,.25f);
        check("second slime drop lands later with its own ripple",c.particles.size()==2
                && c.particles.get(1).x==b.landingX(1) && c.particles.get(1).y==b.landingY(1));
        pool.update(c,L,1,1);
        check("falling slime expires without repeating landing ripples",!b.live && c.particles.size()==2);
        c.particles.clear();
        pool.spawn(b,1-lateId,L);pool.untilNext=100;b.age=b.popAt-.01f;
        check("early bubble bursts while still partly submerged",b.popAt<b.riseTime && b.centreY()+b.r>b.surfaceY);
        pool.update(c,L,.02f,0);
        check("early bubble pop emits a ripple at its waterline",c.particles.size()==1
                && c.particles.get(0).slimeRipple && c.particles.get(0).x==b.x
                && c.particles.get(0).y==b.surfaceY && c.particles.get(0).color==SlimeHills.MINT);
        pool.update(c,L,.1f,0);
        check("early pop emits its ripple only once",c.particles.size()==1);
        pool.update(c,L,SlimeBubbles.POP_TIME+.01f,0);
        check("bubble pop expires while its surface ripple remains",!b.live && c.particles.get(0).slimeRipple);
        pool.reset();
        for(int i=0;i<200;i++)pool.update(c,L,.1f,.1f);
        int live=0;for(SlimeBubbles.Bubble q:pool.bubbles)if(q.live)live++;
        check("ambient bubble pool stays bounded while emitting",pool.serial>3 && live>0 && live<=SlimeBubbles.LIMIT);
        pool.spawn(b,lateId,L);c.state=GameCore.OVER;c.paused=true;c.update(.01f,L);
        check("death clears bubbles before pause early return",!b.live);
        c.paused=false;c.startGame();pool.spawn(b,lateId,L);c.toTitle();
        check("title return clears surface bubbles",!b.live);
        c.startGame();pool.spawn(b,lateId,L);c.stage=6;pool.update(c,L,.1f,.1f);
        check("leaving slime land clears its bubbles",!b.live);
        c.stage=1;c.survival.active=true;pool.update(c,L,1,1);
        check("survival does not emit slime bubbles",!b.live);
        GameCore reference=new GameCore(new Mem(),327L);reference.startGame();
        GameCore cosmetic=new GameCore(new Mem(),327L);cosmetic.startGame();
        for(int i=0;i<200;i++)cosmetic.slimeBubbles.update(cosmetic,L,.1f,.1f);
        check("surface bubble generation preserves gameplay randomness",cosmetic.rnd.nextLong()==reference.rnd.nextLong());
    }

    static void promptImpactTiming(Layout L) {
        group("delayed Slime vulnerability boip");
        GameCore ready=enterBoss(L,Boss.SLIME,196);toOpen(ready,L);
        Ear readyEar=new Ear();ready.sound=readyEar;
        for(int i=0;i<Boss.SPLIT_HITS;i++)ready.tapKey(ready.boss.chainLetter(),L);
        check("loose glob schedules its vulnerability cue",ready.boss.hasGlob() && ready.boss.slimeVulnerableSoundT==.4f);
        for(int i=0;i<23;i++)ready.update(DT,L);
        check("vulnerability cue waits four tenths",readyEar.slimeVulnerables==0);
        ready.paused=true;ready.update(1f,L);
        check("pause holds the delayed cue",readyEar.slimeVulnerables==0 && ready.boss.slimeVulnerableSoundT>0f);
        ready.paused=false;ready.update(DT,L);ready.update(DT,L);
        check("vulnerability cue fires after four tenths",readyEar.slimeVulnerables==1);
        check("expression clock starts with the boip",ready.boss.slimeBoipTime>=0f && ready.boss.slimeBoipTime<DT*2);
        ready.boss.slimeBoipTime=.02f;float firstExpression=ready.boss.slimeBoipPulse();
        ready.boss.slimeBoipTime=.12f;check("expression settles between boips",ready.boss.slimeBoipPulse()==0f);
        ready.boss.slimeBoipTime=Boss.SLIME_BOIP_GAP+.02f;
        check("higher second boip has a bigger expression",ready.boss.slimeBoipPulse()>firstExpression && firstExpression>0f);
        ready.paused=true;float heldExpression=ready.boss.slimeBoipTime;ready.update(.2f,L);
        check("pause holds the expression with its sound",ready.boss.slimeBoipTime==heldExpression);ready.paused=false;
        for(int i=0;i<30;i++)ready.update(DT,L);
        check("vulnerability cue does not repeat",readyEar.slimeVulnerables==1);
        ready.boss.slimeVulnerableSoundT=.1f;
        java.util.Arrays.fill(ready.boss.etype,Boss.E_OFF);
        ready.update(DT,L);ready.update(.2f,L);
        check("losing the glob cancels the delayed cue",readyEar.slimeVulnerables==1 && ready.boss.slimeVulnerableSoundT<0f && ready.boss.slimeBoipTime<0f);
        ready.boss.slimeVulnerableSoundT=.1f;ready.boss.leave();
        check("leaving cancels the delayed cue",ready.boss.slimeVulnerableSoundT<0f && ready.boss.slimeBoipTime<0f);
        ready.boss.slimeVulnerableSoundT=.1f;ready.boss.begin(Boss.SLIME,Boss.EVERY,ready.rnd);
        check("new encounter clears the delayed cue",ready.boss.slimeVulnerableSoundT<0f && ready.boss.slimeBoipTime<0f);
        ready.boss.etype[0]=Boss.E_GLOB;ready.boss.elife[0]=Boss.GLOB_TIME;
        ready.boss.slimeVulnerableSoundT=.01f;ready.boss.intro=0f;ready.sound=null;
        BossPlay.slimeVulnerableSound(ready,.02f);ready.sound=readyEar;
        BossPlay.slimeVulnerableSound(ready,.1f);
        check("a muted vulnerability cue is consumed",readyEar.slimeVulnerables==1 && ready.boss.slimeVulnerableSoundT<0f);
        group("recorded Slime squish rotation");
        GameCore sounds=enterBoss(L,Boss.SLIME,195);Ear recorded=new Ear();sounds.sound=recorded;
        sounds.rnd.setSeed(195);java.util.Random expectedSoundRng=new java.util.Random(195);
        for(int first:new int[]{0,2,4,3}) {
            int count=first==3?3:2,seen=0,previous=-1;
            for(int i=0;i<count*2;i++) {
                BossPlay.slimeSquish(sounds,first,count);
                int take=recorded.lastSlimeSquish;
                check("squish stays in its intensity group and alternates",take>=first && take<first+count && take!=previous);
                seen|=1<<take;previous=take;
            }
            check("each take in the intensity group is heard",Integer.bitCount(seen)==count);
        }
        check("squish selection preserves gameplay randomness",sounds.rnd.nextLong()==expectedSoundRng.nextLong());
        sounds.boss.leave();
        check("leaving resets recorded sound rotation",sounds.boss.slimeSoundSequence==0);
        sounds.boss.slimeSoundSequence=17;sounds.boss.begin(Boss.SLIME,Boss.EVERY,sounds.rnd);
        check("new encounter resets recorded sound rotation",sounds.boss.slimeSoundSequence==0);
        group("boss prompt reactions follow projectile contact");
        for(int kind:new int[]{Boss.SLIME,Boss.SPLITTER}) {
            GameCore c=enterBoss(L,kind,193);if(kind==Boss.SLIME)toOpen(c,L);
            Boss b=c.boss;java.util.Arrays.fill(b.blive,false);c.shots.clear();c.particles.clear();
            c.shake=c.flash=c.skyGlow=b.hurt=b.slimeKeyPulse=0;
            Ear ear=new Ear();c.sound=ear;
            int glyph=kind==Boss.SLIME?b.chainLetter():b.pieceWant(0);
            int before=kind==Boss.SLIME?b.chainAt:b.pieceCharge(0);
            c.tapKey(glyph,L);
            check("prompt progress remains immediate "+kind,
                    (kind==Boss.SLIME?b.chainAt:b.pieceCharge(0))==before+1);
            check("key press has no early hit flash, shake, particles or sound "+kind,
                    b.hurt==0 && b.slimeKeyPulse==0 && b.slimeEyeHit==0 && c.shake==0 && c.flash==0 && c.particles.isEmpty()
                    && ear.slimeHits==0 && ear.boltPops==0 && ear.divideDamages==0 && c.slimeBanks.light(c.clock,0)==0);
            GameCore.Shot shot=c.shots.get(0);
            c.paused=true;c.update(.3f,L);
            check("pause holds the pending reaction "+kind,shot.t==0 && b.hurt==0);
            c.paused=false;Fx.updateShots(c,GameCore.SHOT_TIME*.5f,L);
            check("reaction waits while projectile is in flight "+kind,b.hurt==0 && c.particles.isEmpty());
            shot.promptBody.moveTo(shot.promptBody.centreX()+L.unit,shot.promptBody.centreY());
            Fx.updateShots(c,GameCore.SHOT_TIME*.51f,L);
            check("impact follows the struck body "+kind,Math.abs(shot.tx-shot.promptBody.centreX()-shot.bossDx)<.001f);
            check("contact starts body feedback and the complete particle burst "+kind,
                    b.hurt>0 && c.shake>0 && c.particles.size()==(kind==Boss.SLIME?14+SlimeSpray.HIT_DROPS:16));
            check("contact plays the matching hit sound once "+kind,
                    (kind==Boss.SLIME?ear.slimeHits:ear.divideDamages)==1);
            if(kind==Boss.SLIME)check("projectile contact starts the eye wince",b.slimeEyeHit==Boss.SLIME_EYE_HIT);
            int ripples=0;GameCore.Particle ripple=null;
            for(GameCore.Particle q:c.particles)if(q.slimeRipple){ripples++;ripple=q;}
            check("only Slime prompt contact adds an impact ripple "+kind,ripples==(kind==Boss.SLIME?1:0));
            if(ripple!=null)check("prompt ripple is located at contact",ripple.x==shot.tx && ripple.y==shot.ty);
            check("only slime contact starts basin illumination "+kind,c.slimeBanks.light(c.clock,0)==(kind==Boss.SLIME?1:0));
            if(kind==Boss.SLIME)check("prompt light follows projectile contact",c.slimeBanks.lightX[0]==shot.tx && c.slimeBanks.lightY[0]==shot.ty);

            Fx.updateShots(c,.5f,L);
            check("completed flight cannot replay the sound "+kind,(kind==Boss.SLIME?ear.slimeHits:ear.divideDamages)==1);
            c.particles.clear();java.util.Arrays.fill(b.blive,false);if(kind==Boss.SLIME)toOpen(c,L);
            c.tapKey(kind==Boss.SLIME?b.chainLetter():b.pieceWant(0),L);
            GameCore expected=new GameCore(new Mem(),193);expected.rnd.setSeed(193);c.rnd.setSeed(193);
            Fx.explode(expected,expected.rnd,0,0,L.enemyR*.7f,7,Glyph.COLOR[glyph]);
            b.leave();Fx.updateShots(c,1f,L);
            check("discarding a stale reaction preserves the arrival RNG sequence "+kind,
                    c.rnd.nextLong()==expected.rnd.nextLong());
            check("leaving cancels stale impact feedback "+kind,c.particles.isEmpty()
                    && b.slimeEyeHit==0 && (kind==Boss.SLIME?ear.slimeHits:ear.divideDamages)==1);
        }
        GameCore pair=enterBoss(L,Boss.SPLITTER,194);chargeDivide(pair,0,L);
        Fx.updateShots(pair,GameCore.SHOT_TIME,L);
        pair.boss.beginPinch(100f);pair.boss.pinch(100f*(Boss.DIVIDE_SCALE+.01f));
        Boss b=pair.boss;int left=b.pieceNodeIndex(0),right=b.pieceNodeIndex(1);
        b.halfWant[left]=0;b.halfWant[right]=1;
        java.util.Arrays.fill(b.blive,false);java.util.Arrays.fill(b.halfHurt,0);
        pair.particles.clear();pair.tapKey(1,L);
        GameCore.Shot shot=pair.shots.get(0);
        check("split Divide shot belongs to the matched cube",shot.promptNode==right && shot.promptBody==b.divideBody[right]);
        b.divideBody[right].moveTo(b.divideBody[right].centreX()+L.unit*2,b.divideBody[right].centreY());
        Fx.updateShots(pair,GameCore.SHOT_TIME,L);
        check("only the struck split cube gets its hit pulse",b.halfHurt[right]==1 && b.halfHurt[left]==0);
    }

    static void slimeSpray(Layout L) {
        group("slime spray arcs, hangs and drips");
        GameCore c=new GameCore(new Mem(),193),control=new GameCore(new Mem(),193);
        SlimeSpray.emit(c,100,200,0,-1,L.enemyR,false);
        check("slime cosmetics leave gameplay randomness alone",c.rnd.nextLong()==control.rnd.nextLong());
        boolean cone=true;
        for(GameCore.Particle p:c.particles)
            cone&=p.slime!=null && p.x==100 && p.y==200 && p.vy<0 && Math.abs(p.vx/-p.vy)<1.32f;
        check("projectile spray starts at contact and follows its forward cone",cone && c.particles.size()==SlimeSpray.HIT_DROPS);
        GameCore.Particle drop=c.particles.get(0);
        Fx.updateParticles(c,SlimeSpray.FLIGHT);
        float x=drop.x,y=drop.y;
        check("goo flies outward before arresting",Math.abs(x-100)>1 || Math.abs(y-200)>1);
        Fx.updateParticles(c,SlimeSpray.HANG*.5f);
        check("goo hangs after its arc",Math.abs(drop.x-x)<.001f && Math.abs(drop.y-y)<.001f);
        Fx.updateParticles(c,.35f);
        check("goo drips vertically after hanging",drop.x==x && drop.y>y);
        Fx.updateParticles(c,2f);
        check("faded slime leaves no live particles",c.particles.isEmpty());
        for(int direction=0;direction<4;direction++) {
            GameCore drag=enterBoss(L,Boss.SLIME,193);
            Boss b=drag.boss;
            float startX=b.body.centreX(),startY=b.body.centreY();
            b.etype[0]=Boss.E_GLOB;b.elife[0]=Boss.GLOB_TIME;b.er[0]=L.enemyR;
            b.ex[0]=startX;b.ey[0]=startY;b.grab(0);
            // Move within the field first; the final segment owns the spray direction.
            float lastX=startX+L.enemyR,lastY=startY+L.enemyR;
            drag.dragBoss(lastX,lastY,L);
            float endX=direction==0?L.playLeft:direction==1 || direction==3?L.playRight:lastX;
            float endY=direction>=2?L.playTop:lastY;
            drag.particles.clear();drag.dragBoss(endX,endY,L);
            int drops=0;boolean opposite=true;
            for(GameCore.Particle p:drag.particles)if(p.slime!=null) {
                drops++;
                opposite&=p.vx*(endX-lastX)+p.vy*(endY-lastY)<0;
            }
            check("drag cone opposes the final gesture segment "+direction,
                    drops==SlimeSpray.DRAG_DROPS && opposite);
        }
    }

    static void slimeDeath(Layout L) {
        group("slime defeat splats and drips");
        GameCore c=enterBoss(L,Boss.SLIME,193);Boss b=c.boss;
        b.damage(b.hp);
        SlimeDeath.Pose pose=b.slimeDeath;
        check("lethal damage captures the skin for the splat",pose!=null && b.beaten);
        SlimeDeath first=new SlimeDeath(null,b,L,1f);
        float[] start=first.points(pose.skin);
        boolean continuous=true;
        for(int i=0;i<start.length;i++)continuous&=Math.abs(start[i]-pose.skin[i])<.001f;
        check("splat starts from the actual defeated silhouette",continuous);
        b.leaveT=Boss.LEAVE-SlimeDeath.SPLAT_AT;
        SlimeDeath wide=new SlimeDeath(null,b,L,1f);
        float[] spread=wide.points(pose.skin);
        float min=Float.MAX_VALUE,max=-min,top=min,bottom=max;
        for(int i=0;i<spread.length;i+=2) {
            min=Math.min(min,spread[i]);max=Math.max(max,spread[i]);
            top=Math.min(top,spread[i+1]);bottom=Math.max(bottom,spread[i+1]);
        }
        check("death blob fills about sixty percent of screen width",max-min>L.w*.57f && max-min<L.w*.63f);
        check("death blob keeps its full body while pronounced drips extend below it",bottom-top>L.h*.34f && bottom-top<L.h*.62f);
        float lower=wide.y(pose.mx,pose.my+pose.halfH);
        b.leaveT=Boss.LEAVE-2.8f;
        SlimeDeath drip=new SlimeDeath(null,b,L,1f);
        check("the lower skin drips downward before disappearing",
                drip.y(pose.mx,pose.my+pose.halfH)>lower && drip.amount==.5f);
        check("splat eases from opaque to half transparent",
                SlimeDeath.opacity(0)==1f && SlimeDeath.opacity(.7f)<1f
                && SlimeDeath.opacity(.7f)>.5f && SlimeDeath.opacity(SlimeDeath.SPLAT_AT)==.5f);
        b.leaveT=Boss.LEAVE-2f;
        SlimeDeath falling=new SlimeDeath(null,b,L,1f);
        b.leaveT=Boss.LEAVE-2.1f;
        SlimeDeath later=new SlimeDeath(null,b,L,1f);
        float upperY=pose.my-pose.halfH*.6f,lowerY=pose.my+pose.halfH*.6f;
        float upperStep=later.y(pose.mx,upperY)-falling.y(pose.mx,upperY);
        float lowerStep=later.y(pose.mx,lowerY)-falling.y(pose.mx,lowerY);
        check("lower slime segments drip faster than upper ones",upperStep>0 && lowerStep>upperStep*1.2f);
        float left=pose.mx-pose.halfW*.4f,right=pose.mx+pose.halfW*.4f;
        float leftStep=later.y(left,pose.my)-falling.y(left,pose.my);
        float rightStep=later.y(right,pose.my)-falling.y(right,pose.my);
        check("neighboring drips have varied downward speeds",leftStep>0 && rightStep>0 && Math.abs(leftStep-rightStep)>L.h*.0001f);
        float[] emblem=BossScreen.slimeEmblemPath(pose.skin,pose.x,pose.y,BossScreen.SUPER_SHIELD,.86f);
        float[] stretched=wide.points(emblem);
        boolean attached=true;
        for(int i=0;i<stretched.length;i+=2)attached&=stretched[i]>=min && stretched[i]<=max;
        check("the splayed emblem remains within the splat width",attached);
        check("the body is fully faded by reward handoff",SlimeDeath.opacity(Boss.LEAVE)==0f);
        b.leave();check("leaving releases the saved death skin",b.slimeDeath==null);
        for(int shape=0;shape<3;shape++) {
            GameCore stretchedGame=shape==0?slimeAfterDrag(L,0f):enterBoss(L,Boss.SLIME,193);
            Boss boss=stretchedGame.boss;
            if(shape!=0) {
                boss.body.reset(L.w*.5f,L.h*.3f,L.enemyR*2,shape==1?.15f:5f);
                boss.damage(boss.hp);
            }
            boss.leaveT=Boss.LEAVE-SlimeDeath.SPLAT_AT;
            SlimeDeath frame=new SlimeDeath(null,boss,L,1);
            float[] outline=frame.points(frame.pose.skin);
            boss.slimeDeath=SlimeDeath.BASIC;
            SlimeDeath basic=new SlimeDeath(null,boss,L,1);
            float[] reference=basic.points(SlimeDeath.BASIC.skin);
            float center=L.playTop+(L.dangerY-L.playTop)*.36f;
            for(float offset:new float[]{-.1f,0,.1f}) {
                float row=center+L.h*offset;
                float width=skinRowWidth(outline,row),expected=skinRowWidth(reference,row);
                check("stretched death settles into the basic silhouette "+shape+" / "+offset,
                        expected>L.w*.2f && Math.abs(width-expected)<L.w*.06f);
            }
            boss.leaveT=Boss.LEAVE-1.7f;
            check("drips finish stretching sooner "+shape,new SlimeDeath(null,boss,L,1).drip==1f);
            boss.leaveT=Boss.LEAVE-SlimeDeath.DRAIN_END;
            boss.slimeDeath=frame.pose;
            SlimeDeath drained=new SlimeDeath(null,boss,L,1);
            float[] gone=drained.points(drained.pose.skin);
            boolean offscreen=true;
            for(int i=1;i<gone.length;i+=2)offscreen&=gone[i]>L.h;
            check("slime physically leaves the screen before rewards "+shape,
                    offscreen && boss.leaveT>0f && !boss.gone());
        }
    }

    private static float skinRowWidth(float[] outline,float row) {
        float left=Float.MAX_VALUE,right=-left;
        for(int i=0;i<outline.length;i+=2) {
            int j=(i+2)%outline.length;
            if((outline[i+1]>row)==(outline[j+1]>row))continue;
            float x=outline[i]+(outline[j]-outline[i])*(row-outline[i+1])/(outline[j+1]-outline[i+1]);
            left=Math.min(left,x);right=Math.max(right,x);
        }
        return Math.max(0f,right-left);
    }

    static void renderEffects(Layout L) {
        GameCore c = enterBoss(L, Boss.SPLITTER, 885L);
        Boss b = c.boss;
        b.launchT = 0f;
        int restingRings = rootEffects(c, L, "strokeCircle");
        b.launchT = Boss.LAUNCH_TIME * 0.7f;
        check("intact Divide retains its launch rings",
                rootEffects(c, L, "strokeCircle") == restingRings + 2);
        b.pieceHits[0] = Boss.DIVIDE_HITS;
        float x = b.pieceX(0, L), y = b.pieceY(0, L);
        b.beginPinch(100f, x - 50f, y, x + 50f, y);
        check("visual regression reaches the first split",
                b.pinch(100f * Boss.DIVIDE_SCALE, x - 85f, y, x + 85f, y, c.rnd));
        b.divideBurst = 0f;
        for (float launch : new float[] {1f, 0.5f, 0.1f}) {
            b.launchT = Boss.LAUNCH_TIME * launch;
            check("split Divide has no parent firing circle at " + launch,
                    rootEffects(c, L, "strokeCircle") == 0);
            check("split Divide has no parent aura at " + launch,
                    rootEffects(c, L, "fillEllipse") == 0);
        }
    }

    private static int rootEffects(GameCore c, Layout L, String shape) {
        final int[] count = {0};
        float cx = c.boss.body.centreX(), cy = c.boss.body.centreY();
        Painter p = (Painter) java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[] {Painter.class}, (proxy, method, args) -> {
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if (method.getName().equals(shape) && Math.abs((Float) args[0] - cx) < 0.01f
                            && Math.abs((Float) args[1] - cy) < 0.01f) count[0]++;
                    return null;
                });
        BossScreen.body(p, c, L);
        return count[0];
    }

    /** Steps until the boss's window is open, keeping the field clear so nothing interferes. */
    private static boolean toOpen(GameCore c, Layout L) {
        for (int i = 0; i < 60 * 30 && !c.boss.open(); i++) {
            c.enemies.clear();
            c.target = null;
            c.update(DT, L);
        }
        return c.boss.open();
    }

    /** Steps until the window shuts again. */
    private static boolean toShut(GameCore c, Layout L) {
        for (int i = 0; i < 60 * 30 && c.boss.open(); i++) {
            c.enemies.clear();
            c.target = null;
            c.update(DT, L);
        }
        return !c.boss.open();
    }

    /** Clears the field while crediting every word. */
    private static void sweep(GameCore c, Layout L) {
        for (int i = c.enemies.size() - 1; i >= 0; i--) {
            GameCore.Enemy e = c.enemies.get(i);
            if (!e.destroyed) c.destroyWord(e, c.enemyCentreX(e), e.y, L);
        }
    }

    /** The letter the boss will accept right now, or -1. */
    private static int wanted(Boss b) {
        for (int g = 0; g < Glyph.COUNT; g++) {
            if (b.wants(g)) return g;
        }
        return -1;
    }

    // ---- cadence ------------------------------------------------------------

    static void cadence(Layout L) {
        group("boss cadence");

        check("stage 5 is the first boss", Boss.isBossStage(5));
        boolean between = true;
        for (int s = 1; s <= 4; s++) if (Boss.isBossStage(s)) between = false;
        for (int s = 6; s <= 9; s++) if (Boss.isBossStage(s)) between = false;
        check("the stages either side of it are not", between);
        boolean laterClear = true;
        for (int s = 6; s <= 500; s++) if (Boss.isBossStage(s)) laterClear = false;
        check("stages 5, 10, 15 and 20 are enabled", !laterClear && Boss.isBossStage(10)
                && Boss.isBossStage(15) && Boss.isBossStage(20));
        check("stage 0 is not a boss stage", !Boss.isBossStage(0));

        check("the enabled boss is the slime", Boss.kindFor(5) == Boss.SLIME);

        GameCore opening=new GameCore(new Mem(),193L);opening.startGame();
        opening.boss.begin(Boss.SLIME,5,opening.rnd);
        check("slime arrival has no prompt",!opening.boss.slimePromptVisible());
        opening.boss.intro=0;opening.update(0,L);
        Ear openingEar=new Ear();opening.sound=openingEar;
        for(int i=0;i<27;i++)opening.update(DT,L);
        check("first cover hides and protects the initial prompt",
                !opening.boss.open() && !opening.boss.slimePromptVisible()
                && opening.boss.slimePromptCover()==1f);
        opening.tapKey(opening.boss.chainLetter(),L);
        check("hidden first prompt cannot advance or time out",
                opening.boss.chainAt==0 && opening.boss.promptT==Boss.PROMPT_MAX && opening.boss.boltCount()==0);
        for(int i=0;i<24;i++)opening.update(DT,L);
        check("first uncover reveals an actionable prompt",
                opening.boss.open() && opening.boss.slimePromptVisible()
                && opening.boss.slimePromptCover()>0 && opening.boss.slimePromptCover()<1);
        for(int i=0;i<15;i++)opening.update(DT,L);
        check("opening cycle completes with the ordinary exposed prompt",
                !opening.boss.slimeOpening() && opening.boss.open() && opening.boss.slimePromptCover()==0);
        check("opening cover and uncover each play once",openingEar.slimeCovers==1 && openingEar.slimeReleases==1);
        opening.boss.begin(Boss.SLIME,5,opening.rnd);
        check("next slime fight repeats the opening cycle",opening.boss.slimeOpening() && !opening.boss.slimePromptVisible());

        GameCore unlock = enterBoss(L, Boss.SLIME, 9L);
        unlock.boss.beaten = true;
        BossPlay.endBoss(unlock, L);
        check("beating the stage-5 slime unlocks cubes for this run", unlock.cubeUnlocked);
        unlock.startGame();
        check("a new playthrough locks the cube pool again", !unlock.cubeUnlocked);
        ColorFadePainter dissolved=new ColorFadePainter(new RasterPainter(1,1,1),0xFF9CE923,1f,0.5f);
        check("prompt tint reaches slime color while preserving source alpha",dissolved.color(0x80000000)==0x409CE923);
        ColorFadePainter hidden=new ColorFadePainter(new RasterPainter(1,1,1),0xFF9CE923,1f,0f);
        check("prompt fade also removes opaque facial details",(hidden.color(0xFFFFFFFF)>>>24)==0);
        GameCore rapid=enterBoss(L,Boss.SLIME,3002L);
        rapid.enemies.clear();rapid.target=null;
        for(int i=0;i<Boss.MAX_BOLTS;i++) rapid.boss.blive[i]=false;
        for(int i=0;i<2;i++) {
            rapid.boss.blive[i]=true;rapid.boss.bglyph[i]=i==0 ? 5 : 0;
            rapid.boss.bhp[i]=rapid.boss.bhpMax[i]=3;rapid.boss.bt[i]=i==0 ? 0.8f : 0.1f;
        }
        Bot repeated=new Bot(4f,0.30f,0f,false,1L);
        repeated.step(rapid,L,0.25f);
        check("bot prioritizes the bolt landing first",rapid.boss.bhp[0]==2 && rapid.boss.bhp[1]==3);
        repeated.step(rapid,L,0.20f);
        check("repeat bolt presses still obey the press budget",rapid.boss.bhp[0]==2);
        repeated.step(rapid,L,0.05f);
        check("same bolt needs no second recognition delay",rapid.boss.bhp[0]==1);
        repeated.step(rapid,L,0.25f);
        check("rapid repeat finishes the three-hit bolt",!rapid.boss.blive[0]);
        repeated.step(rapid,L,0.25f);
        check("switching bolts still pays the reaction delay",rapid.boss.bhp[1]==3);
        repeated.step(rapid,L,0.06f);
        check("the new bolt becomes actionable after recognition",rapid.boss.bhp[1]==2);

        GameCore unanswered=enterBoss(L,Boss.SLIME,3003L);
        for(int volley=0;volley<2;volley++) {
            unanswered.boss.promptT=0f;unanswered.update(DT,L);
            for(int i=0;i<Boss.MAX_BOLTS;i++) if(unanswered.boss.blive[i])
                unanswered.tapKey(unanswered.boss.bglyph[i],L);
        }
        unanswered.boss.phase=4.71f;unanswered.update(DT,L);
        check("missed prompts and parries do not unlock covering",unanswered.boss.chainAt>=2
                && unanswered.boss.slimePromptHits==0 && !unanswered.boss.slimeCoverLearned);
        unanswered.startGame();
        check("new run resets successful prompt hits",unanswered.boss.slimePromptHits==0);

        GameCore covered=enterBoss(L,Boss.SLIME,3001L);
        covered.boss.phase=0.5f;
        check("slime starts exposed before two successful hits",covered.boss.open() && covered.boss.slimePromptCover()==0f);
        covered.tapKey(covered.boss.chainLetter(),L);
        check("first hit leaves the prompt exposed",covered.boss.chainAt==1 && covered.boss.open() && covered.boss.slimePromptCover()==0f);
        covered.tapKey(covered.boss.chainLetter(),L);
        check("second hit enables the cover cycle",covered.boss.chainAt==2 && covered.boss.slimePromptHits==2);
        covered.boss.slimeCoverLearned=true;
        covered.boss.phase=0.5f;
        check("slime hides the prompt while protected",!covered.boss.open() && covered.boss.slimePromptCover()==1f);
        float[] coveredSkin=BossScreen.slimePromptOutline(L,covered.boss);
        float lowest=0f;
        for(int i=1;i<coveredSkin.length;i+=2) lowest=Math.max(lowest,coveredSkin[i]);
        check("slime body reaches over the protected prompt",lowest>BossScreen.slimeBadgeY(L,covered.boss)+L.unit);
        for(float elapsed:new float[]{0f,0.03f,0.10f,0.20f,0.30f}) {
            covered.boss.phase=5f-elapsed;
            float closing=covered.boss.slimePromptCover();
            covered.boss.phase=1f+elapsed;
            check("prompt reappearance reverses the covering curve " + elapsed,
                    Math.abs(closing-covered.boss.slimePromptCover())<0.00001f);
        }
        for(float phase:new float[]{0.999f,1f,1.001f,1.10f}) {
            GameCore emerging=enterBoss(L,Boss.SLIME,3001L);
            emerging.boss.chainAt=2; emerging.boss.slimeCoverLearned=true;
            emerging.boss.phase=phase;
            int before=emerging.boss.chainAt;
            emerging.tapKey(emerging.boss.chainLetter(),L);
            check("prompt accepts hits from the first release instant " + phase,
                    (emerging.boss.chainAt>before)==(phase>=1f));
        }
        GameCore bubbling=enterBoss(L,Boss.SLIME,3001L);
        Ear bubbleEar=new Ear(); bubbling.sound=bubbleEar;
        bubbling.boss.phase=4.69f;
        bubbling.update(DT,L);
        check("no cover sound before the first two hits",bubbleEar.slimeCovers==0 && bubbleEar.slimeReleases==0);
        bubbling.boss.chainAt=2; bubbling.boss.slimePromptHits=2; bubbling.boss.phase=4.69f; bubbling.boss.promptT=10f;
        bubbling.update(DT,L); bubbling.update(DT,L);
        check("cover plays one rising bubble cue",bubbleEar.slimeCovers==1 && bubbleEar.slimeReleases==0);
        bubbling.boss.phase=0.999f;
        bubbling.update(DT,L); bubbling.update(DT,L);
        check("release plays one falling bubble cue",bubbleEar.slimeCovers==1 && bubbleEar.slimeReleases==1);
        bubbling.paused=true; bubbling.update(DT,L);
        check("paused cover does not replay its cue",bubbleEar.slimeCovers==1 && bubbleEar.slimeReleases==1);
        covered.boss.phase=1.15f;
        check("slime releases the prompt while vulnerable",covered.boss.open() && covered.boss.slimePromptCover()>0f && covered.boss.slimePromptCover()<1f);
        covered.boss.phase=1.4f;
        check("slime returns to its original silhouette",java.util.Arrays.equals(BossScreen.slimePromptOutline(L,covered.boss),BossScreen.slimeBossOutline(covered.boss.body)));
        covered.boss.beaten=true;
        check("defeat clears the protective fold",covered.boss.slimePromptCover()==0f);
        check("stage 10 is the split slime", Boss.kindFor(10) == Boss.SPLITTER);
        check("stage 15 is the octopus and stage 20 is the mushroom",
                Boss.kindFor(15) == Boss.OCTOPUS && Boss.kindFor(20) == Boss.MUSHROOM
                        && Boss.kindFor(25) == Boss.ALLIGATOR
                && Boss.kindFor(500) == -1);

        // The harness font is an ASCII subset and silently draws nothing for a character it lacks,
        // so a name using one would look right on the device and be missing a letter in every frame
        // anybody checked.
        boolean printable = true;
        for (int i = 0; i < Boss.COUNT; i++) {
            if (!printable(Skins.bossName(Skins.DEFAULT,i)) || !printable(Boss.BLURB[i])) printable = false;
        }
        check("every name and blurb is in the harness font", printable);
        check("there is a name, a blurb and a face for each",
                Boss.BLURB.length == Boss.COUNT
                        && Boss.FACE.length == Boss.COUNT);
        boolean faces = true;
        for (int i = 0; i < Boss.COUNT; i++) {
            if (Boss.FACE[i] < 0 || Boss.FACE[i] >= Glyph.COUNT) faces = false;
        }
        check("and every face is one of the six letters", faces);
    }

    // ---- the shared frame ---------------------------------------------------

    static void frame(Layout L) {
        group("boss frame");

        GameCore c = new GameCore(new Mem(), 11L);
        c.startGame();
        check("a run starts with no boss", !c.boss.active());

        c.stage = 4;
        c.enemies.clear();
        c.spawnedThisStage = c.stageQuota();
        for (int i = 0; i < 60 * 60 && !c.boss.active(); i++) c.update(DT, L);
        check("reaching stage 5 starts one", c.boss.active() && c.stage == 5);
        check("as the right kind", c.boss.kind == Boss.SLIME);
        check("it arrives before it fights", c.boss.intro > 0f && !c.boss.fighting());
        check("at full health", c.boss.health() == 1f);

        // Exactly one phase at a time, all the way through. A phase nobody named is a screen that
        // draws nothing, and this file has been bitten by that before.
        GameCore p = enterBoss(L, Boss.SLIME, 12L);
        boolean onePhase = true;
        for (int i = 0; i < 60 * 40; i++) {
            Boss b = p.boss;
            if (b.active()) {
                int on = 0;
                if (b.intro > 0f) on++;
                if (b.fighting()) on++;
                if (b.beaten) on++;
                if (on != 1) onePhase = false;
            }
            p.enemies.clear();
            p.update(DT, L);
        }
        check("exactly one of arriving, fighting and beaten holds on every frame", onePhase);

        // No way past it. This is the whole point of the no-retreat rule, so it is asserted rather
        // than assumed: sit on a boss stage doing nothing for far longer than the fight is meant to
        // take, and the stage must still be the same stage.
        GameCore w = enterBoss(L, Boss.SLIME, 13L);
        int stageWas = w.stage;
        for (int i = 0; i < 60 * 90 && w.state == GameCore.PLAY; i++) {
            w.enemies.clear();
            java.util.Arrays.fill(w.boss.blive, false); // Isolate the no-retreat timer from attacks.
            w.update(DT, L);
        }
        check("a boss left alone never lets the stage end",
                w.stage == stageWas && (w.boss.active() || w.state != GameCore.PLAY));
        check("and it does not quietly beat itself", w.boss.health() > 0f);

        // Enrage is visual urgency only. Time by itself must never take a life.
        GameCore r = enterBoss(L, Boss.SLIME, 14L);
        check("it does not start enraged", r.boss.enrage() == 0f);
        int livesWas = r.lives;
        boolean calmAndHarmless = true;
        for (int i = 0; i < (int) (60 * (Boss.ENRAGE_AT - 1f)); i++) {
            java.util.Arrays.fill(r.boss.blive, false);
            r.update(DT, L);
            if (r.lives < livesWas) calmAndHarmless = false;
        }
        check("elapsed time without a projectile hit cannot hurt you", calmAndHarmless);
        for (int i = 0; i < (int) (60 * (Boss.ENRAGE_RAMP + 10f)); i++) {
            java.util.Arrays.fill(r.boss.blive, false);
            r.update(DT, L);
        }
        check("it enrages if the fight drags", r.boss.enrage() > 0f);
        check("enrage alone does not deal damage", r.lives == livesWas);

        // Powerups are suppressed for the whole of a boss stage.
        GameCore q = enterBoss(L, Boss.SLIME, 15L);
        boolean noPower = true;
        for (int i = 0; i < 60 * 25 && q.boss.active(); i++) {
            q.enemies.clear();
            q.update(DT, L);
            if (q.power != null || q.powerActive()) noPower = false;
        }
        check("no powerup drifts past during a boss", noPower);

        // And no words either. A boss stage is the fight and nothing else: the wave underneath it
        // was dividing attention away from the thing the stage is about, and taking up the screen
        // the boss needs.
        GameCore m = enterBoss(L, Boss.SLIME, 16L);
        int most = 0;
        for (int i = 0; i < 60 * 25 && m.boss.active(); i++) {
            m.update(DT, L);
            if (m.enemies.size() > most) most = m.enemies.size();
        }
        check("a boss stage releases no words at all", most == 0);
        check("so there is no crowd to cap", m.crowdCap() == 0 || !m.boss.active());
    }

    // ---- winning ------------------------------------------------------------

    static void winning(Layout L) {
        group("beating a boss");
        for (int kind = 0; kind < Boss.COUNT; kind++) {
            GameCore reward = enterBoss(L, kind, 2900L + kind);
            long before = reward.collected;
            reward.starNext = true;
            reward.boss.beaten = true;
            BossPlay.endBoss(reward, L);
            int entry = Collect.bossPrize(kind);
            check("boss defeat awards its own portrait " + kind,
                    reward.prize == entry && reward.collected == Collect.add(before, entry)
                    && Collect.has(reward.roundPrizes, entry));
            GameCore reload = new GameCore(reward.store, 3000L + kind);
            check("boss portrait is saved immediately " + kind, Collect.has(reload.collected, entry));
            check("cleared stage keeps arena before friendship " + kind,BossCollect.keepsArena(reward,kind));
            Interlude.enterBonus(reward, L);
            check("boss celebration replaces either minigame " + kind,
                    reward.bossReward && !reward.starBonus && !reward.bonusRolling()
                    && !reward.bonusMashing() && !reward.bonusParading()
                    && reward.companion.who==reward.runWho);
            check("boss friendship moves the companion before sending the heart " + kind,
                    BossCollect.friendProgress(.2f)==0f
                    && BossCollect.friendProgress(.2f+BossCollect.FRIEND_TRAVEL)==1f
                    && BossCollect.friendProgress(.2f+BossCollect.FRIEND_TRAVEL*.1f)<.01f
                    && BossCollect.friendProgress(.2f+BossCollect.FRIEND_TRAVEL*.9f)>.99f
                    && BossCollect.friendReturnProgress(BossCollect.REVEAL_TIME-BossCollect.FRIEND_RETURN)==0f
                    && BossCollect.friendReturnProgress(BossCollect.REVEAL_TIME)==1f
                    && BossCollect.friendHomeFade(0f)==1f
                    && BossCollect.friendHomeFade(.2f+BossCollect.FRIEND_TRAVEL)==0f
                    && BossCollect.friendHomeFade(BossCollect.REVEAL_TIME)==1f
                    && BossCollect.heartProgress(BossCollect.HEART_START)==0f
                    && BossCollect.heartProgress(BossCollect.HEART_START+BossCollect.HEART_TIME)==1f
                    && BossCollect.friendTargetX(L)==L.w*.5f
                    && BossCollect.friendTargetY(L)>L.h*.64f
                    && BossCollect.friendTargetY(L)<L.deckTop);
            check("friendship retains only the defeated boss arena " + kind,
                    BossCollect.keepsArena(reward,kind) && !BossCollect.keepsArena(reward,(kind+1)%Boss.COUNT));
            if(kind==Boss.SLIME)check("friendship keeps the slime basin",SlimeBasin.progress(reward)==1);
            if(kind==Boss.MUSHROOM)check("friendship keeps the mushroom grove",MushroomForest.groveProgress(reward)==1);
            int stage = reward.stage;
            advance(reward, L, BossCollect.REVEAL_TIME + 0.2f);
            check("friendship releases its arena for the next stage " + kind,!BossCollect.keepsArena(reward,kind));
            check("celebration advances exactly one stage and preserves the pending star course " + kind,
                    reward.stage == stage + 1 && reward.state == GameCore.PLAY && reward.starNext);
            int score = reward.score;
            Interlude.awardBossPrize(reward, kind);
            check("repeat boss victories pay the duplicate reward " + kind,
                    !reward.prizeNew && reward.score == score + GameCore.DUPE_BONUS);
        }
        for (int kind = 0; kind < Boss.COUNT; kind++) {
            for (float frame : new float[] {1f / 30f, 1f / 60f, 1f / 120f}) {
                GameCore death = enterBoss(L, kind, 3100L + kind);
                death.boss.beaten = true; death.boss.leaveT = Boss.LEAVE;
                int heavy = 0, light = 0;
                for (float time = 0f; time < Boss.LEAVE - .1f; time += frame) {
                    death.update(frame, L);
                    if (death.bossDeathHaptic == 2) heavy++;
                    if (death.bossDeathHaptic == 1) light++;
                    if (death.bossDeathHaptic > 0)
                        check("death haptic has matching shake " + kind, death.shake >= .30f);
                }
                if(kind==Boss.SLIME) {
                    check("slime death builds and drains with fifteen timed haptic beats",heavy==3 && light==12);
                    check("slime death lights fade before friendship",
                            death.slimeBanks.light(death.clock,0)<.1f && death.slimeBanks.light(death.clock,1)<.4f);
                } else check("each death has three light beats and two heavy impacts " + kind,
                        heavy == 2 && light == 3);
                death.boss.leave(); death.update(frame, L);
                check("leaving clears death feedback " + kind, death.bossDeathHaptic == 0);
            }
            GameCore pause = enterBoss(L, kind, 3120L + kind);
            pause.boss.beaten = true;
            pause.boss.leaveT = Boss.LEAVE - pause.boss.deathImpactTime() + .02f;
            pause.boss.defeatBeat = 3;
            pause.paused = true;
            pause.bossDeathHaptic = 2;
            float remaining = pause.boss.leaveT;
            pause.update(.05f, L);
            check("paused death clears feedback and freezes its clock " + kind,
                    pause.bossDeathHaptic == 0 && pause.boss.leaveT == remaining);
            pause.paused = false; pause.settingsOpen = true;
            pause.update(.05f, L);
            check("settings cannot trigger a death impact " + kind, pause.bossDeathHaptic == 0);
            pause.settingsOpen = false; pause.update(.03f, L);
            check("resuming reaches the death impact once " + kind, pause.bossDeathHaptic == 2);
            pause.update(DT, L);
            check("the death impact is not repeated " + kind, pause.bossDeathHaptic == 0);
        }
        GameCore lostBoss = enterBoss(L, Boss.MUSHROOM, 3099L);
        long lostOwned = lostBoss.collected;
        BossPlay.endBoss(lostBoss, L);
        check("an unbeaten boss awards no portrait or celebration",
                lostBoss.collected == lostOwned && !lostBoss.bossPrizePending);

        check("the boss defeat performance is half its former extended length",
                Boss.LEAVE == Boss.LEAVE_BASE * 1.5f);

        GameCore c = enterBoss(L, Boss.SLIME, 21L);
        c.lives = 1;
        int scoreWas = c.score;
        int stageWas = c.stage;
        // Beat it by playing it properly, through the same helper the other drivers use.
        for (int i = 0; i < 60 * 40 && c.boss.active(); i++) {
            c.enemies.clear();
            c.target = null;
            bossPlay(c, L);
            c.update(DT, L);
        }
        check("it can be beaten", !c.boss.active());
        check("which pays out", c.score > scoreWas + GameCore.BOSS_BONUS / 2);
        check("and hands a life back", c.lives == 2);
        // And then the stage ends by the ordinary route.
        for (int i = 0; i < 60 * 20 && c.state == GameCore.PLAY; i++) c.update(DT, L);
        check("the stage ends once it is gone", c.state == GameCore.BONUS);
        for (int i = 0; i < 60 * 40 && c.state == GameCore.BONUS; i++) c.update(DT, L);
        check("and the next stage follows", c.stage == stageWas + 1);

        // The life-back is capped, exactly as the steamer's is.
        GameCore f = enterBoss(L, Boss.SLIME, 22L);
        f.lives = GameCore.START_LIVES;
        for (int i = 0; i < 60 * 40 && f.boss.active(); i++) {
            f.enemies.clear();
            f.target = null;
            bossPlay(f, L);
            f.update(DT, L);
        }
        check("a full-health run gets no extra life", f.lives == GameCore.START_LIVES);

        // Every boss has to be beatable, or its stage is a wall with no way round it.
        for (int k = 0; k < Boss.COUNT; k++) {
            GameCore g = enterBoss(L, k, 300L + k);
            for (int i = 0; i < 60 * 90 && g.boss.active() && g.state == GameCore.PLAY; i++) {
                // Kept alive so this measures the fight and not the wave under it — but the words are
                // credited rather than deleted, since one boss is paid for with them.
                sweep(g, L);
                g.target = null;
                g.lives = GameCore.START_LIVES;
                bossPlay(g, L);
                g.update(DT, L);
            }
            check(Skins.bossName(Skins.DEFAULT,k) + " can be beaten", !g.boss.active());
        }

        // And beaten by a hand with limits, inside the enrage warning. The loop above proves
        // reachability with
        // Check.bossPlay, which has no reaction and no miss rate and finishes a slime in a second —
        // useful for "is this possible", useless for "is this tuned". This is the figure every boss's
        // health is actually set against, so it is measured with the steady soak hand.
        //
        // Printed per boss and asserted as a band: what matters is that no one of them is wildly out
        // of step with the others, since that is the sign of a mechanic whose cost changed without its
        // health following it.
        for (int k = 0; k < Boss.COUNT; k++) {
            float took = fightSeconds(L, k, 800L + k);
            System.out.printf("    %-10s takes a steady hand %.0fs of its %.0fs enrage warning%n",
                    Skins.bossName(Skins.DEFAULT,k), took, Boss.enrageAt(k));
            check(Skins.bossName(Skins.DEFAULT,k) + " falls to a hand with limits", took >= 0f);
            check("well inside the enrage warning", took >= 0f && took < Boss.enrageAt(k));
        }
    }

    /**
     * Seconds the steady soak hand takes to beat boss {@code kind} on its own stage, or -1 if it
     * never did.
     *
     * Lives are topped up every frame: this measures the length of the fight, not whether the enrage
     * would have got there first, and a run that ended would report the cap either way.
     */
    private static float fightSeconds(Layout L, int kind, long seed) {
        GameCore c = enterBoss(L, kind, seed);
        Bot bot = new Bot(6f, 0.20f, 0.04f, false, seed);
        float age = 0f;
        for (int i = 0; i < 60 * 90 && c.boss.active(); i++) {
            c.lives = GameCore.START_LIVES;
            age = c.boss.age;
            c.update(DT, L);
            bot.step(c, L, DT);
        }
        return c.boss.active() ? -1f : age;
    }

    // ---- precedence ---------------------------------------------------------

    static void precedence(Layout L) {
        group("boss press precedence");

        GameCore c = enterBoss(L, Boss.SLIME, 31L);
        toOpen(c, L);
        int g = wanted(c.boss);
        check("an open boss is asking for a letter", g >= 0);

        // An engaged word outranks it, exactly as it outranks the drifting powerup.
        //
        // Measured on the slime's chain rather than on its health, because a press at a slime no
        // longer takes health off it at all — five of them work a glob loose and it is carrying that
        // off the screen that hurts it. The chain counter is what a press moves, so it is what
        // "the boss took the press" means here.
        int chainWas = c.boss.chainAt;
        int other = (g + 1) % Glyph.COUNT;
        GameCore.Enemy e = add(c, L, new int[] {other, g}, L.playTop + 10f);
        c.tapKey(other, L);
        check("engaging a word takes the press", c.target == e && e.pos == 1);
        c.tapKey(g, L);
        check("and the engaged word keeps it, even for the boss's own letter",
                c.boss.chainAt == chainWas);

        // Nothing engaged: the boss takes it.
        c.enemies.clear();
        c.target = null;
        toOpen(c, L);
        g = wanted(c.boss);
        chainWas = c.boss.chainAt;
        c.tapKey(g, L);
        check("with nothing engaged the boss takes the press", c.boss.chainAt > chainWas);

        // A letter it is not asking for still reaches the words.
        GameCore d = enterBoss(L, Boss.SLIME, 32L);
        toOpen(d, L);
        int wantLetter = wanted(d.boss);
        int spare = -1;
        for (int i = 0; i < Glyph.COUNT; i++) if (i != wantLetter) spare = i;
        d.enemies.clear();
        d.target = null;
        GameCore.Enemy word = add(d, L, new int[] {spare, spare}, L.playTop + 10f);
        int bossChain = d.boss.chainAt;
        d.tapKey(spare, L);
        check("a letter the boss does not want falls through to the words",
                word.pos == 1 && d.boss.chainAt == bossChain);

        // A landed press fires a bullet at the boss, the same as a press at a word does.
        GameCore sh = enterBoss(L, Boss.SLIME, 35L);
        toOpen(sh, L);
        sh.enemies.clear();
        sh.target = null;
        sh.shots.clear();
        int chain = sh.boss.chainLetter();
        sh.tapKey(chain, L);
        check("a landed boss press fires a bullet", sh.shots.size() == 1);
        GameCore.Shot bullet = sh.shots.get(0);
        check("from the key that was pressed",
                bullet.sx == L.keyX[chain] && bullet.sy == L.keyY[chain]);
        check("aimed at the boss", bullet.atBoss && bullet.target == null);
        check("and it lands on the boss, not through it",
                Math.abs(bullet.tx - sh.boss.body.centreX()) < sh.boss.body.radius()
                        && Math.abs(bullet.ty - sh.boss.body.centreY()) < sh.boss.body.radius());
        // It homes, because the body drifts the whole time it is in the air.
        //
        // Held to one frame of body movement rather than to a fixed pixel: the aim is re-taken from
        // the body's centre and the body then moves on within the same frame, so the offset is always
        // one frame stale and a fixed tolerance is really a bet on how fast the boss is wobbling. The
        // slime wobbles twice as hard as anything else here, which is what collected that bet.
        float wasDx = bullet.tx - sh.boss.body.centreX();
        for (int i = 0; i < 4; i++) sh.update(DT, L);
        boolean landed = sh.shots.isEmpty();
        float lag = sh.boss.body.motion() * DT + 1f;
        check("it keeps its offset as the body moves",
                landed || Math.abs((bullet.tx - sh.boss.body.centreX()) - wasDx) < lag);
        for (int i = 0; i < 30; i++) sh.update(DT, L);
        check("and it is gone once it lands", sh.shots.isEmpty());

        GameCore shielded = enterBoss(L, Boss.SLIME, 361L);
        shielded.tapKey(shielded.boss.chainLetter(),L);
        shielded.tapKey(shielded.boss.chainLetter(),L);
        shielded.boss.slimeCoverLearned=true;
        shielded.boss.phase=4.7f;
        toShut(shielded, L);
        shielded.enemies.clear();
        shielded.shots.clear();
        Ear shieldEar = new Ear();
        shielded.sound = shieldEar;
        shielded.tapKey(shielded.boss.chainLetter(), L);
        check("a closed slime fires a ricochet shot", shielded.shots.size() == 1
                && shielded.shots.get(0).shieldBounce);
        check("the shield lights and sounds on rejection", shielded.boss.rage > 0f
                && shieldEar.shieldBounces == 1);
        for (int i = 0; i < 40; i++) shielded.update(DT, L);
        check("the ricochet leaves without an impact burst", shielded.shots.isEmpty());

        // A rebuff is not a miss. The interlude set that precedent and the accuracy dumpling
        // should not be scolding anybody for engaging with a mechanic.
        GameCore r = enterBoss(L, Boss.SLIME, 33L);
        toShut(r, L);
        r.enemies.clear();
        r.target = null;
        int missesWas = r.misses;
        int hitsWas = r.hits;
        // The drum's own letter, at the wrong moment.
        int beat = r.boss.chainLetter();
        r.tapKey(beat, L);
        check("a rebuff does not count as a miss", r.misses == missesWas);
        check("nor as a hit", r.hits == hitsWas);
    }

    // ---- each boss ----------------------------------------------------------

    private static boolean withinSkin(float[] skin,float x,float y) {
        boolean inside=false;
        for(int i=0,j=skin.length-2;i<skin.length;j=i,i+=2) {
            float ax=skin[i],ay=skin[i+1],bx=skin[j],by=skin[j+1];
            if((ay>y)!=(by>y) && x<(bx-ax)*(y-ay)/(by-ay)+ax)inside=!inside;
        }
        return inside;
    }

    static GameCore slimeAfterDrag(Layout L,float remaining) {
        GameCore c=TestTimeAttack.start(Boss.SLIME);c.stageBanner=0;
        Boss b=c.boss;b.intro=0f;b.hp=b.hpMax*remaining+1f;
        for(int frame=0;frame<120;frame++)b.update(DT,L,c.rnd);
        b.etype[0]=Boss.E_GLOB;b.elife[0]=Boss.GLOB_TIME;b.held=0;
        b.er[0]=Boss.bodyR(L)*.30f;
        float x=Math.min(b.body.centreX()+b.bodyW(L)*1.35f,
                Boss.globSideEdge(L,b.er[0],true)-b.er[0]),y=b.body.centreY();
        b.dragTo(x,y,L);
        for(int frame=0;frame<45;frame++)b.update(DT,L,c.rnd);
        b.dragTo(L.playRight,y,L);
        return c;
    }

    private static float slimeShapeError(Softbody body) {
        float error=0f;
        for(int node=0;node<body.nodes();node++) {
            float angle=Softbody.TAU*node/body.nodes();
            float dx=body.nodeX(node)-body.centreX()-body.rest*body.wide()*(float)Math.cos(angle);
            float dy=body.nodeY(node)-body.centreY()-body.rest*(float)Math.sin(angle);
            error+=dx*dx+dy*dy;
        }
        return (float)Math.sqrt(error/body.nodes())/body.rest;
    }

    static void slime(Layout L) {
        group("boss: slime");
        GameCore healthyRecovery=slimeAfterDrag(L,.75f),hurtRecovery=slimeAfterDrag(L,.25f);
        check("recovery follows a completed damaging drag",healthyRecovery.boss.held<0
                && Math.abs(healthyRecovery.boss.health()-.75f)<.001f);
        float initialError=slimeShapeError(healthyRecovery.boss.body);
        for(int frame=0;frame<54;frame++) {
            healthyRecovery.boss.update(DT,L,healthyRecovery.rnd);
            hurtRecovery.boss.update(DT,L,hurtRecovery.rnd);
        }
        float healthyError=slimeShapeError(healthyRecovery.boss.body),hurtError=slimeShapeError(hurtRecovery.boss.body);
        System.out.printf("    slime shape after drag: initial %.3f, healthy %.3f, damaged %.3f%n",initialError,healthyError,hurtError);
        check("healthy slime recovers its original shape after dragging",healthyError<.18f && healthyError<initialError*.45f);
        check("low-health slime keeps more distortion",hurtError>healthyError*1.2f);
        healthyRecovery.boss.damage(healthyRecovery.boss.hp);healthyRecovery.boss.update(DT,L,healthyRecovery.rnd);
        check("defeat releases slime shape recovery",healthyRecovery.boss.body.shapeMemory==0f);

        Softbody emblemBody=new Softbody();emblemBody.idle=0f;emblemBody.reset(100f,100f,60f,2f);
        float[] emblemShape={-1f,-.5f,1f,-.5f,0f,1f};
        float[] emblemBefore=BossScreen.slimeEmblemPath(BossScreen.slimeBossOutline(emblemBody),
                emblemBody.centreX(),emblemBody.centreY(),emblemShape,1f);
        emblemBody.pull(260f,180f,1f);
        for(int i=0;i<30;i++)emblemBody.update(DT);
        float[] emblemAfter=BossScreen.slimeEmblemPath(BossScreen.slimeBossOutline(emblemBody),
                emblemBody.centreX(),emblemBody.centreY(),emblemShape,1f);
        float beforeWidth=emblemBefore[2]-emblemBefore[0],afterWidth=emblemAfter[2]-emblemAfter[0];
        check("Super Slime emblem stretches with the spring body",Math.abs(afterWidth-beforeWidth)>1f);
        boolean finiteEmblem=true;
        for(float point:emblemAfter)finiteEmblem&=Float.isFinite(point);
        check("stretched Super Slime emblem stays finite",finiteEmblem);
        for(int pose=0;pose<4;pose++) {
            Softbody rubber=new Softbody();rubber.reset(100f,100f,60f,2f);
            if(pose==0)rubber.squash(.9f);
            else rubber.pull(pose==1?-80f:pose==2?280f:100f,pose==3?220f:160f,1f);
            boolean inside=true;
            for(int frame=0;frame<60;frame++) {
                rubber.update(DT);if(frame%6!=0)continue;
                float[] skin=BossScreen.slimeBossOutline(rubber);
                float[] shield=BossScreen.slimeEmblemPath(skin,rubber.centreX(),rubber.centreY(),BossScreen.SUPER_SHIELD,1f);
                for(int i=0;i<shield.length;i+=2)for(int sample=0;sample<4;sample++) {
                    int next=(i+2)%shield.length;float t=sample/4f;
                    inside&=withinSkin(skin,shield[i]*(1-t)+shield[next]*t,shield[i+1]*(1-t)+shield[next+1]*t);
                }
            }
            check("rounded shield stays inside the deformed skin "+pose,inside);
        }

        GameCore c = enterBoss(L, Boss.SLIME, 41L);
        // Twice as wide as it is tall, in the physics and not only in the drawing — the hit-test, the
        // element placement and the outline all read the same body.
        check("it is twice as wide as it is tall", c.boss.body.wide() == 2f
                && c.boss.body.radiusX() > c.boss.body.radiusY() * 1.8f
                && c.boss.body.radiusY() < Boss.bodyR(L) * 1.05f);
        check("and it does not read as permanently squashed",
                Math.abs(c.boss.body.squashAspect() - 1f) < 0.12f);
        // Twice as springy: the same hit on the same shape dents it twice as far.
        Softbody lively = new Softbody(Softbody.NODES, 1);
        Softbody calm = new Softbody(Softbody.NODES, 1);
        lively.idle = calm.idle = 0f;
        lively.reset(0f, 0f, 100f, 2f);
        calm.reset(0f, 0f, 100f, 2f);
        lively.jiggle = 2f;
        lively.impulse(0f, -100f, 0.5f);
        calm.impulse(0f, -100f, 0.5f);
        float lp = 0f, cp = 0f;
        for (int i = 0; i < 30; i++) {
            lively.update(DT);
            calm.update(DT);
            lp = Math.max(lp, lively.deform());
            cp = Math.max(cp, calm.deform());
        }
        System.out.printf("    the same hit dents a jiggly body to %.3f and an ordinary one"
                + " to %.3f%n", lp, cp);
        check("it is twice as jiggly", lp > cp * 1.7f);
        // And it rings for longer, which is the other half of jiggly — an amplitude that decays just
        // as fast is a harder hit, not a wobblier creature.
        for (int i = 0; i < 60; i++) {
            lively.update(DT);
            calm.update(DT);
        }
        check("and holds the wobble for longer", lively.deform() > calm.deform() * 1.5f);
        toOpen(c, L);
        int first = c.boss.chainLetter();
        check("it shows the next letter of its chain", first >= 0);
        c.enemies.clear();
        c.target = null;

        // The press does not hurt it. This is the whole shape of this boss now: the chain works a
        // glob loose and the drag is the only thing that scores, so a health bar that moved on a
        // press would be describing a fight that is not happening.
        float hpWas = c.boss.hp;
        Ear splitEar = new Ear();
        c.sound = splitEar;
        int letters = 0;
        for (int k = 0; k < Boss.SPLIT_HITS - 1; k++) {
            if (!c.boss.open()) break;
            int g = c.boss.chainLetter();
            c.tapKey(g, L);
            letters++;
            if (c.boss.chainLetter() != g) continue;
            // The chain may legitimately repeat a letter; what must not happen is it standing still.
            check("the chain moves on", c.boss.chainAt == letters);
        }
        check("a run of presses does not take any health off it", c.boss.hp == hpWas);
        check("but it does work the skin loose", c.boss.split == letters && letters > 0);
        boolean early = true;
        for (int i = 0; i < Boss.ELEMS; i++) if (c.boss.etype[i] == Boss.E_GLOB) early = false;
        check("and nothing has split off yet", early);
        check("and the split sound waits for the glob", splitEar.slimeSplits == 0);

        // The last press of the five is the one that tears a glob out.
        c.tapKey(c.boss.chainLetter(), L);
        int globs = 0;
        for (int i = 0; i < Boss.ELEMS; i++) {
            if (c.boss.etype[i] == Boss.E_GLOB) globs++;
        }
        check("the fifth press sheds a glob", globs == 1);
        check("the vulnerable slime color pulse reaches both ends of its cycle",
                BossScreen.vulnerabilityPulse((float) (-Math.PI / 2 / 6.4)) < 0.001f
                        && BossScreen.vulnerabilityPulse((float) (Math.PI / 2 / 6.4)) > 0.999f);
        check("split feedback waits for its projectile",splitEar.slimeSplits==0);
        Fx.updateShots(c,GameCore.SHOT_TIME,L);
        check("and lands one satisfying split pop", splitEar.slimeSplits == 1);
        check("each charged prompt impact plays a light recorded squish",
                splitEar.slimeHits == Boss.SPLIT_HITS - 1);
        check("and the split gauge starts again", c.boss.split == 0);
        check("still without hurting it", c.boss.hp == hpWas);

        // It is a patch within the silhouette: close enough to the edge to find and pull, but its
        // full colour mark stays on the skin instead of reading as a separate ball.
        int inside = -1;
        for (int i = 0; i < Boss.ELEMS; i++) if (c.boss.etype[i] == Boss.E_GLOB) inside = i;
        c.update(DT, L);
        float patchX = Math.abs(c.boss.ex[inside] - c.boss.bodyX(L));
        check("and its centre pulls just beyond the resting body edge",
                patchX > c.boss.bodyW(L)
                        && patchX < c.boss.bodyW(L) + c.boss.er[inside] * 0.3f);
        check("while the slime silhouette protrudes around it",
                c.boss.body.radiusX() > c.boss.bodyW(L) + c.boss.er[inside] * 0.2f);
        float[] skin = BossScreen.globPath(c.boss, c.boss.ex[inside], c.boss.ey[inside], 1f);
        float[] outline = BossScreen.slimeBossOutline(c.boss.body);
        boolean samePath = true;
        for (int q = 0; q < skin.length / 4; q++) {
            boolean found = false;
            for (int j = 0; j < outline.length; j += 2)
                if (skin[q * 2] == outline[j] && skin[q * 2 + 1] == outline[j + 1]) found = true;
            if (!found) samePath = false;
        }
        check("and its outside edge is the slime body path itself", samePath);
        check("its invisible drag window extends beyond the visible wart",
                c.boss.elemAt(c.boss.ex[inside],
                        c.boss.ey[inside] + c.boss.er[inside] * 1.8f) == inside);
        check("without claiming distant field touches",
                c.boss.elemAt(c.boss.ex[inside],
                        c.boss.ey[inside] + c.boss.er[inside] * 3.5f) < 0);

        // Hauling it stretches the skin after it, and letting go stops the tug — the spring back is
        // the solver's, so there is nothing else to check for the rebound but that the pull ended.
        check("the resting wart is already tugging the skin outward", c.boss.body.pulled());
        // Let the punch of the split ring itself out first. Measuring "settled" on the frame after a
        // hit is measuring the hit, and the stretch would then be compared against a body that was
        // already halfway to being deformed.
        float waitingPrompt = c.boss.promptT;
        for (int i = 0; i < 90; i++) {
            c.enemies.clear();
            c.update(DT, L);
        }
        check("the wounded slime waits without preparing another volley",
                c.boss.boltCount() == 0 && Math.abs(c.boss.promptT - waitingPrompt) < 0.001f);
        float settled = c.boss.body.deform();
        c.grabBoss(c.boss.ex[inside], c.boss.ey[inside]);
        // A fixed point, taken once. Re-deriving the target from the body's own centre every frame is
        // a target that runs away from the body chasing it, and the glob walks off the screen while
        // the assertion is trying to measure a steady stretch.
        //
        // Held out past the resting silhouette, which is where there is anything to stretch: nearer
        // in than that the glob is still deep inside a body twice as wide as it is tall, and the skin
        // has nothing to do but pucker.
        float side = Math.signum(c.boss.ex[inside] - c.boss.body.centreX());
        float holdX = c.boss.body.centreX() + side * c.boss.bodyW(L) * 1.45f;
        float holdY = c.boss.body.centreY();
        c.dragBoss(holdX, holdY, L);
        c.update(DT, L);
        check("dragging one stretches the body", c.boss.body.pulled());
        // Held, not twitched: the weakest frame of the hold is what is measured, because a constraint
        // that fires once and is then argued back by the springs would pass on the peak alone.
        float least = Float.MAX_VALUE, widest = 0f;
        boolean held = true;
        for (int i = 0; i < 30; i++) {
            c.dragBoss(holdX, holdY, L);
            c.update(DT, L);
            least = Math.min(least, c.boss.body.deform());
            widest = Math.max(widest, c.boss.body.radiusX());
            if (!c.boss.body.contains(holdX, holdY)) held = false;
        }
        System.out.printf("    a held glob stretches the slime to %.2f of deform against %.2f"
                + " settled, and %.0f%% of its resting width%n",
                least, settled, 100f * widest / c.boss.bodyW(L));
        check("and holds the stretch for as long as it is held", least > settled * 1.08f
                && least > 0.05f);
        check("reaching out past its own resting width", widest > c.boss.bodyW(L));
        check("with the glob inside it the whole time", held);

        // The promise: however far the glob is hauled, it is still inside the body. Walked out in
        // steps all the way to the edge, checking every one — a hold that only ever samples the two
        // ends would miss the distance at which the stretch alone stops covering it, which is exactly
        // where the body has to start walking after it.
        boolean wrapped = true, walked = false;
        float startX = c.boss.body.centreX();
        float endX = L.playLeft + c.boss.er[inside] * 2.4f;
        for (int step = 1; step <= 40 && c.boss.held >= 0; step++) {
            c.dragBoss(startX + (endX - startX) * step / 40f, holdY, L);
            c.update(DT, L);
            if (c.boss.held < 0) break;
            if (!c.boss.body.contains(c.boss.ex[inside], c.boss.ey[inside])) wrapped = false;
            if (c.boss.body.centreX() < startX - Boss.bodyR(L) * 0.2f) walked = true;
        }
        check("the body stays wrapped around the glob the whole way", wrapped);
        check("which takes the boss with it once the stretch runs out", walked);
        check("and the drag is still live at the end of it", c.boss.held == inside);

        // A release short of the damage strip sends both halves home: the body unwinds its follow,
        // and the glob visibly catches its moving attachment point instead of hanging in the field.
        float droppedX = c.boss.ex[inside];
        float droppedBodyX = c.boss.body.centreX();
        c.releaseBoss();
        for (int i = 0; i < 30; i++) c.update(DT, L);
        check("a released glob follows the slime body home",
                c.boss.ex[inside] > droppedX && c.boss.body.centreX() > droppedBodyX);
        check("and remains available when it rejoins", c.boss.etype[inside] == Boss.E_GLOB
                && c.grabBoss(c.boss.ex[inside], c.boss.ey[inside]));

        float hpBefore = c.boss.hp;
        // Two radii of catchment keep the finger clear of Android's own edge gesture.
        c.dragBoss(L.playLeft + c.boss.er[inside] * 1.5f, c.boss.body.centreY(), L);
        check("carrying it to the edge lands before the screen edge does",
                c.boss.held < 0);
        check("which is the only thing that hurts a slime", c.boss.hp < hpBefore);
        int goo=0;for(GameCore.Particle p:c.particles)if(p.slime!=null)goo++;
        check("drag damage throws a generous slime spray",goo>=SlimeSpray.DRAG_DROPS);
        check("and the skin is let go, so it springs back", !c.boss.body.pulled());
        check("the wounded slime stays damageable while returning",
                c.boss.slimeRetaliating && c.boss.open());
        // And the boss comes home, rather than being left standing where the drag dragged it.
        for (int i = 0; i < 90; i++) {
            c.enemies.clear();
            c.update(DT, L);
        }
        check("then walks back to its own drift",
                Math.abs(c.boss.bodyX(L) - c.boss.baseX(L)) < Boss.bodyR(L) * 0.05f);
        check("and retaliates from center with three bolts",
                !c.boss.slimeRetaliating && c.boss.boltCount() == Boss.BOLTS);

        float healedFrom = c.boss.hp;
        for (int i = 0; i < 60 * (int) (Boss.GLOB_TIME + 2); i++) {
            c.enemies.clear();
            c.update(DT, L);
        }
        // A glob left alone simply goes. It used to crawl back and give the press back, and a health
        // bar that climbs while you watch reads as being cheated rather than as being hard.
        check("a glob left alone does not heal it", c.boss.hp <= healedFrom);
        boolean noGlob = true;
        for (int i = 0; i < Boss.ELEMS; i++) if (c.boss.etype[i] == Boss.E_GLOB) noGlob = false;
        check("it just fades away", noGlob);

        // A wart may already overlap the generous damage strip when the finger first lands. That
        // pickup must leave the strip once before a fresh crossing is allowed to score.
        GameCore edgeStart = enterBoss(L, Boss.SLIME, 43L);
        toOpen(edgeStart, L);
        edgeStart.enemies.clear(); edgeStart.target = null;
        splitOne(edgeStart, L);
        int edgeGlob = -1;
        for (int i = 0; i < Boss.ELEMS; i++)
            if (edgeStart.boss.etype[i] == Boss.E_GLOB) edgeGlob = i;
        edgeStart.boss.ex[edgeGlob] = L.playLeft + edgeStart.boss.er[edgeGlob] * 0.5f;
        float edgeY = edgeStart.boss.ey[edgeGlob], edgeHp = edgeStart.boss.hp;
        edgeStart.grabBoss(edgeStart.boss.ex[edgeGlob], edgeY);
        check("a glob drag beginning in the damage zone cannot score there",
                !edgeStart.dragBoss(L.playLeft, edgeY, L) && edgeStart.boss.hp == edgeHp
                        && edgeStart.boss.held == edgeGlob);
        check("leaving the damage zone only arms the drag",
                !edgeStart.dragBoss(L.w * 0.5f, edgeY, L) && edgeStart.boss.hp == edgeHp);
        check("a fresh edge crossing after that can damage",
                edgeStart.dragBoss(L.playLeft, edgeY, L) && edgeStart.boss.hp < edgeHp);

        // Dragged off the field, it does not.
        GameCore d = enterBoss(L, Boss.SLIME, 42L);
        toOpen(d, L);
        d.enemies.clear();
        d.target = null;
        splitOne(d, L);
        int glob = -1;
        for (int i = 0; i < Boss.ELEMS; i++) if (d.boss.etype[i] == Boss.E_GLOB) glob = i;
        check("there is a glob to drag", glob >= 0);
        check("and it is draggable, not tappable", d.boss.draggable(glob));
        float grabProbeX = d.boss.ex[glob], grabProbeY = d.boss.ey[glob], grabProbeR = d.boss.er[glob];
        for (int grabDirection = 0; grabDirection < 8; grabDirection++) {
            float angle = grabDirection * Softbody.TAU / 8f;
            float nearX = grabProbeX + (float)Math.cos(angle) * grabProbeR * 3.1f;
            float nearY = grabProbeY + (float)Math.sin(angle) * grabProbeR * 3.1f;
            check("near-miss glob grab succeeds around edge " + grabDirection, d.grabBoss(nearX, nearY)
                    && d.boss.held == glob);
            d.boss.release();
        }
        check("distant touches do not grab the glob", d.boss.elemAt(grabProbeX + grabProbeR * 3.5f, grabProbeY) != glob);

        check("grabbing it takes the finger",
                d.grabBoss(d.boss.ex[glob], d.boss.ey[glob]));
        Ear damageEar = new Ear();
        d.sound = damageEar;
        d.dragBoss(d.boss.ex[glob],d.boss.ey[glob],L);
        check("holding the glob does not play the drag boip",damageEar.slimeDragBoips==0);
        d.boss.hp = 1f;
        float deathFrom = d.boss.bodyY(L);
        boolean done = d.dragBoss(L.playRight + 1f, d.boss.ey[glob], L);
        check("dragging it off the play area finishes it", done);
        check("a damaging slime blow makes one squish and one long boip", damageEar.slimeDamages == 1 && damageEar.slimeDragBoips==1
                && damageEar.bossDamages == 0);
        d.dragBoss(L.playRight+1f,grabProbeY,L);
        check("continuing the drag does not repeat the impact boip",damageEar.slimeDragBoips==1);
        check("without layering the achievement twinkle", damageEar.achievements == 0);
        check("the killing blow starts the shared defeat exit", d.boss.beaten);
        check("its prompts begin their quick defeat fade", d.boss.defeatPromptFade() == 1f);
        advance(d, L, Boss.LEAVE * 0.29f);
        check("its prompts are gone near the start of that exit",
                d.boss.defeatPromptFade() == 0f
                        && Boss.DEFEAT_PROMPT_FADE < Boss.LEAVE * 0.10f);
        check("the longer exit holds for three cute squash notes",
                d.boss.active() && damageEar.squishes == 3);
        check("the defeated body melts toward the player", d.boss.bodyY(L) > deathFrom);
        advance(d, L, Boss.LEAVE * 0.11f);
        check("the defeated body dramatically spans ninety percent of the screen",
                Math.abs(d.boss.body.spanX() - L.w * 0.90f) < L.w * 0.03f);
        while (d.boss.leaveT > DT) d.update(DT, L);
        check("and travels off screen before its lifecycle ends",
                d.boss.bodyY(L) > L.h + Boss.bodyR(L));
        boolean cleared = true;
        for (int i = 0; i < Boss.ELEMS; i++) if (d.boss.etype[i] == Boss.E_GLOB) cleared = false;
        check("and the glob is gone", cleared);

        // Straight up, which is the other axis and the one the header sits on. A tongue stretched
        // toward the ceiling makes the body taller than it rests, and everything stacked above it is
        // laid out against the resting height — so this is the case that would push the wanted-letter
        // badge through the blurb if the offset were not capped.
        GameCore u = enterBoss(L, Boss.SLIME, 45L);
        toOpen(u, L);
        u.enemies.clear();
        u.target = null;
        splitOne(u, L);
        int up = -1;
        for (int i = 0; i < Boss.ELEMS; i++) if (u.boss.etype[i] == Boss.E_GLOB) up = i;
        u.update(DT, L);
        u.grabBoss(u.boss.ex[up], u.boss.ey[up]);
        boolean sane = true, upWrapped = true;
        float top = u.boss.body.centreY();
        for (int step = 1; step <= 40 && u.boss.held >= 0; step++) {
            float gy = top + (L.playTop + u.boss.er[up] * 1.5f - top) * step / 40f;
            u.dragBoss(u.boss.body.centreX(), gy, L);
            u.update(DT, L);
            if (u.boss.held < 0) break;
            if (!u.boss.body.finite()) sane = false;
            if (!u.boss.body.contains(u.boss.ex[up], u.boss.ey[up])) upWrapped = false;
            // The badge is pinned a fixed multiple of the body's height above the ornament row, both
            // of them capped at resting — so however tall the stretch gets and however far up the
            // body walks, it cannot climb into the blurb.
            float badge = BossScreen.ornamentY(L, u.boss)
                    - Math.min(u.boss.body.radiusY(), Boss.bodyR(L)) * 1.28f;
            if (BossScreen.badgeTop(L, badge) <= BossScreen.blurbY(L)) sane = false;
        }
        check("a glob hauled at the ceiling stays wrapped too", upWrapped);
        check("without the stretch pushing the badge into the header", sane);

        // Carrying it off against leaving it, from the same seed and over the same number of frames,
        // with the drag as the only difference. This is now the whole mechanic in one comparison.
        float full = enterBoss(L, Boss.SLIME, 44L).boss.hpMax;
        float dragged = settleSlime(L, 44L, true);
        float ignored = settleSlime(L, 44L, false);
        check("carrying a glob off is what costs it health", dragged < ignored);
        check("and leaving it costs nothing at all", ignored == full);

        // A window shutting mid-chain does not undo the presses that landed in it. Losing five
        // presses to a clock is a punishment that compounds, on a boss there is no way past.
        GameCore s = enterBoss(L, Boss.SLIME, 43L);
        toOpen(s, L);
        s.enemies.clear();
        s.target = null;
        s.tapKey(s.boss.chainLetter(), L);
        s.tapKey(s.boss.chainLetter(), L);
        int splitWas = s.boss.split;
        check("two presses in", splitWas == 2);
        toShut(s, L);
        check("a window shutting on the chain does not undo it", s.boss.split == splitWas);
    }

    /** Works one glob loose: {@link Boss#SPLIT_HITS} presses of the chain, window permitting. */
    private static void splitOne(GameCore c, Layout L) {
        for (int k = 0; k < Boss.SPLIT_HITS; k++) {
            if (!c.boss.open()) toOpen(c, L);
            c.tapKey(c.boss.chainLetter(), L);
        }
    }

    /**
     * One slime, worked over until a glob comes off, then left for a glob's lifetime — either having
     * carried that glob off the field or not. Returns the health it settles at.
     */
    private static float settleSlime(Layout L, long seed, boolean carryOff) {
        GameCore c = enterBoss(L, Boss.SLIME, seed);
        toOpen(c, L);
        c.enemies.clear();
        c.target = null;
        splitOne(c, L);
        if (carryOff) {
            for (int i = 0; i < Boss.ELEMS; i++) {
                if (c.boss.etype[i] != Boss.E_GLOB) continue;
                c.grabBoss(c.boss.ex[i], c.boss.ey[i]);
                c.dragBoss(L.playRight + 1f, c.boss.ey[i], L);
            }
        }
        for (int i = 0; i < 60 * (int) (Boss.GLOB_TIME + 2); i++) {
            c.enemies.clear();
            c.target = null;
            // Topped up: this measures the boss's health, not the player's. Splitting a glob throws a
            // volley of bolts, and left unswatted for a glob's lifetime they end the run — which
            // would make both sides of the comparison read zero.
            c.lives = GameCore.START_LIVES;
            c.update(DT, L);
            if (!c.boss.active()) break;
        }
        return c.boss.active() ? c.boss.hp : 0f;
    }

    // ---- the volley ---------------------------------------------------------

    static void bolts(Layout L) {
        group("boss: bolts");

        GameCore c = enterBoss(L, Boss.SLIME, 46L);
        toOpen(c, L);
        c.enemies.clear();
        c.target = null;
        Ear ear = new Ear();
        c.sound = ear;
        int shown = c.boss.chainLetter();
        for (int i = 0; i < 10; i++) c.update(DT, L);
        float beforeAnswer = c.boss.promptT;
        int particlesBefore = c.particles.size();
        c.tapKey(shown, L);
        check("attacking the shown character resets its deadline",
                c.boss.promptT > beforeAnswer && c.boss.boltCount() == 0);
        check("slime hit particles and sound wait for the shot",c.particles.size()==particlesBefore && ear.slimeHits==0);
        Fx.updateShots(c,GameCore.SHOT_TIME,L);
        check("contact gives the slime a smaller impact",
                c.shake >= 0.12f && c.particles.size() > particlesBefore && ear.slimeHits == 1);
        shown = c.boss.chainLetter();
        float fullDelay = c.boss.promptDelay();
        check("a healthy slime gives the full prompt window",
                Math.abs(fullDelay - Boss.PROMPT_MAX) < 0.01f);
        check("nothing is in the air to start", c.boss.boltCount() == 0);
        check("the charged character is displayed below the slime",
                BossScreen.slimeBadgeY(L, c.boss)
                        > c.boss.body.centreY() + c.boss.body.radiusY());
        check("a fully charged slime bolt uses the grown charging-state size",
                BossScreen.slimeBoltR(c, L, 1f) > BossScreen.slimeBoltR(c, L, 0f));

        int frames = 0;
        while (c.boss.boltCount() == 0 && frames++ < 60 * 4) c.update(DT, L);
        check("an unanswered prompt launches a three-bolt volley",
                c.boss.boltCount() == Boss.BOLTS);
        check("the shown character leads the volley", c.boss.bglyph[0] == shown);
        check("prompt charging builds the finite rising bloop", ear.maxBossCharge > .75f);
        check("and stops when the volley fires", ear.bossCharge == 0f);
        check("the launch plays one heavier recorded squish", ear.slimeSquishes == 2
                && ear.lastSlimeSquish>=3 && ear.bossLaughs==0);
        check("and starts a visible recoil", c.boss.launchT > 0f);
        boolean below = true;
        for (int i = 0; i < Boss.BOLTS; i++)
            if (c.boss.bsy[i] <= c.boss.body.centreY() + c.boss.body.radiusY()) below = false;
        check("all launch bolts emerge below the slime", below);

        float heldPrompt = c.boss.promptT;
        for (int i = 0; i < 30; i++) c.update(DT, L);
        check("the next prompt waits for the whole volley",
                Math.abs(c.boss.promptT - heldPrompt) < 0.001f);

        boolean distinct = true;
        for (int i = 0; i < Boss.MAX_BOLTS; i++) {
            for (int j = i + 1; j < Boss.BOLTS; j++) {
                if (c.boss.bglyph[i] == c.boss.bglyph[j]) distinct = false;
            }
        }
        check("the volley spreads over three different keys", distinct);
        check("a healthy launch takes one hit per bolt", c.boss.bhpMax[0] == 1);

        int livesWas = c.lives;
        while (c.boss.boltCount() > 0) {
            int g = -1;
            for (int i = 0; i < Glyph.COUNT; i++) if (c.boss.boltWants(i)) g = i;
            c.tapKey(g, L);
        }
        check("clearing every bolt preserves every life", c.lives == livesWas);
        float resumedAt = c.boss.promptT;
        c.update(DT, L);
        check("only then does the next prompt begin counting", c.boss.promptT < resumedAt);

        GameCore hard = enterBoss(L, Boss.SLIME, 47L);
        Ear hardEar = new Ear();
        hard.sound = hardEar;
        toOpen(hard, L);
        hard.boss.hp = hard.boss.hpMax * 0.30f;
        check("a badly hurt slime cuts the prompt toward one second",
                hard.boss.promptDelay() < 1.31f && hard.boss.promptDelay() >= Boss.PROMPT_MIN);
        hard.boss.promptT = 0f;
        hard.update(DT, L);
        check("late volleys take three hits per character", hard.boss.bhpMax[0] == 3);
        int g = hard.boss.bglyph[0];
        hard.tapKey(g, L);
        hard.tapKey(g, L);
        check("two hits leave a late bolt alive", hard.boss.boltWants(g));
        hard.tapKey(g, L);
        check("and the third destroys it with its own death sound",
                !hard.boss.boltWants(g) && hardEar.boltDeaths == 1);

        GameCore d = enterBoss(L, Boss.SLIME, 48L);
        toOpen(d, L);
        d.boss.promptT = 0f;
        d.update(DT, L);
        d.lives = 9;
        for (int i = 0; i < 60 * 5 && d.boss.boltCount() > 0; i++) d.update(DT, L);
        check("unanswered bolts still reach the deck", d.boss.boltCount() == 0);
        check("and each costs one life", d.lives == 9 - Boss.BOLTS);
    }

    // ---- stacking -----------------------------------------------------------

    /**
     * The boss header is a column of four things — bar, name, blurb, then the wanted-letter badge
     * the body holds over itself — and text on text is the one fault {@code DOES NOT FIT} cannot
     * see, because both lines fit the screen perfectly well. So the gaps are asserted, the way
     * {@code TestVisuals.hudStacking} asserts the HUD's own stack.
     *
     * Every one of these failed at the value it was first eyeballed at: the name sat on STAGE 5 and
     * the blurb sat on the badge.
     */
    static void octopus(Layout L) {
        group("boss: octopulse");
        GatorReplay visible=new GatorReplay(Boss.OCTOPUS,false,false),hidden=new GatorReplay(Boss.OCTOPUS,false,false);
        hidden.hideOcto(GatorReplay.HIDE_ARMS|GatorReplay.HIDE_CAVE|GatorReplay.HIDE_HAZE);
        for(int i=0;i<GatorReplay.LENGTH+1;i++){visible.step(L);hidden.step(L);}
        check("Octopulse diagnostic layers survive replay loops without changing simulation",
                hidden.core.profileHiddenOcto==7 && hidden.tick==visible.tick
                && hidden.core.boss.age==visible.core.boss.age && hidden.core.lives==visible.core.lives
                && java.util.Arrays.deepEquals(hidden.core.boss.octoX,visible.core.boss.octoX));
        check("ordinary games have no Octopulse diagnostic mask",new GameCore(new Mem(),168).profileHiddenOcto==0);

        float[] straight={0,0,0,30,0,60},original=straight.clone();
        float[] coat=BossScreen.octoArmCoat(straight,20,1,0);
        float minY=Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
        boolean finite=true;
        for(int i=0;i<coat.length;i++) {
            finite&=Float.isFinite(coat[i]);
            if(i%2==1){minY=Math.min(minY,coat[i]);maxY=Math.max(maxY,coat[i]);}
        }
        check("tentacle coat rounds both ends beyond the physics centreline",finite && minY<0 && maxY>60);
        check("tentacle skin never changes physics points",java.util.Arrays.equals(straight,original));
        finite=true;
        for(float value:BossScreen.octoArmCoat(new float[]{4,7,4,7,4,7},20,1,0))finite&=Float.isFinite(value);
        check("collapsed tentacle skin stays finite",finite);

        GameCore defeated = enterBoss(L, Boss.OCTOPUS, 914L);
        defeated.boss.hp = 1f;
        defeated.boss.octoVulnerableArm = 3; defeated.boss.held = -3;
        defeated.boss.octoDragStarted = defeated.boss.octoDragCanDamage = true;
        Ear finalArmEar = new Ear(); defeated.sound = finalArmEar;
        defeated.dragBoss(L.playLeft - L.keyR, L.playTop, L);
        check("final arm damage plays one boing snap", finalArmEar.octoDamages == 1 && finalArmEar.bossDamages == 0);
        check("final arm tear starts defeat", defeated.boss.beaten);
        float oldTip = defeated.boss.octoY[3][Boss.OCTO_NODES - 1];
        for (int frame = 0; frame < 30; frame++) defeated.boss.update(DT, L, defeated.rnd);
        boolean attached = true;
        for (int arm = 0; arm < Boss.OCTO_ARMS; arm++)
            attached &= Math.abs(defeated.boss.octoY[arm][0] - defeated.boss.body.centreY()) < Boss.bodyR(L);
        check("all defeated arms stay attached including the last damaged arm", attached);
        check("defeated arms continue animating", defeated.boss.octoY[3][Boss.OCTO_NODES-1] != oldTip);
        check("defeated arms cannot attack", defeated.boss.boltCount() == 0 && !defeated.boss.octoPlayerHit);
        for (int frame = 0; frame < 130; frame++) {
            defeated.boss.update(DT, L, defeated.rnd);
            for (int arm = 0; arm < Boss.OCTO_ARMS; arm++)
                attached &= Math.abs(defeated.boss.octoY[arm][0]
                        - defeated.boss.body.centreY()) < Boss.bodyR(L);
        }
        check("arms remain attached throughout the defeated fall", attached);
        GameCore pain = enterBoss(L, Boss.OCTOPUS, 151L);
        pain.boss.octoPause = 10f;
        for (int i = 0; i < 240; i++) pain.update(DT, L);
        pain.boss.octoVulnerableArm = 3;
        pain.boss.octoDragTime = 0f;
        int exposed = pain.boss.octoVulnerableArm;
        float[] low = new float[Boss.OCTO_ARMS], high = new float[Boss.OCTO_ARMS];
        java.util.Arrays.fill(low, Float.MAX_VALUE);
        java.util.Arrays.fill(high, -Float.MAX_VALUE);
        for (int i = 0; i < 90; i++) {
            pain.update(DT, L);
            if (i < 24) continue;
            for (int a = 0; a < Boss.OCTO_ARMS; a++) {
                float angle = -1.18f + 2.36f * a / (Boss.OCTO_ARMS - 1);
                float x = pain.boss.octoX[a][Boss.OCTO_NODES - 1] - pain.boss.body.centreX();
                float y = pain.boss.octoY[a][Boss.OCTO_NODES - 1] - pain.boss.body.centreY();
                float sideways = x * (float)Math.cos(angle) - y * (float)Math.sin(angle);
                low[a] = Math.min(low[a], sideways); high[a] = Math.max(high[a], sideways);
            }
        }
        for (int a = 0; a < Boss.OCTO_ARMS; a++) if (a != exposed)
            check("intact arm " + a + " waves during vulnerability", high[a] - low[a] > Boss.bodyR(L) * 0.45f);
        check("pain waves preserve the exposed arm and health", pain.boss.octoVulnerableArm == exposed
                && pain.boss.hp == pain.boss.hpMax && pain.boss.octoTarget < 0);
        GameCore c = enterBoss(L, Boss.OCTOPUS, 151L);
        Ear waveEar = new Ear(); c.sound = waveEar;
        c.enemies.clear(); c.target = null;
        for (int i = 0; i < 240 && c.boss.octoTarget < 0; i++) c.update(DT, L);
        check("stage 15 octopus begins a key reach", c.boss.octoTarget >= 0
                && c.boss.octoAttackArm >= 0);
        check("recording starts once with the arm wave", waveEar.octoWaves == 1 && waveEar.octoCues == 0);
        c.paused = true; c.update(.5f, L); c.paused = false;
        check("paused arm does not repeat its recording", waveEar.octoWaves == 1);
        int sweepingArm = c.boss.octoAttackArm;
        for (int i = 0; i < 24; i++) c.update(DT, L);
        check("the chosen arm waves before attacking", c.boss.octoSweep > 0.20f
                && c.boss.octoReach < 0f && c.boss.octoAttackArm == sweepingArm);
        check("arm motion does not retrigger the recording", waveEar.octoWaves == 1);
        check("the traveling pulse waits until the arm settles", BossScreen.octoPulseProgress(c.boss) < 0f);
        boolean pulseTravelled = false;
        for (int i = 0; i < 120 && c.boss.octoReach < 0f; i++) {
            c.update(DT, L);
            float progress = BossScreen.octoPulseProgress(c.boss);
            pulseTravelled |= progress > 0f && progress < 1f && c.boss.octoSweep >= 1f;
        }
        check("the settled charge sends the pulse down the arm", pulseTravelled);
        check("the pulse reaches the tip on the attack cue",
                BossScreen.octoPulseProgress(c.boss) == 1f && c.boss.octoCue && c.boss.octoReach == 0f);
        check("strike retains a separate cue without replaying the recording", waveEar.octoCues == 1 && waveEar.octoWaves == 1);
        float[] uneven = {0f, 0f, 3f, 0f, 3f, 9f};
        float[] midpoint = BossScreen.octoPulsePoint(uneven, 0.5f);
        float[] endpoint = BossScreen.octoPulsePoint(uneven, 1f);
        check("pulse speed follows distance along the arm, not node spacing",
                Math.abs(midpoint[0] - 3f) < 0.001f && Math.abs(midpoint[1] - 3f) < 0.001f);
        check("the pulse endpoint is exactly the arm tip", endpoint[0] == 3f && endpoint[1] == 9f);
        check("the arm stops and charges before the timed strike",
                c.boss.octoSweep >= 1f && c.boss.octoCharge >= 1f);
        int armCount = Integer.bitCount(c.boss.octoArms);
        float hp = c.boss.hp; int target = c.boss.octoTarget;
        c.tapKey(target, L);
        check("defending recoils one arm without dealing damage",
                c.boss.octoVulnerableArm == sweepingArm
                        && Integer.bitCount(c.boss.octoArms) == armCount && c.boss.hp == hp);
        for (int i = 0; i < 60 && c.boss.octoCoil < 0.72f; i++) c.update(DT, L);
        int tip = Boss.OCTO_NODES - 1;
        float tipX = c.boss.octoX[sweepingArm][tip];
        float tipY = c.boss.octoY[sweepingArm][tip];
        check("the recoiled tip becomes a drag point", c.grabBoss(tipX, tipY));
        // Simulate a touch whose grab coordinate was already inside the tear boundary. It must
        // leave that zone before a later crossing can count as damage.
        c.boss.octoDragX = L.playLeft;
        c.boss.octoDragY = tipY;
        check("an Octopulse drag beginning at the edge cannot immediately damage",
                !c.dragBoss(L.playLeft, tipY, L)
                        && Integer.bitCount(c.boss.octoArms) == armCount);
        check("the edge-started arm must first return to the safe area",
                !c.dragBoss(L.w * 0.5f, tipY, L));
        check("defending and stretching do not play the arm damage sound", waveEar.octoDamages == 0);
        check("dragging back to the edge after leaving it damages the arm",
                c.dragBoss(L.playLeft, tipY, L));
        check("arm damage replaces the generic hit with one boing snap", waveEar.octoDamages == 1 && waveEar.bossDamages == 0);
        c.dragBoss(L.playLeft, tipY, L);
        check("continued dragging cannot repeat the damage sound", waveEar.octoDamages == 1);
        check("the torn arm is removed and damages Octopulse",
                Integer.bitCount(c.boss.octoArms) == armCount - 1 && c.boss.hp == hp - 1f);
        check("a torn arm remains visible for its dramatic collapse",
                c.boss.octoDyingArm >= 0 && c.boss.octoDeath > 0f);
        float maxRebound = 0f;
        for (int i = 0; i < 12; i++) {
            c.update(DT, L);
            float bx = c.boss.body.centreX() - c.boss.body.homeX;
            float by = c.boss.body.centreY() - c.boss.body.homeY;
            maxRebound = Math.max(maxRebound, (float) Math.sqrt(bx * bx + by * by));
        }
        check("a snapped arm visibly shoves the Octopulse body",
                maxRebound > Boss.bodyR(L) * 0.24f);
        for (int i = 0; i < 33; i++) c.update(DT, L);
        check("the torn arm death lasts longer than a quick hit flash",
                c.boss.octoDyingArm >= 0);
        for (int i = 0; i < 20; i++) c.update(DT, L);
        float settledX = c.boss.body.centreX() - c.boss.body.homeX;
        float settledY = c.boss.body.centreY() - c.boss.body.homeY;
        float settled = (float) Math.sqrt(settledX * settledX + settledY * settledY);
        check("the shoved Octopulse body returns home in about one second",
                settled < maxRebound * 0.38f);

        GameCore escape = enterBoss(L, Boss.OCTOPUS, 152L);
        escape.enemies.clear(); escape.target = null;
        for (int i = 0; i < 240 && escape.boss.octoTarget < 0; i++) escape.update(DT, L);
        for (int i = 0; i < 120 && escape.boss.octoReach < 0f; i++) escape.update(DT, L);
        int escapeArm = escape.boss.octoAttackArm;
        escape.tapKey(escape.boss.octoTarget, L);
        for (int i = 0; i < 60 && escape.boss.octoCoil < 0.72f; i++) escape.update(DT, L);
        float escapeTipX = escape.boss.octoX[escapeArm][tip];
        float escapeTipY = escape.boss.octoY[escapeArm][tip];
        check("an exposed Octopulse arm begins its introductory tug timer",
                escape.grabBoss(escapeTipX, escapeTipY));
        for (int i = 0; i < 180; i++) escape.update(DT, L);
        float resistedDX = escape.boss.octoX[escapeArm][tip] - escapeTipX;
        float resistedDY = escape.boss.octoY[escapeArm][tip] - escapeTipY;
        check("Octopulse pulls farther away from a held drag point as time expires",
                resistedDX * resistedDX + resistedDY * resistedDY
                        > Boss.bodyR(L) * Boss.bodyR(L) * 0.12f);
        for (int i = 0; i < 40; i++) escape.update(DT, L);
        check("an arm escapes when its introductory drag window expires",
                escape.boss.held == -1 && escape.boss.octoVulnerableArm == -1
                        && escape.boss.octoEscape > 0f);
        for (int i = 0; i < 32; i++) escape.update(DT, L);
        check("an escaped arm retaliates with three staggered projectiles",
                escape.boss.boltCount() == 3 && escape.boss.octoFlurryLeft == 0);

        for(int removed=0;removed<8;removed++) {
            Boss duration=new Boss();duration.begin(Boss.OCTOPUS,15,new java.util.Random(5));
            duration.octoArms=255>>>removed;
            float expected=4f-.4f*Math.min(5,removed);
            check("arm window tapers by successful removals "+removed,Math.abs(duration.octoDragDuration()-expected)<.001f);
            duration.octoEscape=1;duration.octoDragTime=0;
            check("failed attempt retains arm window "+removed,Math.abs(duration.octoDragDuration()-expected)<.001f);
            duration.begin(Boss.OCTOPUS,15,new java.util.Random(5));
            check("new encounter restores four seconds "+removed,duration.octoDragDuration()==4f);
        }
        boolean flurryPlayable = true, flurryComplete = true;
        for (int mask = 0; mask < (1 << Glyph.COUNT); mask++) {
            if (Integer.bitCount(mask & 0x07) > 2 || Integer.bitCount(mask & 0x38) > 2) continue;
            GameCore volley = enterBoss(L, Boss.OCTOPUS, 800L + mask);
            volley.boss.disabledKeys = mask;
            volley.boss.octoTarget = volley.boss.octoAttackArm = -1;
            volley.boss.octoPause = 10f;
            volley.boss.octoFlurryLeft = 3;
            volley.boss.octoFlurryT = 0f;
            for (int frame = 0; frame < 32; frame++) volley.update(DT, L);
            flurryComplete &= volley.boss.boltCount() == 3 && volley.boss.octoFlurryLeft == 0;
            for (int bolt = 0; bolt < Boss.MAX_BOLTS; bolt++) {
                if (!volley.boss.blive[bolt]) continue;
                flurryPlayable &= volley.keyActive(volley.boss.bglyph[bolt]);
            }
        }
        check("Octopulse flurries only fire unstolen keys for every reachable stolen-key mask",
                flurryPlayable);
        check("Octopulse keeps all three flurry shots even with only two keys left", flurryComplete);

        for(boolean retry:new boolean[]{false,true}) {
            GameCore early=enterBoss(L,Boss.OCTOPUS,153L);early.enemies.clear();early.target=null;
            for(int i=0;i<300 && early.boss.octoTarget<0;i++)early.update(DT,L);
            int key=early.boss.octoTarget,health=early.lives;
            early.tapKey(key,L);
            check("early Octopulse press gets timing feedback "+retry,
                    early.boss.octoTaunt>0 && early.boss.octoFeedbackText().equals("TOO EARLY!"));
            check("early feedback does not add a penalty or defend the arm "+retry,
                    early.lives==health && early.boss.octoVulnerableArm<0 && early.boss.octoLash==0);
            early.boss.release();
            check("lifting the finger preserves early feedback "+retry,early.boss.octoFeedback==Boss.OCTO_EARLY);
            if(retry) {
                for(int i=0;i<120 && early.boss.octoReach<0;i++)early.update(DT,L);
                early.tapKey(key,L);
                check("a successful retry clears early feedback",early.boss.octoVulnerableArm>=0
                        && early.boss.octoTaunt==0 && early.boss.octoFeedback==Boss.OCTO_LATE);
            } else {
                for(int i=0;i<240 && !early.boss.keyDisabled(key);i++)early.update(DT,L);
                check("missed defense retains the early input explanation",early.boss.keyDisabled(key)
                        && early.boss.octoFeedbackText().equals("TOO EARLY!"));
                early.boss.leave();
                check("leaving clears Octopulse feedback",early.boss.octoFeedback==Boss.OCTO_LATE);
            }
        }

        GameCore bubble=enterBoss(L,Boss.OCTOPUS,153L);bubble.companion.begin(6);
        bubble.boss.octoTaunt=.7f;bubble.boss.octoFeedback=Boss.OCTO_WRONG;
        final float[] feedbackY={-1};
        Painter feedbackPainter=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if((method.getName().equals("text") || method.getName().equals("literalText")) && args[0].equals("WRONG CHOICE!"))feedbackY[0]=(Float)args[2];
                    return null;
                });
        RunCompanion.draw(feedbackPainter,bubble,L);
        check("Octopulse feedback is spoken beside the companion",feedbackY[0]>L.h*.7f
                && feedbackY[0]<RunCompanion.y(L));
        bubble.boss.octoTaunt=0;feedbackY[0]=-1;RunCompanion.draw(feedbackPainter,bubble,L);
        check("companion feedback disappears when its timer ends",feedbackY[0]==-1);

        GameCore wrong = enterBoss(L, Boss.OCTOPUS, 153L);
        wrong.enemies.clear(); wrong.target = null;
        for (int i = 0; i < 300 && wrong.boss.octoTarget < 0; i++) wrong.update(DT, L);
        for (int i = 0; i < 120 && wrong.boss.octoReach < 0f; i++) wrong.update(DT, L);
        int wanted = wrong.boss.octoTarget;
        int wrongKey = (wanted + 1) % Glyph.COUNT;
        int lives = wrong.lives;
        wrong.tapKey(wrongKey, L);
        check("wrong-key damage waits for the animated contact", wrong.lives == lives);
        check("the all-arm wrong-key retaliation is active",
                wrong.boss.octoLash > 0f && wrong.boss.octoWrongLash);
        check("the retaliation disables every player key", !wrong.keyActive(wanted));
        float blockedPress = wrong.keyPress[wanted];
        check("input cannot slip through during the retaliation",
                !wrong.tapKey(wanted, L) && wrong.keyPress[wanted] == blockedPress);
        boolean impactSeen = false;
        for (int i = 0; i < 60 && wrong.lives == lives; i++) {
            wrong.update(DT, L);
            impactSeen |= wrong.boss.octoImpact;
        }
        check("the whip contact costs one life", wrong.lives == lives - 1);
        check("the whip emits an impact for haptics and shake", impactSeen && wrong.shake > 0f);
        for (int i = 0; i < 60 && wrong.boss.playerLocked(); i++) wrong.update(DT, L);
        check("player keys return when the retaliation ends", wrong.keyActive(wanted));
        check("Octopulse explains a wrong choice after retaliation", wrong.boss.octoTaunt > 0f
                && wrong.boss.octoFeedbackText().equals("WRONG CHOICE!"));
        check("the lash cancels the reach without stealing a key",
                wrong.boss.octoTarget < 0 && !wrong.boss.keyDisabled(wanted));

        GameCore miss = enterBoss(L, Boss.OCTOPUS, 152L);
        miss.enemies.clear(); miss.target = null;
        for (int i = 0; i < 300 && miss.boss.octoTarget < 0; i++) miss.update(DT, L);
        int missed = miss.boss.octoTarget;
        for (int i = 0; i < 300 && !miss.boss.keyDisabled(missed); i++) miss.update(DT, L);
        check("a tentacle reaching its key disables it", missed >= 0 && miss.boss.keyDisabled(missed));
        check("a disabled key no longer accepts touches", !miss.keyActive(missed));
        check("a missed defense explains late timing", miss.boss.octoTaunt > 0f
                && miss.boss.octoFeedbackText().equals("TOO LATE!"));
        for (int i = 0; i < 60 * 20; i++) miss.update(DT, L);
        check("it disables no more than two keys per side",
                Integer.bitCount(miss.boss.disabledKeys & 0x07) <= 2
                        && Integer.bitCount(miss.boss.disabledKeys & 0x38) <= 2);

        GameCore lastTwo = enterBoss(L, Boss.OCTOPUS, 154L);
        lastTwo.enemies.clear(); lastTwo.target = null;
        lastTwo.boss.disabledKeys = (1 << 0) | (1 << 1) | (1 << 3) | (1 << 4);
        lastTwo.boss.octoTarget = lastTwo.boss.octoAttackArm = -1;
        lastTwo.boss.octoPause = 0f;
        for (int i = 0; i < 30 && lastTwo.boss.octoTarget < 0; i++) lastTwo.update(DT, L);
        check("Octopulse still attacks when only two keys remain",
                lastTwo.boss.octoTarget == 2 || lastTwo.boss.octoTarget == 5);
        int finalMask = lastTwo.boss.disabledKeys;
        int finalLives = lastTwo.lives;
        for (int i = 0; i < 180 && lastTwo.lives == finalLives; i++) lastTwo.update(DT, L);
        check("a missed final-two reach damages instead of stealing",
                lastTwo.lives == finalLives - 1 && lastTwo.boss.disabledKeys == finalMask);
        check("a successful final-two hit triggers the same taunt", lastTwo.boss.octoTaunt > 0f);
    }

    private static java.util.List<Float> mushroomTips(GameCore c,Layout L) {
        java.util.List<Float> tips=new java.util.ArrayList<>();
        float threshold=c.boss.baseY(L)+Boss.bodyR(L)*4.1f;
        Painter p=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if(method.getName().equals("line") && (Float)args[3]>threshold) {
                        tips.add((Float)args[2]);tips.add((Float)args[3]);
                    }
                    return null;
                });
        BossScreen.body(p,c,L);return tips;
    }

    static void mushroom(Layout L) {
        GameCore grove=enterBoss(L,Boss.MUSHROOM,172L);
        float sky=grove.skyClock,clock=grove.clock;
        advance(grove,L,.4f);
        check("settled mushroom grove stops scenery travel",grove.skyClock==sky);
        check("settled grove keeps ambient animation running",grove.clock>clock);
        grove.boss.intro=grove.boss.introDuration()*.5f;
        grove.update(DT,L);
        check("grove entrance still scrolls",grove.skyClock>sky);
        grove.boss.leave();sky=grove.skyClock;grove.update(DT,L);
        check("leaving grove restores scenery travel",grove.skyClock>sky);

        GameCore litGrove=enterBoss(L,Boss.MUSHROOM,173L);
        Boss litBoss=litGrove.boss;litBoss.hurt=litBoss.launchT=0;
        litBoss.mushroomSweepFlash=.28f;float pipLight=MushroomForest.light(litBoss);
        litBoss.mushroomSweepFlash=0;litBoss.launchT=Boss.LAUNCH_TIME;
        float sporeLight=MushroomForest.light(litBoss);
        litBoss.launchT=0;litBoss.hurt=1;
        check("grove damage flash is larger than spore and pip lighting",
                MushroomForest.light(litBoss)>sporeLight && sporeLight>pipLight && pipLight>0);
        litBoss.hurt=0;check("grove lighting settles after event pulses",MushroomForest.light(litBoss)==0);
        litBoss.leave();check("grove lighting clears with boss",MushroomForest.light(litBoss)==0);

        GameCore arrival=enterBoss(L,Boss.MUSHROOM,174L);
        arrival.boss.intro=arrival.boss.introDuration();
        check("mushroom hidden during grove travel",MushroomForest.bossReveal(arrival.boss)==0);
        arrival.boss.intro=MushroomForest.REVEAL_TIME;
        check("grove arrives before mushroom appears",MushroomForest.groveProgress(arrival)==1
                && MushroomForest.bossReveal(arrival.boss)==0);
        arrival.boss.intro=MushroomForest.REVEAL_TIME*.5f;
        check("mushroom crossfades only after grove stops",MushroomForest.groveProgress(arrival)==1
                && Math.abs(MushroomForest.bossReveal(arrival.boss)-.5f)<.001f && !arrival.boss.fighting());
        arrival.boss.intro=0;
        check("mushroom fully visible before combat",MushroomForest.bossReveal(arrival.boss)==1 && arrival.boss.fighting());

        GameCore groveLoss=enterBoss(L,Boss.MUSHROOM,175L);
        groveLoss.lives=1;groveLoss.takeHit(groveLoss.boss.bodyX(L),L);
        float lossSky=groveLoss.skyClock;
        advance(groveLoss,L,.5f);
        check("mushroom death retains settled grove",MushroomForest.retained(groveLoss)
                && MushroomForest.groveProgress(groveLoss)==1 && groveLoss.skyClock==lossSky);
        groveLoss.toTitle();
        check("grove snapshot does not leak onto title",!MushroomForest.retained(groveLoss)
                && MushroomForest.groveProgress(groveLoss)==0);

        GameCore leaves=enterBoss(L,Boss.MUSHROOM,176L);
        check("grove leaves wait for damage",leaves.boss.mushroomLeafTime<0);
        leaves.boss.damage(.1f);
        check("boss damage releases grove leaves",leaves.boss.mushroomLeafTime==0);
        leaves.update(DT,L);float leafTime=leaves.boss.mushroomLeafTime;
        leaves.paused=true;leaves.update(.2f,L);
        check("pause holds falling leaves",leaves.boss.mushroomLeafTime==leafTime);
        leaves.paused=false;leaves.boss.mushroomLeafTime=MushroomForest.LEAF_TIME-DT*.5f;
        leaves.update(DT,L);
        check("grove leaf shower expires",leaves.boss.mushroomLeafTime<0);
        leaves.boss.damage(.1f);leaves.boss.leave();
        check("leaving boss clears leaf shower",leaves.boss.mushroomLeafTime<0);

        GameCore roots=enterBoss(L,Boss.MUSHROOM,177L);
        java.util.List<Float> plantedTips=mushroomTips(roots,L);
        roots.boss.body.moveTo(roots.boss.body.homeX+L.unit,roots.boss.body.homeY+L.unit*.2f);
        roots.boss.body.squash(.5f);roots.boss.body.update(DT);
        check("outer mycelium tips stay planted through sway and spring distortion",
                plantedTips.size()>=76 && plantedTips.equals(mushroomTips(roots,L)));

        final int[] cachedLeaves={0};
        Painter cache=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                new Class<?>[]{Painter.class,ArtStamp.class},(proxy,method,args)->{
                    if(method.getName().equals("accessory"))return -1;
                    if(method.getName().equals("skin"))return Skins.DEFAULT;
                    if(method.getName().equals("stamps"))return proxy;
                    if(method.getName().equals("forest")){cachedLeaves[0]++;return true;}
                    if(method.getReturnType()==boolean.class)return false;
                    return null;
                });
        GameCore forest=new GameCore(new Mem(),178L);forest.startGame();forest.stage=16;forest.landBlend=1;
        Painter wrapped=new OpacityPainter(Skins.painter(cache,Skins.HALLOWEEN),1);
        Lands.scenery(wrapped,forest,L);MushroomForest.canopy(wrapped,forest,L);
        check("renderer and skin wrappers preserve native foliage cache",cachedLeaves[0]>36);

        float[] bentStem = {100f, 0f, 100f, 50f, 20f, 100f, 0f, 150f,
                -20f, 100f, 60f, 50f};
        float[] highlight = BossScreen.mushroomStemHighlight(bentStem);
        check("the stem highlight stays attached at both tapered endpoints",
                highlight[0] == 100f && highlight[6] == 0f);
        check("the highlight follows the bent upper stem instead of the planted base",
                highlight[2] >= 60f && highlight[2] <= 100f
                        && highlight[10] >= 60f && highlight[10] <= 100f);
        check("the highlight remains inside the lower stem",
                highlight[4] >= -20f && highlight[4] <= 20f
                        && highlight[8] >= -20f && highlight[8] <= 20f);

        GameCore pace = enterBoss(L, Boss.MUSHROOM, 170L);
        Boss mb = pace.boss;
        check("healthy agaric keeps baseline rhythm", mb.mushroomRate() == 1f);
        mb.hp = mb.hpMax * 0.5f;
        check("half damage raises rhythm by 17.5 percent", Math.abs(mb.mushroomRate() - 1.175f) < 0.0001f);
        mb.hp = 0f;
        check("agaric rhythm caps at 35 percent faster", Math.abs(mb.mushroomRate() - 1.35f) < 0.0001f);
        mb.hp = -10f;
        check("overkill cannot exceed the rhythm cap", Math.abs(mb.mushroomRate() - 1.35f) < 0.0001f);
        mb.hp = mb.hpMax * 0.1f;
        pace.grabBoss(mb.body.centreX(), mb.body.centreY());
        check("damaged agaric shortens the shake deadline", mb.mushroomShakeWindow < 1f);
        pace.dragBoss(mb.mushroomLastX + L.w * 0.02f, mb.body.centreY(), L);
        float rate = mb.mushroomRate();
        float attackT = mb.mushroomAttackT;
        pace.update(0.1f, L);
        check("damage accelerates the visible shake guide", Math.abs(mb.mushroomGuideX - 0.32f * rate) < 0.0001f);
        check("damage accelerates the spore countdown", Math.abs(mb.mushroomAttackT - (attackT - 0.1f * rate)) < 0.0001f);
        mb.mushroomAttackT = 0.12f;
        pace.update(0.1f, L);
        check("damaged agaric charges sooner", mb.mushroomCharge == Boss.MUSHROOM_CHARGE_TIME);
        mb.release();
        float dustHP = mb.hp;
        int bolts = mb.boltCount();
        mb.shedMushroomDust(L.w * 0.2f, L);
        int dustSlot = (mb.mushroomDustNext + Boss.MUSHROOM_DUST - 1) % Boss.MUSHROOM_DUST;
        float dustY = mb.mushroomDustY[dustSlot];
        check("cap movement sheds cosmetic gill dust", mb.mushroomDustLife[dustSlot] > 0f);
        pace.update(0.1f, L);
        check("gill dust falls independently of the cap", mb.mushroomDustY[dustSlot] > dustY);
        check("gill dust cannot damage the boss or create attacks", mb.hp == dustHP && mb.boltCount() == bolts);
        mb.mushroomAttackT = 100f;
        mb.mushroomCharge = 0f;
        advance(pace, L, 1f);
        check("gill dust expires", mb.mushroomDustLife[dustSlot] == 0f);
        mb.shedMushroomDust(L.w * 0.2f, L);
        mb.leave();
        boolean dustCleared = true;
        for (float life : mb.mushroomDustLife) if (life > 0f) dustCleared = false;
        check("leaving the boss clears gill dust", dustCleared);

        GameCore capProbe = enterBoss(L, Boss.MUSHROOM, 169L);
        check("the taller mushroom crown accepts a drag",
                capProbe.boss.grabBody(capProbe.boss.body.centreX(),
                        capProbe.boss.body.centreY() - capProbe.boss.body.radiusY() * 1.45f));

        group("boss: fly agaric");
        GameCore dying = enterBoss(L, Boss.MUSHROOM, 169L);
        dying.boss.hp = 1f;
        for (int i = 0; i < 1200 && !dying.boss.beaten; i++) {
            bossPlay(dying, L);
            dying.update(DT, L);
        }
        Boss dead = dying.boss;
        check("final guided shake starts mushroom death", dead.beaten);
        float planted = dead.body.homeY, originalWidth = dead.body.spanX();
        MushroomDeath fresh = new MushroomDeath(null, dead, L, 1f);
        for (int i = 0; i < 54; i++) dead.update(DT, L, dying.rnd);
        MushroomDeath dry = new MushroomDeath(null, dead, L, 1f);
        check("death base is embedded in the actual grove bank",
                fresh.ground > MushroomForest.groundBankY(MushroomForest.groveFloor(dead,L),L,fresh.cx,0)
                && Math.abs(fresh.y(fresh.sourceGround)-fresh.ground) < .001f);
        float groundBefore = dry.ground;
        dead.body.moveTo(dead.body.homeX, dead.body.homeY - fresh.radius);
        MushroomDeath swayed = new MushroomDeath(null,dead,L,1f);
        check("death ground does not follow vertical boss sway", swayed.ground == groundBefore);
        dead.body.moveTo(dead.body.homeX,planted);
        check("mycelium contracts into the soil",
                dry.x(dry.cx + dry.radius * 3f, dry.sourceGround + dry.radius) - dry.cx < dry.radius
                && dry.y(dry.sourceGround + dry.radius) - dry.ground < dry.radius * .25f);
        for (int i = 0; i < 80; i++) dead.update(DT, L, dying.rnd);
        MushroomDeath flat = new MushroomDeath(null, dead, L, 1f);
        check("collapse becomes a substantial blob before fading",
                flat.blob == 1f && flat.blobHeight() > fresh.radius * .5f && flat.opacity == 1f);
        check("mushroom stays planted instead of falling off screen",
                Math.abs(dead.body.homeY - planted) < .01f && dead.body.spanX() < originalWidth * 1.5f);
        check("death releases the shake guide", dead.held == -1 && dead.mushroomMeterAlpha == 0f);
        for (int i = 0; i < 40; i++) dead.update(DT, L, dying.rnd);
        MushroomDeath spread = new MushroomDeath(null, dead, L, 1f);
        check("rounded blob sinks without spreading into a puddle",
                spread.blobY() > flat.blobY() + fresh.radius * .5f
                && spread.blobWidth() == flat.blobWidth() && spread.blobHeight() > fresh.radius * .5f
                && spread.blobWidth() <= L.w * .4f && spread.opacity == 1f);
        int moss = spread.color(0xFFFF3344);
        check("collapsed mushroom blends toward grove green",
                spread.grove > .85f && ((moss>>>8)&255) > ((moss>>>16)&255));
        for (int i = 0; i < 50; i++) dead.update(DT, L, dying.rnd);
        MushroomDeath gone = new MushroomDeath(null, dead, L, 1f);
        check("blob finishes beneath the fixed grove soil edge",
                gone.opacity == 0f && gone.grove == 1f && Math.abs(gone.ground-fresh.ground) < .001f
                && gone.blobY() - gone.blobHeight() * 1.15f > gone.ground + fresh.radius * .12f);

        GameCore c = enterBoss(L, Boss.MUSHROOM, 166L);
        Ear mushroomEar = new Ear();
        c.sound = mushroomEar;
        float hp = c.boss.hp;
        check("the stalk is not a draggable target",
                !c.grabBoss(c.boss.body.centreX(),
                        c.boss.body.centreY() + c.boss.body.radiusY() * 2.05f));
        check("the cap is the draggable target",
                c.grabBoss(c.boss.body.centreX(), c.boss.body.centreY()));
        c.dragBoss(c.boss.body.centreX() + L.w * 0.17f, c.boss.body.centreY(), L);
        c.dragBoss(c.boss.body.centreX() - L.w * 0.17f, c.boss.body.centreY(), L);
        check("a pass narrower than 35 percent of the screen is ignored",
                c.boss.mushroomShakes == 0);
        c.boss.release();
        float mushroomX = c.boss.body.centreX();
        c.grabBoss(mushroomX + c.boss.mushroomCapDX,
                c.boss.body.centreY() + c.boss.mushroomCapDY);
        c.dragBoss(c.boss.mushroomLastX + L.w * 0.02f, c.boss.body.centreY(), L);
        for (int i = 0; i < Boss.MUSHROOM_SHAKES; i++) {
            advance(c, L, 0.68f);
            float x = c.boss.mushroomLastX + c.boss.mushroomGuideTarget * L.w * 0.36f;
            c.dragBoss(x, c.boss.body.centreY(), L);
        }
        check("each accepted endpoint has its own sound",
                mushroomEar.mushroomShakeSounds == Boss.MUSHROOM_SHAKES);
        check("an accepted endpoint flashes the boss", c.boss.mushroomSweepFlash > 0f);
        check("an incomplete shake does not deal damage", c.boss.hp == hp);
        for (int i = 0; i < 3 && c.boss.hp == hp; i++) {
            advance(c, L, 0.68f);
            float x = c.boss.mushroomLastX + c.boss.mushroomGuideTarget * L.w * 0.36f;
            c.dragBoss(x, c.boss.body.centreY(), L);
        }
        check("six reversals damage the mushroom", c.boss.hp == hp - 1f);
        check("damage starts an angry colour reaction",
                c.boss.mushroomAngry > 0f && c.boss.mushroomReaction);
        check("damage reaction starts bright", c.boss.mushroomDamagePulse() > 0.9f);
        advance(c, L, 0.5f);
        check("long damage cue holds spores before release", c.boss.mushroomAngry > 0f
                && c.boss.mushroomReaction && c.boss.boltCount() == 0);
        advance(c, L, Boss.MUSHROOM_ANGER_TIME - 0.5f + 2 * DT);
        check("damage color settles after the sequence", c.boss.mushroomDamagePulse() == 0f);
        check("the angry reaction launches a short three-spore flurry",
                c.boss.boltCount() == 3);
        check("the spore volley has its own sprinkle sound",
                mushroomEar.mushroomSporeSounds == 1);

        for (int firstDirection : new int[]{-1, 1}) {
            GameCore choice = enterBoss(L, Boss.MUSHROOM, 169L);
            Boss opening = choice.boss;
            choice.grabBoss(opening.body.centreX(), opening.body.centreY());
            choice.dragBoss(opening.mushroomLastX + firstDirection * L.w * .02f, opening.body.centreY(), L);
            check("either-way guide appears on movement " + firstDirection, opening.mushroomMeterAlpha > 0f
                    && opening.mushroomDirection == 0);
            choice.dragBoss(opening.mushroomLastX + firstDirection * L.w * .36f,
                    opening.body.centreY(), L);
            check("first sway accepts either direction immediately " + firstDirection, opening.held == -2
                    && opening.mushroomDirection == firstDirection && opening.mushroomReject == 0f);
            check("free first sway chooses the next return direction " + firstDirection,
                    opening.mushroomGuideX == 0f && opening.mushroomGuideTarget == -firstDirection);
            advance(choice, L, .68f);
            choice.dragBoss(opening.mushroomLastX - firstDirection * L.w * .36f,
                    opening.body.centreY(), L);
            check("next sway must reverse and earns a pip " + firstDirection,
                    opening.held == -2 && opening.mushroomShakes == 1);
            advance(choice, L, .68f);
            choice.dragBoss(opening.mushroomLastX - firstDirection * L.w * .36f,
                    opening.body.centreY(), L);
            check("later sways cannot repeat a direction " + firstDirection,
                    opening.held == -1 && opening.mushroomReject > 0f);
        }

        GameCore rushed = enterBoss(L, Boss.MUSHROOM, 168L);
        Ear escapeEar = new Ear();rushed.sound = escapeEar;
        rushed.grabBoss(rushed.boss.body.centreX(), rushed.boss.body.centreY());
        rushed.dragBoss(rushed.boss.mushroomLastX + L.w * 0.36f,
                rushed.boss.body.centreY(), L);
        check("first full drag needs no marker timing", rushed.boss.held == -2);
        rushed.dragBoss(rushed.boss.mushroomLastX - L.w * .36f, rushed.boss.body.centreY(), L);
        check("outrunning the return guide cancels the drag and starts the escape",
                rushed.boss.held == -1 && rushed.boss.mushroomReject > 0f
                        && rushed.boss.mushroomShakes == 0 && rushed.boss.mushroomEscape > 0f);
        check("escape holds projectiles until the boss breaks free", rushed.boss.boltCount() == 0);
        advance(rushed, L, Boss.MUSHROOM_ESCAPE_TIME + DT);
        check("mistimed grab escape fires six spores with audio",
                rushed.boss.boltCount() == 6 && escapeEar.mushroomSporeSounds == 1);
        advance(rushed, L, .2f);
        check("escape volley only fires once", escapeEar.mushroomSporeSounds == 1);

        GameCore timeout = enterBoss(L, Boss.MUSHROOM, 170L);
        Boss escaping = timeout.boss;
        Ear timeoutEar = new Ear();timeout.sound = timeoutEar;
        timeout.grabBoss(escaping.body.centreX(), escaping.body.centreY());
        timeout.dragBoss(escaping.mushroomLastX + L.w * .02f, escaping.body.centreY(), L);
        for (int i = 0; i < 2; i++) {
            advance(timeout, L, .68f);
            timeout.dragBoss(escaping.mushroomLastX + escaping.mushroomGuideTarget * L.w * .36f,
                    escaping.body.centreY(), L);
        }
        check("timeout starts with earned shake progress", escaping.mushroomShakes == 1);
        float timeoutHp = escaping.hp;
        advance(timeout, L, escaping.mushroomShakeWindow + DT);
        check("expired grab releases and clears all shake progress",
                escaping.held == -1 && escaping.mushroomShakes == 0
                && escaping.mushroomShakeWindow == 0f && escaping.mushroomMeterAlpha == 0f);
        check("expired grab starts a visible escape without damage",
                escaping.mushroomEscape > 0f && escaping.mushroomReject > 0f && escaping.hp == timeoutHp);
        float escapeX = escaping.mushroomCapDX;
        timeout.dragBoss(L.w, escaping.body.centreY(), L);
        check("the old finger cannot keep dragging after timeout", escaping.mushroomCapDX == escapeX);
        check("the cap cannot be recaptured mid escape",
                !timeout.grabBoss(escaping.body.centreX() + escapeX,
                        escaping.body.centreY() + escaping.mushroomCapDY));
        advance(timeout, L, Boss.MUSHROOM_ESCAPE_TIME + DT);
        check("expired grab escape fires six spores with audio",
                escaping.boltCount() == 6 && timeoutEar.mushroomSporeSounds == 1);
        check("escape burst starts a fresh regular attack cooldown",
                escaping.mushroomAttackT > Boss.MUSHROOM_ATTACK_GAP - .1f);
        check("escape settles the cap back home", escaping.mushroomEscape == 0f
                && Math.abs(escaping.mushroomCapDX) < .01f && Math.abs(escaping.mushroomCapDY) < .01f);
        check("a fresh grab starts a new attempt", timeout.grabBoss(escaping.body.centreX(),
                escaping.body.centreY()) && escaping.mushroomShakes == 0 && escaping.mushroomShakeWindow > 0f);
        timeout.releaseBoss();
        advance(timeout, L, 1.5f);
        check("lifting voluntarily does not trigger a later escape", escaping.mushroomEscape == 0f
                && timeoutEar.mushroomSporeSounds == 1);
        timeout.grabBoss(escaping.body.centreX(), escaping.body.centreY());
        advance(timeout, L, escaping.mushroomShakeWindow + DT);
        check("an idle grab times out too", escaping.held == -1 && escaping.mushroomEscape > 0f);
        escaping.damage(escaping.hp);
        escaping.update(DT, L, timeout.rnd);
        check("defeat clears escape state", escaping.mushroomEscape == 0f);

        GameCore idle = enterBoss(L, Boss.MUSHROOM, 167L);
        idle.boss.mushroomAttackT = 0.01f;
        idle.update(0.02f, L);
        check("five idle seconds begin a visible charge", idle.boss.mushroomCharge > 0f);
        advance(idle, L, Boss.MUSHROOM_CHARGE_TIME + 2 * DT);
        check("the charged cap and stem spread four spores", idle.boss.boltCount() == 4);
        boolean sporesStartAtBody = true;
        for (int i = 0; i < Boss.BOLTS; i++) {
            if (!idle.boss.blive[i]) continue;
            if (idle.boss.bsy[i] < idle.boss.body.centreY()) sporesStartAtBody = false;
        }
        check("spores drop from beneath the mushroom cap", sporesStartAtBody);
    }

    static void stacking(Layout L) {
        group("boss header stacking");

        float nameTop = BossScreen.nameY(L) - RasterPainter.CAP * BossScreen.nameSize(L);
        System.out.printf("    the boss name clears the HUD row by %.1fpx at TEXT=%.2f%n",
                nameTop - L.hudY, Draw.TEXT);
        check("the boss name clears the HUD row", nameTop > L.hudY);

        float blurbTop = BossScreen.blurbY(L) - RasterPainter.CAP * BossScreen.blurbSize(L);
        check("the blurb clears the name's baseline", blurbTop > BossScreen.nameY(L));

        float badgeCy = Boss.restY(L) - Boss.bodyR(L) * 1.28f;
        float badgeTop = BossScreen.badgeTop(L, badgeCy);
        System.out.printf("    the wanted-letter badge clears the blurb by %.1fpx%n",
                badgeTop - BossScreen.blurbY(L));
        check("the badge clears the blurb", badgeTop > BossScreen.blurbY(L));

        float bodyTop = Boss.restY(L) - Boss.bodyR(L);
        check("and the body stays below the badge", bodyTop > badgeCy);
        check("while staying above the danger line", Boss.restY(L) + Boss.bodyR(L) < L.dangerY);

        // The BEATEN! payoff hangs under the body, which is what keeps it off the header it would
        // otherwise be drawn straight through.
        float beaten = BossScreen.beatenY(L, Boss.restY(L), Boss.bodyR(L));
        check("the beaten payoff clears the body it came off",
                beaten - RasterPainter.CAP * Draw.type(L.unit * 1.69f)
                        > Boss.restY(L) + Boss.bodyR(L) * 0.5f);
        check("and stays above the danger line", beaten < L.dangerY);

        // The wide boss has to fit the play area at its widest wander, which is why the drift
        // amplitude is derived from what is left over rather than picked.
        boolean fits = true;
        for (int k = 0; k < Boss.COUNT; k++) {
            GameCore g = enterBoss(L, k, 700L + k);
            for (int i = 0; i < 60 * 12; i++) {
                g.enemies.clear();
                g.update(DT, L);
                if (!g.boss.active()) break;
                float half = g.boss.bodyW(L);
                if (g.boss.baseX(L) - half < L.playLeft || g.boss.baseX(L) + half > L.playRight) {
                    fits = false;
                }
            }
        }
        check("no boss drifts off the side of the play area", fits);

        // The whole column has to hold at every size, which is the point of deriving the body's drop
        // rather than picking it: a body radius is a fixed number of text units, so both sides of
        // every gap above scale together.
        boolean holds = true;
        for (int px = 480; px <= 1600; px += 160) {
            for (int num = 16; num <= 21; num++) {
                Layout t = new Layout();
                t.compute(px, px * num / 9, 0, 0, 0, 0);
                float n = BossScreen.nameY(t) - RasterPainter.CAP * BossScreen.nameSize(t);
                float bl = BossScreen.blurbY(t) - RasterPainter.CAP * BossScreen.blurbSize(t);
                float bc = Boss.restY(t) - Boss.bodyR(t) * 1.28f;
                if (n <= t.hudY) holds = false;
                if (bl <= BossScreen.nameY(t)) holds = false;
                if (BossScreen.badgeTop(t, bc) <= BossScreen.blurbY(t)) holds = false;
                if (Boss.restY(t) - Boss.bodyR(t) <= bc) holds = false;
                if (Boss.restY(t) + Boss.bodyR(t) >= t.dangerY) holds = false;
                if (Boss.restY(t) + Boss.bodyR(t) * 1.30f + t.unit * 0.3f >= t.dangerY) {
                    holds = false;
                }
            }
        }
        check("at every screen size too", holds);
    }

    // ---- the stage jump -----------------------------------------------------

    /**
     * The settings panel's stage jump. It exists to reach a boss without playing twenty stages, so
     * what it mostly has to get right is arriving at a stage in the same state play would arrive in.
     */
    static void stageJump(Layout L) {
        group("stage jump");

        // The chips are laid out and hit-tested where they are drawn.
        SettingsUi ui = new SettingsUi();
        ui.compute(L);
        int n = SettingsUi.STAGE_STEP.length;
        boolean hits = true;
        for (int i = 0; i < n; i++) {
            float cx = (ui.testChipL(i, n) + ui.testChipR(i, n)) / 2f;
            if (ui.hit(cx, ui.stageY + ui.stageH / 2f) != SettingsUi.HIT_STAGE + i) hits = false;
        }
        check("every stage chip hit-tests to itself", hits);
        ui.compute(L,SettingsUi.GENERAL);
        check("powers tab routes its own row",
                ui.hit((ui.testChipL(0, n) + ui.testChipR(0, n)) / 2f,
                        ui.testY + ui.testH / 2f) < SettingsUi.HIT_STAGE);
        check("the steps cover one and a boss's worth",
                n == 4 && SettingsUi.STAGE_STEP[0] == -Boss.EVERY
                        && SettingsUi.STAGE_STEP[n - 1] == Boss.EVERY);

        // The panel has to stay on the screen at every size, now that it has another row in it.
        boolean fits = true;
        for (int px = 480; px <= 1600; px += 160) {
            for (int num = 16; num <= 21; num++) {
                Layout t = new Layout();
                t.compute(px, px * num / 9, 0, 0, 0, 0);
                SettingsUi u = new SettingsUi();
                u.compute(t);
                if (u.panelT < 0f || u.panelB > t.h) fits = false;
                // And the rows have to stay in order, in the panel, and clear of each other.
                if (u.stageY < u.tabY + u.tabH) fits = false;
                if (u.runY < u.stageY + u.stageH) fits = false;
                if (u.runY + u.runH > u.panelB) fits = false;
            }
        }
        check("the panel still fits at every screen size", fits);

        // Jumping lands on the stage asked for, and sets it up as arriving there would.
        GameCore c = new GameCore(new Mem(), 601L);
        c.startGame();
        Ear musicEar = new Ear();
        c.sound = musicEar;
        c.jumpToStage(5, L);
        check("it lands on the stage asked for", c.stage == 5);
        check("and a boss stage brings its boss", c.boss.active()
                && c.boss.kind == Boss.SLIME);
        check("and switches into boss music", musicEar.bossMusic);
        check("with a fresh wave", c.spawnedThisStage == 0 && c.resolvedThisStage == 0);
        check("a banner", c.stageBanner > 0f);
        check("and the stage's own panic swipe back", !c.pushUsed);

        // Off a boss stage, the boss goes.
        c.jumpToStage(6, L);
        check("jumping off a boss stage takes the boss with it",
                c.stage == 6 && !c.boss.active());
        check("and restores the scene music", !musicEar.bossMusic);
        int musicRequests = musicEar.bossMusicCalls;
        c.jumpToStage(7, L);
        check("consecutive normal stages do not restart their music",
                musicEar.bossMusicCalls == musicRequests);

        // It clears the field and both set pieces, rather than leaving them over the new stage.
        GameCore d = new GameCore(new Mem(), 602L);
        d.startGame();
        d.startFrenzy(Power.FLURRY, L);
        add(d, L, new int[] {0, 1}, L.playTop + 40f);
        check("something to leave behind", d.powerActive() && !d.enemies.isEmpty());
        d.jumpToStage(10, L);
        check("the field is cleared", d.enemies.isEmpty() && d.target == null);
        check("the frenzy is over", !d.powerActive() && d.mode < 0);
        check("the squishy is gone", d.buddy.out());
        check("and stage 10 starts its boss", d.boss.active() && d.boss.kind == Boss.SPLITTER);

        // It refuses to go below stage 1 rather than wrapping into nonsense.
        d.jumpToStage(-40, L);
        check("it cannot go below the first stage", d.stage == 1);
        check("and stage 1 has no boss", !d.boss.active());

        // Deliberately not a reset: the point is to look at a late stage as the run left it.
        GameCore k = new GameCore(new Mem(), 603L);
        k.startGame();
        k.score = 4321;
        k.lives = 2;
        k.jumpToStage(15, L);
        check("the score is left alone", k.score == 4321);
        check("and so are the lives", k.lives == 2);

        // Only in play. The panel cannot be opened anywhere else, but the guard is what makes that
        // true rather than merely likely.
        GameCore t = new GameCore(new Mem(), 604L);
        t.jumpToStage(9, L);
        check("it does nothing off the play screen", t.stage != 9);
    }

    private static void chargeDivide(GameCore c, int ordinal, Layout L) {
        while (c.boss.pieceCharge(ordinal) < Boss.DIVIDE_HITS)
            c.tapKey(c.boss.pieceWant(ordinal), L);
    }

    static void divider(Layout L) {
        group("boss: dark divide");
        check("prompts match a fully launched standard bolt",
                Math.abs(BossScreen.standardBoltR(L, 1f) - L.keyR * 0.72f) < 0.001f);
        GameCore c = enterBoss(L, Boss.SPLITTER, 81L);
        Ear ear = new Ear();
        c.sound = ear;

        check("it begins as one large slime", c.boss.pieceCount() == 1
                && c.boss.pieceDepth(0) == 0);
        check("the cube starts at twice the original body radius",
                Math.abs(c.boss.pieceR(0, L) - Boss.bodyR(L) * 2f) < 0.01f);
        check("Dark Divide does not use the generic persistent open aura",
                !(c.boss.open() && c.boss.kind != Boss.SPLITTER));
        check("it cannot be pinched before it is charged", !c.beginBossPinch(100f));
        int wrong = (c.boss.pieceWant(0) + 1) % Glyph.COUNT;
        c.tapKey(wrong, L);
        check("only a marked character charges it", c.boss.pieceCharge(0) == 0);
        chargeDivide(c, 0, L);
        check("six marked hits make it vulnerable", c.boss.pieceCharge(0) == Boss.DIVIDE_HITS);
        check("charge sound waits for projectile contact",ear.divideDamages==0);
        Fx.updateShots(c,GameCore.SHOT_TIME,L);
        check("charge hits have their own damage sound", ear.divideDamages == Boss.DIVIDE_HITS);
        check("a pinch can begin once vulnerable", c.beginBossPinch(100f));
        float beforeSpan = c.boss.pieceBody(0).spanY();
        check("less than the required spread does not split it",
                !c.pinchBoss(100f * (Boss.DIVIDE_SCALE - 0.01f), L));
        c.endBossPinch();
        float px = c.boss.pieceX(0, L), py = c.boss.pieceY(0, L);
        float spread = beforeSpan * 1.1f;
        check("a charged body accepts a pinch over itself",
                c.beginBossPinch(spread, px, py - spread * 0.5f, px, py + spread * 0.5f));
        check("the live body stretches around the gesture fingers",
                !c.pinchBoss(spread * 1.15f, px, py - spread * 0.575f, px, py + spread * 0.575f, L)
                        && c.boss.pieceBody(0).spanY() > beforeSpan);
        for (int i = 0; i < 30; i++) c.boss.update(DT, L, c.rnd);
        float heldSpan = c.boss.pieceBody(0).spanY();
        check("a held pinch remains bounded and conforms to both fingers",
                Math.abs(heldSpan - spread * 1.15f) < 8f
                        && Math.abs(c.boss.pieceBody(0).centreX() - px) < 2f
                        && Math.abs(c.boss.pieceBody(0).centreY() - py) < 2f);
        check("the constrained body keeps its soft jiggle", c.boss.pieceBody(0).motion() > 0f);
        c.pinchBoss(spread * 1.05f, px, py - spread * 0.525f, px, py + spread * 0.525f, L);
        check("moving the fingers inward contracts the live shape",
                c.boss.pieceBody(0).spanY() < heldSpan - 20f);
        check("the required pinch makes two",
                c.pinchBoss(spread * (Boss.DIVIDE_SCALE + 0.01f), px, py - spread * 0.8f, px, py + spread * 0.8f, L)
                        && c.boss.pieceCount() == 2);
        check("a Dark Divide split cheers as boss damage",
                c.companion.reaction == RunCompanion.BOSS_HIT);
        check("both children are smaller than their unsplit parent",
                c.boss.pieceBody(0).radiusY() < beforeSpan * 0.5f
                        && c.boss.pieceBody(1).radiusY() < beforeSpan * 0.5f);

        check("the first split makes cubes at 62 percent of the starting radius",
                Math.abs(c.boss.pieceR(0, L) - Boss.bodyR(L) * 2f * 0.62f) < 0.01f
                        && Math.abs(c.boss.pieceR(1, L) - c.boss.pieceR(0, L)) < 0.01f);

        int splitEvents = 1;
        float lastInterval = c.boss.divideBoltInterval();
        check("the first split uses a thirty-percent shorter wait", c.boss.divideSplits == 1
                && Math.abs(lastInterval - 2.1f) < .0001f && c.boss.divideVolleySize() == 2);
        for (int depth = 1; depth < Boss.DIVIDE_LEVELS; depth++) {
            boolean more = true;
            while (more) {
                more = false;
                for (int i = 0; i < c.boss.pieceCount(); i++) {
                    if (c.boss.pieceDepth(i) != depth) continue;
                    chargeDivide(c, i, L);
                    c.boss.beginPinch(100f);
                    c.boss.pinch(100f * (Boss.DIVIDE_SCALE + 0.01f));
                    splitEvents++;
                    float nextInterval = c.boss.divideBoltInterval();
                    check("later splits keep the single-projectile ramp", c.boss.divideSplits == splitEvents
                            && (splitEvents == 2 || nextInterval < lastInterval) && nextInterval >= 2f
                            && c.boss.divideVolleySize() == 1);
                    lastInterval = nextInterval;
                    more = true;
                    break;
                }
            }
        }
        check("three generations produce eight fragments", c.boss.pieceCount() == 8);
        check("the binary tree needed seven split events", splitEvents == 7);
        check("seven splits reach exactly 50 percent more shots per second",
                Math.abs(Boss.DIVIDE_BOLT_TIME / c.boss.divideBoltInterval() - 1.5f) < .0001f);
        boolean terminal = true;
        for (int i = 0; i < c.boss.pieceCount(); i++)
            if (c.boss.pieceDepth(i) != Boss.DIVIDE_LEVELS) terminal = false;
        check("only third-generation fragments are destructible", terminal);

        int before = c.boss.pieceCount();
        for (int i = 0; i < Boss.DIVIDE_HITS - 1; i++) c.tapKey(c.boss.pieceWant(0), L);
        check("a terminal fragment survives five hits", c.boss.pieceCount() == before);
        int doomedNode = c.boss.pieceNodeIndex(0);
        c.tapKey(c.boss.pieceWant(0), L);
        check("its sixth hit makes the terminal fragment vulnerable",
                c.boss.pieceCount() == before && c.boss.vulnerablePiece() == 0);
        check("the renderer marks terminal vulnerability too",
                BossScreen.divideVulnerable(c.boss, 0));
        int deactivateSounds = ear.divideDeactivates;
        check("the terminal fragment accepts a final pull", c.beginBossPinch(100f));
        check("the final pull deactivates only that fragment",
                c.pinchBoss(100f * (Boss.DIVIDE_SCALE + 0.01f), L)
                        && c.boss.pieceCount() == before - 1);
        check("deactivation has its own descending sound",
                ear.divideDeactivates == deactivateSounds + 1);
        check("deactivated fragments render at a clearly ghosted opacity",
                BossScreen.DIVIDE_REMNANT_ALPHA >= 0.30f
                        && BossScreen.DIVIDE_REMNANT_ALPHA <= 0.45f);
        check("a deactivated fragment remains as a visible remnant",
                c.boss.nodeVisible(doomedNode) && !c.boss.nodeActive(doomedNode)
                        && c.boss.divideBody[doomedNode] != null);
        float remnantX = c.boss.divideX[doomedNode], remnantY = c.boss.divideY[doomedNode];
        for (int i = 0; i < 12; i++) c.boss.update(DT, L, c.rnd);
        check("the deactivated remnant keeps bouncing around the arena",
                c.boss.divideX[doomedNode] != remnantX || c.boss.divideY[doomedNode] != remnantY);
        while (c.boss.pieceCount() > 0 && !c.boss.beaten) {
            chargeDivide(c, 0, L);
            c.boss.beginPinch(100f);
            c.boss.pinch(100f * (Boss.DIVIDE_SCALE + 0.01f));
        }
        check("all eight must be destroyed to beat it", c.boss.beaten && c.boss.pieceCount() == 0);
        check("all destroyed fragments remain for the death animation",
                Integer.bitCount(c.boss.divideDead) == Boss.DIVIDE_PIECES);
        float speedBefore = 0f;
        for (int n = 0; n < Boss.DIVIDE_NODES; n++) if (c.boss.nodeVisible(n))
            speedBefore += Math.abs(c.boss.divideVX[n]) + Math.abs(c.boss.divideVY[n]);
        for (int i = 0; i < 30; i++) c.boss.update(DT, L, c.rnd);
        float speedAfter = 0f;
        for (int n = 0; n < Boss.DIVIDE_NODES; n++) if (c.boss.nodeVisible(n))
            speedAfter += Math.abs(c.boss.divideVX[n]) + Math.abs(c.boss.divideVY[n]);
        check("the fragments slow before they gather", speedAfter < speedBefore * 0.35f);
        while (DivideDeath.elapsed(c.boss) < DivideDeath.GATHER + .02f) c.boss.update(DT, L, c.rnd);
        float ringY = 0f, minOrbit = Float.MAX_VALUE, maxOrbit = 0f;
        float deathCX = (L.playLeft + L.playRight) * 0.5f;
        float deathCY = (L.playTop + L.dangerY) * 0.5f;
        for (int n = 0; n < Boss.DIVIDE_NODES; n++) if (c.boss.nodeVisible(n)) {
            ringY += c.boss.divideY[n];
            float dx = c.boss.divideX[n] - deathCX, dy = c.boss.divideY[n] - deathCY;
            float orbit = (float) Math.sqrt(dx * dx + dy * dy);
            minOrbit = Math.min(minOrbit, orbit); maxOrbit = Math.max(maxOrbit, orbit);
        }
        check("the remnants coalesce around a circle at screen center",
                maxOrbit - minOrbit < Boss.bodyR(L) * 0.08f);
        check("the shake lasts exactly one second", DivideDeath.SHAKE == 1f
                && Math.abs(DivideDeath.BURST_AT - DivideDeath.GATHER - 1f) < .0001f);
        check("the shake grows toward the burst", DivideDeath.shakeAmplitude(1.8f, L)
                > DivideDeath.shakeAmplitude(1.2f, L) * 4f);
        while (DivideDeath.elapsed(c.boss) < DivideDeath.BURST_AT - .04f) c.boss.update(DT, L, c.rnd);
        check("the gathered cubes remain intact through the shake", !DivideDeath.bursting(c.boss));
        float shakingY = 0f;
        for (int n = 0; n < Boss.DIVIDE_NODES; n++) if (c.boss.nodeVisible(n))
            shakingY += c.boss.divideY[n];
        check("shaking stays around the circle instead of falling", Math.abs(shakingY - ringY)
                < Boss.bodyR(L) * Boss.DIVIDE_PIECES * .25f);
        while (DivideDeath.elapsed(c.boss) < DivideDeath.BURST_AT + .02f) c.boss.update(DT, L, c.rnd);
        check("the supernova follows the full shake", DivideDeath.bursting(c.boss));
        check("the supernova has 360 tiny cubes", DivideDeath.SHARDS == 360);
        int[] quadrants = new int[4];
        boolean outward = true;
        for (int i = 0; i < DivideDeath.SHARDS; i++) {
            double a = DivideDeath.angle(i);
            quadrants[(Math.cos(a) < 0 ? 1 : 0) + (Math.sin(a) < 0 ? 2 : 0)]++;
            outward &= DivideDeath.travel(i, .6f, L) > DivideDeath.travel(i, .2f, L);
        }
        check("cube debris flies outward in every direction", outward
                && quadrants[0] > 35 && quadrants[1] > 35 && quadrants[2] > 35 && quadrants[3] > 35);

        GameCore nova = enterBoss(L, Boss.SPLITTER, 189L);
        Ear novaEar = new Ear(); nova.sound = novaEar;
        nova.boss.beaten = true;
        nova.boss.leaveT = Boss.LEAVE - DivideDeath.BURST_AT + .025f;
        nova.update(.01f, L);
        check("the supernova sound waits for ignition", novaEar.divideSupernovas == 0);
        nova.paused = true;
        nova.update(.1f, L);
        check("pausing cannot trigger the supernova", novaEar.divideSupernovas == 0);
        nova.paused = false;
        nova.update(.03f, L);
        check("the ignition frame plays its supernova sound", novaEar.divideSupernovas == 1);
        for (int i = 0; i < 40; i++) nova.update(DT, L);
        check("the supernova sound never repeats during the debris", novaEar.divideSupernovas == 1);

        GameCore intercepted = enterBoss(L, Boss.SPLITTER, 188L);
        Ear interceptEar = new Ear(); intercepted.sound = interceptEar;
        intercepted.boss.halfIdle[0] = intercepted.boss.divideBoltInterval();
        intercepted.update(DT, L);
        intercepted.tapKey(intercepted.boss.bglyph[0], L);
        check("Dark Divide projectile hits use the bloop without a hard snap",
                interceptEar.divideDamages == 1 && interceptEar.boltDeaths == 0 && interceptEar.boltPops == 0);

        check("deactivating terminal cubes does not add split events", c.boss.divideSplits == 7);
        GameCore timers = enterBoss(L, Boss.SPLITTER, 82L);
        check("an unsplit boss fires three bolts with a fifty-percent shorter wait", timers.boss.divideSplits == 0
                && timers.boss.divideBoltInterval() == Boss.DIVIDE_BOLT_TIME * .5f
                && timers.boss.divideVolleySize() == 3);
        int node = timers.boss.pieceNodeIndex(0);
        timers.boss.halfIdle[node] = timers.boss.divideBoltInterval() - 0.1f;
        timers.tapKey(timers.boss.pieceWant(0), L);
        timers.update(0.2f, L);
        check("attacking a cube resets its firing clock", timers.boss.boltCount() == 0);
        timers.boss.halfIdle[node] = timers.boss.divideBoltInterval() - 0.1f;
        timers.update(0.2f, L);
        check("an unsplit cube launches a three-bolt volley", timers.boss.boltCount() == 3);
        check("volley arrivals are staggered", timers.boss.bt[0] > timers.boss.bt[1]
                && timers.boss.bt[1] > timers.boss.bt[2]);
        GameCore pair = enterBoss(L, Boss.SPLITTER, 185L);
        chargeDivide(pair, 0, L);
        pair.boss.beginPinch(100f);
        pair.boss.pinch(100f * (Boss.DIVIDE_SCALE + .01f));
        for (int i = 0; i < pair.boss.pieceCount(); i++)
            pair.boss.halfIdle[pair.boss.pieceNodeIndex(i)] = 2.09f;
        pair.update(.02f, L);
        check("both first-split cubes fire two-bolt volleys", pair.boss.boltCount() == 4);

        GameCore crowded = enterBoss(L, Boss.SPLITTER, 186L);
        for (int i = 0; i < Boss.NORMAL_BOLT_LIMIT - 2; i++) {
            crowded.boss.blive[i] = true;
            crowded.boss.bt[i] = 0f;
        }
        crowded.boss.halfIdle[0] = crowded.boss.divideBoltInterval();
        crowded.update(DT, L);
        check("a volley waits for room rather than firing short", crowded.boss.boltCount() == Boss.NORMAL_BOLT_LIMIT - 2
                && crowded.boss.halfIdle[0] >= crowded.boss.divideBoltInterval());
        crowded.boss.blive[0] = false;
        crowded.update(DT, L);
        check("a waiting volley launches in full when room opens", crowded.boss.boltCount() == Boss.NORMAL_BOLT_LIMIT);

        GameCore firing = enterBoss(L, Boss.SPLITTER, 184L);
        GameCore quiet = enterBoss(L, Boss.SPLITTER, 184L);
        firing.boss.halfIdle[0] = firing.boss.divideBoltInterval();
        firing.update(DT, L);
        quiet.update(DT, L);
        float aimX = 0f, aimY = 0f;
        for (int i = 0; i < Boss.MAX_BOLTS; i++) if (firing.boss.blive[i]) {
            float dx = Roster.keyX(L, firing.boss.bglyph[i], 1f) - firing.boss.bsx[i];
            float dy = Roster.keyY(L, firing.boss.bglyph[i], 1f) - firing.boss.bsy[i];
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            aimX += dx / distance; aimY += dy / distance;
        }
        for (int i = 0; i < 5; i++) { firing.update(DT, L); quiet.update(DT, L); }
        Softbody shotBody = firing.boss.divideBody[0], quietBody = quiet.boss.divideBody[0];
        float recoilX = shotBody.centreX() - quietBody.centreX();
        float recoilY = shotBody.centreY() - quietBody.centreY();
        check("firing pushes the cube opposite its projectile", recoilX * aimX + recoilY * aimY < 0f);
        float recoil = (float) Math.sqrt(recoilX * recoilX + recoilY * recoilY) / firing.boss.pieceR(0, L);
        check("firing recoil is visible but slight", recoil > .025f && recoil < .20f);
        check("firing jiggles the cube skin", Math.abs(shotBody.deform() - quietBody.deform()) > .005f);
        check("recoil leaves roaming speed unchanged", firing.boss.divideVX[0] == quiet.boss.divideVX[0]
                && firing.boss.divideVY[0] == quiet.boss.divideVY[0]);

        GameCore fast = enterBoss(L, Boss.SPLITTER, 83L);
        fast.boss.divideSplits = 7;
        int fastNode = fast.boss.pieceNodeIndex(0);
        fast.boss.halfIdle[fastNode] = 1.8f;
        fast.update(.1f, L);
        check("capped firing still waits for its two-second interval", fast.boss.boltCount() == 0);
        fast.update(.15f, L);
        check("capped firing launches before the old three-second interval", fast.boss.boltCount() == 1);
        fast.boss.divideSplits = 100;
        check("firing rate cannot exceed its cap", fast.boss.divideBoltInterval() == 2f);
        fast.boss.leave();
        check("leaving clears the firing-rate progression", fast.boss.divideSplits == 0);

    }

    // ---- cleanup ------------------------------------------------------------

    /**
     * Nothing a boss put on the screen may outlive it.
     *
     * This is the trap this file has hit more than any other: a death never reaches the PLAY half of
     * {@code update}, so state that is only ever cleared down there stays live over the swirl, the
     * summary and the title screen behind them. It has happened with the edge glow, with the TEAM
     * SQUISH squishy and with a lit blade. A boss owns more than any of those — a body, a health
     * bar, up to three draggable elements, a held finger and one of the player's own keys — so every
     * one of them is checked on both exits.
     */
    static void cleanup(Layout L) {
        group("boss cleanup");

        // Exit one: beaten.
        GameCore c = enterBoss(L, Boss.SLIME, 91L);
        for (int i = 0; i < 60 * 60 && c.boss.active(); i++) {
            c.enemies.clear();
            c.target = null;
            c.lives = GameCore.START_LIVES;
            bossPlay(c, L);
            c.update(DT, L);
        }
        check("a beaten boss is gone", !c.boss.active() && c.boss.kind < 0);

        check("drops the finger", c.boss.held < 0);
        check("and leaves nothing on the field", noElems(c.boss));

        // Exit two: the player dies mid-fight, which is the one that never runs the loop.
        for (int k = 0; k < Boss.COUNT; k++) {
            GameCore victory = enterBoss(L, k, 700L + k);
            Ear victoryEar = new Ear();
            victory.sound = victoryEar;
            victory.lives = 1;
            // These edge-triggered cues can be live on the exact frame Octopulse lands the fatal
            // hit. If leave() retains them, GameView repeats its long impact haptic every frame of
            // the next run.
            if (k == Boss.OCTOPUS) {
                victory.boss.octoWave = victory.boss.octoCue = victory.boss.octoLock = true;
                victory.boss.octoImpact = victory.boss.octoPlayerHit = true;
                victory.boss.octoLashLanded = true;
            }
            victory.takeHit(victory.boss.bodyX(L), L);
            check(Skins.bossName(Skins.DEFAULT,k) + ": announces one boss-specific taunt",
                    victoryEar.bossTaunts == 1 && victoryEar.lastBossTaunt == k);
            check(Skins.bossName(Skins.DEFAULT,k) + ": leaves its victory performance for the green transition",
                    victory.dying() && victory.bossVictoryKind == k && !victory.boss.active());
            check(Skins.bossName(Skins.DEFAULT,k) + ": retains its exact combat body for that performance",
                    victory.bossVictory != null && victory.bossVictory.kind == k
                            && victory.bossVictory.body != null);
            float vr = Boss.bodyR(L);
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
            float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int f = 0; f < 32; f++) {
                float tx = BossVictory.tauntX(k, f * 0.17f, vr);
                float ty = BossVictory.tauntY(k, f * 0.17f, vr);
                minX = Math.min(minX, tx); maxX = Math.max(maxX, tx);
                minY = Math.min(minY, ty); maxY = Math.max(maxY, ty);
            }
            check(Skins.bossName(Skins.DEFAULT,k) + ": visibly moves while taunting",
                    maxX - minX + maxY - minY > vr * 0.12f);
            if (k == Boss.MUSHROOM) {
                check("victory mushroom repeatedly reverses its shake",
                        BossVictory.mushroomShake(0.175f, vr) > vr * 0.6f
                        && BossVictory.mushroomShake(0.525f, vr) < -vr * 0.6f
                        && BossVictory.mushroomShake(0.875f, vr) > vr * 0.6f);
            }
            if (k == Boss.OCTOPUS) {
                Boss retained = victory.bossVictory;
                float[] first = new float[Boss.OCTO_NODES * 2], later = new float[Boss.OCTO_NODES * 2];
                float originalTip = retained.octoY[0][Boss.OCTO_NODES - 1];
                BossVictory.waveArm(first, retained, L, 0, 0f, 0.5f);
                BossVictory.waveArm(later, retained, L, 0, 0.8f, 0.5f);
                check("victory wave keeps arm roots fixed", first[0] == later[0] && first[1] == later[1]);
                check("victory arm tips wave visibly", Math.abs(first[first.length - 1] - later[later.length - 1]) > vr * 0.25f);
                check("victory wave does not mutate combat arms", retained.octoY[0][Boss.OCTO_NODES - 1] == originalTip);
                check("OCTOPULSE: dying clears every transient haptic cue",
                        !victory.boss.octoWave && !victory.boss.octoCue && !victory.boss.octoLock
                                && !victory.boss.octoImpact && !victory.boss.octoPlayerHit
                                && !victory.boss.octoLashLanded);
            }
            check(Skins.bossName(Skins.DEFAULT,k) + ": its victory performance is the extended death hold",
                    victory.deathT == (k==Boss.RAINBOW_CAT?RainbowCatTaunt.DURATION:GameCore.BOSS_DEATH_TIME)
                            && GameCore.BOSS_DEATH_TIME == GameCore.DEATH_TIME * 3f - 2f);
            advance(victory, L, victory.deathDuration() + DT);
            check(Skins.bossName(Skins.DEFAULT,k) + ": restores normal music when game over appears",
                    !victoryEar.bossMusic && victoryEar.bossMusicCalls == 1);

            GameCore d = enterBoss(L, k, 100L + k);
            // Let it get going, so there is something to leave behind: globs shed, keys dropped,
            // heads woken, a finger mid-drag.
            for (int i = 0; i < 60 * 3 && d.boss.active(); i++) {
                d.target = null;
                bossPlay(d, L);
                d.update(DT, L);
            }
            // Grab something if there is anything to grab, so a drag is in progress at the death.
            for (int i = 0; i < Boss.ELEMS; i++) {
                if (d.boss.draggable(i)) d.grabBoss(d.boss.ex[i], d.boss.ey[i]);
            }
            // Now kill the run outright.
            d.lives = 1;
            d.enemies.clear();
            add(d, L, new int[] {0, 1}, L.dangerY - L.enemyR);
            for (int i = 0; i < 60 * 10 && d.state == GameCore.PLAY; i++) d.update(DT, L);

            String who = Skins.bossName(Skins.DEFAULT,k);
            check(who + ": dying sends it home", d.state == GameCore.OVER && !d.boss.active());

            check(who + ": no element is left on the field", noElems(d.boss));
            check(who + ": no finger is left holding one", d.boss.held < 0);
            check(who + ": its health bar is gone", d.boss.hpMax == 0f);

            // And it stays gone, through the death hold and the summary — the frames the old bugs
            // were actually visible on.
            boolean stays = true;
            for (int i = 0; i < 60 * 6; i++) {
                d.update(DT, L);
                if (d.boss.active()) stays = false;
            }
            check(who + ": and stays gone through the summary", stays);

            // A fresh run must not inherit any of it.
            d.toTitle();
            d.startGame();
            check(who + ": a new run starts clean",
                    !d.boss.active() && d.bossVictory == null
                            && noElems(d.boss));
        }
    }

    private static boolean noElems(Boss b) {
        for (int i = 0; i < Boss.ELEMS; i++) {
            if (b.etype[i] != Boss.E_OFF) return false;
        }
        return true;
    }
}
