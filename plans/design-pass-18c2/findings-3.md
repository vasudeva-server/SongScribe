# Design pass 18c2, step 3 — unrepresentable states and placement

**Guards retired: 9** (C1: 2, C3: 1, C4: 2, C5: 1, C6: 1, C8: 2). No `@Nullable` is retired.

**Types introduced to carry an invariant the code checks at runtime: 1** (C9). D1's structure B
would add a second; the lean is A.

Paths are under `src/main/java/songscribe/` unless they start with another root.

## Decisions

### D1. Whether "this note has a stem" is carried by a type

**Decision:** Structure A. The advisor agrees. The con of B is that each beam caller of
`stemCenterXSs` gains a cast that cannot fail.

`dom/NoteElement.stemmedNotehead()` casts `notehead()` and states "Ask it only of a note whose type
`isNoteWithStem()`". `layout/StemGeometry.computeBaseStem` (`StemGeometry.java:71`),
`unbeamedStemLengthSs` (`:54`) and `stemCenterXSs` (`:142`) carry the same precondition. Each caller
today meets it: `LayoutEngine.calculateUnbeamedStems`, `StaffElementRenderer.renderStem` and
`ElementColumnBuilder.calculateStemTopSs` / `calculateStemBottomSs` check `isNoteWithStem()`,
`flagBBoxLocalSs` returns before a stemless note, and the beam paths pass beam members.

**Structure A — the precondition stays.** A note is one class, and its `ElementType` says whether it
has a stem.

- Pro: the question is answered in one place, `ElementType.isNoteWithStem()`.
- Con: a new caller that passes a whole note to `computeBaseStem` compiles, and fails with a
  `ClassCastException` in `stemmedNotehead()`.

**Structure B — `dom` gets `StemmedNoteElement extends NoteElement`**, which `ElementType` builds for
a type with a `StemmedNotehead`. It holds `stemmedNotehead()`, and the three `StemGeometry` methods
take it.

- Pro: a whole note cannot reach the stem functions, and the cast goes.
- Con: which types have a stem is then stated twice, by `ElementType`'s appearance and by the class
  that its factory builds, and nothing but the factory keeps them in step. Every `isNoteWithStem()`
  check before a stem function stays, as an `instanceof`.

Lean: A. B moves the checks to another form and retires none.

## Confirmations

**Decision:** Confirmed as written, except the entries with their own line.

### C1. A grace note answers no dots (defect)

**Decision:** As written, and `copySubtypeStateFrom` (`dom/NoteElement.java`) reads `sourceNote.dots()`,
not the raw field.

**Structure.** `NoteElement.dots()` answers `Dots.NONE` for a grace note, as
`NoteElement.direction()` answers `UP` for one. The grace check at
`ui/renderer/StaffElementRenderer.java:157` goes (`renderDots` returns for `NONE` itself), and
`io/musicxml/NoteBuilder.java:138` reads `writtenDots.count()`.

**Evidence.** A grace note can hold dots today. `ui/edit/EditModeManager.decorate` (`:244-250`)
writes the selected dot action onto any `NoteElement` preview. Choosing the grace duration disables
the dot action (`ui/action/UIAction.java:688`) but does not clear its group:
`ide_search_text` for `clearNoteDecorations\(` answers only `ui/action/Actions.java:366` and
`ui/edit/GraceModeManager.java:454`, and the second runs after the grace note has landed.
`io/musicxml/NoteMapper.java:259` and `io/StaffElementIO.java:540` also write dots with no grace
check. The dots are then not drawn (`StaffElementRenderer.java:157`) and not saved
(`NoteBuilder.java:138`), but `DotGeometry.dotsRightExtentSs` reserves their width. The path through
the preview was read, not run. `UIAction.java:685` states that a grace note is always undotted.

**Ruled out.** A check in `DotGeometry`: it leaves a third place that each reader must remember.
Discarding the write in `setDots`: `copySubtypeStateFrom` assigns the field too, so two write sites
would each need the rule.

### C2. `DotGeometry` owns the dots of a rest (defect)

