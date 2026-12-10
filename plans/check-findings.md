# Check findings — branch `design-pass-10` against `develop`

Review target: the 18 commits this branch added since it left `develop`. That is 102
production files, 34 test files and 8 changed guides and plans. Four reviewers read
it: Design, Contract & API, Correctness & Efficiency, and Test Conformance. I checked
the strongest claims against the code before I wrote them here.

No reviewer found a bug that crashes the app or loses data.

**Approved:** every finding below. Design findings 6, 7, 8, 9 and 10 are approved as
written. Finding 38: the instrument list holds bank 0 only.

**Status:** all applied, with three changes decided after approval. 19c: `LayoutResultBuilder`
is now the nested `LayoutResult.Builder`, and the constructor reads it. 20b: not applied; the
constants stay package-private, because a test may not redeclare their literals. The
attribution height clause in `TextBlock.forAttributionLines` and its test are deleted, as for
the squiggle geometry.

---

## Production bugs

### 1. A line break that the dialog does not see can delete the rest of an above-staff annotation

- **Where.** `ui/dialog/AnnotationDialog.java`, the filter `SingleLineWhileUpFilter`, and
  `dom/Annotation.java`, the constructor.
- **What the code does now.** When the annotation sits above the staff, the dialog
  filter stops the user from typing a second line. It looks for `\n` and `\r` only. The
  `Annotation` constructor splits text with `\R`. That pattern also matches the Unicode
  line separator (U+2028), the paragraph separator (U+2029), U+0085, vertical tab and
  form feed. For an above-staff annotation the constructor keeps the first line only.
- **What goes wrong.** A user can paste text that holds one of those other separators.
  The dialog shows it as one line. On OK, the constructor cuts it and keeps only the
  part before the separator. The rest disappears with no message.
- **What to do.** Give the one-line rule one home. `Annotation` gets a query such as
  `allowsSeveralLines(Direction)` and keeps the one splitter. The dialog filter asks
  `Annotation` to split the text, so both sides use one definition of a line break.
  Finding 8 is the design form of this bug.
- **Confidence.** High that the two definitions differ. Low that a user will meet it.

### 2. `LayoutResult.getElementXSs` answers 0 when it cannot find the element

- **Where.** `layout/LayoutResult.java:181`, the method that gives where an element sits
  across the line.
- **What the code does now.** It asks `ColumnsByElement.find` for the element's column.
  If there is no column, it returns `0`.
- **What goes wrong.** `0` is a real position: the left edge of the line. The new class
  `ColumnsByElement` says in its own Javadoc that a missing column for an element of
  the line is a layout defect. If that defect ever happens, a beam, a hit rectangle or
  an insertion shift lands at the left edge with no signal. The design guide forbids
  this kind of default. Its 8 production callers all pass an element of the line that
  was laid out. The one doubtful caller is `GraceModeManager.cancelThresholdPx`. Its
  sibling `connectThresholdPx` asks for the same grace note through `getElementColumn`
  and handles null.
- **What to do.** `getElementXSs` calls `ColumnsByElement.require`, which fails loudly.
  `cancelThresholdPx` uses `getElementColumn` and handles null, as its sibling does,
  if a grace note with no column can reach it. I check that caller before I change it.
- **Confidence.** High that the default is wrong. Medium on the grace-note caller.

### 3. `Articulations` promises an order that a file round trip does not keep

- **Where.** `dom/Articulations.java:33`, the class Javadoc, and
  `io/musicxml/NoteMapper.java:323-329`, the reader.
- **What the code does now.** The Javadoc says the articulations keep the order they
  were put in, "so a round trip keeps it". The writer writes them in that order. The
  reader always adds the accent first and the staccato second.
- **What goes wrong.** A note where the user put a staccato and then an accent comes
  back from a file as accent, staccato. Today nothing in production reads the order,
  so a user sees nothing. The promise is false all the same.
- **What to do.** The order has no meaning in music. Store articulations in an
  `EnumMap` keyed by `ArticulationType`. The order is then the enum's order, always, and
  the round-trip clause becomes true without any test. Delete the three copies of the
  order promise (`Articulations` class, `Articulations.view`,
  `NoteElement.getArticulations`). If you approve Finding 6, this goes into the shared
  store.
- **Confidence.** High.

### 4. `AnnotationSquiggle`'s Javadoc describes the wave's geometry, and the description is already wrong

