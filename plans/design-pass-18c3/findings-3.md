# Design Pass 18c3 — Step 3 findings: unrepresentable states and placement of Slide geometry

**Guards retired: 16**, `@Nullable` among them: 3 in item 4, 8 in item 9, 5 in item 10. Item 9 adds two
queries that can answer null.

**Types introduced to carry a runtime invariant: 0.** Two invariants move into an existing type:
`SlideLayout.Glissando` carries the agreement of its values (item 1) and its minimum length (item 2).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. A glissando stores its two end points only

**Decision:** as written, but with no `angle()`. Its only reader is the strip of `HitRegionBuilder`, which needs
the unit direction `(end - start) / length`. `length()` is the one computed value.

**Structure.** `SlideLayout.Glissando` holds `startXSs`, `startYSs`, `endXSs` and `endYSs`. `angle()` and
`length()` are computed from them. `HitRegionBuilder.glissandoStripSs` ends the strip at the stored end
point, and its comment about the walk along the angle goes. The strip itself stays in `HitRegionBuilder`.

**Evidence.**

- The record stores six values (`layout/SlideLayout.java:35-38`). A call can give an angle and a length
  that disagree with the points.
- `HitRegionBuilder.java:328-350` reads the start, the angle and the length. It computes the end again,
  because the two forms are separate. `SlideRenderer.java:291-296` reads the two points.
- The two computed values equal the stored ones: the drawn segment has the direction of the segment
  between the notes (`SlideGeometry.java:95-109`).

### 2. A glissando that is too short cannot be built

**Structure.** `SlideLayout.Glissando` becomes a final class with a private constructor. A private static
factory on it is the one way to build it. The factory takes the two notes' anchors and answers null when
the drawn length is less than the minimum. It stays a case of the sealed `SlideLayout`. This replaces the
word "records" for this case in the decision of findings 2, item 1.

**Evidence.**

- The check is in `SlideGeometry.java:105-107`. The public record constructor accepts any length.
- `ide_find_references` on `songscribe.layout.SlideLayout` shows one construction, `SlideGeometry.java:111`.
  It shows no comparison of two layouts.

**Other structure, and its con.** A record with a check in its compact constructor. The constructor stays
public with four adjacent `double` values that a call can transpose, and the check fails only at run time.

### 3. The anchors move to `SlideLayout.NoteAnchors`, with their factory

**Structure.** `SlideGeometry.NoteAnchors` becomes the nested record `SlideLayout.NoteAnchors`. It is not a
permitted case of `SlideLayout`. `noteAnchorsAt` becomes `NoteAnchors.of(note, elementXSs, beaming)`.
`Beaming` stays a parameter beside the note.

**Evidence.** The record is the input of both slide kinds (`SlideGeometry.java:80-83`, `:115`).
`noteAnchorsAt` answers this record and uses nothing else of `SlideGeometry` (`:60-66`).

**Other structure, and its con.** A top-level `NoteAnchors`. Item 4 then needs a `Glissando` constructor or
factory that the whole package can call, and item 2 no longer holds inside `layout`.

### 4. The source note computes its glissando

**Structure.** `computeGlissando(source, target)` becomes `source.glissandoTo(target)` on `NoteAnchors`. It
calls the private factory of item 2. `target` is not nullable. A caller with no target does not call. One
test of the length, `attachLength - 2 * gap < minimum`, comes before the division. It answers null. That
null stays, because a short glissando is a normal result of the note layout.

**Evidence.**

- Two parameters of the same type can be transposed (`SlideGeometry.java:73-75`). The receiver states the
  direction.
- The null target passes through as a null result (`:76-78`).
- `attachLength <= 2 * gap` (`:91-93`) is inside the minimum test (`:105`), because the minimum is positive.
  It only guards the division, and the one test guards it too.

**Retires:** the `@Nullable` parameter, `target == null`, and `attachLength <= 2 * gap`.

**Other structure, and its con.** `Glissando.between(source, target)`. `between(target, source)` compiles
and draws the line from the wrong edges.

### 5. The fall is a factory on `Fall`

**Structure.** `computeFall(source)` becomes `SlideLayout.Fall.after(source)`. The public record constructor
stays: `Fall` has no value that it must refuse, and `translateXSs` uses it.

**Evidence.** `SlideGeometry.java:114-116`. It has one caller, `LayoutEngine.java:720`.

### 6. The glissando constants move to `Glissando`

**Structure.**

