# Check Findings

- **Status:** Fixed
- **Scope:** `/check` with no arguments: the commits of branch `design-pass-18c2`, `develop...3df749507`
- **Diagnosis agent:** acd564806da5fe330
- **Confirming agent:** ab0d0f7d4e761ae11

Terms used in every fix. A *grace note* is the small note played just before a main note, its *host*. A
*staff space* is the distance between two staff lines, and is the unit of every measurement. A *column*
is the horizontal room that one element of a line takes. The *preview* is the ghost note that follows
the mouse before a click. A class named without a path is under `src/main/java/songscribe/`, and a test
class is under `src/test/java/songscribe/`.

Every fix that changes Java follows `.claude/rules/ide.md`, `.claude/rules/java.md`,
`.claude/rules/contracts.md` and `guides/conventions/comments.md`. A fix that touches a test first reads
`guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`, and for an e2e test
`guides/conventions/testing-e2e.md`. Make the fixes in the order of this file. No fix compiles or runs
tests; the final check does.

## ✅ Fix 40: Place a grace note without asking the old layout what is under the pointer

**Agent:** opus, medium

**Place.** `EditModeManager.elementWasPlacedProvisionally` and `renewPreviewElement` (`ui/edit`), reached
from `AcceptedInsertion.landProvisionally`, which `GraceModeManager.enterGraceNote` calls.

**What is wrong.** `landProvisionally` puts the grace note on the line and then renews the preview through
`ScoreActions.setPreviewElement`. That places the preview under the pointer at once, from the layout of
the line before the grace note, because `enterGraceNote` calls `invalidateLayout` only afterward. For a
press in a gap between two notes, `LayoutHitTester.findInsertionIndex` skips the element with no column
and answers the end of the line, and `LayoutHitTester.calculateInsertionXSs` then requires a column for
every element. The grace note has none, so it throws `IllegalStateException`. The grace note is already
on the line, grace entry never starts, and no undo step can remove it.

**Change.**

- `elementWasPlacedProvisionally` renews the preview through `ScoreActions.replacePreviewElement`, as
  `elementWasPlaced` does. That replaces the element and asks nothing about the pointer.
- Both callers of `renewPreviewElement` then pass the same function. Remove the `previewSetter` parameter,
  and call `replacePreviewElement` in the method.
- The comment in `elementWasPlaced` about the layout that does not hold the placed element is the reason
  for both callers. Move it to that call in `renewPreviewElement`, and keep it true for a placement that
  no edit records: the caller discards the layout and places the preview afterward.

**Test.** Add one e2e method to `e2e/GraceEntryTest`,
`testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost`. Load `SongFixture.THREE_NOTES`, choose the
grace eighth, and click `ScoreDriver.insertionPointAfter` the first note at `MIDDLE_STAFF_LINE`. The grace
note stands between the first and the second note, and grace entry is in progress. Then click at
`HOST_STAFF_POSITION`, right of the grace note (`insertionPointAfter` its new location), and the host
stands directly after it.

**Guides.** `guides/conventions/messages.md`, `guides/subsystems/score-view.md`.

**Result:** When the user pressed in a gap between two notes to place a grace note, the app put the grace
note on the line and at once worked out where the preview belongs. It used the measurements of the line
from before the press, which did not include the grace note, so the press failed with an error. The grace
note stayed on the line, and Undo could not remove it. Now the app only swaps the preview for a new one at
that moment. It works out the preview's place after it has thrown the old measurements away. A grace note
pressed between two notes now stays there and waits for its host, as one pressed at the end of a line does.
The new e2e method in `GraceEntryTest` checks this with real clicks. It has not been compiled or run yet.

One thing goes further than the section states. After the change, nothing called `setPreviewElement` through
the `ScoreActions` interface, so it is removed from that interface. The method itself stays on `ScoreView`,
where `ScoreViewController` calls it. The Javadocs of `setPreviewElement`, `replacePreviewElement`,
`elementWasPlacedProvisionally` and `landProvisionally` now tell a caller to discard the layout of a changed
line before the preview is placed.

## ✅ Fix 2: Give the sizes of the parts of a note one owner

**Agent:** opus, medium

**Place.** `engraving/GraceNoteMetrics`, `engraving/StemMetrics`, `dom/ElementType`, `dom/ElementBounds`,
`dom/NoteElement.headBBoxSs`, `layout/AccidentalGeometry.drawnScale`, `layout/StemGeometry`,
`smufl/Anchor`, `ui/renderer/RenderingUtils`, `ui/renderer/StaffElementRenderer`.

**What is wrong.** Eight places ask "is this a grace note?" and pick a size for one part. The layout
multiplies a glyph's box by a share, and the renderer separately picks a font of the matching size. Only
comments keep the reserved room equal to the ink.

**Change.**

- `GraceNoteMetrics` becomes a record of four shares of a full-size note: head, flag, accidental and stem
  length. It has two instances, full size (all 1) and grace: head 0.8, flag 0.67, accidental 0.75, stem
  length 0.8. Rename the type for what it now is, such as `NotePartScales`. The notes on LilyPond for the
  flag and the stem length move to the grace instance.
- `ElementType` answers the instance for its kind. `computeBounds` runs in the constructor of the enum, so
  it takes the instance by kind and uses no constant of the enum.
- The standard length of a stem is `StemMetrics.STEM_LENGTH_SS` times the stem-length share.
  `StemMetrics.GRACE_NOTE_STEM_LENGTH_SS` goes. `StemMetrics.graceStemTopYSs` reads the share from the grace
  instance, so that the length has one owner. `StemGeometry.standardStemLengthSs` loses its branch.
- `NoteElement.headBBoxSs`, `AccidentalGeometry.drawnScale` and `StemGeometry.flagBBoxLocalSs` multiply by
  the share with no test of the kind. `StemGeometry.flagOriginXSs` loses its early return: its formula
  gives 0 for a share of 1.
- `Anchor` gets a `scale` method like `BBox.scale`. `ElementType.graceStemUpSE` goes, and
  `StemGeometry.computeBaseStem` scales the anchor by the head's share. The direction of a grace note is
  always up, so the choice by direction already gives the right anchor.
- `RenderingUtils` answers the font for a share. `headFont`, `flagFont`, `accidentalFont` and `fontFor` go,
  and `StaffElementRenderer` passes the share that the layout used. A share of 1 gives `MUSIC_FONT` itself.
  Each other share keeps one derived font, so that painting creates none.
- `ElementType.computeStemmedNoteBoundsSs` and `computeGraceNoteBoundsSs` become one method that uses the
  scaled box, the scaled anchors and the scaled stem length. The "stem down" values of a grace note may
  change: their only reader, `NoteAttachedStacker`, passes the direction of the note, which is up.
- `ElementBounds` holds five facts: the right edge, the top and the bottom of the head, the tip of an
  upward stem and the tip of a downward stem. The three heights become methods. `symmetric` gives a type
  with no stem the head's top and bottom as its tips. Its Javadoc is: "The measurements of an element type
  in staff spaces."
- `flagOriginXSs` keeps only its `@param` and `@return`. The reason, that the flag is scaled but the stem
  keeps its full width, becomes a comment on the formula.
