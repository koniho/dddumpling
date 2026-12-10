# Game localization

The game supports English and Simplified Chinese (`zh-Hans`). In Settings, tap the
language label in the header to cycle through **System language**, **English**, and
**简体中文**. The choice is saved locally, separately from gameplay and cloud progress.
System mode selects Chinese for `zh`, mainland China, Singapore, or explicit `Hans`
locales. Traditional Chinese locales retain English unless the player chooses Chinese.

`zh-Hans.json` is the translation source for game copy and narration, including
collectibles, stories, tutorials, accessories, release history, and native dialogs.
Use [the terminology guide](TERMINOLOGY.md) for canonical terms and context-specific
meanings. English source text is the lookup key. Keep meaningful leading/trailing spaces in
fragment keys. The shared `Localization` class translates at presentation boundaries;
never translate persisted IDs, achievement IDs, keyboard symbols, or game state.
The brand name and platform service names retain their names.

For new dynamic copy, use a complete message with numbered placeholders:

```java
Localization.format("{0} OF {1} COLLECTED", owned, total)
```

Translate the complete template so Chinese can reorder its values. The phrase matcher
also supports the existing concatenated labels and pre-broken story/release lines,
choosing the longest matching phrase at word boundaries. Unknown phrases retain their
English text. Avoid splitting English before translation: tutorials, matchup names,
accessory names, and high-score blurbs translate before their layout work.

After editing the catalogue:

```sh
python3 tools/localization.py
python3 tools/localization.py --check
```

The generator produces `ChineseCatalog.java` for all game hosts and `chinese-copy.js`
for browser-shell strings listed in `web-strings.json`. Commit generated files with
the source catalogue. `check.sh` checks freshness and direct rendered-copy coverage.
`TestLocalization` checks the content catalogues, tutorial pages, settings persistence,
Mandarin speech text, and unchanged gameplay randomness. Review new wording in context;
automated coverage does not establish translation quality.

Android, iOS, and web use system Chinese font fallback. The headless renderer requires
an installed CJK font and fails clearly if none is available. Preview in portrait:

```sh
GAME_LANGUAGE=zh-CN ./check.sh -q -f 114-story-open,120-settings-audio-0
```

Narration uses the same translated copy and selects `zh-CN` speech. Chinese uses a
natural voice pitch instead of the English chipmunk pitch. Android and web require
an installed local Mandarin voice; iOS uses an available system Mandarin voice.
If the voice is unavailable, narration stays silent while text and play remain usable.
Changing language stops pending narration. No speech service, download, or network
translation is required. Recorded nonverbal character sounds remain unchanged.

This implements in-game language support. It does not change store listings, publish
an app, or replace platform cloud/game services.
