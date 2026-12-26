# Game localization

The game supports English, Simplified Chinese (`zh-Hans`), Japanese (`ja`),
Indonesian (`id`), and Traditional Chinese for Taiwan (`zh-Hant`). In Settings, tap the language label in the header to cycle through
**System language**, **English**, **简体中文**, **日本語**, **Bahasa Indonesia**, and **繁體中文**. The choice is saved locally, separately from gameplay and cloud progress.
System mode chooses the first supported device/browser language. Chinese (`zh`,
`zh-CN`, `zh-SG`, or explicit `Hans`), Japanese (`ja`), and Indonesian (`id`, including
legacy `in` tags) are recognized. Every other Chinese tag (`zh-TW`, `zh-HK`, `zh-MO`,
or explicit `Hant`) selects Traditional Chinese. Unsupported preferences fall back to
English. Saved IDs 0–2 retain their meaning; Japanese, Indonesian and Traditional
Chinese append IDs 3, 4 and 5.

`zh-Hans.json`, `ja.json`, `id.json`, and `zh-Hant.json` contain the same English source keys for game
copy and narration, including
collectibles, stories, tutorials, accessories, release history, and native dialogs.
Use the terminology guides for [Chinese](TERMINOLOGY.md), [Japanese](TERMINOLOGY-ja.md),
[Indonesian](TERMINOLOGY-id.md), and [Traditional Chinese](TERMINOLOGY-zh-Hant.md) for canonical terms and context-specific meanings. English source text is the lookup key. Keep meaningful leading/trailing spaces in
fragment keys. The shared `Localization` class translates at presentation boundaries;
never translate persisted IDs, achievement IDs, keyboard symbols, or game state.
The brand name and platform service names retain their names. Squishy names remain
in English with a smaller translated subtitle when a translated language is selected. English mode
shows one name without a duplicate subtitle. Narration remains in the selected language.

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

The generator produces one Java catalogue per locale for all game hosts and `localized-copy.js`
for browser-shell strings listed in `web-strings.json`. Commit generated files with
the source catalogue. `check.sh` checks key and placeholder parity, case-fold conflicts, freshness, and direct
rendered-copy coverage.
`TestLocalization` checks the content catalogues, tutorial pages, settings persistence,
localized speech text, and unchanged gameplay randomness. Review new wording in context;
automated coverage does not establish translation quality.

Android, iOS, and web use system Chinese font fallback. The headless renderer requires
an installed CJK font and fails clearly if none is available. Preview in portrait:

```sh
GAME_LANGUAGE=zh-CN ./check.sh -q -f 114-story-open,120-settings-audio-0
```

Narration uses the same translated copy and selects `zh-CN`, `ja-JP`, `id-ID`, or `zh-TW` speech.
Android accepts only a Chinese voice whose region matches, so Traditional Chinese uses
Taiwan Mandarin rather than a Cantonese `zh-HK` voice.
Translated voices use natural pitch instead of the English chipmunk pitch. Android
and web require an installed local voice in the selected language; iOS uses an
available system voice. If the voice is unavailable, narration stays silent while
text and play remain usable. Changing language stops pending narration. No speech
service, download, or network translation is required. Recorded nonverbal character
sounds remain unchanged.

Japanese kana and kanji use CJK font fallback and punctuation-aware wrapping.
Indonesian wraps at word boundaries. Tutorial caches track the active locale.
Already-translated wrapped lines and squishy subtitles use the literal-text painter
path so Latin translations are not translated twice.

This implements in-game language support. It does not change store listings, publish
an app, or replace platform cloud/game services.

For new or edited release notes, follow the [release-note localization checklist](../docs/release-notes.md#localize-release-note-copy). Review every title and body line for coverage, the game's tone, and canonical terminology in each supported language.