- **Where.** `layout/AnnotationSquiggle.java`, the class Javadoc and the constants. This
  is the wavy line drawn under an annotation that a lint check flags.
- **What the code does now.** The class Javadoc gives the stroke width, the gap below
  the baseline, the wave height and the period, and quotes three private constants with
  `{@value}`. It says one period is twice the wave height. The code sets the period to
  `2.5 * WAVE_HEIGHT_SS`, with `2.5` as a bare number. `centerline`'s Javadoc also says
  "the wave starts at its midline, rising". The class converts three pixel constants to
  staff spaces by hand, where `DocumentScale.pxToSs` already does that conversion.
- **What goes wrong.** The shape of the wave is an engraving rule that only the user
  relies on. Under the contracts guide (*A corpus test derives from its corpus*) it is
  not a clause, and the Javadoc does not state it. The sentence about the period is the
  proof: nothing kept it true, and it is already false.
- **What to do.**
  - Delete the geometry from the class Javadoc. It keeps the type's purpose.
  - Delete "the wave starts at its midline, rising" from `centerline`. Keep what its
    caller relies on: the ink's horizontal span and its maximum depth.
  - Name `2.5` as a constant, for example `PERIOD_PER_WAVE_HEIGHT`, with no Javadoc
    reference to it.
  - Use `DocumentScale.pxToSs` for the three constants.
  - Finding 14 moves the second paragraph (spacing against paint extent) to
    `LayoutResult`.
- **Confidence.** High.

### 5. A failure to read the instrument list reports that MIDI failed, when playback works

- **Where.** `ui/playback/MidiController.java:137-144`, in `openMidi`.
- **What the code does now.** The call that reads and publishes the instrument list sits
  inside the same `try` block that reports "MIDI initialization failed".
- **What goes wrong.** If reading the instrument list throws after the sequencer opened,
  the user gets the sound-failure warning and an empty instrument list. Playback still
  works.
- **What to do.** Read the instrument list after the `try` that opens the sequencer, in
  its own failure path. If you approve Finding 9, this falls into the new state type.
- **Confidence.** Medium.

---

## Design findings

### 6. `Attachments` and `Articulations` are one store written twice

- **Where.** `dom/Attachments.java` and `dom/Articulations.java`, both new on this branch.
  Their users are `StaffElement` (`putAttachment`, `removeAttachment`, `findAttachment`,
  `getAttachments`, `copyStateFrom`) and `NoteElement` (`putArticulation`,
  `removeArticulation`, `findArticulation`, `getArticulations`,
  `copyArticulationsFrom`).
- **What the code does now.** Each class maps a key to one mark. Each has the same five
  operations with the same bodies: put, remove, find, a read-only view, and replace with
  copies. A put over a key that is in use gives the new mark the old mark's hand-placed
  offsets, so a dragged position survives an edit. The only differences are the key
  (`kind()` against `getType()`), a cast on find, and an extra `clear()`.
- **What goes wrong.** The offset rule is written in two `put` bodies and in four
  Javadocs. Two test classes check it case for case. If one copy changes, for example to
  carry a new piece of per-mark state, nothing makes the other change. Lyrics are a
  third keyed store already, as an `EnumMap` in `StaffElement`.
- **Symptoms it explains.**
  - Two near-identical classes.
  - The offset rule and the element-level contract written twice.
  - `NoteElementArticulationsTest` and `StaffElementAttachmentsTest` mirror each other.
  - In `HitTargetLivenessTest`, `DecorationDeleteUndoTest` and `AttachmentDialogE2ETest`,
    the attachment arm and the articulation arm mirror each other.
  - The order promise in Finding 3, written three times in three wordings.
- **Corrected design.** One package-private generic store in `dom`, for example
  `Slots<K, M extends LineElement>`. Its constructor takes the key function and the copy
  function. It owns put with the offset rule, remove, find, view and replace with
  copies, and states each rule once. `StaffElement` holds a store keyed by
  `AttachmentKind<?>` and keeps its typed `findAttachment` by applying `kind.cast`.
  `NoteElement` holds a store keyed by `ArticulationType`, backed by an `EnumMap` per
  Finding 3. `Attachments` and `Articulations` are deleted.