- The Javadocs that link the old constants (`Accidental.glyph`, `NoteElement.headBBoxSs`,
  `AccidentalGeometry.placedAccidental`, `StemGeometry.flagBBoxLocalSs`) and the names in the setup line of
  `specs/grace-spacing.md` follow the new members. The comment in `StaffElementRenderer.renderAccidental`
  about matching the clearance goes.

A grace stem is never lengthened or shortened. That test of the kind in `StemGeometry` stays.

**Tests.** In `layout/StemGeometryTest`, `testFlagBoxAttachesAtTheStoredStemTip` and the test of stem
lengths read the shares from the type.

**Guides.** `guides/subsystems/line-layout.md`, `guides/conventions/spatial-units.md`.

**Result:** A grace note is drawn smaller than a full-size note, and each of its parts has its own size: the
head, the flag, the accidental and the stem. Before, the code that reserves room for a part and the code that
draws it each asked whether the note is a grace note, and each chose the size on its own. If one of them had
changed alone, the drawn part would no longer have matched the room kept for it. Now each kind of note answers
one set of four sizes, in the new type `NotePartScales`, and both sides read it. A change to one number there
changes the reserved room and the drawing together. The sizes are the same as before, so the score must look
the same. The two tests of the stem and the flag read the sizes from the kind of note too. Nothing has been
compiled or run yet, but the inspections of the IDE show no errors. Neither guide needed a change.

Three things go further than the section states. The size of the head is applied where the attachment point of
a stem is looked up, not only in `computeBaseStem`. The method that finds the center of a stem,
`stemCenterXSs`, uses the same lookup, so it is now correct for a grace note as well, and its Javadoc no longer
excludes one. The multiplication that gives the standard length of a stem is one new method,
`StemMetrics.standardLengthSs`, because three places need it. `ElementType.computeBounds` had a parameter that
it never used, and that parameter is gone.

## ✅ Fix 1: Record that a grace notehead is drawn at 80%

**Agent:** sonnet, low

The user decided that the head of a grace note is 80% of a full-size head. The code already draws it so.

- In `plans/design-pass-register.md`, under *Grace notes*, the line for the head keeps that it is the
  ordinary `noteheadBlack` and never `noteheadBlackSmall`. It names the head's share of the grace instance
  of Fix 2 as the owner of the size, and states no number.
- In `plans/design-pass-18c2/findings-2.md`, under Q1, the decision says 80%.
- The grace instance of Fix 2 gets a Javadoc on the head's share: the user chose the size by its look, so
  do not derive it from LilyPond.

**Result:** The app drew a grace note's head at 80% of a full-size head, but the two planning records said
70%, and nothing in the code said why it is 80%. Both records now agree with the app: the register names
the one place that sets the size and states no number, and the recorded decision says 80%. A note beside
the size says that the user chose it by its look. The app looks the same as before. Beyond what was asked,
the recorded decision now also gives the current name of the place that holds the grace sizes.

## ✅ Fix 3: Put provisional accidentals back through one scope

**Agent:** opus, medium

**Place.** `InsertionSpacingCalculator.calculateInsertion`, `EditFitGate.judge` with `stamp` and `restore`,
`MeasuredLine.from` (all in `layout`), and `dom/AccidentalChain`.

**What is wrong.** Both methods write the accidentals that an edit would give onto the real notes, measure,
and write the old ones back by hand. One that forgets the last step leaves notes with accidentals that no
undo step can remove.

**Change.**

- Add `ProvisionalStamps` to `dom`, an `AutoCloseable` built from a list of `AccidentalChain.Restamp`.
  Building it stamps each note. `close()` restores each one that was not released, and throws no checked
  exception.
- It can release given notes, matched by identity, so that they keep their new states.
- It gives the `ProvisionalStamp` of each restamp, from which `EditFitGate` works out whether the drawn
  accidental changed.
- Both methods use it in a `try (…)` block. `EditFitGate.judge` releases `Edit.detached` only for
  `Verdict.FITS`. Its contract does not change: every other note holds its old state on return, also when
  the fit check throws.
- `calculateInsertion` and `calculateStampedInsertion` become one method.
- Both forms of `MeasuredLine.from` get this precondition: "The notes that the edit reaches hold the
  accidental states that the edit gives them."

`ProvisionalInsertion` keeps its own list, because it holds the states from one user action to the next.

**Tests.** None to add. `EditFitGateTest` holds the promises of the gate.

**Guides.** `guides/subsystems/accidentals.md`, `guides/subsystems/horizontal-spacing.md`.

**Result:** Before the app accepts an edit, it checks that the line still has room. To measure, it puts the
accidentals that the edit would cause on the real notes for a moment, and then takes them off again. Two
places did this by hand, each with its own code to take them off. Now one new type, `ProvisionalStamps`, does
both halves, and Java itself runs the second half when the check ends, also when the check fails with an
error. A future check that uses it cannot forget to take the accidentals off. The app acts as before. Nothing
has been compiled or run yet; the IDE's inspections find no error in the changed files.

Three things go further than the section states:

- The two methods that put a temporary accidental on one note and take it off again are now closed to code
  outside the `dom` package. Such code gets a temporary accidental only through `ProvisionalStamps`.
- `ProvisionalStamp` now holds the whole decision about its note, and answers itself whether the accidental
  that the note draws changes. `ProvisionalInsertion` changed in one line for this.
- Four tests in `InsertionSpacingCalculatorTest` measured a line directly. Three of them did not first put the
  accidentals on the notes, which `MeasuredLine.from` now requires, and one never took them off. All four now
  measure through one helper that does both. They check the same things as before.

`accidentals.md` lists the new type. `horizontal-spacing.md` needed no change, because the type belongs to the
accidentals.

## ✅ Fix 4: Split the two questions about the tip of a stem

**Agent:** sonnet, medium

**Place.** `StemGeometry.stemTipYSs` (`layout`).

**What is wrong.** For a beamed note the method returns the tip of a stem of standard length, which is not
where the stem is drawn. A caller that asks for "the stem tip" gets a believable wrong height.

**Change.**

- `unbeamedStemTipYSs(note)` takes the two `@invariant` clauses of the present contract and the
  precondition `isNoteWithStem()`.
- `standardStemTipYSs(note)` has this contract: "The tip of a stem of the standard length of the note's
  type. No beam has set the stem yet, so this is not where a beamed stem is drawn."
- `ElementColumnBuilder.calculateStemTopSs` and `calculateStemBottomSs` choose between them by `beaming`,
  through one shared private method.
- `LayoutEngine.calculateUnbeamedStems`, `StaffElementRenderer.renderStem` and
  `StemGeometry.flagBBoxLocalSs` call the first.
- Rewrite the note "→ Pass 18f. A beamed member's column holds a standard-length stem edge on purpose" in
  `plans/design-pass-register.md` for the two methods.

The columns keep the heights that they have now.

**Tests.** Fix 25 rewrites the test. Here, `StemGeometryTest` only calls the new methods.

**Guides.** `guides/subsystems/line-layout.md`.