**Structure.** `DotGeometry` gets the dot X positions of a `RestElement` and the right edge of a rest
with its dots. `ui/renderer/RestRenderer.renderDots` draws at those positions, and `DOT_GAP_SS`
(`RestRenderer.java:36`) moves to `DotGeometry`; `DOT_SPACING_SS` becomes private.
`ElementColumnBuilder.calculateRightExtentInternal` answers that right edge for a rest when
augmentation is included. The drawn position of the dots does not change. A rest keeps its own first
dot rule (the glyph's advance width plus `DOT_GAP_SS`).

**Evidence.** `ElementColumnBuilder.java:207-209` gives a rest `getGlyphWidthSs()` for both right
extents. `RestRenderer.java:76-83` draws the dots to the right of that width. `ide_search_text` for
`Dots\.NONE` under `layout/**` answers only `DotGeometry` and `LayoutEngine.java:850`, so no other
layout code reserves them. The invariant `DotGeometry` then owns is that reserved space matches the
drawn dots.

**Effect to see at step 7b.** A dotted rest gets more room after it.

### C3. `DotGeometry` answers the row of a note's dots

**Structure.** `DotGeometry.dotRowSp(StaffPosition)` returns the half-space row of the dots: one
above a note on a line, else the note's own. `forEachDotPosition` derives its Y offset from it, and
`LayoutEngine.tieSeatRowHasDot` compares it with the seat row. `DOT_ON_LINE_Y_SHIFT_SS` is deleted,
and `tieSeatRowHasDot` drops `!notePosition.isOnLine()`: off a line the dot row is the note's row,
which is never one half-space from itself. It returns an `int`, not a `StaffPosition`, so no range
limit applies to the row above the lowest position.

**Evidence.** `DotGeometry.java:48` and `LayoutEngine.java:850,856` each state that a note on a line
moves its dot up.

### C4. The two `Dots.NONE` guards of `DotGeometry` are dead logic

**Structure.** `DotGeometry.java:44-46` and `:66-68` are deleted.

**Evidence.** `Dots.NONE.count()` is zero, so the loop at `:52` calls the consumer zero times, and
`dotsRightExtentSs` then returns its base. The only effect of the guards is to skip a computation.

### C5. The note's own direction is not a parameter

**Structure.** `DotGeometry.firstDotXSs`, `forEachDotPosition` and `dotsRightExtentSs`, and
`StemGeometry.flagBBoxLocalSs`, `computeBaseStem` and `unbeamedStemLengthSs` lose `direction`, and
read `note.direction()`. `StemGeometry.stemCenterXSs` keeps it: it takes the beam's.
`ElementColumn.getRightExtentFacingSs` drops `direction == null` (`ElementColumn.java:191`), since
`flagBBoxLocalSs` returns `null` for a stemless note. `StaffElementRenderer.renderDots` loses its
parameter. `src/test/java/songscribe/layout/StemGeometryTest.java:112` drops the argument.

**Evidence.** Every production caller passes the note's own direction: `DotGeometry.java:30` (only
when it is `UP`), `:50`, `:73`; `ElementColumnBuilder.java:221,224,292`;
`ElementColumn.java:195`; `LayoutEngine.java:471`; `SlideGeometry.java:89`;
`StaffElementRenderer.java:182,315`. The test passes `note.direction()` (`StemGeometryTest.java:100`).
Only `LayoutEngine.java:367,455` and `BeamGroupRenderer.java:176` pass another, and they call
`stemCenterXSs`.

### C6. `flagBBoxLocalSs` drops the stemless check

**Structure.** `StemGeometry.java:113` reads `beaming == Beaming.BEAMED`. The `flagGlyph == null`
return below it covers a stemless note.

**Evidence.** A stemless note is a whole note, and `dom/NoteValue.flagGlyph` answers `null` for
`WHOLE`.

### C7. The X of a flag's origin is written once

**Structure.** `StemGeometry.flagOriginXSs(ElementType, double stemLeftXSs)` answers the origin for
both sizes. `flagBBoxLocalSs` and `StaffElementRenderer.renderFlags` call it, and
`getGraceFlagOriginXSs` becomes private.

**Evidence.** The same choice between the stem's left edge and `getGraceFlagOriginXSs` is written at
`StemGeometry.java:128-135` and `StaffElementRenderer.java:283-291`.

### C8. The dead "full width", which puts a flag's right edge in the wrong place, is deleted

**Structure.** `StaffElement.getAdvanceWidthSs`, `ElementType.getFullElementWidthSs` and
`ElementBounds.fullWidthSs` are deleted. `KeyChangeElement.getGlyphWidthSs` answers
`extent().widthSs()` itself, and its `getAdvanceWidthSs` goes. `computeStemmedNoteBoundsSs` and
`computeGraceNoteBoundsSs` lose their flag and stem-X code, with the two `flagGlyph != null` guards.
`src/test/java/songscribe/dom/KeySignatureExtentTest.java:293` reads `getElementWidthSs()`.

**Evidence.** `ide_find_references` on `StaffElement#getAdvanceWidthSs` answers no usage. On
`ElementType#getFullElementWidthSs`, in production it answers only that method.
`KeyChangeElement.getAdvanceWidthSs` is read only by `KeyChangeElement.getGlyphWidthSs`. The width
that these compute is `stemUpX + flag.rightSs`, while `StemGeometry` draws the flag from
`stemUpX - thickness`, so the two differ by the stem's thickness. No behavior reads it.

**Ruled out.** Correcting the formula: it corrects a value that nothing reads.

### C9. An accidental's start X exists only with a drawn accidental

**Structure.** `AccidentalGeometry` gets `record PlacedAccidental(Accidental accidental, float
startXSs)` and `@Nullable PlacedAccidental placedAccidental(NoteElement)`.
`getAccidentalStartXSs` and `getAccidentalWidthSs` are deleted. `NoteGeometry.inkLeftSs` and
`StaffElementRenderer.renderAccidental` each test the one result.

