# Task: Glass FAB menu

Prototype a liquid-glass version of the M3 Expressive
[FAB menu](https://m3.material.io/components/fab-menu/guidelines). A tinted
glass FAB morphs into a circular close button, and the menu items **goo out
of it** the same way the side buttons come out of the play button in
`GlassMediaControls`.

Follow the principles in [liquid-expressive-motion.md](../liquid-expressive-motion.md).
Section numbers below (§N) refer to that doc.

---

## M3 reference (what we're remaking)

From the M3 guidelines and `androidx.compose.material3.FloatingActionButtonMenu` /
`FabMenuBaselineTokens` (material3 `1.5.0-alpha27` in this project):

**Behavior**
- Opens only from a FAB (not an extended FAB). Aligned to the window's trailing edge, mirrored in RTL.
- 2–6 related items. Every item has a label. Icons are strongly recommended.
- The FAB **turns into the close button**. Items appear with enter/exit
  motion, starting from the FAB's **top trailing corner**.
- Items are added from the bottom up when opening (nearest to the FAB first)
  and removed from the top down when closing. M3 staggers them with a
  `SlowEffects` spring on the visible item count. Each item reveals its width
  with `FastSpatial` and its alpha with `FastEffects`.
- Don't use it together with a floating toolbar or nav rail.
- Items scroll behind the close button if the window is too short (out of scope for now).

**Metrics**

| Token | Value |
|---|---|
| Close button | 56 × 56dp, fully round (corner 28dp), icon 20dp |
| FAB → close morph | Baseline 56dp/16dp corner, Medium 80dp/20dp, Large 96dp/28dp, all → 56dp circle, anchored `TopEnd` |
| FAB icon | 24dp → 20dp |
| Gap, close button → bottom item | 8dp |
| Gap between items | 4dp |
| Item | 56dp tall, fully round, hugs its content (no fixed or equal widths) |
| Item padding | 24dp leading, 8dp icon–label, 24dp trailing. Icon 24dp. Label `titleMedium` |
| Margins | 16dp from the screen edges (24dp on large windows) |

**Colors.** Three sets that match the FAB's color style:

| Set | FAB (closed) | Close button (open) | Items |
|---|---|---|---|
| Primary | `primaryContainer` / `onPrimaryContainer` | `primary` / `onPrimary` | `primaryContainer` / `onPrimaryContainer` |
| Secondary | `secondaryContainer` / … | `secondary` / `onSecondary` | `secondaryContainer` / … |
| Tertiary | `tertiaryContainer` / … | `tertiary` / `onTertiary` | `tertiaryContainer` / … |

Container colors become glass tints at `TintAlpha` (§10).

---

## Components to build

### 1. `GlassFabMenu` (container, layout and choreography)

`components/GlassFabMenu.kt`. Its shape follows `GlassMediaControls`:

```kotlin
@Composable
fun GlassScope.GlassFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: GlassFabMenuColors = GlassFabMenuDefaults.primaryColors(),
    fabSize: GlassFabSize = GlassFabSize.Baseline,
    appearance: GlassAppearance = GlassFabMenuDefaults.Appearance,
    travelMergeRadius: Dp = GlassFabMenuDefaults.TravelMergeRadius,
    pressMergeRadius: Dp = GlassFabMenuDefaults.PressMergeRadius,
    tintAlpha: Float = GlassFabMenuDefaults.TintAlpha,
    fabIcon: @Composable (progress: () -> Float) -> Unit = GlassFabMenuDefaults.AddToCloseIcon,
    content: @Composable GlassFabMenuScope.() -> Unit,
)
```

- Owns one `GlassGroup` (§1) shared by the toggle FAB and every item.
- Owns the expansion drivers (one per item, see Choreography).
- A custom `Layout` that reads the animated values only during measure/placement (§9).
  The toggle FAB is placed **last** so it's on top for touches while items are tucked behind it.
- Trailing-aligned (`Alignment.End`) and RTL-aware (`placeRelative`).
- `BackHandler(enabled = expanded) { onExpandedChange(false) }`.

### 2. `GlassToggleFab` (FAB → close button)

Private to the menu file to start with. Driven by `checkedProgress`:

| Property | Closed (0) | Open (1) |
|---|---|---|
| Size | 56 / 80 / 96dp | 56dp |
| Corner | 16 / 20 / 28dp | 28dp (circle) |
| Tint | `primaryContainer` @ tintAlpha | `primary` @ tintAlpha |
| Icon | Add, 24dp, `onPrimaryContainer` | Close, 20dp, `onPrimary` |

- `checkedProgress` uses the menu's bouncy-out / calm-in springs (§5), so the
  circle overshoots a little when it opens.
- Icon: swap Add → Close at progress 0.5, with a rotation (like M3's
  `animateIcon`), or use a `Crossfade(fastEffectsSpec)` (§10).
- Press: same as `MediaButton`. The corner morphs toward `PressedCorner`
  (`fastSpatialSpec`), with `PressSpring` and its 0.75 threshold (§6, §7).
  Use `indication = null`.
- The size change is anchored `TopEnd` so the circle stays in the corner the items come out of.
- Semantics: `Role.Button`, `stateDescription` Expanded/Collapsed, label "Toggle menu".

### 3. `GlassFabMenuItem` (glass pill: icon + label)

Declared inside `GlassFabMenuScope` so it can read its index and expansion from the menu.

```kotlin
@Composable
fun GlassFabMenuScope.GlassFabMenuItem(
    onClick: () -> Unit,
    text: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
)
```

- 56dp tall pill. Width hugs its content (24 + 24 icon + 8 + label + 24).
  Glass tinted with `primaryContainer`, content color `onPrimaryContainer`,
  text style `titleMedium`.
- Measure the content unbounded and keep it trailing-aligned, like
  `GlassGroupButton`'s `wrapContentWidth(unbounded = true)`. While the glass
  is still narrow, the content then spills instead of getting squashed (and
  it's faded out at that point anyway).
- Press: pill → `PressedCorner` morph + `PressSpring` (§6, §7). It grows
  toward the leading edge (the trailing edge stays put) and reaches toward its
  neighbors with `pressMergeRadius`.
- `enabled` only when the menu is expanded and the item is out. Hide it from
  semantics while it's tucked.
- Clicking runs `onClick`. The caller usually collapses the menu.
  (M3's container transform into a new surface is out of scope.)

### 4. `GlassFabMenuDefaults` + `GlassFabMenuColors` + `GlassFabSize`

Everything tunable goes in `Defaults`, with KDoc that explains *why* each
value is what it is (as in `GlassMediaControlsDefaults`):

- M3 metrics from the table above.
- `primaryColors()`, `secondaryColors()`, `tertiaryColors()`.
- Motion: `TravelMergeRadius`, `PressMergeRadius`, `ShrinkDelay = 0.35f`,
  `ContentFadeEnd = 0.2f`, `StaggerDelayMillis`, `WidenDelay`, `TintAlpha = 0.75f`, `Appearance`.
- `enum class GlassFabSize { Baseline, Medium, Large }` with initial size and corner.

### 5. Shared: extract `PressSpring`

`PressSpring` is private in `GlassMediaControls.kt`, and an earlier copy is
inlined in `GlassButtonGroup`. Move it into `components/PressSpring.kt`
(internal) so the media controls and the FAB menu share one implementation.
Optional cleanup: switch `GlassButtonGroup` over to it.

### 6. `FabMenuScene`

`scenes/FabMenuScene.kt`, added to the `Scene` enum.

- Backdrop: the scrolling `ImageGrid` (as in `ToolbarComparisonScene`), so
  there's real content behind the glass to refract.
- `GlassFabMenu` at `BottomEnd`, 16dp margins, above the nav bar inset.
  Use 3–5 example items (e.g. *Playlist, Collection, Station, Share*).
- A tweaks `BottomSheetScaffold` like `MediaPlayerScene`'s: dark mode, seed
  color, color set (Primary/Secondary/Tertiary), FAB size, and item count
  (2–6). Optional: sliders for merge radius and stagger.

---

## Choreography: how it goos out

Each item `i` (0 = bottom, nearest the close button) has its own
`expansion_i` spring. Its sub-phases are remapped from that one value (§4).

**Tucked position (expansion = 0):** a 56 × 56 circle sitting exactly behind
the close button, trailing edges lined up, scale 0.
**Resting position (expansion = 1):** its slot in the stack, at full pill width.

### Opening

1. **The FAB morphs** into the circular close button (`checkedProgress`,
   bouncy) and its tint deepens from `primaryContainer` to `primary`.
2. **Staggered launch, bottom first.** Item `i` starts its spring at
   `i * StaggerDelayMillis` (start around 30–50ms) with
   `spring(LowBouncy, StiffnessLow)` (§5).
3. **Grow out of the circle.** Scale goes from 0 to 1 early in the item's
   progress, while it's still a circle overlapping the close button. It looks
   like a bead squeezing out of the top of the FAB.
4. **Travel up as a circle.** It slides up to its slot. The merge radius
   follows the bell curve `4t(1-t)` (§2), so the bead stays connected to the
   close button and to the item below it, then pinches off.
5. **Widen after pinch-off** (`WidenDelay`, the opening counterpart of
   `ShrinkDelay`). Width animates from 56dp to full width, toward the leading
   edge. The bouncy spring makes the stack overshoot upward and settle.
6. **Content fades in last**, only once the item has pinched off (the last
   ~20% of progress), so the label never shows on top of goo (§4).

### Closing (reverse, calm)

1. The close button morphs back into the FAB (no bounce) and its tint and icon change back.
2. Staggered **top first**. Each item uses `spring(NoBouncy, StiffnessLow)`.
3. Content fades out within the first 20%.
4. The item narrows back to a circle and slides down, still full height.
   Merging peaks mid-trip, so it blobs into the item below and into the close button.
5. It shrinks away (`scale = 1 - shrink`, `ShrinkDelay = 0.35`) behind the close button.

### Merge radius rules

- The group's merge radius is 0 at rest. While anything is moving, use the
  largest travel bell value across all items, or set a per-element
  `mergeRadius` on each item from its own bell. Per-element is probably
  better, since it lets one item reach out while the others stay crisp.
- **Watch the 4dp gap.** Items only fuse once the merge radius passes 8dp
  (2 × gap). The resting merge radius between items must stay 0. Under a
  press, the radius is what makes it reach the neighbors. If the 4dp gap
  makes the goo too easy to trigger, try 8dp as a design deviation and note
  it in `Defaults`.

### Interruption

Tapping again halfway through must reverse smoothly from wherever things
are. That's another reason to use per-item springs (`animateTo` keeps the
current velocity) and remap off them instead of using timed sequences.

---

## Technical risks / prerequisites

1. **`MAX_GLASS_SHAPES = 6`** (`glass/GlassShader.kt`). Close button plus 6
   items is 7 shapes. Any shape past 6 draws on its own and **won't merge**.
   Options: raise it to 8 (check the uniform array sizes and shader cost), or
   limit the prototype to 5 items. Raising it to 8 is the better option.
2. **Layout bounds vs. glass bounds.** Items expand above the FAB. The menu's
   measured size should cover the fully expanded stack (plus overshoot room)
   so it doesn't jump in size. Alternatively, let it size to the animated
   stack like the media controls and anchor it bottom-end. Either way, check
   that `GlassScopeNode`'s sample reach (`glassSampleReach`) covers shapes
   that overshoot.
3. **Draw order of content.** The glass overlay draws elements in attach
   order. Make sure item content doesn't draw over the close button while
   it's tucked (item content is faded out by then, so this should be fine,
   but check).
4. **Bouncy springs past 1.** Clamp scale and width where overshoot would look
   wrong (e.g. width beyond full), and keep vertical overshoot (§8).

---

## Implementation steps

1. [ ] Raise `MAX_GLASS_SHAPES` to 8 (or decide to cap at 5 items) and check that the shader still compiles and runs smoothly.
2. [ ] Extract `PressSpring` into `components/PressSpring.kt`.
3. [ ] Add `GlassFabMenuDefaults` / `GlassFabMenuColors` / `GlassFabSize` with M3 metrics.
4. [ ] Build `GlassToggleFab`: morph, tint, icon, press. Check it on its own in the scene.
5. [ ] Build `GlassFabMenu`'s layout with items snapping between tucked and resting (no animation yet). Check positions, RTL, and sizing.
6. [ ] Add per-item expansion springs with stagger, plus the travel and scale phases.
7. [ ] Add the merge bell, widen delay, and content fade. Tune until it looks like it's goo-ing out of the FAB.
8. [ ] Add the closing path (calm springs, top first, shrink delay) and interruption.
9. [ ] Item press: morph, growth toward the leading edge, reach.
10. [ ] Add `FabMenuScene` with the tweaks sheet. Register it in `Scenes.kt`.
11. [ ] Semantics: toggle state, hidden items cleared, back handling, custom "Close menu" action on the last item (as in the M3 sample).
12. [ ] Update `liquid-expressive-motion.md` with anything new learned
    (e.g. stagger and widen-after-pinch-off as reusable patterns).

## Done when

- The FAB is tinted glass and morphs into a 56dp circle on tap, with a little bounce.
- Items come out of the top of the close button one after another, bottom first.
  They bridge to it while traveling, pinch off, widen into labeled pills, and
  settle with overshoot.
- Closing reverses calmly, top first, and items blob back into the button before disappearing.
- At rest, every shape is crisp and separate, matching M3 metrics and color sets.
- Pressing any piece gives the media-controls press feel (squish to rounded rect, reach, spring back).
- Re-tapping halfway reverses smoothly. Works in light/dark, all three color
  sets, all three FAB sizes, and RTL.

## Stretch ideas

- **Vertical shove on press:** a pressed item grows a few dp taller and pushes
  its neighbors on the soft reactor spring (§3), blobbing through the 4dp gap.
  This brings back the media-controls feel in a vertical layout.
- **Chained follow instead of fixed stagger:** item `i` targets item `i-1`'s
  progress, giving a rope-like pull out of the FAB.
- **Container transform:** a selected item grows into a sheet or screen (the M3 "Expanding" behavior).
- **Scrolling** when the window is too short: items scroll behind the close button.