**Result:** Before, one method answered "where is the tip of this stem?" for every note, and a flag on
the call chose between two answers. For a note joined to a beam, the answer was the tip of an
ordinary-length stem, which is not where the beamed stem is drawn. Now there are two methods with two
names: one gives the drawn tip of a note with no beam, and one gives the ordinary-length tip that
spacing uses before the beam sets the stem. A caller cannot get the second by accident. Nothing in the
app looks different. The first method also says that its two length rules do not apply to grace notes,
because without that sentence the first rule is false for them. The line layout guide needed no change.

## ✅ Fix 25: Name each promise about stem tips in a test of its own

**Agent:** sonnet, medium

**Place.** `layout/StemGeometryTest`. Uses the two methods of Fix 4.

**What is wrong.** `testStemTipsKeepTheirLengthRulesAtEveryPositionAndStem` picks one of four rules inside a
loop, so a failure does not name the rule. The three tests before it compare values that now come from one
function, so most of their rows cannot find a difference.

**Change.**

- Split that test by promise, each over every position from `StaffPosition.MIN` to `StaffPosition.MAX`:
  `standardStemTipYSs` gives the standard length of the type; an unbeamed grace stem has its standard
  length; an unbeamed stem toward the middle line reaches at least that line; a stem against its natural
  direction is shorter by the stated amount, up to the limit; any other stem has the standard length.
- Add `layout/ElementColumnBuilderTest`, with one unbeamed and one beamed row of the check that the edge of
  a column is the tip of the stem. Both notes stand away from the middle line. Delete these two tests here.
- Keep a full-size and a grace row of the check that the flag's box starts at the tip. Delete the other
  rows and the constants and cases that nothing uses.
- The class Javadoc states what is left.

**Result:** Before, one test checked four stem length rules at once and chose among them as it ran, so a
failure did not say which rule was broken. Three other tests repeated many cases that could not find a
difference. Now each of the five rules has its own test, and each one covers every staff position and every
stem setting. A test also fails if it finds no note to check. The two checks of the space that a note takes
up in spacing are in a new test class, one with a beam and one without. The check of where the flag starts
keeps one full-size note and one grace note. The full-size one is a note far from the middle line, whose
stem is longer than usual, so the check can tell the drawn tip from the ordinary one. A failure now names
the rule in the app that broke. Nothing was compiled or run; the final check does that.

## ✅ Fix 5: Return the positions of dots as a value

**Agent:** opus, medium

**Place.** The two forms of `DotGeometry.forEachDotPosition` (`layout`).

**What is wrong.** Each calls a function with two unnamed numbers. A caller that names them in the wrong
order compiles and draws the dots in the wrong place, and a test has no result to check.

**Change.**

- Return `DotRow(double yOffsetSs, List<Double> xsSs)`: the Y of the row and the X of each dot's origin,
  from the origin of the note or the rest. The list is empty for `Dots.NONE`. One method takes a note and
  its `Beaming`, and one takes a rest. The present `@invariant` clauses move to them.
- `StaffElementRenderer.renderDots` and `RestRenderer.renderDots` loop over the row.
- Both forms of `dotsRightExtentSs` compute from the same row.
- `rowOffsetSs` takes one staff position and answers the row's distance from the middle line. Each caller
  subtracts the position of its own origin.

**Tests.** `layout/DotGeometryTest` reads the row. Its `Point` record and both collecting functions go.

**Guides.** `guides/subsystems/line-layout.md`.

**Result:** The code that works out where the dots of a note or a rest go used to hand each dot to its
caller as two plain numbers, and nothing stopped a caller from reading the height as the distance across.
`DotGeometry.dotRow` now answers one value, `DotRow`, which names the height of the row and lists the
distance across for each dot. The drawing and the space reserved for the dots both read that value, so they
cannot disagree. The dots are meant to be drawn exactly where they were. The test reads the value directly,
and now also checks the height of the row when there are no dots.

The section asks each of the two renderers to loop over the row. The two loops would be the same code, so
there is one, `RenderingUtils.drawDots`, which both renderers call, and both `renderDots` methods are gone.

## ✅ Fix 13: Promise that dots stand apart, and that a rest's dot is clear of the rest

**Agent:** sonnet, low

**Place.** The two methods of Fix 5 in `DotGeometry`.

Add these clauses. The code already does what they say:

- to both: `@invariant each dot is to the right of the one before it and does not touch it`;
- to the one for a rest: `@invariant the first dot is clear of the rest's glyph`.

List both promises under *Domain promises decided* in `plans/design-pass-18c2/record.md`.

**Result:** The code already put each dot clearly to the right of the one before it, and the first dot
of a rest clear of the rest, but neither was promised in writing. Now the spacing of the dots is
promised for notes and rests, the clear first dot is promised for rests, and both are on the list that
the review reads. Nothing
changes on screen. A later change that made dots touch, or set a rest's dot on the rest, now breaks a
stated promise.

## ✅ Fix 21: Test the promises about dots, not the formula

**Agent:** sonnet, medium

Joins finding 22: both rewrite the same assertions. Uses Fixes 5 and 13.

**Place.** `layout/DotGeometryTest`.

**What is wrong.** The expected row copies the body of `DotGeometry.dotRowSp`. Only two staff positions run,
and not the note on the highest ledger line, whose dots lie outside the range of `StaffPosition`. Every
check passes when two dots are drawn in one place.

**Change.**

- Run every position from `StaffPosition.MIN` to `StaffPosition.MAX`. Assert that the dots are in a space,
  an odd position, and that their row is the note's own or the one directly above.
- For every value of `Dots`, on notes and on rests, assert that the left edge of each dot is to the right of
  the right edge of the dot before it.
- Take the note types with `ElementType::isNote`, and create no element for the filter.

**Result:** The test of note dots tried only a note on the middle line and one just beside it, worked out
the expected height by copying the program's own formula, and passed even when two dots were drawn on top
of each other. It now tries every height from the highest ledger line to the lowest, including the highest,
where the dots are above the last height a note can have. At each height it checks what the user should see:
the dots are in a space, either the note's own or the one directly above. For notes and rests with any
number of dots, it also checks that each dot is to the right of the one before it and does not touch it.
Nothing changes in the app. The test was not run; the final check runs it.

## ✅ Fix 6: Make each phase of grace entry a type, and give the host's place an owner

**Agent:** opus, medium

**Place.** `GraceModeManager` (`ui/edit`), `PreviewElementManager` and `PreviewOverlayRegistry`
(`ui/component/score`). Make it after Fix 40.

**What is wrong.** One record holds the pending insertion for all three phases, and only a check stops the
phase that writes the pair from using it. The mouse handlers read "not waiting for the host" as "the button
is held", which includes that phase. Each question about the host's place measures the whole line again,
up to five times for one change of pitch.

**Change.**

- `ActiveGrace` becomes a sealed interface with one record for each phase: button held, waiting for the
  host, and pairing. Each holds the line component and the grace note. Only the first two hold the
  `ProvisionalInsertion`.
- `mousePressed`, `mouseReleased`, `mouseMoved`, `mouseDragged` and `mouseClicked` use a `switch` over the
  three. In the pairing phase each consumes the event and does nothing. `cancel` does nothing in that phase,
  because the pair is being recorded.
- The waiting state owns the `InsertionResult` of the host. It holds for one `LayoutResult` of the line and
  one state of the preview. It is computed when it is first asked for, and again when the component holds
  another layout or the preview was reported changed.
