# Achievement accessories

For new styles, follow the [adding accessories checklist](adding-accessories.md).

Issue #214 adds cosmetic progression: discover an appealing item, play toward its
achievement, earn it, then customize a favorite companion in the display case.
The current art is a first pass for iterative review. Scene portraits and gallery
exports belong to follow-on #215.

Open a collected squishy to see the accessory picker at the top, a large featured
squishy in the center, and its story at the bottom. Tap a worn accessory directly
on the squishy to select that category; this does not remove it. Picking uses the
renderer’s attachment geometry and follows the dance transforms across body families.
The picker is a toy box: floating category objects open a curved ribbon of styles.
Press and drag sideways to swoosh through the ribbon, with a bounded fling, soft
edge resistance and a position indicator for longer collections. Only nearby
choices render and participate in hit testing, independent of catalog size.
Tap an earned accessory or drag it downward onto the featured squishy to equip and
save immediately. A sideways gesture never equips. Tap an already equipped item to remove it. Dragging an equipped item
onto the squishy keeps it on. Dropping elsewhere or cancelling a drag leaves the outfit unchanged.
Locked items show their achievement goal without changing the outfit. The picker
has no separate Remove control, promotional heading or tap/drag instructions. No extra Dress Up screen
or Wear It step.
Shaking the phone while the outfit screen is open chooses earned styles only and saves the whole outfit atomically;
it never changes another squishy. Category changes tumble the new choices into place. A 1.6-second cooldown prevents
one shake from repeatedly changing outfits. Motion is ignored during touch gestures,
opening, dialogs and backgrounding. Android subscribes to accelerometer samples only
when the editor can accept a shake; two separated peaks reject tilt and single bumps.
iOS forwards UIKit motion-shake events through the same shared wardrobe gate.
The dice button is removed and the five category objects span the row.
Each change plays the shared Star Path sparkle/star-outline burst, followed by a
random nonrepeating dance; cosmetic randomness is separate from gameplay RNG.
Each category has distinct synthesized don/doff foley: fabric swishes, glasses clicks,
paired soft steps, elastic mask pops, and magical Flair twinkles. Each clip includes
a short squishy cheer at the dance onset, so no delayed audio callback can outlive
the UI. Android and iOS share PCM and gain through `Sound.accessoryChange`; all
cues follow effects volume. Tapping the worn style plays its removal cue; unchanged drops and cancelled drops stay silent.
An earned style can be worn by any number of squishies at the same time. Editing
one outfit never removes items from another. One item per slot; all five combine.
No item affects gameplay. Ninja hides conflicting head/face accessories temporarily.
Equipped hats and boots replace the contextual explorer equipment in those slots.

## Starting rewards

| Slot | Style | Existing achievement |
| --- | --- | --- |
| Hat | Sunny Scout | Collect 1 squishy |
| Hat | Sprout Cap | Reach stage 5 |
| Hat | Star Crown | Win Star Path |
| Sunglasses | Rosy Outlook | Collect 10 squishies |
| Sunglasses | Sea Glass | Reach stage 10 |
| Sunglasses | Stargazer | Survive 3 minutes |
| Boots | Cloud Clogs | Win the steamer game |
| Boots | Star Steps | Survive 1 minute |
| Boots | Party Heels | Complete All Bosses |
| Mask | Ninja | Clear 5 perfect stages |
| Mask | Duck | Reach stage 20 |
| Mask | Samurai | Collect 25 squishies |
| Mask | Sky Hero | Survive 2 minutes |
| Flair | Starstruck | Beat Super Slime |
| Flair | Flutter | Visit 2 lands in one run |
| Flair | Soft Glow | Survive 5 minutes |
| Flair | Glitter | Visit 3 lands in one run |
| Eyewear | Googly Eyes | Beat Octopulse |
| Hat | Pocket Magician | Beat Dark Divide |
| Hat | Sideways Scout | Collect 1 squishy |
| Hat | Cozy Tuque | Survive 4 minutes |
| Hat | Rice Field Hat | Beat Fly Agaric |
| Eyewear | Snow Goggles | Reach stage 30 |
| Boots | Snow Stompers | Survive 4 minutes |
| Boots | Canvas High-Tops | Collect 10 squishies |
| Boots | Trail Trekkers | Visit 4 lands in one run |
| Boots | Rainbow Runners | Visit 5 lands in one run |

The collection has seven hats, five eyewear styles, seven footwear styles, four
masks and four animated flair styles. Footwear uses foam clogs, glitter shoes and rounded high heels. Fly Agaric
uses a narrower footwear attachment span to keep the shoes under its stem. The
Ninja cosmetic reuses the gameplay hood art but grants no power; Sky Hero is an
original teal/violet design with a comet emblem. Mask artwork draws under glasses
and hats. The first three mask save IDs are retained despite their new names.
Category counts and variant lookup come from `Accessories`, rather than assuming
three items per category.

