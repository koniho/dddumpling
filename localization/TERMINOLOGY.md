# Simplified Chinese terminology

Use the English gameplay meaning in [GLOSSARY.md](../GLOSSARY.md), the owning
mechanic, and the displayed context to choose a translation. The same English word
can have different meanings; translate those meanings consistently rather than
forcing one Chinese word into every context. These choices apply to both visible
copy and spoken narration in `zh-Hans.json`.

## Gameplay and controls

| English | Chinese | Meaning and distinction |
| --- | --- | --- |
| word | 图案序列 | One falling sequence of picture symbols, normally matched from left to right. Use 序列 rather than 组合 because order matters; powers can bypass that order. |
| letter / character | 图案 | One symbol in that sequence or on a matching button. Character in a story can instead mean a person or companion. |
| key | 按键 | The input button; four or six are available. Match a falling 图案 to its 按键. |
| pips | 小点 | The marks indicating how many presses remain on a stacked symbol. |
| squish / pop / clear (gameplay) | 捏爆 | Clearing falling symbols or a sequence; the score statistic is 捏爆数. LET'S SQUISH is 一起捏爆！ Do not apply this to clearing saved data or popping open a lid. |
| tap | 点击 | A single tap on a control; retain 点击 in prompts and narration. |
| swipe | 滑动 | A swipe gesture; add direction where needed (向上滑动). Named Rescue Swipe remains 救援上滑. |
| squishy | 软萌伙伴 | A collectible squeezable character, including fruit, animals, and slime as well as dumplings. In instructions about clearing falling symbols, use 图案 or 图案序列. |
| companion squishy | 随行伙伴 | The player's selected companion. Short labels may use 伙伴. |
| combo | 连击 | The combo statistic, distinct from the Flurry power. |
| chain | 连锁 | A linked clearing effect, distinct from combo. |
| streak | 连续…次数 | Name the repeated action. The gator's parry-and-hit streak is 连续格挡反击次数, not the scoring combo. |
| danger line / legacy damage line | 危险线 | The same boundary above the keys. |
| projectile | 飞行攻击 | An incoming boss attack; PROJECTILES DEFENDED is 挡下的飞行攻击. |
| stage / wave / land | 关卡 / 波次 / 区域 | Separate progression concepts. |
| run | 一局 / 本局 | A play session, inflected for context; not running on foot. |
| collection / display case | 收藏 / 收藏柜 | The collection versus the place where it is displayed. |

## Modes and powers

| English | Chinese | Meaning and distinction |
| --- | --- | --- |
| Time Attack | 计时挑战 | Measures elapsed completion time; does not impose a countdown. |
| Boss Time Attack | 首领计时挑战 | The boss version of the timed completion mode. |
| Flurry | 疾风连打 | Any key can hit. Never use 连击 as this power's name. |
| Ninja | 忍者 | Swipe through symbols to slice them. |
| Multi | 连锁捏爆 | Legacy power that chains matching symbols; not merely “multiple.” |
| Team Squish | 合力捏捏 | The selected companion fights alongside you. 捏捏 preserves the tactile, cute name; 合力 conveys teamwork. TEAM shortens to 合力. |
| Incognito | 蒙面 | Hides faces; colors remain available for matching. It does not make everything invisible. |
| Monochrome | 黑白 | Hides colors; faces remain available for matching. |

Lowercase descriptive “rainbow flurries” in the Rainbow Cat battle means 彩虹连射;
it is not the Flurry power. Preserve these contextual distinctions in release notes
as well as tutorials. Some release-note sentences span several catalogue entries;
read adjacent lines together before changing them.

## Names and collecting

| English | Chinese | Meaning and distinction |
| --- | --- | --- |
| Slime Hills | 软泥丘陵 | Use this region name in story sentences too. |
| Fly Agaric | 毒蝇伞 | The mushroom species, not a flying mushroom. See [iPlant's species entry](https://www.iplant.cn/info/Amanita%20muscaria?t=z). |
| Marble Glob | 云纹软泥 | The two-color marbled finish (TIEDYE), not a glass toy marble. |
| Starlings | 小星星 | Star-shaped collectibles in this game, not birds. |
| Common / Uncommon / Rare | 普通 / 少见 / 稀有 | Distinct collection rarity tiers. |
| Chase / Grail | 隐藏款 / 珍藏 | Collection rarity tiers, not a pursuit action or a literal holy cup. |

Squishy display names retain their English identity above a translated subtitle.
The subtitle and narration can preserve playfulness rather than a literal word-for-word rendering.
Use the visible name and story/art, not internal asset IDs (some accessory IDs retain
old names). Keep brand and platform names intact. Never translate persisted IDs.

The catalogue is shared by UI and Mandarin narration. Update all full-message,
fragment, and capitalization variants of a term, then regenerate both platform
catalogues using the commands in [README.md](README.md).
