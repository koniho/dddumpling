package com.dddumpling.game;

/** Local review attempts, never an assumption that a player submitted a rating. */
final class ReviewPrompt {
    static final long DAY=86400000L, SESSION_GAP=30L*60*1000, COOLDOWN=5L*DAY;
    long lastSession, lastAttempt;
    boolean available, pending, preview, attempted;

    void load(GameCore.Store store) {
        if(store==null)return;
        String[] f=store.loadReviewPrompt().split("\n",-1);
        try {
            long session,attempt;
            boolean used=false,queued=false;
            if(f.length==8 && f[0].equals("1") && f[7].equals("end")) {
                int sessions=Integer.parseInt(f[1]),days=Integer.parseInt(f[2]);
                long day=Long.parseLong(f[3]);
                if(sessions<0 || sessions>3 || days<0 || days>2 || day< -1)return;
                session=Long.parseLong(f[4]);attempt=Long.parseLong(f[5]);
                used=attempt>0;
            } else if(f.length==6 && f[0].equals("2") && f[5].equals("end")) {
                session=Long.parseLong(f[1]);attempt=Long.parseLong(f[2]);
                if(!flag(f[3]) || !flag(f[4]))return;
                used=f[3].equals("1");queued=f[4].equals("1");
            } else return;
            if(session<0 || attempt<0)return;
            lastSession=Math.max(session,attempt);lastAttempt=attempt;attempted=used;pending=queued;
        } catch(NumberFormatException ignored) {}
    }
    private static boolean flag(String value) { return value.equals("0") || value.equals("1"); }
    private void save(GameCore c) {
        if(c.store!=null)c.store.saveReviewPrompt("2\n"+lastSession+"\n"+lastAttempt+"\n"
                +(attempted?1:0)+"\n"+(pending?1:0)+"\nend");
    }
    private void activity(GameCore c) {
        long now=StoreUpdate.now(c);
        if(now<=0)return;
        // Foreground polling keeps a long play session from becoming a new session mid-run.
        if(lastSession>0 && now-lastSession>=SESSION_GAP) {
            attempted=false;
            if(!c.updatePrompt.open)c.storeUpdate.shown=false;
        }
        lastSession=Math.max(lastSession,now);
    }
    void play(GameCore c) { activity(c);save(c); }
    boolean eligible(GameCore c) {
        long now=StoreUpdate.now(c);
        return c.store!=null && now>0 && !attempted
                && (lastAttempt==0 || now>=lastAttempt && now-lastAttempt>=COOLDOWN);
    }
    void milestone(GameCore c) {
        activity(c);
        if(eligible(c))pending=true;
        save(c);
    }
    static boolean safe(GameCore c) {
        return UpdatePrompt.suitable(c) && !c.updatePrompt.open && !c.updatePrompt.pending && !c.cloudUi.open
                && !c.preferences.externalBusy && !c.bossRetry.pending
                && c.leaderboardNotice.board<0 && c.leaderboards.nextNotice()<0;
    }
    int takeRequest(GameCore c) {
        if(!c.externalServices)return 0;
        if(available)activity(c);
        if(!safe(c))return 0;
        if(preview && BuildFlags.DEVELOPER) {preview=false;return 2;}
        if(!available || !pending || attempted || c.storeUpdate.shown || !eligible(c))return 0;
        pending=false;attempted=true;c.storeUpdate.shown=true;
        lastAttempt=StoreUpdate.now(c);save(c);
        return 1;
    }
    void test() { if(BuildFlags.DEVELOPER)preview=true; }
    void reset(GameCore c) {
        if(!BuildFlags.DEVELOPER)return;
        lastSession=lastAttempt=0;
        pending=preview=attempted=false;save(c);
    }
}