- **What it touches.** 1 new file, 2 deleted, 2 edited (`StaffElement`, `NoteElement`).
  No caller outside `dom` changes. In tests, the two mirrored offset tests become one
  test of the store. The kind-specific remove and copy-from-empty cases stay.
- **Recommendation.** Do it. The rule that keeps a dragged mark in place becomes one fact
  with one contract and one test.
- **Leaving it.** Each change to how a mark keeps its offsets is made and tested twice.
  The next one-per-key decoration copies the class a third time.

### 7. A placed attachment carries an untyped layout, so three renderers look it up again

- **Where.** `ui/renderer/PlacedAttachment.java` (its `layout` component),
  `AttachmentRenderer.render`, `AnnotationRenderer.render`,
  `MetronomeRenderer.renderAttachment`, `layout/DecorationLayouts.requireTypeset`, and
  `LayoutResult.DecorationLayout.Typeset`.
- **What the code does now.** `AttachmentRenderer` switches over the five attachment
  kinds. For each one it fetches the layout and wraps it in a `PlacedAttachment`. Only
  the fermata and dynamic renderers read that layout. The annotation renderer ignores it,
  fetches the layout again through the element frame, and casts the content to
  `AnnotationContent`. The tempo and beat-change renderers also ignore it and fetch again
  by a second route that skips the frame.
- **What goes wrong.**
  - Every annotation, tempo change and beat change is looked up twice per paint. The
    first answer is thrown away.
  - The two lookup routes agree today only because `LineRenderer.renderAttachments`
    always builds the frame with no X override. With an override, the frame route
    answers from the insertion preview's table, which holds articulations only.
  - `DecorationContentRenderer`'s Javadoc says no renderer casts. `AnnotationRenderer`
    casts.
  - The fact "annotations, tempo changes and beat changes are laid out as typeset text;
    fermatas and dynamics as a plain box" lives only in `SystemStacker`. No type carries
    it, so each reader must rediscover it.
- **Corrected design.** `PlacedAttachment` takes its layout type as a type parameter. In
  `AttachmentRenderer`'s switch, each arm fetches the layout once in the shape its
  renderer needs: a plain layout for fermata and dynamic, a typeset layout for the other
  three. `AnnotationRenderer` and `MetronomeRenderer` read `placed.layout()` and look
  nothing up. To remove the cast, `Typeset` becomes generic in its content. While the
  table is keyed by `LineElement`, one unchecked cast stays. It moves into
  `DecorationLayouts`, the class that knows what it stored. Finding 10 makes that cast
  "is this a block of text lines".
- **What it touches.** `PlacedAttachment`, `AttachmentRenderer`, `AnnotationRenderer`,
  `MetronomeRenderer`, `TempoChangeRenderer`, `BeatChangeRenderer`, `FermataRenderer`,
  `DynamicMarkingRenderer`, `LayoutResult.DecorationLayout.Typeset`, `DecorationLayouts`,
  and the `putTypeset` calls in `SystemStacker`. No test asserts these signatures.
- **Recommendation.** Do it.
- **Leaving it.** Each new text-based attachment copies the second lookup or the cast.
  The day `renderAttachments` passes a real X override, one route changes tables and the
  other does not.

### 8. The rule "an annotation above the staff has one line" lives in four places

- **Where.** The `Annotation` constructor, `AnnotationDraft.shownText`,
  `AnnotationDialog.SingleLineWhileUpFilter`, and `AnnotationDialog.applyPlacement`
  (which sets the row count and what Enter does). The rule is also written in three
  class Javadocs: `Annotation`, `AnnotationDraft` and `AnnotationDialog`.
- **What goes wrong.** The four places use two definitions of a line break. That is the
  bug in Finding 1.
- **Corrected design.** `Annotation` owns the rule: one query, for example
  `allowsSeveralLines(Direction)`, and one splitter. The draft and the dialog ask it.
  The Javadoc rule stays on `Annotation`. `AnnotationDraft` and `AnnotationDialog` link to
  it.
- **What it touches.** `Annotation`, `AnnotationDraft`, `AnnotationDialog`. The dialog
  test rows in `AnnotationDraftTest` stay.
- **Recommendation.** Do it. It fixes Finding 1 at its cause.

### 9. The instrument list codes three states as null, empty and full, beside a second flag

- **Where.** `ui/playback/MidiController.java`: `instruments()` returns an observable
  nullable list, and `isAvailable()` sits beside it. `ui/dialog/PreferencesDialog.java`:
  the instruments tab's `showInstruments()` and its `shownInstruments` field.