- `PreviewOverlayRegistry.previewDidChange` reports the change to the manager before it updates the
  overlays. `previewTypeDidChange` reports it before it calls `restorePreviewElement`. Do not compare the
  preview element by identity: `EditModeManager.decorate` changes it in place.
- `getLockedInsertionXSs` answers the X of `getHostInsertionPreview`'s result, and its Javadoc states the
  conditions once. It answers null while the button is held.
- `enterGraceNoteInsert` takes its check that the host fits from the same result.
- `PreviewElementManager.trackMouse` in grace entry asks only whether a host can be placed, and stores no
  mouse X.
- Wrap the comment in `resetState` about the abort and the commit at the width of its neighbors.

There is no stored result beside a phase flag.

**Tests.** No unit test. The e2e methods in the final check exercise each phase.

**Guides.** `guides/subsystems/score-view.md`, `guides/subsystems/horizontal-spacing.md`.

**Result:** Placing a grace note has three phases: the button is held, the note waits for its host, and the
pair is recorded. The code kept all three in one record with a phase label, so code for one phase could use
data that was valid only in another. For example, a request to cancel while the pair was being recorded
would have tried to remove the grace note a second way. Now each phase is a type of its own, and the
recording phase does not hold the data that a cancel or a measurement needs. In that phase, mouse events and
a cancel do nothing.

The place where the host will stand was measured again for each question about it. Now the waiting phase
keeps the measurement, and measures again only when the line has a new layout or the preview was reported
changed. The check that the host fits on the line uses the same measurement. A mouse move while the note
waits asks only whether a host can be placed, and measures nothing itself. The user sees no difference,
except that the app does less work when the pitch of the preview changes. The IDE inspections report no
errors in the three changed classes. Nothing has been compiled or run yet.

Two things go further than the section states. The question for the index of the host's slot now fails with
an error unless a grace note waits for its host, where it once answered in all three phases; both callers ask
it only then. The register entry for pass 22 cites lines of `GraceModeManager` that moved, so its line
numbers are corrected.

## ✅ Fix 16: Delete the update of the connecting line that never has an effect

**Agent:** sonnet, low

Uses Fix 6.

**Place.** `PreviewOverlayRegistry.previewDidMove` (`ui/component/score`).

**What is wrong.** The method runs when only the insertion index of the preview changed. It also updates the
overlay that draws the line from a waiting grace note to the preview of its host. That overlay shows only
while a grace note waits, and then the index is fixed at the host's slot, so the method never runs. When the
wait starts, `PreviewElementManager.restorePreviewElement` drops the old hover, and when it ends,
`reanchorPreviewElement` reports a change. Both go through `previewDidChange`, which updates the overlay.
The comment says that the line first appears through this method, and that its X never moves. Neither is true.

**Change.**

- Delete the update of `graceGlissandoOverlay` in `previewDidMove`, and the whole comment above it. The
  method then updates only `overlay`. Keep `previewDidChange` as it is.
- Add to the Javadoc of `previewDidMove`: "Never while a grace note awaits its host, whose slot is fixed."

**Tests.** None: nothing that the user sees changes.

**Result:** Before, each move of the preview also asked the line from a waiting grace note to its host to
update, although that update never had an effect, and a comment there gave a false account of when the line
appears. Now the move updates only the preview, the false comment is gone, and the method's description says
that it does not run while a grace note waits for its host. The user sees no change.

## ✅ Fix 7: Give the tempo controls the function that opens the prompt

**Agent:** sonnet, medium

**Place.** The constructors of `TempoSection` and `TempoDialog` (`ui/dialog`).

**What is wrong.** `TempoSection` takes the main window only to build that function, so its tests build a mock
application.

**Change.**

- `TempoSection` takes a `Consumer<OtherValueComboBox>` in place of the main window, and passes it to its
  combo box. Its `@param` says that it opens the prompt of the "Other…" row for the combo it is given.
- `TempoDialog` builds the function, with the `OtherValuePrompt`, the `OtherValueController` and the
  `OtherValueDialog` that it opens. Its own constructor keeps its parameters.

**Tests.** `TempoSectionTest` passes a function that does nothing, and uses no `MockEnvHelper`.

**Guides.** `guides/conventions/dialogs.md`.

**Result:** Before, the tempo controls received the main window only so that they could build the prompt
behind "Other…", so their tests had to build a mock application. Now the tempo dialog builds that prompt and
hands the controls a function that opens it. The tests pass a function that does nothing and need no mock
application. The app looks and acts as before. No guide statement became wrong, so no guide changed.

## ✅ Fix 24: Test every kind of tempo in the round trip

**Agent:** sonnet, low

**Place.** `ui/dialog/TempoSectionTest`, `testSetTempoThenGetTempoRoundTrips`.

**What is wrong.** Only a text-only mark is tried. If the controls always answered with text only, an edit in
the dialog would remove the metronome mark, and this test would pass.

**Change.** Make it one parameterized test with three rows: text only, a metronome with a description, and a
metronome with none. Compare the whole `Tempo`. Name it for the promise: the controls give back the tempo
that they were given.

**Result:** The test loaded only a text-only tempo into the dialog's tempo controls, so controls that
always answered "text only" would have passed it, while an edit in the dialog removed the metronome mark.
It now runs three times: text only, a metronome mark with a description, and a metronome mark without one.
Each run checks that the controls give back the whole tempo they were given. The test tempos of the class
now use an eighth-note beat, which is not the default, so controls left untouched cannot pass.

## ✅ Fix 38: Prove the two rules of the tempo controls with real events

**Agent:** opus, medium

Uses Fix 7.

**Place.** `TempoSection`, `TempoDialog`, `ui/dialog/TempoSectionTest`, `e2e/SongTempoDialogTest`.

**What is wrong.** Two unit tests check only that bindings are wired: that the checkbox is disabled while the
description is empty, and that the "(none)" row is barred while the checkbox is checked. The guides give
wiring to e2e tests, and no e2e method proves these rules. The tests find the controls by class, because the
description combo and the checkbox have no component name.

**Change.**

- Name both controls with constants beside `TEMPO_TYPE_COMBO` and `TEMPO_SPINNER` in `TempoSection`:
  `tempo-description-combo` and `tempo-show-only-description`. `TempoDialog` exports them as it does the
  other two.
- Delete `testCheckBoxIsDisabledWhileTheDescriptionIsEmpty`, `testNoneRowIsBarredWhileTheCheckBoxIsChecked`,
  `childOfType` and what nothing then uses, `NONE_INDEX` included.
- Add one e2e method to `SongTempoDialogTest` for both rules. Open the dialog with
  `AttachmentDialogDriver.openSongTempo`. Choose the "(none)" row: the checkbox is disabled. Choose a
  description: the checkbox is enabled. Check it, then choose "(none)" again: the description stays. Cancel.
- Add a second e2e method, for the wiring that Fix 7 moves: the "Other…" row opens the prompt, and OK selects
  the entered value in the combo. The prompt is `OtherValueDialog`. Give its text field a component name if
  it has none.

**Guides.** `guides/conventions/dialogs.md`.

