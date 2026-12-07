# Store review prompts

`ReviewPrompt` owns local eligibility and attempt history for both platforms. Earning
the Slime boss collectible or winning any boss encounter arms a request, including
repeat wins and Boss Time Attack. No session-count, day-count or Slime-ownership
prerequisite applies. Ordinary collectibles and Survival rewards do not arm requests.
Returning to a clear title screen consumes the pending request. Tutorials, summaries,
settings, cloud UI and update notices take priority. Pending milestones survive defeat,
new runs and app restarts; multiple milestones coalesce into one request.

Automatic requests are at least five days apart and limited to one per play session.
A gap of at least 30 minutes without foreground review polling or run/boss activity
starts another session. A later eligible boss milestone is required for a retry;
launching the app or reaching the cooldown deadline alone does not arm one. There is
no per-version restriction. Existing attempt timestamps migrate to the five-day policy.

The host asks the native store; the store decides whether to display its sheet.
Persisted history records an attempt, never a submitted rating, even when the sheet
is suppressed. The history is device-local and excluded from cloud saves. Existing
Settings review links still open the store listing.

Google Play builds use Play In-App Review. App Store builds use StoreKit. Automatic
requests are disabled for developer builds, offline Android builds and iOS sandbox
receipts. Failures or store suppression do not interrupt play or open a fallback popup.

## Developer checks

On **Settings → Developer → Progress**, tap **TEST REVIEW**, close Settings, and return
to the title screen. Once tutorials or other active notices finish, a clearly labeled
native preview appears. It bypasses eligibility without changing real attempt history.
**Try store flow** requests the real native sheet, which may still be suppressed:
Google Play generally requires a recognized store install/account, while TestFlight
suppresses review sheets. The preview is not a simulated rating submission.

**RESET REVIEW** clears pending requests, session state and review cooldown only. **CLEAR ALL
PROGRESS** also resets review history. Neither changes an actual store rating.

`TestReviewPrompt` covers eligibility, persistence, timing, cooldown and developer guards.
The iOS input tests cover the bridge and chip interaction. Settings preview frames 121
and 122 cover the developer Progress layout. Native iOS compilation requires the Mac CI.
