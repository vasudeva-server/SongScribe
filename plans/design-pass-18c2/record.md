# Design Pass — Note geometry

Run by `/design-pass 18c2` — register row `18c2`, *Note geometry*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/Beaming.java`
- `src/main/java/songscribe/layout/StemGeometry.java`
- `src/main/java/songscribe/layout/AccidentalGeometry.java`
- `src/main/java/songscribe/layout/DotGeometry.java`
- `src/main/java/songscribe/layout/NoteGeometry.java`

Step 2 deleted `ElementSeat` and `NoteColumnGeometry`. The members that steps 2 and 3 added or changed
in other files (`git diff be4a5d0a2 HEAD -- src`) belong to the target too.

Tests:

- `src/test/java/songscribe/layout/StemGeometryTest.java`

The register's row states: `NoteGeometry.centeredOverNotehead` (`NoteGeometry.java:121`) stays,
taking `Footprint` and `ElementAtColumn`, until 18n moves it; 18c2 does not move it.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Note geometry*: the seven production types and `StemGeometryTest`. No order to fix, and no open ownership question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds. When a step completes, delete every note that no later step acts on. A finding
for a later step goes in *Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

1. What is drawn for a grace note today is an ordinary `noteheadBlack` at a reduced font size, not
   `noteheadBlackSmall` — so Bravura's `noteheadBlackSmall` stem anchors do not belong to the glyph the
   notehead actually uses. The open question is whether grace notes should be drawn with
   `noteheadBlackSmall` at all, which is a change to the notehead, its flag and its accidentals
   together, not a one-line fix. The grace stem anchor is derived by scaling in two places,
   `StemGeometry.GRACE_STEM_UP_SE` and `ElementType.computeGraceNoteBoundsSs`, with nothing making them
   agree. `StemmedNotehead.BLACK_SMALL` and `SMuFLGlyph.NOTEHEAD_BLACK_SMALL` are deleted, so re-adding
   them is part of that future change rather than a prerequisite for it.
2. `NoteGeometry.getLedgerLineBaseExtentSs` and `getLedgerLineExtentSs` have no caller in either tree;
   only a Javadoc `{@link}` in `NoteGeometry` names them. Dead.
3. Note geometry owns a note's note-local horizontal extent: the notehead, its accidentals and its
   dots. Today `NoteColumnGeometry.glissandoAttachExtentSs` / `extentSs` and
   `ElementColumnBuilder.calculateLeftExtentSs` / `calculateRightExtentInternal` (18f) each compute it.
   The dots are already shared through `DotGeometry.dotsRightExtentSs`; the accidental left edge is
   written twice (`ElementColumnBuilder.java:188-191` against `NoteColumnGeometry.java:51-57`). Step 2
   decides which type holds the extent. The column extent adds the flag and the fall reservation, the
   slide extent adds the stem, so the shared type gives parts, not two totals. Settled at the map of
   pass 18c.
4. **Step 2.** `ElementSeat` is a type switch over `StaffElement` subtypes. `RestElement` and
   `BreathMarkElement` already expose `seatSp()`, so the seat can be a method on `StaffElement`.
5. **Step 2.** `NoteGeometry.getNoteheadXOffsetSs` always returns 0 and carries `@SuppressWarnings`. Its
   parameters are unused.
6. **Step 3.** `NoteColumnGeometry` holds the nested record `ColumnExtent`.
7. **Step 5.** Only `StemGeometry` has a test (`layout/StemGeometryTest`). `DotGeometry`,
   `AccidentalGeometry`, `NoteGeometry`, `Beaming`, `ElementSeat` and `NoteColumnGeometry` have none.
8. `Footprint` (`layout/Footprint.java:28`) is absolute on the line; `CollisionRegion`
   (`layout/CollisionRegion.java:27`) is an offset from its mark's top-left corner. Do not merge them,
   and do not make `CollisionRegion` a `BBox`. Settled at pass 18c1; the register holds the full text
   for 18g, 18i, 18l and 18n.
9. The components of `Footprint` and `CollisionRegion` stay bare `double`s with the `Ss` suffix, and the
   operations that build one from another value are on the records. Do not reopen it for a call site that
   transposes two arguments. Settled at pass 18c1; the register holds the full text for 18g, 18i, 18l
   and 18n.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis. Harvested to the register at step 9, before this file is
deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.

`DotGeometry.dotRow(NoteElement, Beaming)` and `DotGeometry.dotRow(RestElement)`

  Proposing: when a note or a rest has two or more dots, each dot is to the right of the one
  before it, with space between them.

  Today: the dots are spaced two dot widths apart, so the proposal is a description.

  Also defensible: no promise, which leaves the spacing of the dots free to change, even to dots
  that touch. I favor the promise because touching dots cannot be counted at a glance.

  Not settled: no line in this record settles the spacing of dots.

`DotGeometry.dotRow(RestElement)`

  Proposing: the first dot of a rest does not overlap the rest.

  Today: the first dot starts a fixed gap after the width of the rest, so the proposal is a
  description.

  Also defensible: a dot tucked into the hollow of a short rest's shape, which would be narrower
  and would overlap the rest's outline box. I favor the clear dot because the code places it so.

  Not settled: no line in this record settles where the dot of a rest stands.

`LayoutHitTester.previewXSs` and `LayoutHitTester.insertionMarkerXSs`

  Proposing: after the last element of a line that has room to spare, the preview and the paste
  marker show the place where the layout puts the element once it is in the line.

  Today: both use the spacing that the layout uses, so the proposal is a description.

  Also defensible: a fixed distance after the last element, which would be simpler, but the element
  would jump sideways after the click. I favor the promise because the preview shows the result of
  the click.

  Not settled: no line in this record settles where the preview or the paste marker stands.

`LayoutHitTester.previewXSs` and `LayoutHitTester.insertionMarkerXSs`

  Proposing: when the element does not fit after the last element, it is centered in the room
  between the last element and the final barline, or the end of the staff when the line has none.

  Today: the element is centered there, so the proposal is a description.

  Also defensible: the element pinned against the final barline or the end of the staff. I favor the
  center because an element against the boundary looks attached to it.

  Not settled: no line in this record settles where the preview stands on a full line.