| Today in `SlideGeometry` | On `SlideLayout.Glissando` | Access |
|---|---|---|
| `GLISSANDO_DRAWN_GAP_SS` | `DRAWN_GAP_SS` | private |
| `MIN_RECT_LENGTH_SS` | `MIN_DRAWN_LENGTH_SS` | private |
| `GLISSANDO_MIN_LENGTH_SS` | `RESERVED_LENGTH_SS` | private |
| `MIN_GLISSANDO_RESERVATION_SS` | `MIN_RESERVATION_SS` | public |

The two lengths are different values and stay two constants. One is the shortest line that is drawn. The
other is the length that the spacing reserves.

**Evidence.** `SlideGeometry.java:34-47`. `ide_find_references` on `MIN_GLISSANDO_RESERVATION_SS` answers one
reader, `HorizontalSpacingCalculator.java:826`. `MIN_RECT_LENGTH_SS` and `GLISSANDO_DRAWN_GAP_SS` have no
reader outside the class.

### 7. The fall gap and the room for a fall move to `Fall`

**Structure.** `FALL_GAP_SS` becomes a private constant of `SlideLayout.Fall`. A static
`Fall.reservedWidthSs()` answers the gap plus the advance width of the glyph.
`ElementColumnBuilder.calculateRightExtentInternal` adds it to the right extent of the note.

**Evidence.** `ElementColumnBuilder.java:240-243` builds this sum from a constant of `SlideGeometry` and the
glyph of `Fall`. `Fall` owns the glyph and the origin, which is one gap from the note.

**What stays.** The sum uses the advance width, and the drawn extent is the bbox. The record of this pass
gives that question to pass 18f.

### 8. `SlideGeometry` is deleted

**Structure.** Items 3 to 7 leave it with no member. Delete the class. Remove it from the membership list of
`guides/subsystems/line-layout.md`. The register names it at the lines of pass 18c3 (the row), 18f
(`FALL_GAP_SS`) and 18i (the tie curve type). Correct those names.

**Evidence.** Its members are one record, three operations and five constants
(`SlideGeometry.java:34-116`). Each is placed above. This supersedes items 7 and 8 of findings 2: the two
kinds still start from one set of anchors, which `LayoutEngine` still builds once.

**Other structure, and its con.** Keep `SlideGeometry` as the class that computes. Another top-level class
cannot call a private constructor, so a glissando that is too short can still be built (item 2).

### 9. One owner for the note that a glissando connects to

**Structure.** `StaffElementRun` gets two queries.

- `pitchedNoteAfter(index)` answers the pitched note directly after the element, or null.
  `hasGlissandoWithoutSecondNote` reads it.
- `glissandoTargetAt(sourceIndex)` answers that note, or null when `isSamePitchAsFollower` is true.

`LayoutEngine.calculateSlides` and `SlideRenderer.glissandoLayout` use `glissandoTargetAt`. The preview of a
drag from a grace note (`renderPreviewGlissando`) uses `pitchedNoteAfter`, so it still draws when the two
pitches are the same. The preview toward a grace note's host (`renderPreviewGlissandoToPreviewElement`)
takes the preview note and reads neither query. `LayoutEngine.slideTargetAnchors` and
`SlideRenderer.targetAnchors` are deleted.

What the app draws changes only in the case of the question below. If the answer is to keep the glissando,
`pitchedNoteAfter` is instead `noteAfter`, which also answers a grace note, and
`hasGlissandoWithoutSecondNote` keeps its own test.

**Evidence.**

- The rule is written in `LayoutEngine.slideTargetAnchors` (`:754-770`) and `SlideRenderer.targetAnchors`
  (`:250-264`). The same-pitch test is at `LayoutEngine.java:727` and `SlideRenderer.java:115`.
- Both copies accept any `NoteElement`, a grace note included. `StaffElementRun.java:256-261` accepts only a
  pitched note.
- The drag preview runs only while the next element is a pitched note
  (`GraceModeManager.hasEligibleHostNote`), so `pitchedNoteAfter` draws there what is drawn today.
- `RangeQueries.glissandoSourceIndex` and `HorizontalSpacingCalculator.glissandoReservationFloorSs` do not
  change. The first also tests the source for the action. The second reads columns, not a run.

**Retires:** the same-pitch test of `calculateSlides` and of `renderSlide`, and the `@Nullable` result, the
bounds test and the type test of each of the two deleted methods.

**What stays.** `slideNoteAnchors` and `SlideRenderer.noteAnchors`. Each is the one place that reads the X of
a note in its own source: the columns, or the layout result plus the preview shift. The shared part is the
call of `NoteAnchors.of`.

