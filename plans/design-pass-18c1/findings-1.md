# Findings — step 1, Map the row

## Decisions

### 1. Where `Footprint` and `CollisionRegion` live

`guides/subsystems/vertical-stacking.md:12-13` lists both as members of Vertical stacking. Every
consumer is in `layout/stacking` or `StaffExtents` (rows 18l and 18n); the producers outside this row
are `DynamicGeometry` (18i), `EndingBracketGeometry` (18i) and `MetronomeContent` (18g).
`NoteGeometry.centeredOverNotehead` (`NoteGeometry.java:121`) is the only producer in this row.

- **A. They stay in this row**, as the first system with `ElementSeat` and `ElementAtColumn`. Pro: this
  row precedes every consumer and producer, so the order needs no exception. Con: the vertical-stacking
  guide's membership lists two types that this row reviews, and `Footprint` and `CollisionRegion` have
  no behavior a pass over them can improve beyond the record itself.
- **B. They leave this row** for row 18l (Skyline), where `StaffExtents` takes `Footprint` as an
  argument (`StaffExtents.java:168,218`). Pro: the guide and the pass agree; `CollisionRegion` is
  reviewed with `StackingLayer.stackAboveWithRegions`, its only reader. Con: `NoteGeometry` imports
  `Footprint` (`NoteGeometry.java:121`), so 18c would take a type from a later row unless decision 2
  also moves `centeredOverNotehead`.

**Decision:** A, narrowed: `Footprint` and `CollisionRegion` stay in 18c as a system of their own,
taken first. A's cons break nothing. B has a real con: Typeset content (18g) and Span geometry (18i)
would take types from Skyline (18l), which comes after them (`MetronomeContent.java:57`,
`DynamicGeometry.java:53`, `EndingBracketGeometry.java:192`).

### 2. Where "centered over the notehead" lives

`NoteGeometry.getNoteheadCenterXSs`, `centeredOffsetSs` and `centeredOverNotehead` (`NoteGeometry.java`
:105-123) place a decoration over a note. Callers of `centeredOverNotehead`: `NoteAttachedStacker`
:442, :474, :524 only (`ide_find_references`). `ElementAtColumn` has two users, `NoteGeometry` and
`NoteAttachedStacker`, so it exists for this operation alone.

- **A. They stay in `NoteGeometry`** with `ElementAtColumn`. Pro: the notehead center is a fact about a
  note's glyph, and `getNoteheadCenterXSs` is used beside it. Con: the note-geometry system takes
  `Footprint` and `ElementAtColumn` from the placement types, so the order is fixed (placement first)
  and `NoteGeometry` depends on a stacking vocabulary type.
- **B. `centeredOverNotehead` and `ElementAtColumn` move to `NoteAttachedStacker`'s package** (18n),
  leaving `getNoteheadCenterXSs`/`centeredOffsetSs` in `NoteGeometry`. Pro: `NoteGeometry` no longer
  depends on `Footprint`; the only caller owns the operation. Con: a dynamic (18i) and an articulation
  then reach the same centering through two different types, unless `DynamicGeometry` also calls
  `centeredOffsetSs` (to be checked by 18i).

**Decision:** B, carried forward to Stacking (18n): `centeredOverNotehead` and `ElementAtColumn` move
to `NoteAttachedStacker`'s package; `getNoteheadCenterXSs` and `centeredOffsetSs` stay in
`NoteGeometry`. B's con is false: `DynamicGeometry.java:50` and `TrillGeometry.java:47` already call
`centeredOffsetSs`. The item spans two systems, so the later one, 18n, acts on it. Until then
`ElementAtColumn` sits with the stacking footprint system, which goes first because
`NoteGeometry.java:121` names it and `Footprint`.

### 3. Who owns a note's horizontal extent

Two places compute a note's left and right extent from `AccidentalGeometry`, `DotGeometry` and
`StemGeometry`:

- `ElementColumnBuilder.calculateLeftExtentSs` / `calculateRightExtentInternal`
  (`ElementColumnBuilder.java:173-252`, row 18f): the column extent for spacing, including the flag
  and the fall reservation (`SlideGeometry.FALL_GAP_SS`, :247).
- `NoteColumnGeometry.glissandoAttachExtentSs` / `extentSs` (`NoteColumnGeometry.java:39,65`): the
  extent for a glissando, with the stem and without the flag.

Both rebuild "notehead, accidental, dots" separately; a change to what a note's ink occupies must be
made in each. The fall's gap is held by `SlideGeometry`, its reservation by `ElementColumnBuilder`.

- **A. `NoteColumnGeometry` owns the note-local extent**, in this pass; `ElementColumnBuilder` (18f)
  reads it for the parts they share. Pro: one place states the notehead/accidental/dot rule.
  Con: the spacing extent includes the flag and the fall, the slide extent does not, so the shared
  type exposes parts rather than two totals.
- **B. Each stays; 18f owns the column extent and this row keeps only the slide extent.** Pro: the two
  extents answer different questions (spacing versus attach point). Con: the notehead/accidental/dot
  composition stays written twice (`ElementColumnBuilder.java:177-180,227` and
  `NoteColumnGeometry.java:46-57`).