- **What the code does now.** Null means MIDI is still opening. An empty list means MIDI
  failed. A full list means it loaded. The tab branches on all three. It enables the
  play-scale action from `isAvailable()`, a second source for "did MIDI open". It copies
  the list into `shownInstruments`. It binds the instrument preference each time it sees
  the loaded state.
- **What goes wrong.** "Failed" and "loaded a sound bank with no instruments" look the
  same. The flag and the empty list are two copies of one fact. The copied field and
  the bind on each notification are correct only because the list is set exactly once.
  Nothing states or enforces that.
- **Corrected design.** A sealed state type on `MidiController`: `Loading`,
  `Unavailable`, `Loaded(List<Instrument>)` with a non-empty list. `instruments()`
  observes it. The tab switches over it. The play-scale action derives from `Loaded`.
  `shownInstruments` goes. The bind happens in the `Loaded` arm, which can be reached
  once only because the state moves forward only.
- **What it touches.** 2 files: `MidiController` and `PreferencesDialog`.
  `PreferencesDialogTest` (end-to-end) reads only the list's contents.
- **Recommendation.** Do it. It replaces a null check and an emptiness check with names,
  and removes one of the two copies of "MIDI opened".

### 10. `AnnotationContent` and `AttributionContent` are one concept: a measured block of text lines

- **Where.** `layout/AnnotationContent.java` (new), `layout/AttributionContent.java`, and
  their two arms in `DecorationContentRenderer.draw`.
- **What the code does now.** Both are records of the same three parts: a list of typeset
  lines, a width and a height. Both build the list with the new `LineStack`. The renderer
  draws both with the same call. They differ only in how they are built: annotation
  lines are left-aligned and the width is the advance; attribution lines are centered and
  the width is the ink width.
- **What goes wrong.** The sealed `DecorationContent` hierarchy tells apart two types that
  every reader treats the same. `AnnotationRenderer` casts to `AnnotationContent` only to
  reach `lastBaselineOffsetSs()`, which applies to any block of lines. A third block of
  text lines would add a third record and a third renderer arm.
- **Corrected design.** One record, for example `TextBlock(lines, widthSs, heightSs)` with
  `lastBaselineOffsetSs()`. Two factories, one per width rule, each with its rule in its
  Javadoc. `DecorationContent` permits `TextBlock` and `MetronomeContent`. The renderer
  has one text arm.
- **What it touches.** 2 records become 1, plus `DecorationContent`,
  `DecorationContentRenderer`, `AnnotationRenderer`, `AttributionRenderer`,
  `SongSettingsAttributionTab` and `SystemStacker`. `AnnotationContentTest` and
  `AttributionContentTest` become tests of the two factories.
- **Recommendation.** Do it. Confidence medium: the two width rules are real
  differences, but they are differences of construction, not of type.

---

## Contract findings

### 11. "Mutation contract: as for `putLyric`" sends callers to the wrong field

- **Where.** `StaffElement.putAttachment`, `StaffElement.removeAttachment`,
  `NoteElement.putArticulation`, `NoteElement.removeArticulation`.
- **What goes wrong.** `putLyric`'s contract says the call must be inside a
  `Line.modifyElement` bracket with the `LYRIC` field. A caller who reads "as for
  putLyric" literally records the wrong field. The right field for an attachment is its
  kind's field, and for an articulation it is `ARTICULATION`.
- **What to do.** State the bracket obligation once, on the `StaffElement` class
  Javadoc, with the field for each kind of write. Delete the four cross-references.

### 12. `SelectionCoordinator.revalidate`'s contract lists steps, not outcomes, and a guide copies it

- **Where.** `ui/selection/SelectionCoordinator.java` near line 323, and
  `guides/subsystems/undo.md:34-36`.
- **What goes wrong.** An end-to-end test derives from this contract. The first paragraph
  lists what the method does in order. The second explains why one check comes first,
  which is a reason inside the body. The clause "must run ahead of every other reader" is
  also in `undo.md`, so there are two copies of one promise.
- **What to do.** State outcomes a caller can see: after a change that deletes the active
  line, nothing is selected; otherwise the element range reflects the change; a selected
  target stays live on the active line. Move the ordering reason into a body comment.
  Keep the "run ahead" clause in the Javadoc and delete the guide bullet.