**Result:** Before, two unit tests set the tempo controls from code and checked that one control followed the
other. No test showed that the rules hold for a person who uses the mouse. Those two tests are gone. Two new
e2e tests, `testShowOnlyTheDescriptionNeedsADescriptionAndKeepsIt` and
`testTheOtherRowOpensThePromptAndOkSelectsTheEnteredDescription`, open the real tempo dialog and click its
controls. The first shows that "show only description" is available only while there is a description, and that
"(none)" cannot be chosen while the box is checked. The second shows that "Other…" opens its prompt, and that
OK there selects the typed text. Neither has been compiled or run yet. The app looks and acts as before.

Two things go further than the section states. The class of the prompt, `OtherValueDialog`, is now public, as
the other dialogs are that an e2e test opens, because the tests are in another package. The step "click a field
and replace its text" was private to `SongSettingsDialogTest`. The new test needs it too, so it is now
`DialogDriver.enterText`, and the 22 calls in `SongSettingsDialogTest` use it there. No guide statement became
wrong, so no guide changed.

## ✅ Fix 11: Name the column of an element on no line for what it is

**Agent:** sonnet, low

Rename `ElementColumnBuilder.buildLightweightColumn` to `buildOffLineColumn`. It leaves nothing out. Its
Javadoc stays.

**Result:** The method that measures the room taken by an element that is on no line, such as the preview,
had a name that suggested it left something out. It is now `buildOffLineColumn`, which says what it is for.
Its two callers in the app and the one test that uses it follow the new name. The app acts as before.

## ✅ Fix 8: Split the placement of the preview from that of the paste marker

**Agent:** opus, medium

**Place.** `LayoutHitTester.calculateInsertionXSs`, and the method of the same name on `LayoutResult`
(`layout`).

**What is wrong.** Nothing states the promise that callers rely on. A yes/no parameter selects one of two
behaviors, and for one of them the mouse position is ignored and the caller passes 0.

**Change.** Two methods on both classes, with a shared private remainder and no change of behavior:

- `previewXSs`, for the preview. It takes the insertion index, the mouse X, the preview element and the line,
  and can place the preview on the element under the mouse. `PreviewElementOverlay` calls it.
- `insertionMarkerXSs`, for the paste marker. It takes the insertion index, the element and the line.
  `InsertionMarkerOverlay` calls it, and its comment about the ignored mouse position goes.

Both state:

- the precondition that `line` is the line that this result lays out, as it is now;
- `@invariant` after the last element of a line that has room to spare, the X is where the committed layout
  puts the element;
- `@invariant` when the element does not fit there, it is centered in the room between the last element and
  the final barline, or the end of the staff when the line has none.

List the two promises under *Domain promises decided* in `plans/design-pass-18c2/record.md`. In
`plans/design-pass-register.md`, the note for pass 18o about the preview and marker X names the two methods.

**Tests.** `layout/LayoutHitTesterTest` calls `previewXSs`.

**Guides.** `guides/subsystems/horizontal-spacing.md`, `guides/subsystems/score-view.md`.

**Result:** One method found the horizontal place of both the preview and the paste marker. A yes/no value
told it which one was meant, and the caller for the paste marker had to pass a mouse position that was then
ignored. There are now two methods. `previewXSs` places the preview, and puts it on the element under the
mouse when there is one. `insertionMarkerXSs` places the paste marker, and takes no mouse position. Both use
the same private calculation for a place before, between or after the elements, so the preview and the marker
stand where they stood before.

Both methods now state what a caller must pass and the two promises about the end of the line. The preview's
promises hold only while the mouse is over no element, because an element under the mouse decides the place
instead, so its description says that too. The full text is on `LayoutHitTester`, and the methods of the
same names on `LayoutResult`, which only pass the call on, refer to it, so that the text exists once.

The record lists the two promises. In the register, the note for pass 18o names the two methods, and the
note for pass 18m has the new count and places of the methods that pass calls on. The two guides say nothing
that this fix makes wrong, so they did not change.

## ✅ Fix 36: Require a column for every element of the line

**Agent:** sonnet, medium

Uses Fix 40, which removes the one call that reaches `LayoutHitTester` with a layout older than its line, and
the precondition of Fix 8. Do not make this fix without Fix 40: a press that enters a grace note anywhere on
a line would throw.

**Place.** `LayoutHitTester`: `findElementAtXSs`, `findInsertionIndex`, and the two methods of Fix 8 with
their shared remainder.

**What is wrong.** A layout holds one column for each element of its line. The code still answers a missing
column with a skipped element, the end of the line or the place of a first element. Such an answer is a
believable wrong place, and it hid the defect of Fix 40.

**Change.**

- Every lookup of a column by `line.getElement(…)` uses `LayoutResult.requireElementColumn`. The null
  branches, the `continue` statements for a missing column, and the fallbacks to `firstElementXSs` go.
- `firstElementXSs` stays for a line with no elements.
- `findElementAtXSs`, `findInsertionIndex` and `hitTestMidLineKeyEdit` state the same precondition as Fix 8,
  on both classes.

**Tests.** None: no caller can reach a missing column.

**Result:** The code that finds what is under the mouse, and where the preview or the paste marker goes,
used to carry on when an element of the line had no position in the computed layout. It skipped the element
or answered with a place that looked right and was wrong. It now stops with an error at once. The one
exception to "every element has a position" is gone, so such a fault can no longer pass unnoticed. A line
with no elements still places its first element as before. The three search methods, on both classes, now say
that the line must be the one the layout was made from. Nothing changes on screen for a correct layout.

## ✅ Fix 27: Test the preview's place for every element that can be appended

**Agent:** sonnet, medium

Uses Fix 8.

**Place.** `layout/LayoutHitTesterTest`.

**What is wrong.** The promise holds for any element, and the test tries a grace note and a plain note. The
test with lyrics does not check that its words widen the gaps.

**Change.**

- Take the rows from `ElementType.values()`, limited to the types that `Line.canInsertRunAt` allows after the
  last element of the line, and add a note with an accidental. Each is a parameterized row with its type in
  the name. Keep the run over every position of the note in front.
- Use a line that is not the song's last, so that no final barline takes part.
- In the lyric test, assert first that the last gap is wider than on the same line without lyrics.

A type whose preview is not where the layout puts it is a defect in `previewXSs`. Correct it there, and do
not remove the row.

**Result:** The test tried only a grace note and a plain note at the end of a line. It now has one row for
each kind of element that can be put after the last element of a line, named by that kind, and one for a
note with a sharp. Each row checks, for every position of the note in front, that the preview stands where
the element lands once it is really on the line. All the lines are followed by another line, so none ends
with a final barline. The test with lyrics first checks that the words make the gap before the preview wider
than on the same line without words.

Two kinds are left out, although the general rule for insertions allows them, because no edit can make a line
that ends with one. A key change may only stand behind a barline and in front of a note. The final double
barline is placed only by the song itself. Every row passes.

## ✅ Fix 9: Name the columns around a gap, and give the final barline its own question

**Agent:** opus, medium

**Place.** Both forms of `HorizontalSpacingCalculator.buildSpring`, with `syllableCollisionFloorSs` and
`lyricGapRequirementSs`; `LyricLift.lyricRequirementSs`; `LayoutEngine.positionTerminalFlushRight` (`layout`).

