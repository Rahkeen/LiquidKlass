# Liquid Expressive: what makes the glass feel good

What makes `GlassMediaControls` feel good, written down so new components
can reuse it. The media controls are the reference. `GlassHorizontalFloatingToolbar`
and `GlassButtonGroup` use earlier versions of the same ideas.

The material idea in one line: **M3 Expressive's shapes, color roles and
spring motion, rendered as one liquid glass surface that gets gooey while it
moves and goes crisp when it rests.**

---

## The principles

### 1. One surface, many shapes

Every piece of a component lives in one `GlassGroup`. They render as a
single smooth-union SDF, not as separate cards. That's why buttons can melt
into each other at all. Merging isn't a separate effect added on top: it comes
from distance plus merge radius.

- Two shapes `gap` apart only bridge once the merge radius passes `2 * gap`.
  Size merge radii against the resting gap (e.g. `PressMergeRadius = 18dp`
  for an 8dp gap).
- Hidden pieces don't disappear: they're **tucked behind** the main shape (the
  main shape is placed last, so it's on top for touches), and they come out
  from its edge. Things come *out of* the glass, they don't fade in next to it.

### 2. Gooey in motion, crisp at rest

Merge radius is always animated and is almost always **0 at rest**. It only
grows while something is happening:

- **Travel:** `travel = 4 * t * (1 - t)`. A bell curve over the travel
  progress that peaks mid-flight and is 0 at both ends. Shapes bridge as they
  leave and pinch off before they settle. (`TravelMergeRadius = 40dp`)
- **Squeeze:** `merge = pressMergeRadius * (press - shove) * growth / gap`.
  Shapes merge only while one press is ahead of its neighbors moving out of
  the way. Once they catch up, the bridge snaps.

A resting component should read as distinct, tidy M3 shapes. The goo is a
transition state, not a style.

### 3. Lead and lag: two springs, one gesture

The finger drives an **actor** on a stiffer spring. Everything it affects
(**reactors**) follows on a **softer, bouncier** spring:

| Role | Spec |
|---|---|
| Actor (pressed button) | `motionScheme.slowSpatialSpec()` |
| Reactors (neighbors) | `spring(stiffness = 60f, dampingRatio = 0.45f)` |

The gap between the two springs is what you feel. The actor grows into the
gap before the neighbors move, so the shapes overlap and blob. Then the
neighbors get pushed clear, overshoot, and bounce back on release. Total width
stays the same: growth comes out of the gaps first, then out of the neighbors.

### 4. Choreograph sub-phases from one driver

Don't run separate timers for each sub-animation. Drive the whole transition
from **one spring value** (`expansion`) and remap ranges off it:

```kotlin
val collapse = 1f - expansion
val shrink   = ((collapse - ShrinkDelay) / (1f - ShrinkDelay)).coerceIn(0f, 1f)  // ShrinkDelay = 0.35
val iconAlpha = (1f - collapse / IconFadeEnd).coerceIn(0f, 1f)                   // IconFadeEnd = 0.2
val travel   = (4f * expansion * collapse).coerceIn(0f, 1f)
```

This gives a fixed order that stays in sync even when interrupted halfway:

1. **Content leaves first.** Icons fade out in the first 20%, before any
   blobbing. Coming back, they fade in only after the containers have pinched
   off.
2. **Shapes travel at full size.** For the first 35% of the collapse they
   slide without shrinking, so they're still big enough to blob into the
   target when they arrive.
3. **Then shrink away** (`glass(scale = 1 - shrink)`) behind the main shape.

### 5. Playful going out, calm coming in

Use different springs for each direction:

| Direction | Spring |
|---|---|
| Out / expand | `DampingRatioLowBouncy`, `StiffnessLow`: flings past its spot, settles back |
| In / collapse | `DampingRatioNoBouncy`, `StiffnessLow`: slides in and merges smoothly |

Always set `visibilityThreshold = 0.0001f` on progress springs so the tail
doesn't snap.

### 6. Shape morph is the press indication

No ripples (`indication = null`). Pressing is shown by the glass itself:

- **Every pressed shape morphs to the same small-cornered rect**
  (`PressedCorner = 16dp`) from its resting shape (pill or rounded rect).
- It **grows** (`SidePressGrowth = 12dp`, `PlayPressGrowth = 24dp`), taking the
  space from its neighbors (principle 3).
- It **reaches out** to merge with its neighbors (principle 2).
- Corners use `motionScheme.fastSpatialSpec()`. The shape changes faster
  than the size, so it reads as a squish.

State changes are morphs too: the play button is a pill while paused and a
24dp rounded rect while playing.

### 7. Every tap gets the full bump

`PressSpring`: on release, wait until `press > 0.75` before animating back.
A quick tap still plays almost the whole press. Launch the press animations
in the effect's scope so a release doesn't cancel them; the release waits,
then takes over.

### 8. Overshoot is part of the effect: clamp only what has to be

- Clamp press values at 0 (`coerceAtLeast(0f)`). Only pressing can take space.
- **Don't** clamp the reactor springs. Their dip below 0 on release is the
  neighbors bouncing back past their resting size.
- Let `expansion` go past 1. It flings the side buttons a bit further out.
- Corner radius springs can undershoot below 0. The shader clamps them, so
  don't worry about it.

### 9. Animate in layout, not composition

Read the `Animatable`s only in `measure` / `layout` / draw lambdas. A press
then re-lays out the row without recomposing it. The component's own size
changes as it animates (it gets wider as buttons fly out), so a centered or
aligned parent keeps it in place without extra work.

### 10. Color: M3 roles tinting glass

- Container colors become the **glass tint** (`TintAlpha = 0.75`). Content
  colors draw on top. There's no `Surface`, so provide `LocalContentColor`
  yourself.
- Changing state switches roles (e.g. `secondaryContainer → tertiaryContainer`
  on play) using `motionScheme.defaultEffectsSpec()`.
- Icon swaps use `Crossfade` with `fastEffectsSpec()`.
- Re-themes by seed color and light/dark like any other M3 component.

---

## Motion spec cheat sheet

| What | Spec |
|---|---|
| Press growth (actor) | `slowSpatialSpec` |
| Neighbor shove (reactor) | `spring(stiffness = 60f, damping = 0.45f)` |
| Corner morph | `fastSpatialSpec` |
| Expand (out) | `spring(LowBouncy, StiffnessLow)` |
| Collapse (in) | `spring(NoBouncy, StiffnessLow)` |
| Tint / content color | `defaultEffectsSpec` |
| Icon swap | `Crossfade(fastEffectsSpec)` |
| Shrink delay | 35% of collapse |
| Icon fade window | first 20% of collapse / last 20% of expand |
| Travel merge | `TravelMergeRadius * 4t(1-t)` |
| Press merge | `PressMergeRadius * clamp((press - shove) * growth / gap)` |
| Press-and-release threshold | 0.75 |

## Checklist for a new component

- [ ] All shapes in one `GlassGroup` (≤ `MAX_GLASS_SHAPES`, currently 6)
- [ ] Hidden pieces tucked *behind* the main shape and coming out of it
- [ ] Merge radius 0 at rest, driven by travel (bell curve) and/or squeeze (lag)
- [ ] Resting merge radius < 2 × resting gap, so neighbors don't fuse
- [ ] Press = shape morph to `PressedCorner` + growth + reach. No ripple.
- [ ] Actor/reactor spring pair for anything a press pushes around
- [ ] One `expansion` driver with remapped sub-phases (content fade → travel → shrink)
- [ ] Bouncy out, no-bounce in
- [ ] `PressSpring` 0.75 threshold
- [ ] Animatables read in layout/draw only
- [ ] M3 color roles as tints, content colors on top, all knobs in `…Defaults`
