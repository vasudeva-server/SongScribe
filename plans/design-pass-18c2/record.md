# Design Pass — Note geometry

Run by `/design-pass 18c2` — register row `18c2`, *Note geometry*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/Beaming.java`
- `src/main/java/songscribe/layout/StemGeometry.java`
- `src/main/java/songscribe/layout/AccidentalGeometry.java`
- `src/main/java/songscribe/layout/DotGeometry.java`
- `src/main/java/songscribe/layout/NoteGeometry.java`
- `src/main/java/songscribe/layout/ElementSeat.java`
- `src/main/java/songscribe/layout/NoteColumnGeometry.java`

Tests:

- `src/test/java/songscribe/layout/StemGeometryTest.java`

The register's row states: `NoteGeometry.centeredOverNotehead` (`NoteGeometry.java:121`) stays,
taking `Footprint` and `ElementAtColumn`, until 18n moves it; 18c2 does not move it.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Note geometry*: the seven production types and `StemGeometryTest`. No order to fix, and no open ownership question. |
| 2 Class design | ✅ | ✅ | — | For the report of step 9: the ledger lines of a grace note were sized from the full-size head (`NoteGeometry.getLedgerLineGeometry`); they now come from `NoteElement.headBBoxSs`. |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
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

- **→ Step 3.** `ui/renderer/RestRenderer.java:73-85` places the augmentation dots of a rest itself, and
  `layout/ElementColumnBuilder.java:222-224` gives a rest only its glyph width. No space reserved for
  those dots was found. `DotGeometry` should own both.
- **→ Step 3.** `layout/LayoutEngine.java:856` derives the dot row from `DOT_ON_LINE_Y_SHIFT_SS`, and
  repeats what `DotGeometry.forEachDotPosition` knows.
- **→ Step 3.** The `direction` parameter of `DotGeometry.firstDotXSs` / `forEachDotPosition` /
  `dotsRightExtentSs` and of `StemGeometry.flagBBoxLocalSs`, `computeBaseStem`, `unbeamedStemLengthSs`
  is the note's own direction at every caller, and can disagree with the note. Only `stemCenterXSs` takes
  the beam's (`LayoutEngine.java:367,455`).
- **→ Step 3.** `NoteGeometry.noteStaffPositionToCoordinateSs(int, double)` (`NoteGeometry.java:26`) takes
  an unwrapped `StaffPosition` at each caller (`ElementHitGeometry.java:55`, `SlideGeometry.java:86`,
  `StaffElementRenderer.java:121`, `RenderingUtils.java:197`) and repeats `StaffPosition.toSs()`.
- **→ Step 3.** `Beaming.of(line.spanRegistry().findBeamJoining(index))` is written at
  `LayoutEngine.java:755`, `StaffElementRenderer.java:382` and `SlideRenderer.java:275`.
- **→ Step 3.** `NoteGeometry.noteNeedsLedgerLines` (`:71`) and `getNoteheadCenterXSs` (`:106`) are
  pass-throughs with one caller each.
- **→ Step 3.** `AccidentalGeometry.getAccidentalWidthSs` returns 0 for "no accidental" (`:29-31`);
  `AccidentalTables` indexes arrays by `ordinal()` (`:33,63`).
- **→ Step 3.** `StaffElementRenderer.java:159` draws no dots for a grace note, but
  `DotGeometry.dotsRightExtentSs` reserves them.
- **→ Step 3.** `DotGeometry.firstDotXSs` and `StemGeometry.forcedShorteningSs` are public with only
  in-class callers. Step 5 also reads this.
- **→ Step 3.** `ElementType.computeStemmedNoteBoundsSs` and `computeGraceNoteBoundsSs` put the right
  edge of a flag at `stemUpX + flag.rightSs`; `StemGeometry.java:151` puts it at
  `stemUpX - thickness + flag.leftSs + width`. They differ by 0.12 ss, so `getFullElementWidthSs`
  disagrees with the flag box.
- **→ Step 7b.** The visual gate covers the small grace head with its stem, flag and ledger lines, and
  the narrower space that a grace accidental reserves.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