**What is wrong.** The short form claims to be the whole spacing of a pair and to need nothing afterward, but
the layout then applies the lyric lift and the optical corrections. The long form takes four columns that can
be swapped.

**Change.**

- Add the package-private record `ColumnGap(prev, curr, beforePrev, afterCurr)`. The last two are null where
  the line has no such column. One factory takes a list of columns and the index of a gap.
- The long form of `buildSpring`, the two lyric methods and `LyricLift` take it in place of the four columns.
  `buildSpring` becomes private.
- Replace the short form with a method that answers only the smallest distance allowed between the origins of
  a pair, with no hairpin and no other column counted. `positionTerminalFlushRight` calls it.
- Remove the two sentences "Only the hairpin minimum-length reservation consults it" and "Beam handling ends
  here: every downstream stage can stay beam-unaware."
- In `plans/design-pass-register.md`, correct the sentence that says that `InsertionSpacingCalculator` and
  `LayoutHitTester` read `buildSprings` and `buildSpring`. Both read `buildIdealSprings`.

**Guides.** `guides/subsystems/horizontal-spacing.md`, `guides/subsystems/lyrics.md`.

**Result:** The code that computes the distance between two neighboring columns took four columns in a row:
the two around the gap, and the one on each far side. A caller could swap two of them and the compiler would
not notice. The four now travel together as one value, `ColumnGap`, which is built from the list of columns
and the position of the gap, so the order is decided in one place.

The step that moves the final barline to the right margin asked for the whole spacing of a pair, with a
description that wrongly said nothing is added to it later, and then used only the smallest distance. It now
calls `calculateMinimumPairDistanceSs`, which gives only that distance and states what it leaves out: a hairpin
between the two columns, and the syllable of a grace note in front of them. The full spacing of a pair is now
private to `HorizontalSpacingCalculator`. The formulas are the same, so no line should be spaced differently.

Three changes go further than the section states. The new method takes no line rest, because the smallest
distance never depends on it. The distance from a grace note to its host was written out in several places in
the calculator, and is now one method, `idealGraceHostDistanceSs`. The register also cited old line numbers for
the two callers, which are corrected. `guides/subsystems/horizontal-spacing.md` lists the new type;
`guides/subsystems/lyrics.md` needed no change.

## ✅ Fix 15: Make the grace gap's allowance private

**Agent:** sonnet, low

`HorizontalSpacingCalculator.GRACE_HOST_COMPRESSION_ALLOWANCE_SS` is used only in its own class, and its
Javadoc links a private constant. Make it private.

**Result:** The amount by which a crowded line may tighten the gap between a grace note and its main note was
visible to the whole codebase, although only the spacing calculator used it. It is now private to that
calculator. The app spaces notes exactly as before.

## ✅ Fix 10: State where the origin of a note is

**Agent:** sonnet, low

**Place.** The class Javadocs of `NoteGeometry`, `StemGeometry` and `AccidentalGeometry` (`layout`), and
`guides/concepts/spatial-units.md`.

They say that positions are measured from the center of the notehead. That is true only of Y.

- Add the term *Note origin* to the guide: the left edge of the notehead, at its vertical center, with X
  growing to the right and Y growing downward.
- Each class says only that coordinates are in staff spaces from the note's origin.

**Guides.** `guides/conventions/guides.md`.

**Result:** The descriptions of the three classes that position a note's head, stem, flag and accidental said
that positions are measured from the center of the notehead. That was wrong for the horizontal direction:
they are measured from the left edge of the head. Each description now says only "from the note's origin",
and the guide of measurement terms defines *Note origin*. A developer who reads it no longer places a mark
half a notehead off. The app behaves as before.

## ✅ Fix 12: Hand the unfinished column to pass 18f

**Agent:** sonnet, low

Add a finding for pass 18f to `plans/design-pass-register.md`, beside its others. `ElementColumnBuilder`
creates an `ElementColumn` and then sets its notehead width, the width of the first letter of its syllable,
and its two gaps to the next syllable. A column takes all four at construction, and the setters go. The
warning on `buildOffLineColumn` that no column with a lyric may follow it then goes too. Change no Java.

**Result:** The list of design passes now holds this as a finding for pass 18f. Before, nothing recorded
that a column is created unfinished and completed afterwards by four separate calls. Pass 18f will now
find it. The app behaves as before, because no code changed.

## ✅ Fix 14: Remove clauses that no caller needs

**Agent:** sonnet, medium

- `ElementType.computeKeySignatureBoundsSs`: keep that this is only the lowest width and that the element
  gives the real one. Link `KeyChangeElement#getGlyphWidthSs()` in place of the method that does not exist.
- `KeyChangeElement.getGlyphWidthSs`: delete the Javadoc. In `StaffElement.getGlyphWidthSs`, delete "the
  spacing column and the click hit rect read this, so a key signature is as wide to the mouse as on the
  staff".
- `ElementColumnBuilder.calculateRightExtentInternal`: delete the Javadoc. In `ElementColumn.stemDirection`,
  delete the reference to `NoteElement#direction`, and keep that a grace note reports `UP`.
- The constructor of `OtherValueComboBox`: delete the `@effects` clause.
- `OtherValueComboBox.setSelectedItem`: delete the paragraph about the routes that end there. Keep that the
  prompt opens after the call returns, with the selection unchanged. The reason for the delay becomes a
  comment on the `invokeLater` line.
- `OtherValueComboBox.EMPTY_INDEX`: delete the paragraph about its visibility and the test.
- The constructor of `TempoSection`: its `@effects` says only that the controls are consistent on return.
  `setTempo`: delete the first sentence and the `@effects` clause.
- `PreviewElementManager`: delete the Javadoc of `currentMouseXSs`, the Javadoc of `shouldShowPreviewOn`, and
  the second sentence of `graceHostPreviewSourceIndexOn`.

**Result:** The documentation comments named above told a caller things they did not need to know,
and one of them pointed to a method that does not exist. Those clauses are removed. The comment on the
lowest width of a key signature now links the method that gives the real width. The reason why the
"Other…" prompt opens late is now a comment on the line that delays it. The app behaves as before.

## ✅ Fix 17: Bring the register up to date

**Agent:** sonnet, low

In `plans/design-pass-register.md`:

- row 18c2 lists its target without `ElementSeat` and `NoteColumnGeometry`, which do not exist;
- row 18c3 says that `SlideGeometry` takes `NoteGeometry.inkLeftSs`, `DotGeometry.dotsRightExtentSs` and the
  note geometry types;
- the note for pass 18f about the left and right extents says that `ElementColumnBuilder` reads the left edge
  from `NoteGeometry.inkLeftSs`, and adds only the flag and the room for a fall.

**Result:** The register (the list of planned design passes) named two types that do not exist, both as
part of pass 18c2 and as what the next passes would use. All three places now describe the code as it
is, so a later pass does not look for missing types. The target of row 18c2 also gains `DotRow`, the new
value that holds the places of augmentation dots, which the section did not name. The line numbers that
the register gives for centering over the notehead, its callers and the line layout guide were out of
date and are corrected.

## ✅ Fix 19: Test what the names of the accidental test promise

**Agent:** sonnet, medium

**Place.** `layout/NoteGeometryTest`,
`testTheDrawnAccidentalLiesInTheReservedSpaceAndShortensTheLedgerLines` and its source.

