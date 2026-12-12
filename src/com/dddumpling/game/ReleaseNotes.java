package com.dddumpling.game;

/** Compact release groups, with an icon opening each isolated feature page. */
final class ReleaseNotes extends Draw {
    static final String[] VERSIONS=ReleaseContent.VERSIONS;
    static final float PAGE_TIME=PANEL_SLIDE_TIME, RESTART_DELAY=2f;
    boolean open,listing;
    float pageSlide;
    boolean pageReturning;
    final ReleaseTransition transition=new ReleaseTransition();
    int page,feature;
    GameCore demo;
    ReleaseHomes homes;
    int homeStep;
    private final Layout mini=new Layout();
    private boolean gesture;
    private int replay,feedbackPending;
    private GameCore.Sound feedbackSound;
    private float restartIn=-1f;
    float listScroll;
    float celebration=-1f;
    private float listDownY,listStartScroll;
    float age;
    private int pressedRow=-1;
    private boolean listDragging,listMoved;
    private boolean detailTracking,detailMoved,detailVertical,detailOutside,demoGesture;
    private float detailDownX,detailDownY;
    private float entrySlide=1f;
    private int entryDirection,pendingFeature=-1,detailEdge;
    private ReleaseNotes previous,next,far;

    static boolean available(GameCore c) {
        return !c.highScoreScreen.open && c.state==GameCore.TITLE && !c.starting() && !c.caseOpen && c.caseFade<0.01f
                && !c.storyOpen() && !c.settingsOpen && c.returnFade<=0f && c.rosterSceneT<=0f;
    }
    static boolean entryHit(GameCore c,Layout L,float x,float y) {
        return available(c) && !c.updatePrompt.open && c.releaseMascot.hit(L,x,y);
    }
    static float size(Layout L) { return Math.min(L.unit,(L.h-L.topSafe-L.padB)/24f); }
    static int columns(Layout L) {
        return Math.max(1,1+(int)Math.floor((L.w*.795f/size(L)-2.8f)/3.8f));
    }
    static float groupHeight(Layout L,int release) {
        int rows=Math.max(1,(ReleaseChange.ITEMS[release].length+columns(L)-1)/columns(L));
        return (6.4f+(rows-1)*3.8f)*size(L);
    }
    static float contentHeight(Layout L) {
        float height=0f;
        for(int release=0;release<VERSIONS.length;release++) height+=groupHeight(L,release);
        return height;
    }
    static float panelLimit(Layout L) { return L.dangerY-size(L)*.6f; }
    static float naturalHeight(Layout L) { return Math.min(contentHeight(L)+4f*size(L),L.h-L.topSafe-L.padB-3f*size(L)); }
    static float panelHeight(Layout L) { return Math.min(naturalHeight(L),panelLimit(L)-top(L)); }
    static float top(Layout L) { return L.topSafe+(L.h-L.topSafe-L.padB-naturalHeight(L))*.5f; }
    static float bottom(Layout L) { return top(L)+panelHeight(L); }
    static float listTop(Layout L) { return top(L)+3f*size(L); }
    static float listBottom(Layout L) { return bottom(L)-size(L); }
    static float groupY(Layout L,int release) {
        float y=listTop(L);
        for(int i=0;i<release;i++) y+=groupHeight(L,i);
        return y;
    }
    static float rowY(Layout L,int release) { return groupY(L,release)+3.6f*size(L); }
    static float itemY(Layout L,int release,int item) {
        return rowY(L,release)+(item/columns(L))*3.8f*size(L);
    }
    static float iconX(Layout L,int release,int item) {
        return L.w*.115f+size(L)*(1.4f+3.8f*(item%columns(L)));
    }
    static float maxScroll(Layout L) {
        float overflow=contentHeight(L)-(listBottom(L)-listTop(L));
        return overflow>size(L)*.01f ? overflow : 0f;
    }
    float homeTime() { return age+homeStep*ReleaseHomes.PERIOD; }
    int item() { return ReleaseChange.ITEMS[page][feature]; }
    int change() { return ReleaseContent.ICONS[item()]; }
    float windowHeight(Layout L) {
        // One card size throughout the version, including the neighboring pages.
        float units=0f;
        for(int id:ReleaseChange.ITEMS[page]) {
            float extra=(ReleaseContent.TEXT[id].length-1)*1.1f;
            for(int line=1;line<ReleaseContent.CONTEXT[id].length;line++)
                if(ReleaseContent.CONTEXT[id][line])extra+=.4f;
            units=Math.max(units,ReleaseChange.artUnits(ReleaseContent.ICONS[id])+8f+extra);
        }
        return units*size(L);
    }
    float windowTop(Layout L) { return L.topSafe+(L.h-L.topSafe-L.padB-windowHeight(L))*.5f; }
    float windowBottom(Layout L) { return windowTop(L)+windowHeight(L); }
    private boolean detailHit(Layout L,float x,float y) {
        return x>=L.w*.10f && x<=L.w*.90f && y>=windowTop(L) && y<=windowBottom(L);
    }
    float demoTop(Layout L) { return windowTop(L)+3.6f*size(L); }
    float demoBottom(Layout L) { return demoTop(L)+ReleaseChange.artUnits(change())*size(L); }
    float navigationY(Layout L) { return windowBottom(L)-size(L); }
    float edgeTop(Layout L) { return windowTop(L); }
    float edgeBottom(Layout L) { return windowBottom(L); }
    float edgeY(Layout L) { return (edgeTop(L)+edgeBottom(L))*.5f; }
    int edgeAt(Layout L,float x,float y) {
        if(y<edgeTop(L) || y>edgeBottom(L) || x<0f || x>L.w) return 0;
        if(x<L.w*.08f && canStep(-1)) return -1;
        if(x>L.w*.92f && canStep(1)) return 1;
        return 0;
    }
    boolean canStep(int direction) { return feature+direction>=0 && feature+direction<ReleaseChange.ITEMS[page].length; }
    private void step(int direction,Layout L) {
        if(listing || pageMoving() || !canStep(direction)) return;
        cancelTouch();feedback();restartIn=-1f;
        entryDirection=direction;pendingFeature=feature+direction;entrySlide=0f;far=neighbor(direction*2,L);
    }
    float entryOffset(Layout L) {
        return entrySlide>=1f?0f:-entryDirection*pageSpacing(L)*panelTravel(entrySlide);
    }
    static float pageSpacing(Layout L) { return L.w*.84f; }
    private ReleaseNotes neighbor(int direction,Layout L) {
        if(!canStep(direction))return null;
        ReleaseNotes card=new ReleaseNotes();card.page=page;card.feature=feature+direction;
        card.reset(L);return card;
    }
    private void prepareNeighbors(Layout L) {
        far=null;previous=neighbor(-1,L);next=neighbor(1,L);
    }
    float closeY(Layout L) { return (listing?top(L):windowTop(L))+1.25f*size(L); }
    private void geometry(Layout L) {
        mini.compute(L.w*.72f,14f*size(L),0,0,0,0);
        float artH=demoBottom(L)-demoTop(L);
        // Leave room for the pickup's expanding bloom, including its bob.
        mini.enemyR=change()==ReleaseChange.SHUFFLE ? Math.min(mini.enemyR,artH/8.5f)
                : Math.min(mini.enemyR*2f,artH*.30f);
        mini.keyR=Math.min(mini.keyR*1.5f,size(L)*2f);
    }
    void show(GameCore c,Layout L) {
        if(open || !available(c)) return;
        cancelTouch();entrySlide=1f;pendingFeature=-1;far=null;
        feedbackSound=c.sound;
        feedback();
        transition.begin(c.releaseMascot,L,c.clock);
        c.releaseMascot.read(c);
        open=true;listing=true;pageSlide=0f;pageReturning=false;page=feature=replay=0;listScroll=0f;demo=null;c.titleTouchDown=false;
    }
    private void feedback() {
        feedbackPending++;
        if(feedbackSound!=null) feedbackSound.uiBloop();
    }
    int takeFeedback() { int count=feedbackPending;feedbackPending=0;return count; }
    void close() {
        if(!open || transition.closing) return;
        feedback();transition.close();detailTracking=false;pendingFeature=-1;entrySlide=1f;far=null;
    }
    void cancelTouch() { gesture=false;listDragging=false;pressedRow=-1;detailTracking=detailOutside=demoGesture=false;detailEdge=0; }
    private int rowAt(Layout L,float x,float y) {
        if(y<listTop(L) || y>listBottom(L)) return -1;
        for(int r=0;r<VERSIONS.length;r++) for(int i=0;i<ReleaseChange.ITEMS[r].length;i++)
            if(Math.abs(x-iconX(L,r,i))<size(L)*1.5f
                    && Math.abs(y-(itemY(L,r,i)-listScroll))<size(L)*1.5f) return itemOffset(r)+i;
        return -1;
    }
    private static int itemOffset(int release) {
        int offset=0;
        for(int i=0;i<release;i++) offset+=ReleaseChange.ITEMS[i].length;
        return offset;
    }
    private void selectItem(int index,Layout L) {
        for(int release=0;release<VERSIONS.length;release++) {
            if(index<ReleaseChange.ITEMS[release].length) { select(release,index,L);return; }
            index-=ReleaseChange.ITEMS[release].length;
        }
    }
    void select(int release,Layout L) { select(release,0,L); }
    void select(int release,int item,Layout L) {
        if(release<0 || release>=VERSIONS.length || item<0 || item>=ReleaseChange.ITEMS[release].length) return;
        boolean tapped=open && listing && !transition.moving();
        if(tapped)feedback();
        cancelTouch();entrySlide=1f;pendingFeature=-1;far=null;
        page=release;feature=item;listing=false;pageSlide=0f;pageReturning=false;reset(L);prepareNeighbors(L);
        if(tapped && ReleaseMascots.active(change()))celebrateMascot();
    }
    boolean pageMoving() { return !listing && (pageReturning || pageSlide<1f || entrySlide<1f); }
    float pageTravel() { return panelTravel(pageSlide); }
    void back() {
        if(transition.moving()) { close();return; }
        cancelTouch();entrySlide=1f;pendingFeature=-1;far=null;
        if(listing) close();else pageReturning=true;
    }
    private void celebrateMascot() {
        celebration=0;
        if(feedbackSound!=null)feedbackSound.squish(change()==ReleaseChange.MISC?Kawaii.DUMPLING:Kawaii.BLOB,0);
    }
    private void activated() { restartIn=!ReleaseChange.homes(change()) && !ReleaseMascots.active(change()) && ReleaseContent.AUTO_RESET[item()] ? (change()==ReleaseChange.KEY_TAPS?ReleaseChange.KEY_TAP_END:0f)+RESTART_DELAY : -1f; }
    void reset(Layout L) {
        age=0f;restartIn=-1f;celebration=-1f;homes=null;homeStep=0;
        if(!ReleaseChange.playable(change())) { demo=null;return; }
        geometry(L);
        demo=new GameCore(null,7000L+page+37L*replay++);demo.collected=Collect.MASK;
        demo.landSeen=14;demo.landChoice=1;
        if(change()==ReleaseChange.TRAVEL) return;
        demo.state=GameCore.PLAY;
        if(change()==ReleaseChange.SHUFFLE) {
            Power w=new Power();w.mystery=true;w.teamAvailable=true;
            w.x=mini.w*.5f;w.y=(demoBottom(L)-demoTop(L))*.5f;demo.power=w;
        } else {
            demo.stage=16;LinkedPairs.beginStage(demo);LinkedPairs.spawn(demo,mini);
            for(GameCore.Enemy e:demo.enemies) { e.y=(demoBottom(L)-demoTop(L))*.48f;e.enterT=1f; }
        }
    }
    void update(float dt,Layout L) {
        if(!open) return;
        if(transition.update(dt)) { open=false;demo=null;homes=null;previous=next=far=null;return; }
        if(!listing && !transition.moving()) {
            pageSlide=Math.max(0f,Math.min(1f,pageSlide+(pageReturning?-dt:dt)/PAGE_TIME));
            if(pageReturning && pageSlide==0f) { listing=true;pageReturning=false;demo=null;homes=null;previous=next=far=null; }
        }
        if(entrySlide<1f && !transition.moving() && !pageReturning) {
            entrySlide=Math.min(1f,entrySlide+dt/PAGE_TIME);
            if(entrySlide>=1f && pendingFeature>=0) {
                ReleaseNotes incoming=entryDirection<0?previous:next;
                feature=pendingFeature;pendingFeature=-1;entryDirection=0;
                demo=incoming.demo;age=incoming.age;replay=incoming.replay;restartIn=incoming.restartIn;
                celebration=incoming.celebration;homes=incoming.homes;homeStep=incoming.homeStep;
                prepareNeighbors(L);
            }
        }
        if(restartIn>=0f && !listing && !transition.moving() && !pageMoving()) {
            restartIn-=dt;
            if(restartIn<=0f) { reset(L);return; }
        }
        listScroll=Math.max(0f,Math.min(maxScroll(L),listScroll));
        advanceContent(dt,L);
        if(previous!=null)previous.advanceContent(dt,L);
        if(next!=null)next.advanceContent(dt,L);
        if(far!=null)far.advanceContent(dt,L);
    }
    private void advanceContent(float dt,Layout L) {
        float beforeAge=age;age+=dt;
        if(change()==ReleaseChange.KEY_TAPS && beforeAge<ReleaseChange.KEY_TAP_END
                && age>=ReleaseChange.KEY_TAP_END && ReleaseContent.AUTO_RESET[item()])
            restartIn=RESTART_DELAY;
        if(celebration>=0f) {
            float before=celebration;celebration+=dt;
            if(change()==ReleaseChange.MISC && feedbackSound!=null)
                for(int beat=1;beat<=2;beat++)if(before<beat*.18f && celebration>=beat*.18f)
                    feedbackSound.squish(Kawaii.DUMPLING,beat);
            if(celebration>=2.8f)celebration=-1f;
        }
        if(demo==null) return;
        geometry(L);demo.clock+=dt;
        if(change()==ReleaseChange.TRAVEL) LandPicker.updateTravel(demo,dt);
        else if(change()==ReleaseChange.SHUFFLE) {
            demo.power.update(dt);
            if(demo.power.hit) demo.power.hitT=Math.min(demo.power.hitT,Power.SELECT_TIME+Power.REVEAL_TIME*.5f);
        } else {
            LinkedPairs.update(demo,dt);
            for(GameCore.Enemy e:demo.enemies) if(e.destroyed) e.destroyT+=dt;
        }
    }
    boolean handleTouch(GameCore c,Layout L,int action,float x,float y) {
        if(!open && !gesture && !(action==0 && entryHit(c,L,x,y))) return false;
        if(open && (transition.moving() || pageMoving())) {
            if(action==0 || action==5) gesture=true;
            if(action==1 || action==3) cancelTouch();
            return true;
        }
        if(open && listing && action==0 && x>=L.w*.04f && x<=L.w*.96f && y>=listTop(L) && y<=listBottom(L)) {
            listDragging=true;listMoved=false;gesture=true;listDownY=y;listStartScroll=listScroll;
            pressedRow=rowAt(L,x,y);return true;
        }
        if(open && listing && action==5) { listDragging=false;pressedRow=-1;return true; }
        if(listDragging) {
            if(action==2) {
                float dy=y-listDownY;
                if(Math.abs(dy)>size(L)*.35f) listMoved=true;
                if(listMoved) listScroll=Math.max(0f,Math.min(maxScroll(L),listStartScroll-dy));
            }
            if(action==1 || action==3) {
                int selected=pressedRow;
                boolean tapped=action==1 && !listMoved && selected>=0 && selected==rowAt(L,x,y);
                cancelTouch();
                if(tapped) selectItem(selected,L);
            }
            return true;
        }
        if(open && !listing) {
            // Defer demo taps until lift, so browsing never activates the outgoing demo.
            if(action==0) {
                detailTracking=true;detailEdge=edgeAt(L,x,y);detailOutside=detailEdge==0 && !detailHit(L,x,y);
                detailMoved=detailVertical=demoGesture=false;detailDownX=x;detailDownY=y;gesture=true;
                boolean header=Math.abs(y-closeY(L))<size(L)
                        && ((x>L.w*.10f && x<L.w*.26f) || (x>L.w*.74f && x<L.w*.90f));
                // The linked-pair demo owns its art region for simultaneous two-finger play.
                demoGesture=detailEdge==0 && demo!=null && change()==ReleaseChange.PAIR
                        && x>=L.w*.14f && x<=L.w*.86f && y>=demoTop(L) && y<=demoBottom(L);
                if(header || demoGesture) { detailTracking=false;touch(c,L,x,y); }
            } else if(action==5 && demoGesture) {
                touch(c,L,x,y);
            } else if(action==5 || action==3) {
                detailTracking=false;
                if(action==3) cancelTouch();
            } else if(detailTracking && (action==2 || action==1)) {
                float dx=x-detailDownX,dy=y-detailDownY;
                if(Math.max(Math.abs(dx),Math.abs(dy))>size(L)*.7f) detailMoved=true;
                if(Math.abs(dy)>size(L)*2f && Math.abs(dy)>Math.abs(dx)) detailVertical=true;
                if(action==1) {
                    boolean swipe=!detailVertical && Math.abs(dx)>=L.w*ModeSelector.SWIPE_DISTANCE
                            && Math.abs(dx)>Math.abs(dy)*1.25f;
                    boolean tap=!detailMoved,outside=detailOutside;int edge=detailEdge;
                    cancelTouch();
                    if(tap && edge!=0 && edge==edgeAt(L,x,y)) step(edge,L);
                    else if(outside) {
                        if(tap && !detailHit(L,x,y)) back();
                    } else if(swipe) step(dx<0?1:-1,L);
                    else if(tap && detailHit(L,x,y)) touch(c,L,x,y);
                }
            }
            if(action==1) cancelTouch();
            return true;
        }
        if(action==0 || action==5) {
            if(open || !gesture) touch(c,L,x,y);
            gesture=true;
        }
        if(action==1 || action==3) gesture=false;
        return true;
    }
    boolean touch(GameCore c,Layout L,float x,float y) {
        if(!open) {
            if(!entryHit(c,L,x,y)) return false;
            show(c,L);return true;
        }
        if(transition.moving() || pageMoving()) return true;
        float s=size(L);
        if(x>L.w*(listing?.82f:.74f) && x<L.w*(listing?.96f:.90f) && Math.abs(y-closeY(L))<s) { close();return true; }
        if(listing) {
            if(x<L.w*.04f || x>L.w*.96f || y<top(L) || y>bottom(L)) close();
            return true;
        }
        if(x<L.w*.26f && x>L.w*.10f && Math.abs(y-closeY(L))<s) { back();return true; }
        int edge=edgeAt(L,x,y);
        if(edge!=0) { step(edge,L);return true; }
        if(y<demoTop(L) || y>demoBottom(L) || x<L.w*.14f || x>L.w*.86f) return true;
        if(ReleaseChange.homes(change())) {
            homeStep=ReleaseHomes.stop(homeTime())+1;age=0f;activated();feedback();return true;
        }
        if(demo==null) {
            if(!ReleaseMascots.active(change()))age=0f;
            if(change()==ReleaseChange.ACHIEVEMENTS || change()==ReleaseChange.WARDROBE || change()==ReleaseChange.DIFFICULTY || ReleaseCelebrations.active(change()) || change()==ReleaseChange.STEAMER_FAN || change()==ReleaseChange.LAND_BONUS || change()==ReleaseChange.SWAMP_SCENERY) { celebration=0f;feedback(); }
            else if(ReleaseMascots.active(change())) { celebrateMascot();feedback(); }
            activated();return true;
        }
        float dx=x-L.w*.14f,dy=y-demoTop(L);
        if(change()==ReleaseChange.TRAVEL) {
            int before=demo.landChoice;
            LandPicker.step(demo,dx<mini.w*.5f ? -1 : 1);
            if(before!=demo.landChoice) {
                activated();
                if(c.sound!=null) c.sound.landShuffle();
            }
        } else if(change()==ReleaseChange.SHUFFLE) {
            Power w=demo.power;
            if(!w.hit) {
                w.hit=true;w.hitT=0f;activated();
                w.effect=Power.mysteryAt(true,demo.rnd.nextInt(Power.mysteryCount(true)));
                if(c.sound!=null) c.sound.shuffleBlip();
            }
        } else {
            for(GameCore.Enemy e:demo.enemies) {
                if(e.destroyed || Math.abs(dx-demo.enemyCentreX(e))>mini.enemyR*1.55f
                        || Math.abs(dy-e.y)>mini.enemyR*1.55f) continue;
                demo.target=e;demo.tapKey(e.word[0],mini);activated();
                if(c.sound!=null) {
                    if(e.destroyed) c.sound.clearWord();else c.sound.wrong();
                }
                break;
            }
        }
        return true;
    }
    static void entry(Painter p,GameCore c,Layout L) {
        if(available(c) && !c.releaseNotes.open) c.releaseMascot.draw(p,c,L);
    }
    void draw(Painter p,GameCore c,Layout L) {
        if(!open) return;
        p.save();p.clipRect(0,0,L.w,L.h);
        Painter glass=new OpacityPainter(p,PANEL_OPACITY);
        if(transition.progress<1f)
            ReleaseMascot.steamer(glass,transition.x(L),transition.y(L),transition.radius(L),c.clock,transition.lidLift());
        p.translate(transition.listX(L),0);
        if(listing) drawPanel(glass,c,L,true);
        else {
            float travel=pageTravel();
            if(travel<1f) {
                p.save();p.translate(-L.w*travel,0);drawPanel(glass,c,L,true);p.restore();
            }
            if(travel>0f) {
                p.save();p.translate(L.w*(1f-travel)+entryOffset(L),0);
                drawPanel(glass,c,L,false);
                if(previous!=null) {
                    p.save();p.translate(-pageSpacing(L),0);previous.drawPanel(glass,c,L,false);p.restore();
                }
                if(next!=null) {
                    p.save();p.translate(pageSpacing(L),0);next.drawPanel(glass,c,L,false);p.restore();
                }
                if(far!=null) {
                    p.save();p.translate(entryDirection*pageSpacing(L)*2f,0);far.drawPanel(glass,c,L,false);p.restore();
                }
                p.restore();
            }
        }
        p.restore();
    }
    private void drawPanel(Painter p,GameCore c,Layout L,boolean list) {
        float s=size(L),cx=L.w*.5f,t=list?top(L):windowTop(L),b=list?bottom(L):windowBottom(L);
        glassPanel(p,L.w*(list?.04f:.10f),t,L.w*(list?.96f:.90f),b,s);
        float closeX=L.w*(list?.89f:.82f),closeY=t+1.25f*s,r=s*.3f;
        p.line(closeX-r,closeY-r,closeX+r,closeY+r,INK,s*.12f);
        p.line(closeX-r,closeY+r,closeX+r,closeY-r,INK,s*.12f);
        if(list) { drawList(p,c,L);return; }
        arrow(p,L.w*.18f,closeY,-1,s);
        p.text(VERSIONS[page],cx,t+s*1.5f,type(s*.55f),INK_DIM,Painter.CENTER,false);
        p.text(ReleaseContent.TITLES[item()],cx,t+s*2.9f,type(s*.75f),GOLD,Painter.CENTER,true);
        p.save();p.clipRect(L.w*.14f,demoTop(L),L.w*.86f,demoBottom(L));
        p.translate(L.w*.14f,demoTop(L));
        float artH=demoBottom(L)-demoTop(L);
        if(ReleaseChange.homes(change())) {
            if(homes==null)homes=new ReleaseHomes(change()==ReleaseChange.ARENA_HOMES);
            homes.draw(p,0,0,L.w*.72f,artH,homeTime(),true);
        } else if(demo==null) {
            float bounce=(float)Math.sin(Math.min(1f,age/.5f)*Math.PI)*s*.35f;
            ReleaseChange.icon(p,change(),L.w*.36f,artH*.5f-bounce,s*(change()==ReleaseChange.WARDROBE?2.4f:1.7f),ReleaseCelebrations.active(change())?Math.min(age,3.4f):(change()==ReleaseChange.WARDROBE || change()==ReleaseChange.DIFFICULTY || change()==ReleaseChange.STEAMER_FAN || change()==ReleaseChange.KEY_TAPS || change()==ReleaseChange.DUEL)?age:c.clock+age,celebration);
        } else if(change()==ReleaseChange.TRAVEL) {
            p.translate(0,artH*.5f-LandPicker.cardY(mini));LandPicker.draw(p,demo,mini);
        } else if(change()==ReleaseChange.SHUFFLE) {
            Renderer.powerup(p,demo,mini,demo.power,1f);
            if(demo.power.hit && demo.power.hitT>=Power.SELECT_TIME)
                p.text(Power.NAMES[demo.power.effect],mini.w*.5f,artH-s*.4f,type(s*.5f),GOLD,Painter.CENTER,true);
        } else {
            LinkedPairArt.draw(p,demo,mini);
            for(GameCore.Enemy e:demo.enemies) Renderer.enemy(p,demo,mini,e);
        }
        p.restore();
        float textY=demoBottom(L)+s*1.25f;
        for(int line=0;line<ReleaseContent.TEXT[item()].length;line++) {
            boolean context=ReleaseContent.CONTEXT[item()][line];
            if(context && line>0) textY+=s*.4f;
            p.text(ReleaseContent.TEXT[item()][line],cx,textY,type(s*(context ? .48f : .55f)),
                    context ? 0xFFC9B5EE : INK,Painter.CENTER,false);
            textY+=s*1.1f;
        }

        if(ReleaseChange.ITEMS[page].length>1) {
            int count=ReleaseChange.ITEMS[page].length;
            float y=navigationY(L),gap=Math.min(s*.65f,L.w*.55f/count);
            for(int i=0;i<count;i++) {
                float x=cx+(i-(count-1)*.5f)*gap;
                p.fillCircle(x,y,Math.min(s*(i==feature?.16f:.11f),gap*.3f),i==feature?GOLD:INK_DIM);
            }
        }
    }
    private void drawList(Painter p,GameCore c,Layout L) {
        float s=size(L);
        p.text("WHAT'S COOKING?",L.w*.46f,top(L)+s*1.8f,type(s*.8f),GOLD,Painter.CENTER,true);
        p.save();p.clipRect(L.w*.09f,listTop(L),L.w*.91f,listBottom(L));
        for(int release=0;release<VERSIONS.length;release++) {
            float headerY=groupY(L,release)-listScroll+s*.75f;
            p.text(VERSIONS[release],L.w*.115f,headerY,type(s*.65f),GOLD,Painter.LEFT,true);
            p.line(L.w*.36f,headerY-s*.3f,L.w*.88f,headerY-s*.3f,0xFF514560,s*.045f);
            for(int i=0;i<ReleaseChange.ITEMS[release].length;i++) {
                int id=ReleaseChange.ITEMS[release][i];float y=itemY(L,release,i)-listScroll,x=iconX(L,release,i);
                int color=listDragging && !listMoved && pressedRow==itemOffset(release)+i ? 0xFF71618A : 0xFF463B5B;
                p.fillPoly(pageShape(x-s*1.4f,y-s*1.4f,x+s*1.4f,y+s*1.4f,s*.4f),color);
                ReleaseChange.listIcon(p,ReleaseContent.ICONS[id],x,y,s*1.05f,c.clock);
            }
        }
        p.restore();
        float height=listBottom(L)-listTop(L),max=maxScroll(L);
        if(max>0f) {
            float thumb=height*height/(height+max),y=listTop(L)+(height-thumb)*listScroll/max;
            p.line(L.w*.935f,listTop(L),L.w*.935f,listBottom(L),Glyph.withAlpha(GOLD,65),s*.12f);
            p.line(L.w*.935f,y,L.w*.935f,y+thumb,GOLD,s*.16f);
        }
    }
    private static void arrow(Painter p,float x,float y,int dir,float s) {
        p.line(x-dir*s*.3f,y-s*.4f,x+dir*s*.3f,y,INK,s*.14f);
        p.line(x+dir*s*.3f,y,x-dir*s*.3f,y+s*.4f,INK,s*.14f);
    }
}