Other achievements keep their existing recognition; future collections can
map additional accessory styles to them.
`Accessories` owns IDs, labels, colors and this mapping. IDs must stay stable.

## Saving and merging

`ProgressData` carries `accessory_owned_ID`, `accessory_seen_ID` and independent
`accessory_outfit_PRIZE_SLOT` maxima. Rewards backfill from local achievement
progress, including cloud-restored progress, without sign-in. New achievements queue a local celebration at the next settled title screen, after gameplay and active tutorials.
Each achievement presents its earned accessories together; Try It On opens a collected squishy
with the reward category selected. The first equip lesson highlights the earned item and finishes
only after a successful equip. Later dismisses the celebration without completing the lesson.
Achievements without cosmetics still celebrate and offer Continue. Acknowledgements persist
independently of platform reporting; interrupted, unacknowledged rewards resume on restart.
Existing achievement progress establishes a silent baseline when this sequence is first installed,
so returning players do not receive a backlog. Earned styles remain available in the display-case wardrobe.

Each squishy/slot record encodes a logical edit clock in the high bits and the
append-only accessory index plus one in the low 10 bits. Zero low bits means an
explicitly saved removal. Cloud merges take the maximum value per slot. Concurrent
edits to different squishies or slots both survive; equal-clock edits to the same
slot resolve by accessory index. A newer removal beats an older equipped snapshot.
Writes persist before changing live outfits.

Existing `accessory_wearer_ID` records from the exclusive-transfer prototype are
migrated once per untouched slot, preserving the original visible outfit (including
its conflict winner). New outfit records, including removals, always take priority
over those legacy records, even if an old device uploads them later. Reset epochs
cover both formats. Do not reorder collectible, slot or accessory IDs; add a
migration before changing their identity or encoding.

Score and tutorial resets preserve the wardrobe. Developer **Reset Outfits**
clears wardrobe records behind a separate merge epoch; stale cloud outfits cannot
resurrect them. Retained achievements regrant eligible items on reconciliation.
**Clear All Progress** clears the underlying achievements too. Developer builds
can use **Gift Accessory**, **All Accessories**, category chips (**All Hats**, **All Shades**,
**All Boots**, **All Masks**, **All Flair**), and **Reset Outfits** in Progress
without recording fake achievement progress or reporting to platform services.

## Attachment extension points

`Painter.accessory(who, slot)` follows every character-local transform and color
wrapper. `AccessoryArt.outfit` takes the actual head, face and feet positions from
the character being drawn. Ordinary shapes reuse `Trinket`'s face offsets and
`AccessoryAnchors`' hat/feet offsets. Ducks and boss friends supply their animated
head positions directly. No lookup uses the companion's home location.

When adding a body shape, extend `AccessoryAnchors` and inspect all slots. Mask
height fits each face without moving its eye line; the same transform applies to
its tap target. Narrow cone/stem feet use smaller footwear. Ducks use a wider
stance, and Rainbow Cat dresses all four paws at their animated positions.

After compiling the headless tools, regenerate the portrait attachment audit with
`java -cp build/harness com.dddumpling.game.AccessoryPlacementPreview out/accessory-fit`.
It renders every style on a representative of each body renderer, all collectible
outfits, Halloween boss variants, and several motion samples. Representatives are
derived from the live catalog so new body types and bosses are included automatically.
When adding a custom character renderer, call `AccessoryArt.outfit` with its live
anchors, inside its facing/scale transform, and forward wardrobe lookups through
any new Painter wrapper. Forward optional `accessoryTargets`/`accessoryTarget`
geometry through wrappers too, transforming its corners with the artwork.
`AccessoryPicking` traces those regions only on taps; ordinary rendering skips
them. New categories need hit-region bounds and an overlap priority. Unknown
silhouettes must not display accessories.
Turtles are not currently in `Collect`; their eventual renderer must supply anchors
through this same hook. Add them to the attachment coverage test and review sheet.

The small vector pieces use the shared Android/iOS drawing seam, with no blur,
new bitmap caches, or per-frame achievement scans. Rewards reconcile only after a
progress revision. `TestAccessories` covers rules, merge conflicts, reset and UI;
`214-` preview frames show the editor, shared outfits, rewards, designs and body families.

## Animated flair

Flair is an independent fifth slot: orbiting glowing stars, fluttering butterflies,
or a softly pulsing mint/lilac aura. It follows the current character transform and
scale, remains visible during Ninja mode, and is cosmetic only. `AccessoryFlair`
is the final character pass, above clothing, paws, and gameplay masks. Body-glitter
sparkles also finish after those layers. It uses a fixed number of clock-driven
vector primitives, without blur surfaces,
gameplay particles, physics state or RNG calls. Decorative orbits keep the face
clear. New styles inherit normal retroactive achievement unlocks and unlimited use.