**What is wrong.** A ledger line that nothing shortened also clears the accidental, so the test passes without
any shortening. The reserved left edge is checked in one direction only. A failing row does not name its
accidental.

**Change.** Two tests over rows of a record with the size, full-size or grace, and the `Accidental`, both in
the display name. The test builds the note.

- At the height of the accidental, the left edge of the ledger line is midway between the right edge of the
  accidental and the left edge of the head. At a height outside the accidental's box, it is further left.
- `NoteGeometry.inkLeftSs` equals the smaller of the left edges of the head and the accidental. Add a
  full-size and a grace note that draw no accidental, where it equals the left edge of the head.

**Result:** Before, one test of notes with accidentals passed even if the ledger lines (the short lines for
notes outside the staff) were never shortened, checked the reserved left edge in one direction only, and did
not say which accidental had failed. Now two tests cover every accidental on full-size and grace notes, and
each failing case is named. The first fails unless a ledger line beside the accidental stops midway between
the accidental and the notehead, and a line above or below the accidental reaches further left. The second
fails unless the left edge of the note's ink is exactly the left edge of the head or the accidental,
whichever is further left, also for notes without an accidental. So a lost shortening, or too much or too
little reserved room, is now caught. The tests have not been run yet.

## ✅ Fix 20: Check a written grace stem above and below the middle line

**Agent:** sonnet, medium

**Place.** `io/musicxml/MusicXmlPositionStandardTest`, `testTheStemOfAGraceNoteIsMeasuredFromTheTopLine`.

**What is wrong.** The only note is on the middle line, position zero, so a wrong sign writes the same number.

**Change.** Make it parameterized: the middle line, one position above it and one below. Work out each expected
value from the MusicXML documentation that the class Javadoc names, not from the code. Use
`MusicXmlTags.STEM`, and delete the local `STEM`.

**Guides.** `guides/subsystems/musicxml.md`.

**Result:** The test wrote a grace note only on the middle line, where a writer that moved the stem tip the
wrong way for higher or lower notes would still pass. It now runs three times: one position above the middle
line, on it, and one below. It expects the tip 13, 8 and 3 tenths of a staff space above the top line, and
exactly one stem with a position in the file. A sign error in the note's height now fails the test. The test
also uses the shared name of the stem element instead of its own copy. It has not been compiled or run.

## ✅ Fix 23: Ask the fit gate for its verdict

**Agent:** sonnet, medium

Uses Fix 3.

**Place.** `layout/InsertionSpacingCalculatorTest`,
`testAnEditThatCanLeaveASyllableMissingIsAcceptedExactlyWhereTheLineItLeavesFits`.

**What is wrong.** The test stamps the notes by hand, as `EditFitGate` does, and never calls the gate. If the
gate stopped doing so, the test would pass.

**Change.** Move the test with its cases to `EditFitGateTest`. Take the verdict from
`EditFitGate.judge(ProjectedEdit, LyricMeasurement)`: the edit is accepted exactly where the line that it
leaves fits. Delete the stamping. `EditFitGateTest` already compares verdicts over line widths, so use one
helper for both, in `LineLayouts` where a third class needs it (Fix 28).

**Result:** Before the app accepts an edit, a gatekeeper checks that the line it leaves still has room. The test
of nine edits that can leave a note without its syllable did the gatekeeper's preparation itself and never
asked it, so it would have passed even if the gatekeeper stopped preparing the line correctly. The test now
asks the gatekeeper for its verdict, and fails unless that verdict matches, at every line width tried, whether
the finished line really fits. It now lives with the other gatekeeper tests, in `EditFitGateTest`.

The section puts the shared comparison in `LineLayouts` only once a third class needs it. It is there now,
because two classes already need it and a copy in each would repeat it. For the same reason `LineLayouts` also
holds the fine line widths, the song with tied notes, the edit that puts a rest on the second note and the two
values these share. Fix 28 therefore finds the comparison helper already moved; what it still has to move is
the tests and any song builder that only then has two users. Nothing has been compiled or run yet; the IDE's
inspections find no error in the three changed files.

## ✅ Fix 28: Move the tests of a measured line to a class of their own

**Agent:** sonnet, medium

Make it after Fix 23.

**Place.** `layout/InsertionSpacingCalculatorTest`.

**Change.** Move these to a new `layout/MeasuredLineTest`, because they test `MeasuredLine` and never call the
insertion calculator: `testAnExistingKeyChangeIsMeasuredAgainstThePastedKeyInFrontOfIt`,
`testAKeyChangeThatThePasteRemovesIsNotMeasured` and
`testARestOnTheSecondNoteOfAGlissandoIsAcceptedExactlyWhereTheLineItLeavesFits`. Move to `LineLayouts` the
helper that compares verdicts over line widths, and any song builder that two classes then need. Correct the
Javadoc of `InsertionSpacingCalculatorTest` to what stays. In `plans/design-pass-register.md`, the 18o note
about the rest on the second note of a glissando names the new class.

**Result:** The test class for the insertion calculator (which works out where an inserted note lands) also
held three tests that only check how a line is measured. Those three are now in a class of their own,
`MeasuredLineTest`, and each class's description states only what it tests. Nothing needed to move to
`LineLayouts`: the comparison over line widths was already there, and no song builder is used by both classes.
The register names the new class in the 18o note and in the list of fit tests in the 18q note.

## ✅ Fix 26: Check the least width of a key signature against every key

**Agent:** sonnet, low

**Place.** `dom/KeySignatureExtentTest`,
`testTheKeyChangeTypeReservesAFloorNoDrawnSignatureFallsUnder`.

It tries three signatures, and not the narrowest, one sharp and one flat. Take the rows from
`accidentalRunCases()`, without the rows that draw nothing. Delete `KeySignatureFloorCase` and
`keySignatureFloorCases`.

**Result:** The test that says no key signature is narrower than the room kept for one before its
keys are known checked three signatures, and none had a single sharp or flat. It now checks every
key, both without a key before it and after a key of the other type. It leaves out the one change
that draws nothing (no sharps or flats to no sharps or flats). So the narrowest signatures are now
checked.

## ✅ Fix 30: Correct the name of a kerning row

**Agent:** sonnet, low

In `KeySignatureExtentTest.kerningCases`, the row with the natural at 0 and the neighbor at -3 says "a natural
three positions above its neighbour touches it". Positions grow downward. Change "above" to "below".

**Result:** The name of one test case said that the natural sign was above the accidental beside it, when the
case places it below. The name now says "below". The test checks the same thing as before; only a failure
report reads differently. The final check needs no added test class for this, but `KeySignatureExtentTest`
is the class that holds the case.

## ✅ Fix 29: Empty the list of opened prompts before each test

**Agent:** sonnet, low

In `ui/dialog/OtherValueComboBoxTest`, one instance serves all tests, and nothing empties `prompted`. Clear it
in a `@BeforeEach`.

**Result:** The tests of the drop-down with an "Other" row share one list that records each drop-down whose
text prompt opened. Nothing emptied the list, so a prompt that one test opened stayed in it for the next test,
and a check of which prompts opened could then pass or fail because of the order of the tests. The list is now
emptied before each test.

## ✅ Fix 18: Correct the formatting slips that are left