### 13. Three Javadocs say the dialog keeps annotation text non-blank; the type does that now

- **Where.** `AnnotationDialog` class Javadoc ("This dialog is where that is enforced"),
  `AnnotationController` class Javadoc ("the UI guarantees blank text never arrives"),
  and `AnnotationDialog.gather` (points to a paragraph on placement and offsets in
  `Annotation` that this branch deleted).
- **What to do.** Say that a blank `Annotation` cannot exist, and that the dialog keeps
  OK unavailable. In `gather`, drop the dead link. The reason an edit keeps the offset is
  the store's put rule (Finding 6).

### 14. "The squiggle is outside the spacing and inside the paint extent" is written three times

- **Where.** `AnnotationSquiggle` class Javadoc, `LayoutResult.paintBelowMidlineSs`, and
  `StaffLinesLayout`'s class Javadoc.
- **What to do.** It is a promise of `LayoutResult`. Keep it there and delete the other
  two.

### 15. `@throws` outside a full contract

- **Where.** `ColumnsByElement.require`, `ElementColumn.resolveSpan`,
  `ElementColumn.resolveTie`, `LayoutResult.requireElementColumn`, `ConfValues.read`
  (which also names the callee `RuntimeError#missingResource`).
- **What goes wrong.** The contracts guide permits `@throws` only in a full contract.
- **What to do.** Keep the precondition ("an element of the line being laid out"). Drop
  the `@throws`.

### 16. Clauses that describe the implementation

Delete each, or cut it to the fact a caller needs.

- `putAttachment`, `putArticulation`: the first sentence "Stores … as this element's …",
  and `@param … the attachment to hold`, which repeats the name.
- `removeAttachment`, `removeArticulation`: the first sentence "Removes this element's …".
- `Articulations.put`: "Stores `articulation` in its type's place."
- `StaffElement` class: "invariants that its storage keeps: no method has either as a
  precondition". This names the mechanism. Callers use the one-per-kind limit and the
  replace-on-put.
- `ReadAnnotation.fromText` `@return`: "the reader drops the annotation and goes on"
  names the caller's next step. "Null means a corrupt document" is enough.
- `AnnotationDraft.withEdit`: "this returns `this`" is about identity. Callers rely on
  the full text being unchanged.
- `AttachmentKind.field()`: "the field that a mutation records" names the reader. The
  meaning is "the element field an attachment of this kind lives in".

### 17. Public Javadocs quote private constants with `{@value}`

- **Where.** `AnnotationContent` quotes `LINE_GAP_RATIO` and links
  `SHARED_BOX_REFERENCE`. (`AnnotationSquiggle` is Finding 4.)
- **What goes wrong.** A constant that a Javadoc names is part of the contract and takes
  the visibility of the member that names it. The line gap is an engraving measurement
  that only the eye judges. Under the contracts guide it is not a clause.
- **What to do.** Drop the geometry from `AnnotationContent`'s Javadoc. The test for the
  line gap then has no ratio to pin, which is correct: the visual gate checks it.
  `SHARED_BOX_REFERENCE`'s own Javadoc says annotations do not use accented letters.
  That is false ("Più mosso"), so it goes (Finding 37).

### 18. `DecorationContent`'s Javadoc says the renderer resolves no font; metronome marks do

- **Where.** `layout/DecorationContent.java`, edited on this branch, and
  `MetronomeRenderer.TEMPO_NOTE_FONT`, which derives a font at paint time.
- **What to do.** Narrow the sentence to the content types for which it is true.

### 19. Names and signatures

- **a.** `BaseDialog.RepackHold.holds()` reads like a question, but it also schedules a
  repack when the mouse button is down. Rename it to say what it does, for example
  `deferWhileButtonDown()`.
- **b.** `AnnotationDraft.savedText()` always returns `shownText()`, and its only
  production reader is `AnnotationDialog.gather`. `AnnotationDraft.of(text, placement)`
  is the canonical constructor under a second name. Delete both. `gather` calls
  `shownText()`. `AnnotationDraftTest` drops its `savedText` assertion.
- **c.** `LayoutResult`'s constructor takes 17 parameters, with three adjacent `double`s
  (`contentAboveStaffSs`, `contentBelowStaffSs`, `annotationDepthBelowLyricsSs`) that a
  call site could swap. Its one caller is `LayoutResultBuilder.build`. Give it a record
  parameter, filled by the builder.