**Evidence.** `getAccidentalWidthSs` answers `0` for no accidental (`AccidentalGeometry.java:29-31`),
so `getAccidentalStartXSs` answers `-padding`, a plausible wrong position. Its only callers test
`drawn() != null` first (`NoteGeometry.java:90`, `StaffElementRenderer.java:348`).
`ide_find_references` on `getAccidentalWidthSs` answers `AccidentalGeometry.java:44` only.

**Ruled out.** `@Nullable Float getAccidentalStartXSs`: the renderer needs the accidental too, so it
keeps its own test and adds a second one that can never fail.

### C10. The formula for the start X is written once

**Structure.** One private function of the padding and the width gives the start X, for
`placedAccidental` and for `computeAccidentalBounds`.

**Evidence.** `-paddingSs - widthSs` is written at `AccidentalGeometry.java:44` and `:67`.

### C11. A staff position's Y is read from `StaffPosition`

**Structure.** `NoteGeometry.noteStaffPositionToCoordinateSs` and
`ui/renderer/RenderingUtils.noteStaffPositionToCoordinateSs` are deleted. Callers write
`middleLineYSs + position.toSs()`, and `position.toSs()` where the middle line is `0`.

**Evidence.** The method is `middleLineYSs + staffPosition * Staff.HALF_SPACE_SS`, and
`StaffPosition.toSs()` is the product. Its callers each unwrap a `StaffPosition`:
`ElementHitGeometry.java:55`, `SlideGeometry.java:84`, `StaffElementRenderer.java:121`, and, through
`RenderingUtils`, `StaffElementRenderer.java:99`.

### C12. `Beaming` answers for an element of a line

**Structure.** `Beaming` gets a second factory, `of(Line, int index)`, over
`line.spanRegistry().findBeamJoining(index)`. The three sites below call it.

**Evidence.** The same expression is written at `LayoutEngine.java:755`,
`StaffElementRenderer.java:379` and `ui/renderer/SlideRenderer.java:275`.

### C13. `noteNeedsLedgerLines` is deleted

**Structure.** `StaffElementRenderer.renderLedgerLines` calls
`note.getStaffPosition().needsLedgerLines()`.

**Evidence.** `NoteGeometry.java:68-70` returns that call; `ide_find_references` on `NoteGeometry`
shows one caller, `StaffElementRenderer.java:321`.

### C14. Members with in-class callers only become private

**Structure.** `DotGeometry.firstDotXSs` and `StemGeometry.forcedShorteningSs` become private.

**Evidence.** `ide_find_references` on each answers calls in its own class only
(`DotGeometry.java:50`, `StemGeometry.java:65`), and no test.

### C15. Guards that stay

Each has a production caller that reaches it.

- `StemGeometry.java:31`, a stem that is not forced; `:59`, no lengthening for a grace stem.
- `StemGeometry.java:113`, a beamed note; `:119`, a note value with no flag.
- `DotGeometry.java:29,32`, only an unbeamed up flag obstructs the dots.
- `AccidentalGeometry.java:54,59`, no accidental, and a grace accidental that reserves no stacking
  space.
- `NoteGeometry.java:55-57`, no accidental at this ledger line's height. `NoteGeometry.java:90`
  becomes the test of C9's result.
- `StaffElementRenderer.java:214,217`, the beam and its layout: both lookups are `@Nullable`, and
  NullAway requires the tests.
- The tests for a `null` flag box, `ElementColumnBuilder.java:225` and `ElementColumn.java:197`, and
  the other conditions of `ElementColumn.java:188-191`, a note with no flag on its right edge.
- `LayoutEngine.java:850`, a note with no dots.
- `StaffElementRenderer.java:175,270,277,321,348`, a stemless note, a note value with no flag, a note
  inside the unledgered positions, and a note with no accidental (`:348` as C9 rewrites it).

### C16. `@Nullable`s that stay

Each is an honest partial answer.

- `StemGeometry.flagBBoxLocalSs`: not every note has a flag.
- `AccidentalGeometry.getAccidentalBoundsSs`: not every note reserves space for an accidental.
- `NoteGeometry.LedgerLineGeometry.closestAccidentalSs`: the same value, held.
- The parameter of `Beaming.of(Beam)`: the lookup of a beam can miss.

### C17. What else stays

- `NoteGeometry.getNoteheadCenterXSs`, though it has one production caller, and `centeredOffsetSs`:
  the register's finding for pass 18n (`plans/design-pass-register.md:638-646`) settles that both
  stay in `NoteGeometry`.
- `AccidentalTables`, two arrays indexed by `ordinal()` (`AccidentalGeometry.java:72-97`): each is
  built from `Accidental.values()`, so every constant has its entry and no index can miss. An
  `EnumMap` would add a `@Nullable` answer that no constant gives.
- `NoteGeometry.LedgerExtentSs` and `StemGeometry.BaseStem` keep bare `double` components with the
  `Ss` suffix, as the record's claimed finding 9 settles for `Footprint`. Each is built in one place.
- `StemGeometry.stemCenterXSs` keeps "a non-grace note" as a precondition: its callers pass beam
  members, and a grace note is never one.
- No `*Utils` or `*Helper` class is in the target, and no parameter of it is a `boolean`.