**Agent:** sonnet, low

Make it last. Other fixes rewrite some of these lines. Correct each one that is still there: no space after a
comma in the constructor of `TempoDialog` and in `TempoSectionTest.tempoSection`; the unwrapped comment in
`GraceModeManager.resetState`; two blank lines after `DotGeometryTest.noteTypes`.

**Result:** None of the listed slips is left, so no code changed. Both constructor calls have a space after
each comma, the comments in `resetState` are wrapped, and one blank line follows `noteTypes`.

## ✅ Fix 41: Remove an unused parameter and an unused constant, and correct a test helper's Javadoc

**Agent:** sonnet, low

Three independent changes. Nothing that the user sees changes.

- `RenderingUtils.drawLedgerLine` (`ui/renderer`) never uses its parameter `invariants`. Remove it. The method
  also takes the left X, the right X and the Y as three bare numbers that can be swapped. Take the
  `NoteGeometry.LedgerExtentSs` that its one caller already holds in place of the first two:
  `drawLedgerLine(g2, extent, ySs)`. Keep its comment about the color. The caller,
  `StaffElementRenderer.renderLedgerLines`, then has no use for its own `invariants` parameter: remove that
  too, and the argument at its one call.
- `HorizontalSpacingCalculator.DEFAULT_COLUMN_GAP_SS` (`layout`) has no reader. Delete it. The normal gap
  between notes is the song's line rest.
- The Javadoc of `StaffElementFactory.graceQuaver()` (`src/test/java/songscribe/dom`) says "one staff position
  above". The note is at position 1, and positions grow downward. Change "above" to "below". The position
  stays.

**Tests.** None to add.

**Result:** The method that draws a ledger line (the short line through or beside a note above or below the
staff) took a value that it never used, and took the left end, right end and height as three loose numbers that
a caller could pass in the wrong order. It now takes the two ends as one value and the height, and the unused
value is gone from it and from its caller. An unused spacing constant (a second "normal gap" between notes) is
deleted, so only the song's line rest sets that gap. The description of a test helper said its grace note sits
above the default position; it now says below, which is where the note is. Nothing that the user sees changes.

## ✅ Fix 42: Delete the members of the layout result and the score view that nothing calls

**Agent:** sonnet, low

**What is wrong.** Nothing in production or test code uses the members below. A reader can take them for a part
of how the app works.

**Change.**

- `LayoutResult` (`layout`): delete `getContentAboveStaffSs`, `getContentBelowStaffSs` and
  `staffTopYSsInLine`. The fields `contentAboveStaffSs` and `contentBelowStaffSs` and their builder setters
  stay, because other methods read them.
- The Javadoc of `LayoutResult.staffBottomYSsInLine` points to `staffTopYSsInLine` for its reason. It gives the
  reason itself: derived from `{@link #paintAboveMidlineSs}`, not from the measured content above the staff,
  because the staff is drawn at the painted midline.
- `ScoreView` (`ui/component`): delete `isDragDisabled` and `setDragDisabled` with the field `dragDisabled` and
  its comment; `getSheetSize` with the field `sheetSize`; `getViewState`; and the enum `ConnectionType`. The
  field `viewState` stays, because `getMode` and `setMode` use it.
- Run `ide_optimize_imports` on both files.
- No entry of `plans/design-pass-register.md` names a deleted member, but the deletions move lines that it
  cites. Look up each symbol that it cites in `LayoutResult.java` or `ScoreView.java` with a line number, the
  short forms such as `:344-414` included, and correct each number that is wrong.

`ScoreView.setActiveScript` has no caller either. Do not delete it: the register keeps it for pass 25, because
the user plans a control that changes the script shown.

**Tests.** None. At the end, run `./scripts/compile.sh --test`, because the final check has already run.

**Result:** The layout result and the score view offered members that nothing in the app or its tests called,
so a reader could take them for part of how the app works. They are deleted, and the reason for where the
bottom of the staff is measured from now stands on that method itself. The app acts as before. The line
numbers that the design pass register cites in these two files are corrected. The compile of the app and test
code succeeded.

## ✅ Final check

**Agent:** opus, medium

Run `./scripts/compile.sh --test`, then the unit test classes that cover the fixes: `StemGeometryTest`,
`ElementColumnBuilderTest`, `DotGeometryTest`, `NoteGeometryTest`, `LayoutHitTesterTest`,
`InsertionSpacingCalculatorTest`, `MeasuredLineTest`, `EditFitGateTest`, `KeyEditFitCalculatorTest`,
`LyricEditFitCalculatorTest`, `HorizontalSpacingCalculatorTest`, `LayoutEngineTest`, `ElementTypeTest`,
`BeamTest`, `KeySignatureExtentTest`, `ProvisionalInsertionTest`, `MusicXmlPositionStandardTest`,
`TempoSectionTest` and `OtherValueComboBoxTest`.

Then the main session runs the e2e methods, first the new ones in a run of their own:

- `GraceEntryTest.testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost` — new (Fix 40). It also takes
  grace entry through all three phases of Fix 6.
- the two new methods of `SongTempoDialogTest` (Fixes 7 and 38).

Then the affected ones:

- `GraceEntryTest.testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease` — Fix 6 changes how a drag is
  handled while the button is held.
- `GraceEntryTest.testEscapeBeforeTheHostPlacesThePreviewAgain` — Fix 6 changes how grace entry is cancelled
  while the note waits. Fix 36 changes how the preview after the last note is found.
- `GraceEntryTest.testAGraceNoteWhoseHostHasNoRoomIsRemovedWithAnAlertAndNoUndoStep` — Fix 6 changes where the
  check for room gets its result.
- `PreviewAfterSongChangeTest.testAfterAnInsertionInAGapThePreviewStaysInThatGap` — Fixes 8 and 36 change how
  the preview is placed in a gap, on a layout that follows a change of the line.
- `LaterClicksOfAGestureTest.testADoubleClickThatPlacesAPasteOnlyPastes` — Fix 8 changes how the paste marker is
  placed.
- `SongSettingsDialogTest.testTheNumberChangesTheTitlePreviewAsItIsTyped` — Fix 38 moves the step that types
  into a field to `DialogDriver`. This is the shortest method of that class that uses it.

The user must look at the score for one thing that no test reads: grace notes with a flag and an accidental,
and dotted notes and rests, look the same as before Fixes 2 and 5.

Run `ide_optimize_imports` on every changed Java file, and `jet_brains_run_inspections` on each changed
production file.

**Result:** Both source trees compile, and all 19 unit test classes pass. One test failed in the first run:
the row of Fix 27 for the final double barline, the bar that ends a song. The test tried to put that bar at
the end of a line, and the song refused, because only the song itself places it. The user cannot do this
either: the command for that bar only changes the bar that already ends the song. The app was right and the
row was wrong, so the row is gone, and the test names the two kinds that no edit puts at the end of a line.
Every other kind passes: its preview stands where the element lands.

The cleanup of imports changed no file. The inspections found no error in the changed production files. They
gave style warnings and warnings about unused code; those that were checked are on lines that the fixes did
not write. The look at the score is still to be done.

**E2e results:** All nine methods passed in their first run: the three new ones, then the six affected ones.
No test needed a revision.