- **d.** `AttachmentDialogController.edit(mainFrame, target, line)`: the precondition says
  `target` is live on `line`, and `line` is `target.element().getParentLine()`. Drop the
  `line` parameter so the two cannot disagree.
- **e.** Test helper `AttachmentCase`: its component `kind` is a `Class`, beside a real
  `AttachmentKind` type. Rename it `attachmentClass`, and `concreteAttachmentKinds()` to
  match. Its fermata `payload` returns filler, documented as "a fermata carries none".
  The tables that read `payload` skip the fermata row.

### 20. Test-only and dead surface

- **a.** `HitTarget.Articulation.requireArticulation()` (`hit/HitTarget.java:162`) has no
  reference in production or tests. Delete it.
- **b.** `AnnotationIO.XML_PLACEMENT` was widened from private to package-private. Its
  only reader outside the class is `AnnotationIOTest.readPlaced`. Make it private again.
  The test writes the literal attribute name the file format defines.
- **c.** `OtherValueComboBox.CONF_RESOURCE_PREFIX` was widened. Its only reader is
  `ConfValues.read`. Move it to `ConfValues` as a private constant.

Every other member the branch added or widened has a production reader. No test uses
reflection into production internals.

---

## Stale or misplaced prose

### 21. Guides and comments that no longer match the code

- **a.** `guides/conventions/dialogs.md:37` says `AnnotationController` extends
  `AttachmentDialogController<@Nullable Annotation, Annotation>` and tells the reader to
  name both type arguments. The code (`AnnotationController.java:35`) and the same
  guide's line 34 use one type argument. Delete line 37.
- **b.** `guides/subsystems/line-layout.md` does not list the new `layout` types
  `ColumnsByElement`, `LineStack`, `AnnotationContent` and `AnnotationSquiggle`, nor
  `LyricRowGeometry`, which now places the lyric band. Add them to its member list.
- **c.** `SystemStacker.java:56-58`: `TEMPO_MARGIN_SS = 1.0; // 4px`. One staff space is
  8px, as the next line says. Delete the three `// Npx` comments; the value already
  states the fact, and one comment is already wrong.
- **d.** `io/musicxml/NoteBuilder.java:61-62`: the comment that explains the nested-name
  imports now sits between the imports and the class Javadoc, away from the imports it
  explains. Move it back above them.
- **e.** `plans/design-pass-register.md` row 10 names the deleted `AttachmentRemoval`.
  Step 9 (close-out) rewrites that row; I leave it for close-out.

---

## Correctness & Efficiency

### 22. Allocation on every paint and layout

- **a.** `Articulations.view()` and `Attachments.view()` return a fresh `List.copyOf` on
  each call. Callers on the paint path include `LineRenderer` (once per element, for
  `isEmpty()`), `AttachmentRenderer`, `HitRegionBuilder`, `hasArticulation` and
  `findMidiDurationOverride`. Nothing a user sees today; it is garbage on every paint.
  Return an unmodifiable view of the store's values. If you approve Finding 6, the store
  does this once.
- **b.** `ChevronMenuButton.getPreferredSize` builds a `new JTextField()` on each call,
  and Swing calls it on every layout pass. Measure once, and again when the look and
  feel changes.

---

## Test Conformance

### Tests that check a clause already checked elsewhere, or at the wrong level

- **23.** `DecorationDeleteUndoTest.java:104` runs the same select, Delete, Undo path once
  for each of six decoration kinds, end to end. The end-to-end guide says one test per
  path, never one per case. `StaffElementAttachmentsTest` already checks remove and
  restore for every kind. Keep one attachment row and one articulation row.
- **24.** `DecorationSelectionRevalidationTest.java:98`: the two rows that undo a note
  edit (annotation, articulation) check what `HitTargetLivenessTest` already checks
  through `isLiveOn`. Keep the rows that prove the coordinator revalidates after an undo
  and after a redo that crosses lines.
- **25.** `BelowStaffAnnotationTest.java:55` and `:80` check that the annotation is below
  the lyrics and that two overlapping annotations do not collide. `AnnotationPlacementTest`
  checks both clauses through the real layout engine, and the class's own Javadoc says so.
  Drop those two assertions. Keep the next-line shift and the dialog test.