**Decision:** A for ownership: the note-local extent belongs to this row's note geometry system,
which takes `NoteColumnGeometry`. Which type holds the extent is class design, for that system's
step 2. B's con is narrower than stated: the dots are already shared through
`DotGeometry.dotsRightExtentSs` (`ElementColumnBuilder.java:227`, `NoteColumnGeometry.java:48`); only
the accidental left edge is written twice (`ElementColumnBuilder.java:177-180` against
`NoteColumnGeometry.java:51-57`). `ElementColumnBuilder` reading the shared extent is carried forward
to Columns (18f).

### 4. Whether `NoteColumnGeometry` and `SlideGeometry` stay in this row

`NoteColumnGeometry`'s only caller is `SlideGeometry.noteContextAt` (`SlideGeometry.java:88-89`;
`ide_find_references` on `NoteColumnGeometry` returns those two and the guide). Register note for 18i:
the tie curve gets a geometry type "beside `SlideGeometry` and `TrillGeometry`", and row 18i is
Span geometry.

- **A. They stay as a third system of 18c**, after note geometry. Pro: they take `Beaming`,
  `NoteGeometry`, `DotGeometry` and `AccidentalGeometry`, and are reviewed once those are settled.
  Con: row 18i sets the pattern for span-like geometry types and meets `SlideGeometry` already fixed.
- **B. They move to 18i.** Pro: a slide, a tie and a trill are reviewed together. Con: 18i then takes
  its note-extent types (`NoteColumnGeometry`) from 18c's leftovers, and decision 3 splits across rows.

**Decision:** A: `SlideGeometry` stays in 18c, as the last system. B has a real con the item omits:
`ElementColumnBuilder.java:247` (18f) and `HorizontalSpacingCalculator.java:794` (18j) take
`SlideGeometry` constants, and both rows come before 18i. `NoteColumnGeometry` goes to note geometry
by decision 3.

## Confirmations

**Decision:** confirmed as written, except *Systems and order*, which carries its own line.

### Systems and order

**Decision:** not confirmed as written. "Placement vocabulary" is not a system: `ElementSeat` shares
nothing with `Footprint` or `CollisionRegion` and takes only `dom` and `engraving`
(`ElementSeat.java:22-28`), and `ElementAtColumn` leaves by decision 2. The map is:

1. **Stacking footprint** — `Footprint`, `CollisionRegion`, and `ElementAtColumn` until 18n moves it.
   `Footprint` and `CollisionRegion` meet at `StackingLayer.java:189`. No test.
2. **Note geometry** — `Beaming`, `StemGeometry`, `AccidentalGeometry`, `DotGeometry`, `NoteGeometry`,
   `ElementSeat`, `NoteColumnGeometry`. `ElementSeat` pairs with `NoteGeometry` at
   `ElementHitGeometry.java:55`; `NoteColumnGeometry` comes by decision 3. Test: `StemGeometryTest`.
3. **Slide geometry** — `SlideGeometry`. No test.

The order below otherwise holds.

1. **Placement vocabulary** — `ElementSeat`, `ElementAtColumn`, `Footprint`, `CollisionRegion`.
   Tests whose subject is one: none (`ide_find_references`, `project_test_files`: only
   `MetronomeContentTest.java:109` names `CollisionRegion`, and its subject is `MetronomeContent`).
   First, because `NoteGeometry.centeredOverNotehead` takes and returns two of its types. Subject to
   decisions 1 and 2.
2. **Note geometry** — `Beaming`, `StemGeometry`, `AccidentalGeometry`, `DotGeometry`, `NoteGeometry`.
   Tests: `src/test/java/songscribe/layout/StemGeometryTest.java` (its subject is `StemGeometry`;
   `BeamLayoutTest:323` only calls `stemCenterXSs` and its subject is beam layout). No test of
   `NoteGeometry` (`ide_find_references`, `project_test_files`: no usage), `DotGeometry`,
   `AccidentalGeometry` (only `EndingBracketGeometryTest:155`, a constant) or `Beaming`. Second,
   because `DotGeometry` takes `StemGeometry` (flag box) and `Beaming`, and `NoteGeometry` takes
   `StemGeometry` and `AccidentalGeometry` (`NoteGeometry.java:79,87`).
3. **Slide geometry** — `NoteColumnGeometry`, `SlideGeometry`. Tests: none (`SlideGeometry`:
   `project_test_files` returns no usage). Third, because `NoteColumnGeometry` takes `NoteGeometry`,
   `StemGeometry`, `DotGeometry`, `AccidentalGeometry` and `Beaming`
   (`NoteColumnGeometry.java:41-74`), and `SlideGeometry` takes `NoteColumnGeometry`. Subject to
   decision 4.

No cycle: no type of system 2 names a type of system 3, and none of system 2 or 3 names `ElementSeat`.

### What stays

- **`ElementSeat` stays in this row** though `ElementHitGeometry` (18d), `ElementColumn` (18f), the
  stackers and `PreviewElementManager` use it: all of them are later rows or outside `layout`, and it
  takes only `dom` and `engraving` types.
- **The claimed findings of the record** (grace stem anchor derived in `StemGeometry.GRACE_STEM_UP_SE`
  and `ElementType.computeGraceNoteBoundsSs`; dead `getLedgerLineBaseExtentSs` and
  `getLedgerLineExtentSs`, `NoteGeometry.java:90,95`) belong to system 2 and need no decision here.