### 10. Dead guards of the renderer

**Decision:** as written, but the two preview methods read the source with `line.noteAt(sourceIndex)`, which throws
for an element that is not a note, and not with a cast. They keep the index as the one statement of the source,
because `Beaming.of` and `pitchedNoteAfter` need it. `determineSlideColor` becomes private: it has one reader.

**Deletion.**

- `renderSlide` becomes private and takes the note's index. It holds the one test that the element is a note
  with a slide. The second test in `renderSlidesFromLine` or `renderSlide` goes.
- `renderPreviewGlissando` and `renderPreviewGlissandoToPreviewElement` delete `!line.hasIndex(sourceIndex)`
  and the `instanceof` return. They cast the element to `NoteElement`.

**Evidence.**

- `ide_find_references` on `SlideRenderer#renderSlide` answers one caller, `SlideRenderer.java:74`, which has
  tested the note and its slide. So `slide == null` (`:89-91`) is never true.
- `LineRenderer.renderPendingConnectGlissando` passes the index of the waiting grace note.
  `GraceGlissandoPreviewOverlay` passes `AwaitingHost.index()`, which is that note too. Both are on the line.

**Retires:** 5 guards (`:89-91`, `:164-170` twice, `:194-197` twice).

### 11. The renderer methods lose their extra parameters

**Structure.** `renderSlide` and `renderPreviewGlissandoToPreviewElement` drop `line`, and read
`invariants.requireCurrentLine()`. The second takes the target's `NoteAnchors` in place of the preview
element and its X. `GraceGlissandoPreviewOverlay` builds them with `Beaming.UNBEAMED`. The register line of
pass 18f that names `SlideRenderer` as the caller that states `UNBEAMED` then names the overlay.

**Evidence.** The methods have six parameters (`SlideRenderer.java:79-86`, `:186-193`), and the rule is four.
`LineRenderer.buildInvariants` sets the current line to the line of the component, which the overlay also
passes. `renderSlide` then has four parameters, and so does the preview method.

### 12. What stays: the other guards and `@Nullable` values

| Where | What | Why it stays |
|---|---|---|
| `NoteElement.getSlide` | `@Nullable` | A note can have no slide. |
| `LayoutResult.getSlideLayout` | `@Nullable` | A note can have no slide, or a glissando that is not drawn. |
| `LayoutEngine.calculateSlides` | note type, `slide == null` | They select the notes with a slide from the whole line. |
| `LayoutEngine.calculateSlides` | `glissando != null` | A short glissando is normal (item 4). |
| `HitRegionBuilder.addSlides` | note type, `slideLayout == null` | The same two reasons. |
| `SlideRenderer.renderSlide` | `instanceof SlideLayout.Fall` | It narrows the nullable layout result. |
| `SlideRenderer.glissandoLayout` | `@Nullable` result, `instanceof Glissando` | The same. |
| `SlideRenderer.previewShiftSs` | `previewShift != null` | A frame can have no insert preview. |
| `SlideRenderer.drawGlissandoIfDrawable` | `glissando != null` | Item 4. Its `target` parameter stops being nullable, and its callers test the query of item 9. |
| `HorizontalSpacingCalculator.glissandoReservationFloorSs` | glissando and pitched-note test | It is the case of two columns that have no glissando between them. |
| `GraceGlissandoPreviewOverlay.getInkBoundsSs` | five null tests | Each is a state of the pointer or of the layout in which no preview shows. |

The `@Nullable` target of `drawGlissandoIfDrawable` is not in the count of 16: the null test moves to its
callers.

## Questions for the user

**Decision:** the user chose to hide the glissando. `pitchedNoteAfter` is the one rule for the screen and for the
song.

**A grace note placed between the two notes of a glissando.** A line has a glissando from note A to note B.
The user picks the grace note and puts it between A and B. While the grace note waits for its main note, the
app draws the glissando from A to the grace note, when the two are far enough apart. When the pair is placed,
the glissando of A is removed. If the user cancels, the glissando goes to B again. The app states that a
glissando leads to the pitched note directly after its first note, but it draws this waiting state anyway.

What should the user see while the grace note waits?

- **The glissando is hidden.** It comes back on cancel. The screen shows what placing the pair will do. The
  glissando disappears before the user has confirmed anything.
- **The glissando goes to the grace note**, as today. The user still sees that A has a glissando. It shows a
  connection that the app never keeps.

The first answer makes `pitchedNoteAfter` of item 9 the one rule for the screen and for the song. The second
needs `noteAfter` for the screen, beside the song's own rule.
