# Android Backdrop Blur & Glass — How Haze 2.x Does It

A deep-dive into how [Haze](https://github.com/chrisbanes/haze) implements backdrop blur and glass on Android, distilled for building our own. Android only; Skiko/iOS/Web paths are ignored.

> Written against Haze `main` at `6c4c137` (2026-12-03, `2.3.0-SNAPSHOT`). Haze 2 was an intentional source break from 1.x (ADR-0001): `hazeChild`, the lambda `hazeEffect(state) { blurEffect { … } }` DSL, `VisualEffect`, `HazeTint`, `HazeStyle` and the public position strategy are all gone. If something below contradicts an older note, this one wins.

---

## Architecture Overview

Haze 2 separates **what an effect consumes** (its *input*), **how it looks** (its *Style*), and **who renders it** (a per-modifier *renderer*).

| Piece | API | Role |
|------|-----|------|
| Shared glue | `HazeState` / `rememberHazeState()` | Registry of captured sources (`HazeArea`s) |
| Source | `Modifier.hazeSource(state, zIndex, key)` | Records its content into a `GraphicsLayer` |
| Blur | `Modifier.hazeBlur(input, style, performanceMode, expandLayerBounds)` | Built-in blur (`haze-blur`) |
| Glass | `Modifier.hazeGlass(input, style, …, groupKey)` | Built-in liquid glass (`haze-glass`) |
| Merging | `Modifier.hazeGlassContainer(mergeDistance, …)` | Blobs nearby glass members together |
| Custom | `Modifier.hazeEffect(factory, input, style, …)` | Your own `HazeEffectFactory` / `HazeEffectRenderer` |

```
                 HazeState (shared)
                   └─ areas: List<HazeArea>   (one per hazeSource: layer, zIndex, key, position)
                        ▲                      ▲
        hazeSource(z=0) │      hazeSource(z=1)│
                        │                      │
              hazeBlur / hazeGlass (input = HazeInput.Sources(state) or Backdrop(state))
                 └─ selects areas → sorts by zIndex → draws each layer at its offset → effect
```

Modules: `haze` (core, sources, custom-effect API), `haze-blur`, `haze-blur-materials`, `haze-glass`, plus `*-material3` style factories. `haze-utils` comes transitively.

### Style / factory / renderer

```kotlin
interface HazeEffectFactory<Style> { fun createRenderer(): HazeEffectRenderer<Style> }

interface HazeEffectRenderer<Style> {
  fun HazeEffectDrawScope.draw(style: Style)          // call drawInput(), then do your thing
  fun HazeEffectLayoutScope.calculateLayerBounds(style: Style): Rect = modifierBounds
  fun onTrimMemory(level: TrimMemoryLevel) = Unit
  fun dispose() = Unit
}
```

- A **Style** is a replayable block of settings (`HazeBlurStyle { blurRadius(20.dp) }`). Snapshot state read inside it is observed, so animating a value redraws without recomposition. Styles you build compare by identity, so `remember`/hoist them.
- A **factory** is stateless and shareable. A **renderer** owns one modifier's resources. A new Style keeps the renderer; a new factory disposes it.
- Resolution order for built-ins: `HazeBlurDefaults.style` → `LocalHazeBlurStyle` → explicit Style (last write wins). Glass: defaults → `LocalGlassStyle` → explicit.
- Renderers never see source geometry, windows or captured layers. Haze does source selection, ordering and cross-window alignment, and hands the renderer one `drawInput()`.

---

## Step 1 — Inputs: Where the Pixels Come From

Every effect declares its input explicitly:

| Input | Consumes | Notes |
|---|---|---|
| `HazeInput.Sources(state, selection, retention)` | Content captured by `hazeSource` | Exact source selection; works across windows/dialogs |
| `HazeInput.Backdrop(state)` | "Whatever is already drawn behind me in this window" | Native on Android 17 QPR (37.2); `Sources` fallback otherwise |
| `HazeInput.Content` | The modifier's own content | Foreground / own-content blur |

### Source capture (HazeSourceNode)

- One node per `hazeSource`; implements `LayoutModifierNode`, `DrawModifierNode`, `TraversableNode`, `GlobalPositionAwareModifierNode`.
- **Captures only on demand.** It observes `state.hasSourceDemand`; with no consuming effect it draws straight to the canvas and releases its layer.
- When capturing, it `placeWithLayer`s its child (isolating it from sibling redraws), records `drawContent()` into a `GraphicsLayer`, bumps `area.contentVersion`, then `drawLayer(contentLayer)` to the real canvas, so content is recorded once and drawn from the layer.
- Position is updated in **`onPlaced`** (root-local, needed before first draw and for lazy-list scroll) and `onGloballyPositioned` (screen position).
- Android lifecycle bug workaround: release the layer when the Activity drops to `CREATED`, because layers lose repaint tracking after stop→start (haze#497).

### Multiple sources and z-order

This is how Haze handles "several background layers":

- Each source has a `zIndex` and an optional `key`.
- `HazeSourceSelection.Behind` (the default): if the effect has a same-state **ancestor** `hazeSource`, take only sources with a lower `zIndex` than the nearest one, and never the ancestors themselves (an ancestor contains the effect, which would be a cycle: Haze throws "cannot draw an ancestor hazeSource"). With no such ancestor, take every source.
- `HazeSourceSelection.All` ignores the ancestor rule. Either can be refined: `.where { it.zIndex >= 1f && it.key != "sensitive" }` (hoist it, since lambdas compare by identity).
- Selected areas are **sorted by `zIndex`** and each layer is drawn at its offset into the effect's input. That composite is what gets blurred.

```kotlin
Background(Modifier.hazeSource(state, zIndex = 0f))
Card(Modifier.hazeSource(state, zIndex = 1f).hazeBlur(HazeInput.Sources(state)))       // sees 0
TopAppBar(Modifier.hazeSource(state, zIndex = 2f).hazeBlur(HazeInput.Sources(state)))  // sees 0 + 1
```

Caveat for components: an effect that is a *descendant* of a source can't see that source. A glass control inside a captured screen would lose the screen. That's why LiquidKlass's `GlassScope` lifts glass into an overlay instead (see below).

### Retention

`HazeSourceRetention.KeepLastFrame` (default) keeps drawing the last output through brief source gaps. On Android it isn't a frozen copy, since retained glass can redraw from live source content (ADR-0012). `ClearWhenUnavailable` clears immediately.

### Input sharing (experimental)

`hazeSource(…, inputSharing = HazeInputSharing.Auto | Always | Never)`. With sharing, the source renders once into an `Offscreen` layer that it draws on screen and that every consumer samples, instead of each effect replaying the source's display list. It saves RenderThread CPU but adds GPU work while scrolling, plus roughly 25–33 MiB of peak GPU memory per full-screen source on a Pixel 8a. Sharing clips to bounds plus `inputSharingOutsets`. Default is `Never`.

---

## Step 2 — Android 17 Native Window Backdrop

`HazeInput.Backdrop` can skip source capture entirely using a platform API added in **Android 17 QPR (full SDK 37.2)**:

```kotlin
val node = RenderNode("HazeBackdrop")
node.setPosition(left, top, right, bottom)
node.setBackdropRenderEffect(effect)          // android.graphics.RenderEffect, filters pixels below
val c = node.beginRecording(w, h)
c.drawColor(Color.TRANSPARENT)                // SRC_OVER transparent keeps the backdrop composited;
node.endRecording()                           // recording a CLEAR suppresses it on 37.2
canvas.drawRenderNode(node)                   // hardware canvas only
```

- Haze calls `setBackdropRenderEffect` **by reflection** and gates on `Build.VERSION.SDK_INT_FULL` ≥ 37.2, not just API 37. (Our Fold is on 37.0, and the 37.0 SDK jar doesn't have the method.)
- Opt-in: `HazeFeatureFlags.isPlatformBackdropEnabled = true`, read at attach.
- It filters the **combined pixels already drawn earlier in the same window**. It can't select sources, include later drawing, or cross dialog/popup windows.
- Any failure (software canvas, setup or draw error) falls back to the `Sources` fallback for the rest of the attachment. That switch can take a frame, and it's sticky.
- While native rendering works, fallback sources aren't recorded at all, so there's no capture cost.

---

## Step 3 — Blur

### Delegate selection (`BlurVisualEffect.android.kt`)

```
blurEnabled && API >= 31 && hardware canvas → RenderEffectBlurVisualEffectDelegate   ← normal path
blurEnabled (else)                          → RenderScriptBlurVisualEffectDelegate  ← experimental, API ≤ 30
otherwise                                   → ScrimBlurVisualEffectDelegate         ← color-only
```

- Blur is **disabled by default on API ≤ 30** (scrim instead). You can enable it with `HazeBlurStyle { blurEnabled(true) }` to get RenderScript, which runs on a background thread and trails content by a frame or more.
- Re-selected when the canvas's hardware-acceleration state changes.

### The RenderEffect chain (API 31+)

1. `RenderEffect.createBlurEffect(r, r, tileMode)`.
2. **Noise + tint**: on API 33+ these are fused into one `RuntimeShader` (`COMBINED_NOISE_TINT_SKSL`): the noise `BitmapShader` (`R.drawable.haze_noise`, `REPEAT`, decoded once per process) is soft-light blended over the blur, then the tint is composited. The SkSL is compiled once per process, because animated styles miss the per-node cache every frame. Older levels chain separate shader and blend effects.
3. Color effects: `HazeColorEffect.tint(color, blendMode)` / `tint(brush)` / `colorFilter(…)`.
4. Optional mask (`DstIn`) for gradient or custom-shaped blur.

The resulting `RenderEffect` is set on a `GraphicsLayer`. Effects are cached per node in an `LruCache<RenderEffectCacheKey, RenderEffect>(maxSize = 50)`, with a slot fast-path for the unchanged case.

### Progressive (gradient) blur

| API | Approach |
|---|---|
| 33+ | Two-pass separable blur in `RuntimeShader`s, radius weighted per pixel by the mask |
| 31–32, full-resolution mode | Linear gradients drawn as several overlapping bands, each with its own blur radius; the composite is faded once |
| 31–32 reduced resolution, non-linear types, RenderScript | Uniform blur faded with a gradient alpha mask |

### Performance mode (input scaling)

- Built-in Blur and Glass take `performanceMode: HazePerformanceMode` (or `LocalHazePerformanceMode` for a subtree): `Quality` = `Fixed(1f)`, `Balanced` = `Fixed(0.5f)`, `Performance` = `Fixed(0f)`, or `Fixed(qualityFraction)`, which interpolates the **total input pixel fraction** between an internal minimum and full resolution.
- **`Default` = `Balanced`.** The adaptive policy from ADR-0004/0005 (radius × area gates, update-cadence weighting, hysteresis) was **removed** from built-ins in Sept 2026 because it wasn't a reliable contract. `Adaptive` is deprecated and behaves like `Default`.
- Custom effects use `HazeSampling` (`Default`/`Adaptive`, `FullResolution`, `Fixed(pixelFraction)`) instead.
- `expandLayerBounds = true` (default) grows the captured layer by the blur radius so edges don't clamp-smear.
- The old "1/3 scale, 25px RenderScript cap" table from Haze 1 no longer describes the RenderEffect path.

---

## Step 4 — Glass (`haze-glass`)

### Renderer (ADR-0002 → ADR-0003)

- ADR-0002 first chose a shared **retained stage graph** (source → blur layer → depth mix → optics → rim/detail), with retained layers per stage and invalidation per stage.
- Pixel 6 profiling showed the cost was **nested layer replay and Vulkan submission**, not fragment work or capture resolution (dropping to 0.5 input scale didn't help).
- So on **API 33+** each glass surface became **one source capture layer plus one output layer** carrying a single composed `RenderEffect` DAG:
  1. blur (semantic two-pass kernels for small or progressive radii, native Gaussian for wide uniform blur);
  2. sharp↔blurred depth mix;
  3. optical `RuntimeShader`: refraction, chromatic aberration, tint/tone, Fresnel, shape mask;
  4. a refraction-detail shader sampling the sharp source, added with premultiplied `Plus`.
- Rim lighting, interaction lighting and group alpha are separate passes only when needed. Interaction lighting draws as a foreground patch after child content.
- Two rejected alternatives are worth remembering:
  - Applying the fused effect directly to the source capture was **slower** than keeping a separate output layer.
  - Android's native full-resolution blur and blend effects increased `QueueSubmit` time and regressed the benchmark.
- Below API 33, or over the render budget, `FallbackGlassDelegate` draws blur + tint clipped to the shape(s), with no refraction and no bridges.
- On Android, a `RuntimeShader` effect gets **one** content input (`createRuntimeShaderEffect(shader, "name")`). Haze shapes its graph around that, rather than a multi-input shader like Skiko allows.

### Containers and merging (ADR-0013)

- `Modifier.hazeGlassContainer(mergeDistance = 16.dp, scrollState, memberTransitionSpec, memberReducedMotionPolicy)` on a common ancestor.
- Every `hazeGlass` below it becomes a **member**, found with `findNearestAncestor` on a `TraversableNode` key. There's **no explicit state object**: they rejected one because it adds a public type and mismatch cases.
- The container draws members' glass **behind its own children**. With `Backdrop` input it therefore samples only what was drawn *before the container*.
- Members within `mergeDistance` form a **cluster**, drawn as one surface over a polynomial smooth-min SDF (`k = mergeDistance`). Facing edges stretch first; a bridge forms below half the distance.
- **Cap: 4 members per drawn surface** (fixed uniform arrays, same as our `MAX_GLASS_SHAPES`). Extra members draw alone and overlaps get double blur and tint.
- Only **consecutive members in layout order** can share a surface, so merging never reorders z.
- Members merge only when input, performance mode and material values match. Shape, tint, background color, light position and interaction response stay per member, and colors blend across the bridge.
- Optics are sized per container: the largest shortest side among all members.
- `groupKey` forces a union: consecutive members with the same key draw as **one shape over their bounding box** (iOS `glassEffectUnion`).
- Member transitions: `MatchedGeometry` (grow out of / retract into a neighbour; the default), `Materialize` (fade), `None`. Pass the lazy list's `ScrollableState` so scroll-driven attaches don't animate.
- The container draws on its own canvas, so clips and alpha between container and member don't apply to the glass. Use `clipToBounds()` before the container on lazy lists.

---

## Position Tracking

Internal now (no public `positionStrategy`). `HazePositionStrategy.Auto` uses `positionInRoot()`, and promotes to `positionOnScreen()` when a source is in a different root or window (sibling `ComposeView`s, dialogs, popups), detected via `LocalView` window IDs. Sharing one `HazeState` across a `Dialog` just works with `HazeInput.Sources`.

---

## Dirty Tracking & Invalidation

- Sources set `shouldAutoInvalidate = false` and invalidate manually. Effects track `HazeArea.contentVersion` and per-area `selectionVersion` (bumped on `zIndex`/`key` change), with bitmask dirty fields, and only re-select or re-record what changed.
- **API ≥ 32**: a re-recorded source layer repaints referencing effects for free, because the effect's layer references the source's `RenderNode`.
- **API ≤ 31**: Haze forces invalidation on pre-draw. On **API 31 specifically**, RenderNodes sometimes don't repaint, so sources also observe snapshot applies (`Snapshot.registerApplyObserver`) and recapture after **any** snapshot change, even unrelated animations.
- Cross-window sources also recapture on every snapshot change (unmeasured cost).
- `TrimMemoryCallback` maps `ComponentCallbacks2` levels to `TrimMemoryLevel` and renderers release retained layers.

---

## Key Compose / Android APIs

| API | Purpose |
|-----|---------|
| `GraphicsLayer.record { }` / `drawLayer()` | Record a display list once, draw it in several places (each is a `RenderNode`) |
| `graphicsLayer.renderEffect` | Apply an `android.graphics.RenderEffect` (API 31+) |
| `RenderEffect.createRuntimeShaderEffect(shader, "input")` | AGSL over the layer content: one input only (API 33+) |
| `RenderEffect.createChainEffect(outer, inner)` | `inner` applies first |
| `RenderNode.setBackdropRenderEffect(effect)` | Filter the window's earlier pixels (SDK 37.2, reflection) |
| `TraversableNode` + `findNearestAncestor` / `traverseDescendants` | Container ↔ member discovery without explicit state |
| `LayoutAwareModifierNode.onPlaced` | Positions before first draw |
| `CompositingStrategy.Offscreen` | Shared source render, correct alpha with masks |

---

## How This Maps to LiquidKlass

| Concern | Haze 2 | LiquidKlass (`glass/`) |
|---|---|---|
| Where glass draws | In place (standalone) or behind a container's children | Lifted into a `GlassScope` overlay, like `SharedTransitionScope` |
| Backdrop | Tagged `hazeSource`s sorted by `zIndex`, or native backdrop | The scope's whole content minus glass elements, one capture (`GlassBackdrop`) |
| Glass inside the captured content | Excluded by the ancestor rule (loses the background) | Works: glass elements draw nothing in place |
| Merging | Proximity clusters plus `groupKey`, found by traversal | Explicit `GlassGroup`, max 4 |
| Per-surface layer | Capture layer + fused output layer | One layer per batch, sized to shapes + sample reach |
| Native 37.2 backdrop | Implemented, opt-in | Seam only (`GlassBackdrop`), not implemented |

Ideas still worth borrowing: `onPlaced` for positions, glass-on-glass via z passes (Haze's sorted sources), per-member colors and lights blended across bridges, `MatchedGeometry` member transitions, and trim-memory release.

---

## Key Files in Haze

| File | What it does |
|------|-------------|
| `haze/.../Haze.kt` | `HazeState`, `HazeArea`, `hazeSource` |
| `haze/.../HazeInput.kt` | `HazeInput`, `HazeSourceSelection` (`Behind`/`All`/`where`) |
| `haze/.../HazeSourceNode.kt` (+ `.android.kt`) | On-demand capture, `placeWithLayer`, lifecycle release |
| `haze/.../HazeEffectNode.kt` | Source selection/sorting, invalidation, backend selection |
| `haze/.../HazeConfiguredEffectSurface.kt` | `drawInput()`: draws each selected layer at its transform |
| `haze/.../HazeBackdropRenderer.android.kt` | `setBackdropRenderEffect` via reflection, 37.2 gate |
| `haze/.../HazeInputSharing.kt` | Shared offscreen source render |
| `haze/.../HazeEffect.android.kt` | API 31/≤31 forced-invalidation switches |
| `haze-blur/.../BlurVisualEffect.android.kt`, `BlurDelegateSelection.kt` | RenderEffect / RenderScript / scrim selection |
| `haze-blur/.../BlurRenderEffect.android.kt` | Noise texture, fused noise+tint SkSL |
| `haze-blur/.../RenderEffectBlurVisualEffectDelegate.android.kt` | Progressive blur per API level |
| `haze-blur/.../BlurVisualEffect.kt`, `BlurVisualEffectUtils.kt` | `LruCache` of `RenderEffect`s |
| `haze-glass/.../RuntimeShaderGlassDelegate.kt`, `GlassShaders.kt` | Fused glass renderer + AGSL |
| `haze-glass/.../HazeGlassContainer.kt`, `GlassMemberNode.kt`, `GlassClusters.kt`, `GlassMergedField.kt` | Containers, membership, clustering, merged SDF |
| `docs/adr/0003-*`, `0010-*`, `0013-*` | Fused renderer, Backdrop input, containers |
