package com.dddumpling.game;

/** Local celebrations acknowledge milestones independently of platform reporting. */
final class AchievementRewards extends Draw {
    private static final String READY="achievement_celebrations_ready";
    static String seen(int achievement) {return "achievement_seen_"+Achievements.id(achievement);}
    static boolean earned(GameCore c,int achievement) {
        return Achievements.steps(c.progress,achievement)>=Achievements.target(achievement);
    }
    static void restore(GameCore c) {
        if(c.progress.maximum("accessory_notice_ready")==0 && c.progress.available()) {
            java.util.ArrayList<String> baseline=new java.util.ArrayList<>();baseline.add("accessory_notice_ready");
            for(int i=0;i<Accessories.COUNT;i++)if(c.wardrobe.owned[i])baseline.add(Accessories.key("seen",i));
            long[] values=new long[baseline.size()];java.util.Arrays.fill(values,1);
            c.progress.accessories(baseline.toArray(new String[0]),values,false);
        }
        if(c.progress.maximum(READY)>0 || !c.progress.available())return;
        java.util.ArrayList<String> keys=new java.util.ArrayList<>();keys.add(READY);
        for(int i=0;i<Achievements.size();i++)if(earned(c,i))keys.add(seen(i));
        long[] values=new long[keys.size()];java.util.Arrays.fill(values,1);
        c.progress.accessories(keys.toArray(new String[0]),values,false);
    }
    static int pending(GameCore c) {
        if(c.progress.maximum(READY)==0)return -1;
        for(int i=0;i<Achievements.size();i++)if(accessory(i)<0 && earned(c,i) && c.progress.maximum(seen(i))==0)return i;
        return -1;
    }
    static boolean acknowledge(GameCore c,int achievement) {
        return achievement<0 || c.progress.accessories(new String[]{seen(achievement)},new long[]{1},false);
    }
    static int accessory(int achievement) {
        for(int i=0;i<Accessories.COUNT;i++)if(Accessories.achievement(i)==achievement)return i;
        return -1;
    }
    static String goal(int achievement) {
        int item=accessory(achievement);
        if(item>=0)return Accessories.GOAL[item];
        int boss=achievement-Achievements.bossStart();
        if(boss>=0 && boss<Boss.COUNT)return "Beat "+WorldCatalog.BOSSES[boss].name;
        return "Achievement complete";
    }
    static void offer(GameCore c) {
        if(!ReleaseNotes.available(c) || c.wardrobe.screen.open || c.paused || c.townOpen || c.cloudUi.open
                || c.releaseNotes.open || c.updatePrompt.open || c.starter.open || Starter.hideCase(c)
                || c.onboarding.briefing || c.onboarding.practice!=null || c.onboarding.titleGuide
                || c.homeT>0 || c.time<Onboarding.SCENE_REVEAL || c.townReturnFade>0
                || c.titleTouchDown || c.modes.pointer>=0 || c.modes.transition<1 || c.modes.swipeOffset!=0)return;
        int next=pending(c);if(next<0)return;
        int target=Collect.has(c.collected,c.caseIndex)?c.caseIndex:-1;
        for(int i=0;target<0 && i<Collect.COUNT;i++)if(Collect.has(c.collected,i))target=i;
        if(target<0)return;
        Pause.release(c);c.wardrobe.screen.show(c,target);
        c.wardrobe.screen.reward=true;c.wardrobe.screen.rewardAchievement=next;
        if(c.sound!=null){c.sound.achievement();c.sound.explain(goal(next));}
    }
    static void draw(Painter p,GameCore c,Layout L,int achievement,float age) {
        float x=L.w*.5f,s=WardrobeScreen.unit(L);
        int item=accessory(achievement);
        float cy=WardrobeScreen.y(L,.36f),r=Math.min(L.w*.22f,WardrobeScreen.height(L)*.16f);
        p.fillCircle(x,cy,r*1.2f,0xFF393354);
        for(int i=0;i<8;i++) {
            float angle=i*(float)Math.PI/4+age*.35f;
            AccessoryArt.star(p,x+(float)Math.cos(angle)*r*1.38f,cy+(float)Math.sin(angle)*r*1.38f,
                    s*(.18f+.05f*(float)Math.sin(age*3+i)),0xFFFFDC93);
        }
        if(item>=0)AccessoryArt.item(p,item,x,cy,r*.85f,c.clock);
        else AccessoryArt.star(p,x,cy,r*.8f,0xFFFFDC93);
        label(p,goal(achievement),x,WardrobeScreen.y(L,.16f),s*.84f,L.w*.78f,INK);
        int count=0;for(int i=0;i<Accessories.COUNT;i++)if(Accessories.achievement(i)==achievement) {
            label(p,Accessories.NAME[i],x,WardrobeScreen.y(L,.59f+count*.065f),s*.88f,L.w*.78f,Accessories.COLOR[i]);count++;
        }
        if(count>0)label(p,count==1?"NEW ACCESSORY":"NEW ACCESSORIES",x,WardrobeScreen.y(L,.53f),s*.55f,L.w*.78f,INK_DIM);
        WardrobeScreen.button(p,L,.855f,item>=0?"TRY IT ON":"CONTINUE",0xFFFFDC93);
        p.text(item>=0?"LATER":"CLOSE",x,WardrobeScreen.y(L,.94f),type(s*.70f),INK_DIM,Painter.CENTER,true);
    }
    private static void label(Painter p,String text,float x,float y,float size,float width,int color) {
        p.text(text,x,y,Math.min(type(size),width/(text.length()*.8f)),color,Painter.CENTER,true);
    }
}
