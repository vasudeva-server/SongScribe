# Design pass 19a, step 2 — class design: findings

Paths are relative to `src/main/java/songscribe/`. Line numbers are 1-based.

Two queries are cited by name below.

- **Q-save**: `ide_find_references` on `songscribe.util.GraphicsState#save`, whole project. It
  answered 47 usages, all in production code, and every one is the resource of a
  try-with-resources (`try (var _ = GraphicsState.save(`).
- **Q-state**: `ide_search_text`, regex, context `code`, over `util/GraphicUtils.java`,
  `ui/renderer/**`, `ui/component/score/**`, `ui/component/ScoreView.java` and
  `ui/dialog/SongSettingsAttributionTab.java`, for `GraphicsState.save`, every `Graphics2D` state
  setter (`setColor`, `setPaint`, `setStroke`, `setFont`, `setTransform`, `transform`, `translate`,
  `scale`, `rotate`, `shear`, `setClip`, `clip`, `clipRect`, `setRenderingHint(s)`,
  `addRenderingHints`, `setComposite`, `setBackground`), `create(` and `dispose(`. It answered 201
  matches.

## Decisions

### D1. What the type is: a scope that restores named properties, or a child graphics context

**Decision:** neither A nor B. The scope always saves and restores the whole paint state on the
caller's `g2`, with no property list. `GraphicsState.save(g2)` holds the paint, the font, the stroke
and the transform in four final, non-null fields. `Property`, the varargs, the mask, `has` and every
`@Nullable` field are deleted. The scope reads `getPaint` and writes `setPaint`. `close` sets the
transform only when `g2.getTransform()` differs from the saved one, because `SunGraphics2D.setTransform`
always drops the cached font data. The clip is not in this state, because `setClip` transforms the
shape and validates the composite clip at each call. It has its own small final scope,
`ClipScope.narrow(g2, shape)`, which saves the transform and the clip, calls `g2.clip(shape)`, and
on close restores the transform and then the clip. No block leaves one of the four properties changed on
purpose (Q-state, run again by the advisor).

The app has two structures for one concept, *a bounded piece of painting that leaves the
`Graphics2D` as it found it*:

- `GraphicsState.save(g2, properties…)` at 47 sites (Q-save): the block changes the caller's own
  `g2`, and `close` puts back the properties that the call named.
- `g.create()` with `dispose()` in a `finally`, at one site,
  `ui/component/score/LineOverlayComponent.java:255-269`: the block changes a copy, and the
  caller's graphics is never touched.

`ui/renderer/RecordingGraphics2D` supports both. Every state method goes to its delegate (lines
535-712), and `create()` (line 522-524) returns a child that shares the accumulator and has its own
copy of the delegate's state.

**A. The scope restores named properties on the caller's `g2`** (today's structure, with the
confirmations below applied).

- Pro: a callee draws on the one `g2` that every signature already passes, so state that a caller
  set for it is the state it draws in. `ui/component/score/LineRenderer.java:193-204` sets a color
  that `StaffElementRenderer.renderNote` (`ui/renderer/StaffElementRenderer.java:91-93`) inherits on
  purpose.
- Con: the property list and the block are written separately, and nothing ties them. A
  `g2.setStroke(…)` added to the block at `ui/renderer/TrillRenderer.java:68`, which saves only
  `COLOR`, compiles, and the stroke stays set for every renderer that paints after it on that line.
  Q-state shows that no site has this fault today: each setter call inside a block names a property
  that the block saved. Step 3 decides whether a form of A can remove this con. A form in which the
  scope itself makes the change still leaves the direct call `g2.setStroke(…)` compiling.

**B. The scope is a child context**: a small `AutoCloseable` that holds `(Graphics2D) g2.create()`,
hands it to the block, and disposes it on close. `Property`, the mask, the seven `@Nullable` fields
and `has` are deleted, and `LineOverlayComponent.java:255-269` uses the same type.

- Pro: every property is restored, with no list to keep in step with the block. The con of A, and
  the two step-3 findings in the record about the mask and the nullable fields, have nothing left
  to apply to. C3 below has nothing left to apply to either.