## Size-aware artwork

`Painter.accessorySize` reports projected radius divided by viewport width. Renderer
supplies the viewport; portrait fitting includes its scale and color/opacity wrappers
forward the value. This keeps Android pixels and iOS points on the same detail curve.
Accessory trim fades in between 6.5% and 12% of viewport width. Small views skip fine
ornament, reduce mask contours and use fewer Flair glow layers; silhouettes, colors,
attachments and orbit timing stay consistent. Large views add seams, jewels, glints
and shading. Star Crown uses a velvet center, five gold points and inset jewels.

Glitter is a fourth Flair style, appended as `glitter_flair` and unlocked by visiting
three lands in a run. Existing achievement holders receive it through the normal
backfill. It samples the live body vector fills and draws anchored gold/white twinkles
before expressions and clothing (the cat portrait excludes dark face ink). Small views
sample 32 sites and large views up to 200; no extra character render, framebuffer or blur
is used. Tapping a glittered body selects Flair. Developer Flair/all chips include it.
The dress-up backdrop fully hides the display-case labels after opening; picker and
story share the same margins and the hero centers within the actual remaining space.

Googly Eyes is the fourth eyewear style, appended as `googly_eyes`, earned by beating
Octopulse. Existing wins backfill it automatically. Independent clock-driven pupils
stay inside white domes; large views add rounded rim shading/reflections and small
views skip that trim. It uses existing eyewear attachments, equip sound and save logic.

Selecting/browsing an accessory or beginning an item drag hushes story narration;
subsequent outfit edits stay quiet. Tap the story text to replay from the beginning.
Closing and opening a story resets this state. Cosmetic sound effects remain active.

Dress-up and reward panels share an outer frame with equal margins beyond conservative
status/navigation safe areas (or larger native insets). Reward names wrap within their
columns. Gold Glitter tints body fills/highlights while retaining shading and dark facial
ink; denser gold flecks use bounded samples and only a few bright cross-shaped glints.

Gold Glitter also has a diagonal golden sheen that crosses the body, then rests before
repeating. Three nested bands clip against existing vector fills/contours, preserving
holes and following the same body transforms. Small views use only a subtle gold pulse;
no clipping work, new particles or blur surfaces are needed there.

Ribbon thumbnails center and scale each accessory's visible artwork to fill its
space with small edge padding. No names or status text reserve space around the
artwork; an orbiting equipped ring and muted artwork/corner lock communicate state. Locked achievement details
remain below the row. Thumbnail fitting does not alter worn attachment geometry.


Shaped eyewear uses heart, beveled hexagon and star frames; Googly Eyes retains its
original art. Snow Goggles has a single shaded visor and strap. New hats add silk,
panel seams, knit stitches and straw weaving only in close views. Winter boots,
canvas high-tops, hiking boots and runners keep distinct silhouettes at small sizes
and add cuffs, stitching, laces and material highlights at large sizes. All new
IDs are appended; existing achievements backfill these rewards automatically.


The outfit backdrop uses an indigo night sky, muted teal hills, faint soft clouds,
twinkling stars and a grounded hero shadow. Cloud drift and grass sways use the game clock;
bounded vector layers need no blur, framebuffer or gameplay RNG on either platform.

Shake-scramble wraps the squishy in a 1.2-second layered whirlwind with orbiting
sparkles. Four shared timed haptic beats finish with a stronger pulse; both hosts
consume the feedback once, and closing the wardrobe clears it.

Dragging a worn accessory off the hero removes it on release. The live attachment
hit regions start the gesture; the accessory lifts visually without editing the
save until dropped. A drop back on the hero or original attachment, cancellation,
or a second finger preserves the outfit. Tapping still selects its category.

Selections and category changes share the wardrobe haptic queue with scramble.
User-driven scrolling ticks as item boundaries pass (including settling), with
hysteresis to suppress finger jitter; programmatic reveals stay silent. Clouds
drift across the sky and wrap fully offscreen, while two star depths drift more
slowly with gentle vertical motion. All motion uses the shared game clock.

User dismissal keeps the wardrobe modal for a 0.72-second return sequence: toys
retract, boxes leave upward, story leaves downward, and the night scene fades as
the squishy returns to the live display-case pose. Repeated input is swallowed.
Forced state changes still use immediate `closeStory()` cleanup.

The ribbon, drag targets and animated box windows use earned-only category indexes
that map back to stable accessory IDs. Each container shows earned/total; empty
containers remain selectable without exposing locked item artwork. Retapping the
open category acknowledges with haptics while preserving its scroll and animation.

Tap changes save immediately, then animate the incoming accessory from its card
to the live attachment bounds while the replaced accessory flies back to its box.
Drag-to-equip settles from the release point and also returns the previous item.
Arrival triggers the existing dress-up sound, flash and dance; exit and forced
state changes clear flights without changing the saved outfit.