- **26.** `HitTargetLivenessTest.java:137`: the equality half of the first test compares
  two records built from the same note and kind. Records over equal parts are equal by
  the language, so it cannot fail. Delete that assertion; keep the `isLiveOn` half.
- **27.** `AnnotationDraftTest.java:94` asserts `savedText()` after `shownText()`. Goes
  with Finding 19b.

### Tests to rewrite

- **28.** `AnnotationTest.java:110` runs five rows through an `if`/`else` inside the test,
  which hides which side failed. Split it into one accepting test and one rejecting
  test.
- **29.** `LineStackTest.java:62-75` names the two boxes, then writes their numbers again
  as bare literals in the expected values (`1.5`, `2.0 + 0.75`). Derive the expected
  values from the boxes' own accessors.
- **30.** `DynamicMarkingSelectionTest` checks that a dynamic put on a note that has one
  replaces it. Nothing in it is about selection. Rename it, for example
  `DynamicReplacesDynamicTest`.
- **31.** `HitTargetLivenessTest.java:122` samples one attachment kind (fermata) and one
  articulation (`ACCENT`) of finite domains. Enumerate them from `AttachmentCase.cases()`
  and `ArticulationType.values()`. Finding 6 halves this.

### Contract cases with no test

- **32.** `AnnotationSquiggle`'s class Javadoc says the spacing holds no room for the
  squiggle, so a lint finding never moves the score. Nothing checks that
  `belowMidlineSs` leaves the squiggle out. If someone adds it, every flagged annotation
  pushes the next line down and every test still passes. Add the one assertion to
  `AnnotationPlacementTest`.
- **33.** `AnnotationPlacementTest` says the line's height reaches a below-staff
  annotation, but its fixtures use only a one-line annotation. Multi-line text is the
  feature this branch adds. Add a three-line row.
- **34.** `AnnotationPlacementTest`'s Javadoc says above-staff placement "is covered by
  the layout of every other above-staff decoration". No test in scope checks an
  above-staff annotation. Weaken the sentence to what is true.

---

## Domain questions

Your answers: 35 — clear the offsets when the placement changes. 36 — flush left is
correct; no Javadoc clause, because it is an engraving rule. 37 — keep the box as it is,
and delete the false claim from `SHARED_BOX_REFERENCE`'s Javadoc. 38 — open.

- **35. A hand-placed offset survives a change from above to below the staff.** The
  annotation dialog commits with `putAttachment`, and the put copies the old
  annotation's X and Y offsets. That is right when only the text changes. The Y offset is
  measured from where layout puts the annotation, so after a flip the same nudge applies
  on the other side of the staff and the lyrics. The annotation can land on the lyrics
  or the staff. The fix is that `AnnotationController.commit` clears the offsets when the
  placement changes.
- **36. Lines inside a centered or right-aligned annotation are always flush left.** The
  MusicXML writer always writes `justify="left"`, and `AnnotationContent` left-aligns
  every line. The block is placed by alignment, but its lines are not. If left is
  intended, the reason goes on `AnnotationContent`.
- **37. Accented capitals in annotations.** `AnnotationContent.SHARED_BOX_REFERENCE`
  says annotations do not use accented letters. "Più mosso" and "Très lent" do. An
  accented capital rises above the shared box and can touch what is stacked above it.
  The lyric reference includes "Ā" for this reason.
- **38. Instruments in banks other than 0.** `MidiController.loadedInstruments` takes the
  first 128 instruments without regard to bank. If a sound bank holds two instruments
  with one program number in different banks, choosing the second snaps back to the
  first.

---

## Considered and not raised

- `Attachment.kind()` could return another kind's constant. The pass record decided the
  self-typed `Attachment` shape, and no reviewer found that its reasoning fails.
- `AttachmentKind.field()` maps each kind to an `ElementField`. That is a mapping, not a
  second list; `ElementField` also holds fields that are not attachments.
- `HitTarget.requireAttachment` exits the app if the target is gone. The selection
  coordinator revalidates before every reader, so no path reaches it. A loud failure on
  a broken precondition is what the null-handling guide asks for.
- The insertion preview no longer draws fermatas. That was deliberate (plan-2 phase 6):
  a preview note only ever gets articulations.
- `AnnotationSquiggle` widths between one stroke and the first trough have no test. That
  is a third example of a class already covered.