- Con: each block has two graphics in reach, the parameter `g2` and the child. A call on the wrong
  one compiles at each of the 47 sites. A setter called on the outer `g2` leaves the outer state
  changed for good, and the block's own drawing, on the child, does not get it. A helper handed the
  outer one, such as `RenderingUtils.applyDecorationColor(g2, …)`
  (`ui/renderer/RenderingUtils.java:142-150`, called inside the blocks at
  `FermataRenderer.java:66`, `ArticulationRenderer.java:63` and `DynamicMarkingRenderer.java:57`),
  does the same.
- Con: `Graphics.create()` makes a new graphics object for each scope, where A makes one
  `GraphicsState`. Scopes are opened for each note on every paint:
  `ui/renderer/StaffElementRenderer.java` opens four (lines 93, 131, 270, 306), and
  `RenderingUtils.drawBravuraGlyph` (`ui/renderer/RenderingUtils.java:176`) opens one for each
  glyph. In `RecordingGraphics2D.create()` each scope makes a wrapper and a copy of the delegate.
  The effect on paint time is not measured.
- Not established: which `Graphics2D` classes reach the renderers besides Swing's and
  `RecordingGraphics2D`. That was not in the places this step read, and B depends on `create()` of
  each one.

Leaning to A, because the fault that B permits is at every site and the fault that A permits is
ruled out today by Q-state, but both cons are real.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

C1, C3, C5, C6 and C7 hold under structure A of D1. Under B the code they name is deleted or
replaced, as D1 states. C2 and C4 hold under either.

### C1. Dead members: `Property.ANTIALIASING` and `Property.STROKE_CONTROL`

**Decision:** the whole enum `Property` is deleted, per D1, with the two hint fields and the
`RenderingHints` import.

Delete both constants (`util/GraphicsState.java:41-42`), the fields `antialiasing` and
`strokeControl` (lines 52-53), their branches in `save` (lines 89-95) and in `close` (lines
111-117), and the `RenderingHints` import.

Evidence: `ide_find_references` on `songscribe.util.GraphicsState.Property#ANTIALIASING` answered
two code usages, lines 89 and 115 of `GraphicsState.java`. The same query on `#STROKE_CONTROL`
answered two, lines 93 and 111. No caller passes either one.

The other structure is to keep them and restore hints where hints are set. It is ruled out: no
site sets a hint for a bounded block. `ide_find_references` on
`songscribe.util.GraphicUtils#setRenderingHints` answered nine call sites, and each sets the hints
on a context for the rest of that context's life (`ScoreComponent.java:263`, `TitlePreview.java:67`,
`LineOverlayComponent.java:258`, `PreviewElementOverlay.java:176`,
`GraceGlissandoPreviewOverlay.java:75`, `SongSettingsAttributionTab.java:603`, and three outside
the named packages). The two constants also cover two of the four hints that
`GraphicUtils.setRenderingHints` sets (`util/GraphicUtils.java:201-222`), so a block that saved
both would still not restore what that method changed.

### C2. Defect: `GraphicUtils.drawRoundedLine` saves and restores the transform by hand

**Decision:** the fix uses `GraphicsState.save(g2)`.

`util/GraphicUtils.java:293-297` reads `g2.getTransform()`, translates, rotates, fills, and calls
`g2.setTransform(savedTransform)`. This is the concept of the type with no use of the type, in the
class whose next method, `drawPath`, uses it (line 327). The restore is also skipped when `fill`
throws.

Fix: the three statements between the read and the restore go into
`try (var _ = GraphicsState.save(g2, GraphicsState.Property.TRANSFORM))`, and the local
`savedTransform` and the `setTransform` call are deleted.

Evidence: Q-state. This is the only `getTransform()` paired with a `setTransform` in the named
places outside `GraphicsState` and the delegation of `RecordingGraphics2D`.

### C3. Defect: `close` restores the clip before the transform

**Decision:** `ClipScope.close` holds the order: the transform first, then the clip.

