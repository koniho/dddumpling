package com.dddumpling.game;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;

public class MainActivity extends Activity implements GameCore.Store {

    private static final String PREFS = "hexatype";
    private static final String KEY_BEST = "best";
    private static final String KEY_COLLECTED = "collected";
    private static final String KEY_COLLECT_TOTAL = "collectTotal";
    private static final String KEY_STEAMER_OPENS = "steamerOpens";
    private static final String KEY_STAR_WINS = "starWins";
    private static final String KEY_ROSTER = "roster";

    private SharedPreferences prefs;
    private Audio audio;
    private GameView game;
    private PlayBridge play;
    private LeaderboardNotifications leaderboardNotifications;
    private BackRegistration backRegistration;
    private boolean resumed;
    private boolean musicPaused;

    private interface BackRegistration { void enabled(boolean enabled); void close(); }
    private static final class Api33Back implements BackRegistration {
        private final android.window.OnBackInvokedDispatcher dispatcher;
        private final android.window.OnBackInvokedCallback callback;
        private boolean registered;
        Api33Back(Activity activity, Runnable action) {
            dispatcher = activity.getOnBackInvokedDispatcher();
            callback = action::run;
        }
        public void enabled(boolean enabled) {
            if (registered == enabled) return;
            if (enabled) dispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            else dispatcher.unregisterOnBackInvokedCallback(callback);
            registered = enabled;
        }
        public void close() { enabled(false); }
    }
    private void navigationChanged() {
        if (game == null) return;
        if (backRegistration != null) backRegistration.enabled(game.handlesBack());
        boolean pauseMusic = !resumed || game.paused();
        if (audio != null && pauseMusic != musicPaused) {
            musicPaused = pauseMusic;
            if (pauseMusic) audio.pauseMusic(); else audio.resumeMusic();
        }
    }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (game == null || !game.back()) super.onBackPressed();
    }


    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        RuntimeDiagnostics.open(this,state!=null);
        Crash.install(this);
        try {
            prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            audio = new Audio(this);
            // setContentView first: it installs the decor view, and
            // Window.getInsetsController() dereferences that decor view, so going
            // fullscreen any earlier throws inside the framework.
            game = new GameView(this, this, audio);
            if (Build.VERSION.SDK_INT >= 33) backRegistration = new Api33Back(this, () -> game.back());
            game.navigationChanged(this::navigationChanged);
            setContentView(game);
            play = new PlayBridge(this, game.core());
            leaderboardNotifications=new LeaderboardNotifications(this,game.core(),prefs);
            leaderboardNotifications.open(getIntent());
            navigationChanged();
            goFullscreen();
            if(BuildFlags.DEVELOPER && getIntent().getBooleanExtra("diagnostics",false))
                game.post(this::showDiagnostics);
            if(BuildFlags.DEVELOPER && getIntent().hasExtra("gator_profile"))
                game.post(() -> game.gatorProfile(getIntent().getStringExtra("gator_profile"),
                        getIntent().getStringExtra("gator_profile_token")));
        } catch (Throwable t) {
            Crash.show(this, t);
        }
    }

    private static final int PLAYTHROUGH_EXPORT=111;
    private String pendingPlaythroughExport;
    private static final java.util.concurrent.ExecutorService playthroughWriter=java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile boolean playthroughWriteFailed;
    private android.util.AtomicFile playthroughFile() {
        return new android.util.AtomicFile(new java.io.File(getFilesDir(),"difficulty-playthroughs.jsonl"));
    }
    @Override public String loadPlaythroughLog() {
        if(!BuildFlags.DEVELOPER)return null;
        try {return new String(playthroughFile().readFully(),java.nio.charset.StandardCharsets.UTF_8);}
        catch(java.io.IOException absent){return "";}
    }
    @Override public boolean savePlaythroughLog(String text) {
        if(!BuildFlags.DEVELOPER)return false;
        playthroughWriter.execute(() -> {
            android.util.AtomicFile file=playthroughFile();java.io.FileOutputStream out=null;
            try {out=file.startWrite();out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));file.finishWrite(out);playthroughWriteFailed=false;}
            catch(java.io.IOException failed){file.failWrite(out);playthroughWriteFailed=true;}
        });
        return !playthroughWriteFailed;
    }
    void exportPlaythroughs(String text) {
        if(!BuildFlags.DEVELOPER)return;
        pendingPlaythroughExport=text;
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("application/json")
                .putExtra(android.content.Intent.EXTRA_TITLE,"dddumpling-playthroughs.jsonl");
        try {startActivityForResult(intent,PLAYTHROUGH_EXPORT);}
        catch(android.content.ActivityNotFoundException unavailable) {
            pendingPlaythroughExport=null;
            new android.app.AlertDialog.Builder(this).setMessage(Localization.text("No file picker is available. The local run log is still saved.")).setPositiveButton(Localization.text("OK"),null).show();
        }
    }

    private static final int APP_ACTION_REQUEST=110;
    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        diagnostic("activity-new-intent");
        if(leaderboardNotifications!=null)leaderboardNotifications.open(intent);
        if(BuildFlags.DEVELOPER && intent.hasExtra("gator_profile"))
            game.gatorProfile(intent.getStringExtra("gator_profile"),intent.getStringExtra("gator_profile_token"));
        if(BuildFlags.DEVELOPER && intent.getBooleanExtra("diagnostics",false)) {
            diagnostic("diagnostics-open");
            showDiagnostics();
        }
    }
    private void showDiagnostics() {
        if(game!=null)Pause.open(game.core());
        RuntimeDiagnostics.show(this);
    }
    private void diagnostic(String event) {
        if(game!=null)game.core().diagnostic(event);
        else RuntimeDiagnostics.record(event+" no-game");
    }
    void requestReview(boolean preview) {
        if(preview && BuildFlags.DEVELOPER) {
            new android.app.AlertDialog.Builder(this).setTitle(Localization.text("Review prompt preview"))
                    .setMessage(Localization.text("The store review sheet would be requested here. This preview does not submit a rating or change the review cooldown. An unpublished Dev app may not show the real Play sheet."))
                    .setNegativeButton(Localization.text("Close"),null)
                    .setPositiveButton(Localization.text("Try store flow"),(dialog,which) -> game.postDelayed(() -> {
                        if(play!=null)play.requestReview();
                    },250)).show();
        } else if(play!=null)play.requestReview();
    }
    void updateLeaderboardNotifications() {if(leaderboardNotifications!=null)leaderboardNotifications.update();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if(leaderboardNotifications!=null)leaderboardNotifications.permissionResult(request);
    }
    void signInPlayGames() {if(play!=null)play.signIn();}
    void openAppAction(int action) {
        if(action==PlayerSettings.LEADERBOARD) {
            int board=game.core().leaderboardUi.take(game.core());
            if(board>=0 && play!=null)play.showLeaderboard(board);
            else game.core().preferences.externalFinished(game.core());
            return;
        }
        if (action == PlayerSettings.ACHIEVEMENTS) {
            if (play != null) play.showAchievements();
            else game.core().preferences.externalFinished(game.core());
            return;
        }
        String url=PlayerSettings.PUBLIC_ANDROID_URL;
        android.content.Intent intent;
        if(action==PlayerSettings.SHARE) {
            android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(android.content.Intent.EXTRA_TEXT,PlayerSettings.invitation(url));
            intent=android.content.Intent.createChooser(send,Localization.text("Share DDDUMPLING"));
        } else intent=new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url));
        try { startActivityForResult(intent,APP_ACTION_REQUEST); }
        catch(android.content.ActivityNotFoundException | SecurityException unavailable) {
            new android.app.AlertDialog.Builder(this).setTitle(action==PlayerSettings.SHARE?Localization.text("Share App"):Localization.text("Rate your app"))
                    .setMessage(action==PlayerSettings.SHARE?PlayerSettings.invitation(url):url)
                    .setPositiveButton(Localization.text("OK"),null)
                    .setOnDismissListener(dialog -> game.core().preferences.externalFinished(game.core())).show();
        }
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if(request==PLAYTHROUGH_EXPORT) {
            String text=pendingPlaythroughExport;pendingPlaythroughExport=null;
            if(result==RESULT_OK && data!=null && data.getData()!=null && text!=null) {
                android.net.Uri uri=data.getData();
                playthroughWriter.execute(() -> {
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                        if(out==null)throw new java.io.IOException("No output stream");
                        out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        runOnUiThread(() -> android.widget.Toast.makeText(this,Localization.text("Playthrough log saved"),android.widget.Toast.LENGTH_SHORT).show());
                    } catch(java.io.IOException | SecurityException failed) {
                        runOnUiThread(() -> new android.app.AlertDialog.Builder(this).setMessage(Localization.text("Could not export the log. The local copy is still available.")).setPositiveButton(Localization.text("OK"),null).show());
                    }
                });
            }
        }
        if(request==APP_ACTION_REQUEST && game!=null) game.core().preferences.externalFinished(game.core());
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        return game != null && game.keyboardEvent(event) || super.dispatchKeyEvent(event);
    }

    @Override protected void onResume() {
        super.onResume();
        diagnostic("activity-resume");
        resumed = true;
        if (play != null) play.resume();
        if (game != null) game.background(false);
        if (audio != null) {
            audio.startMusic();
            if (game == null || !game.paused()) audio.resumeMusic();
        }
    }

    @Override protected void onPause() {
        diagnostic("activity-pause");
        resumed = false;
        if (game != null) game.core().progress.checkpoint(game.core().score);
        if (play != null) play.pause();
        if (game != null) game.background(true);
        super.onPause();
        if (audio != null) {
            audio.pauseMusic();
            // A story left open stays open, but it stops being read to an empty room. It does
            // not pick up again on resume: half a sentence from nowhere is worse than silence.
            audio.hush();
        }
    }

    @Override protected void onDestroy() {
        diagnostic("activity-destroy changing-config="+isChangingConfigurations()+" finishing="+isFinishing());
        if (play != null) play.close();
        if (backRegistration != null) backRegistration.close();
        super.onDestroy();
        if (audio != null) audio.release();
    }

    @Override public String loadTown() { return prefs.getString("town_v1", ""); }
    @Override public boolean saveTown(String value) {
        return prefs.edit().putString("town_v1", value).commit();
    }

    @Override public byte[] loadProgress() {
        String saved = prefs.getString("progress_v1", "");
        return android.util.Base64.decode(saved, android.util.Base64.NO_WRAP);
    }

    @Override public void saveProgress(byte[] data) {
        prefs.edit().putString("progress_v1", android.util.Base64.encodeToString(data,
                android.util.Base64.NO_WRAP)).apply();
    }

    @Override public String progressReplica() {
        // Backup restores must receive a new writer ID, otherwise offline increments collide.
        android.util.AtomicFile file = new android.util.AtomicFile(
                new java.io.File(getNoBackupFilesDir(), "progress-writer"));
        try (java.io.DataInputStream in = new java.io.DataInputStream(file.openRead())) {
            String id = in.readUTF();
            if (!id.matches("[a-zA-Z0-9_-]{1,64}")) throw new java.io.IOException("Invalid writer ID");
            return id;
        } catch (java.io.FileNotFoundException missing) {
            String id = java.util.UUID.randomUUID().toString();
            java.io.FileOutputStream out = null;
            try {
                out = file.startWrite();
                java.io.DataOutputStream data = new java.io.DataOutputStream(out);
                data.writeUTF(id); data.flush(); file.finishWrite(out);
                return id;
            } catch (java.io.IOException e) {
                if (out != null) file.failWrite(out);
                throw new IllegalStateException("Cannot save progress writer", e);
            }
        } catch (java.io.IOException e) { throw new IllegalStateException("Cannot read progress writer", e); }
    }

    String progressOwner() { return prefs.getString("progress_owner", ""); }
    boolean bindProgressOwner(String player) {
        String owner = progressOwner();
        if (!owner.isEmpty()) return owner.equals(player);
        return prefs.edit().putString("progress_owner", player).commit();
    }

    @Override public int loadBest() {
        return prefs.getInt(KEY_BEST, 0);
    }

    @Override public void saveBest(int best) {
        prefs.edit().putInt(KEY_BEST, best).apply();
    }

    @Override public int loadCaseIndex() { return prefs.getInt("case_index", 0); }
    @Override public void saveCaseIndex(int value) { prefs.edit().putInt("case_index", value).apply(); }
    @Override public boolean resetHighScores(byte[] progress) {
        // A fresh save's deck choice is inferred from the absence of score keys.
        android.content.SharedPreferences.Editor edit=prefs.edit().putInt(KEY_ROSTER,loadRosterState())
                .putString("high_scores", "").putString("survival_records", "").putString("time_attack_records", "").remove("survival_award").putInt(KEY_BEST,0);
        for(int land=1;land<Lands.COUNT;land++) edit.putInt("best_land_"+land,0);
        if(progress!=null) edit.putString("progress_v1",android.util.Base64.encodeToString(progress,android.util.Base64.NO_WRAP));
        return edit.commit();
    }
    @Override public String loadSurvivalAward() { return prefs.getString("survival_award", ""); }
    @Override public void saveSurvivalAward(String value) { prefs.edit().putString("survival_award", value).commit(); }
    @Override public String loadTimeAttack() { return prefs.getString("time_attack_records", ""); }
    @Override public void saveTimeAttack(String value) { prefs.edit().putString("time_attack_records", value).apply(); }
    @Override public String loadSurvival() { return prefs.getString("survival_records", ""); }
    @Override public void saveSurvival(String value) { prefs.edit().putString("survival_records", value).apply(); }
    @Override public String loadLeaderboards() { return prefs.getString("leaderboard_submissions", ""); }
    @Override public boolean saveLeaderboards(String value) {
        return prefs.edit().putString("leaderboard_submissions", value).commit();
    }
    @Override public String loadHighScores() { return prefs.getString("high_scores", ""); }
    @Override public void saveHighScores(String value) { prefs.edit().putString("high_scores", value).apply(); }

    @Override public String appVersion() {
        try {
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            long build=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
            return "android:"+info.versionName+":"+build;
        } catch(android.content.pm.PackageManager.NameNotFoundException unavailable) { return "android:unknown"; }
    }
    @Override public String loadReviewPrompt() { return prefs.getString("review_prompt", ""); }
    @Override public void saveReviewPrompt(String value) { prefs.edit().putString("review_prompt",value).apply(); }
    @Override public String loadStoreUpdate() { return prefs.getString("store_update", ""); }
    public void saveStoreUpdate(String value) { prefs.edit().putString("store_update",value).apply(); }
    void openUpdateListing() {
        try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(PlayerSettings.PUBLIC_ANDROID_URL))); }
        catch(android.content.ActivityNotFoundException | SecurityException e) {
            android.widget.Toast.makeText(this,Localization.text("The store could not be opened. Please try again later."),android.widget.Toast.LENGTH_LONG).show();
        }
    }
    public String loadUpdateState() { return prefs.getString("update_prompt", ""); }
    @Override public void saveUpdateState(String value) { prefs.edit().putString("update_prompt", value).apply(); }
    @Override public String loadReleaseSeen() { return prefs.getString("release_seen", ""); }
    @Override public void saveReleaseSeen(String value) { prefs.edit().putString("release_seen", value).apply(); }
    @Override public int loadCaveChoice() { return prefs.getInt("cave_dumpling", -1); }
    @Override public void saveCaveChoice(int value) { prefs.edit().putInt("cave_dumpling", value).apply(); }
    @Override public int loadLandState() { return prefs.getInt("land_state", 0); }
    @Override public void saveLandState(int value) { prefs.edit().putInt("land_state", value).apply(); }

    @Override public int loadLandBest(int land) {
        return land == 0 ? loadBest() : prefs.getInt("best_land_" + land, 0);
    }
    @Override public void saveLandBest(int land, int value) {
        if (land == 0) saveBest(value);
        else prefs.edit().putInt("best_land_" + land, value).apply();
    }

    @Override public int loadLanguage() { return prefs.getInt("language",Localization.SYSTEM); }
    @Override public void saveLanguage(int value) { prefs.edit().putInt("language",value).apply(); }
    @Override public int loadPlayerSettings() { return prefs.getInt("playerSettings", PlayerSettings.DEFAULT); }
    @Override public int loadTutorials() {
        int saved=prefs.getInt("tutorials",0);
        // Import the retired standalone lesson once; Reset Tutorials must stay authoritative.
        if(prefs.contains("push_lesson_seen")) {
            if(prefs.getBoolean("push_lesson_seen",false))saved|=1<<(TutorialSpeech.RESCUE+9);
            prefs.edit().putInt("tutorials",saved).remove("push_lesson_seen").apply();
        }
        return saved;
    }
    @Override public void saveTutorials(int value) { prefs.edit().putInt("tutorials", value).apply(); }
    @Override public int loadPowerTutorials() { return prefs.getInt("powerTutorials", 0); }
    @Override public void savePowerTutorials(int value) { prefs.edit().putInt("powerTutorials", value).apply(); }
    @Override public void savePlayerSettings(int value) { prefs.edit().putInt("playerSettings", value).apply(); }

    @Override public long loadCollected() {
        return prefs.getLong(KEY_COLLECTED, 0L);
    }

    @Override public void saveCollected(long owned) {
        prefs.edit().putLong(KEY_COLLECTED, owned).apply();
    }

    @Override public int loadCollectTotal() {
        return prefs.getInt(KEY_COLLECT_TOTAL, 0);
    }

    @Override public int[] loadCollectionCounts() {
        int[] counts = new int[Collect.COUNT];
        for (int i = 0; i < counts.length; i++) counts[i] = prefs.getInt("collectedCount_" + i, 0);
        return counts;
    }

    @Override public void saveCollectionCounts(int[] counts) {
        SharedPreferences.Editor edit = prefs.edit();
        for (int i = 0; i < counts.length; i++) edit.putInt("collectedCount_" + i, counts[i]);
        edit.apply();
    }

    @Override public void saveCollectTotal(int total) {
        prefs.edit().putInt(KEY_COLLECT_TOTAL, total).apply();
    }

    @Override public boolean loadCaveMiningNext() { return prefs.getBoolean("caveMiningNext",false); }
    @Override public void saveCaveMiningNext(boolean mining) { prefs.edit().putBoolean("caveMiningNext",mining).apply(); }
    @Override public int loadCartTrack() { return prefs.getInt("mineTrack", 0); }
    @Override public void saveCartTrack(int progress) { prefs.edit().putInt("mineTrack", progress).apply(); }
    @Override public int loadMineCarts() { return prefs.getInt("mineCarts", 0); }
    @Override public void saveMineCarts(int carts) { prefs.edit().putInt("mineCarts", carts).apply(); }

    @Override public int loadStarWins() {
        return prefs.getInt(KEY_STAR_WINS, 0);
    }

    @Override public void saveStarWins(int wins) {
        prefs.edit().putInt(KEY_STAR_WINS, wins).apply();
    }

    @Override public int loadSteamerOpens() {
        return prefs.getInt(KEY_STEAMER_OPENS, 0);
    }

    @Override public void saveSteamerOpens(int opens) {
        prefs.edit().putInt(KEY_STEAMER_OPENS, opens).apply();
    }

     public int loadRosterState() {
        if (prefs.contains(KEY_ROSTER)) return prefs.getInt(KEY_ROSTER, 0);
        // Existing players keep the deck they already learned; only a genuinely fresh save
        // begins with the four-key teaching roster.
        return prefs.contains(KEY_BEST) || prefs.contains(KEY_COLLECTED)
                || prefs.contains(KEY_COLLECT_TOTAL) ? 1 : 0;
    }

     public void saveRosterState(int state) {
        prefs.edit().putInt(KEY_ROSTER, state).apply();
    }

    private void goFullscreen() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 30) hideBars30(w);
        else hideBarsLegacy(w);
    }

    private static void hideBars30(Window w) {
        w.setDecorFitsSystemWindows(false);
        WindowInsetsController ic = w.getInsetsController();
        if (ic != null) {
            ic.hide(android.view.WindowInsets.Type.systemBars());
            ic.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @SuppressWarnings("deprecation")
    private static void hideBarsLegacy(Window w) {
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        // Immersive mode is dropped whenever the bars are swiped in; re-assert it.
        if (has) {
            try {
                goFullscreen();
            } catch (Throwable t) {
                Crash.show(this, t);
            }
        }
    }
}
