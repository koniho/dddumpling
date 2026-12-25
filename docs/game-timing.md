# Game timing

Kids Mode snapshots the preference at the start of a run. `GameCore.traversalRate()`
is the single source of its movement multiplier: **0.45 in Kids Mode, 1 otherwise**.
Never multiply the shared update clock by this value. The developer speed slider,
runtime setting, and persistence hooks have been removed; old saved speed values are ignored.

| Area | Apply Kids traversal multiplier? | Boundary in code |
| --- | --- | --- |
| Falling words, including frenzy words and side entrances | Yes | `GameCore.update`: downward movement |
| Word's final lunge and its arrival at the player | Yes | `GameCore.update`: `attackT` and lunge displacement stay together |
| Boss letter bolts, including spores and Divide volleys | No, own rate | `Boss.ageBolts`: Kids flight takes `KidsBoss.flight` times longer; queued launches keep their schedule |
| Player shots toward words or bosses | No | `Fx.updateShots`: normal `dt` for flight progress |
| Cave enemy approaching the player | Yes | `Cave.update`: approach after the reveal; contact deadline follows position |
| Cave player bolts | No | `CaveEnemy.update`: normal flight and impact timing |
| Boss introduction, prompts, charge, attacks, arm sequences, recovery, defeat | No | `Boss.update`: ordinary `dt`; Kids windows and gaps are separate durations in `KidsBoss` |
| Stage gaps, spawn countdowns, frenzy duration | No | `GameCore.update`: ordinary `dt` |
| Steamer, Star Path, Cart Rush, Dumpling Mine | No | Normal animation timing; Kids Steamer holds its play phase until completion; the Kids Star Path flight has its own pace |
| Cave travel, route choice, reveal, hazards, retreat, camera | No | Normal sequence and animation timing |
| Key feedback, particles, soft bodies, UI, music, celebrations, collection parade | No | Normal animation/audio clocks |
| Panic-swipe push-back playback | No | `slideT` resolves the player's action at normal speed |

Normal boss encounters are unaffected by Kids Mode tuning. Movement-linked
cues (word entrance/warning and cave approach stomps) follow the slowed position.

Kids Mode's other assistance remains separate: four keys and early-stage movement/spawn pacing. Word length
and stack odds follow the actual stage, with a six-press total cap including multipress
keys. Linked pairs use the same 200 ms window as normal mode. These are rule choices,
not a shared time multiplier. Lives and game over remain enabled.

### Kids Mode bosses

All values live in `KidsBoss`; Adventure, retries and Boss Time Attack use the run's setting.
Bosses have less health and never enrage. Projectiles come one at a time, except Rainbow Cat's
two spaced stars on escape.

- **Slime:** fixed key, no covered phase, three taps per glob. The key prompt pauses while a glob
  is out, and any clear tug counts, not only one that reaches a wall.
- **Dark Divide:** fixed keys, two generations of pieces instead of three, shorter stretches.
- **Octopulse:** four arms to tear, a tripled strike window and a doubled grab window. Wrong keys
  are harmless and at most one key can be stolen.
- **Fly Agaric:** any side-to-side passes count, at any rhythm, and survive a lifted finger.
- **Gummy Gator:** slow single strikes, long openings, no combos and no counter-shot for early taps.
- **Rainbow Cat:** circle, heart and diamond only. Lifts and slips keep the traced part.

Each lost Adventure attempt at the same boss adds help, up to twice, until the run ends.
`TestKids` plays every boss with one action every 0.9 seconds and a 25% error rate.

Kids Mode gives the Steamer unlimited play time and a fixed ten-pip target, independent of
lifetime wins. Its spinner, lid escape and parade still finish normally. Star Path
flies a separate ten-star course with one gentle bend, a wider catch and a slower scroll.
The scroll waits at each star, so there is no deadline or restart; after three idle seconds the
flyer drifts over. A touch anywhere steers. The saved normal difficulty ladder is ignored while
flying, though wins still advance it.

Existing gameplay effects are separate too: frenzy fall-rate boosts, panic-swipe
recovery, and brief earned slow-motion beats retain their own rules. Pause still freezes
play. Real-time input windows use `elapsed`, independently of simulation slow motion.

When adding movement, decide explicitly whether it belongs in this table. Pass scaled
time only to flight/movement, never to a whole boss, minigame, or animation system.
Regression coverage lives in `TestKids`, `TestSettings`, `TestWords`,
`TestLinkedPairs`, `TestCave`, and `TestCaveMining`.