`util/GraphicsState.java:106-120` calls `g2.setClip(clip)` and only then
`g2.setTransform(transform)`. `Graphics.getClip` answers in the user space that is current at the
call, and `setClip` reads its argument in the user space that is current at the call. A block that
saves `CLIP` and `TRANSFORM` and changes the transform therefore gets its saved clip applied
through the changed transform, and the clip that is left is in the wrong place.

No caller reaches it today: the one block that saves `CLIP`,
`ui/renderer/BeamGroupRenderer.java:260`, does not save `TRANSFORM` (`ide_find_references` on
`Property#CLIP` answered that one call site).

Fix: `close` restores `TRANSFORM` first, then `CLIP`. The order of the other properties does not
matter, because no one of them is read through another.

### C4. Defect: `BeamGroupRenderer` replaces the clip where it must narrow it

**Decision:** `drawBeam` opens `ClipScope.narrow(g2, clipSs)` only for a partial beam, and both paths
call one extracted method that fills and strokes the beam. No site calls `setClip`.

`ui/renderer/BeamGroupRenderer.java:271` calls `g2.setClip(clipSs)` to cut a partial beam down to
its stub. `setClip` discards the clip that was there, which on screen is the region Swing asked the
line to repaint. The stub is then painted even where it lies outside that region. An overlay that
sits over the stub is a sibling that paints over the line (`ui/component/ScoreView.java:397-400`),
and Swing does not repaint it outside the region, so the stub lands on top of it.

Fix: `g2.clip(clipSs)`, which intersects. The block keeps `CLIP` in its `save` call, and `close`
puts the first clip back as it does now.

This is in row 19c's package. The change has no con now: it is one call inside a block whose
`save` call does not change.

### C5. What stays: `LineOverlayComponent` keeps `create()` and `dispose()`

`ui/component/score/LineOverlayComponent.java:255-269` paints on a copy of the graphics Swing gave
it, sets the hints, the translation and the scale on the copy, and disposes it. It is not moved to
`GraphicsState`.

Reason: the block must hand back every property, the four hints included, and after C1 no
`Property` names a hint. The copy restores all of them. The other structure,
`GraphicsState.save(g2, TRANSFORM)` with the hints set in place, leaves the hints changed on the
graphics that Swing goes on to use after `paintComponent` returns.

### C6. What varies, and what is not abstracted

**Decision:** nothing varies between the sites, so `GraphicsState` is one final class with no enum, no
interface and no subclass. `ClipScope` is a second type, because its state and its restore order differ.

One thing varies between the 47 sites: which properties the block restores. Q-save shows eleven
combinations of five properties: `COLOR`, `FONT`, `STROKE` and `TRANSFORM` each alone; `COLOR`
with `FONT`, with `STROKE`, and with `TRANSFORM`; `TRANSFORM` with `FONT`; `COLOR`, `FONT` and
`TRANSFORM`; `COLOR`, `STROKE` and `TRANSFORM`; and `CLIP`, `COLOR` and `STROKE`.

`Property` stays one enum of those five, nested in `GraphicsState`, and `GraphicsState` stays one
final class with no interface and no subclass. A type for each property, or a type for each
combination, is not introduced: nothing but `save` and `close` reads a property, and no site
passes a combination to another site.

### C7. The owner of the invariant *a block restores each property that it changes*

**Decision:** the owner is `GraphicsState`, and D1 gives the form. The invariant is: a block leaves the
paint, the font, the stroke and the transform as it found them. Hints, composite, background and XOR
mode are not restored, and no block sets one.

No type carries it today: the caller writes the list at `save`, and writes the changes in the
block (the con of A in D1). The owner is `GraphicsState`, not the 47 callers. Step 3 decides the
form.

Evidence that no site breaks it today: Q-state. Every setter call that lies inside a `save` block
names a property in that block's list. The setter calls outside every block are
`RenderingUtils.applyDecorationColor` (`ui/renderer/RenderingUtils.java:149`), whose three callers
call it inside a block that saves `COLOR`; `GraphicUtils.drawRoundedLine` (C2);
`LineOverlayComponent.paintComponent` (C5); `GraphicUtils.setRenderingHints` (C1); and the
delegation and `reset` of `RecordingGraphics2D`.
