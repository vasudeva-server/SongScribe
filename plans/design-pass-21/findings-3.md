# Design Pass 21 — Findings of Step 3: Unrepresentable States and Placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

**Counts.** Guards retired: 2 (the `null` test and the empty test of `preparePaste`, C1, with the
`EMPTY` arm that answered them), one of them on a `@Nullable`. Types introduced to carry an invariant
that the code checks at runtime: 0. The one new type (C8) removes a duplication.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `preparePaste` cannot be reached with an empty clipboard: the test and `FragmentInsertOutcome.EMPTY` go

**Structure.** `ClipboardManager.getFragment()` becomes `requireFragment()`, which returns a
non-null `Fragment` and throws when the clipboard holds none, as
`guides/conventions/null-handling.md` states for `requireXxx()`. `preparePaste` calls it. The test
at `ui/component/ScoreViewController.java:740-742`, the value `FragmentInsertOutcome.EMPTY` (`:693`)
and its arm in `ui/edit/PasteModeManager.java:84` are deleted. The private field
`ClipboardManager.fragment` stays `@Nullable`: nothing is copied at first. It holds under every
answer to Q1, because under each one no `Fragment` is empty.

**Evidence.** `preparePaste` has two callers (`ide_find_references`, production:
`ScoreViewController.java:832`, `PasteModeManager.java:80`). The first is in `paste()`, which only
`PasteAction.performOn` calls (`ui/action/PasteAction.java:58`), and the action is enabled only
while the clipboard holds content (`PasteAction.java:53`). The second runs only in paste mode, which
only `paste()` enters (`ide_find_references` on `PasteModeManager#enter`:
`ScoreViewController.java:821`). While the mode is pending every action is off, Cut and Copy
included (`UIAction.enableFromInsertionPointMode`), so the clipboard cannot change.

**The structure this rules out.** `PasteModeManager` takes the fragment when the mode is entered and
passes it to `preparePaste`. Its con: `PasteModeManager` is a singleton that exists before any
paste, so it needs a `@Nullable` field and its own check in `insertionPointChosen`.

### C2. `FragmentInsertOutcome.LINE_FULL` goes; `DECLINED_BY_ALERT` covers it

**Structure.** `refusalToLand` returns `DECLINED_BY_ALERT` for the line that is full
(`ScoreViewController.java:813`). The enum holds `CANCELLED` and `DECLINED_BY_ALERT`.

**Evidence.** The one reader of the reason handles both in one arm
(`PasteModeManager.java:84`), and both have shown an alert (`ScoreViewController.java:803-811`).
`ide_find_references` on `FragmentInsertOutcome`: no test names a value.

**The structure this rules out.** Three values. Its con: a `switch` over the reason must answer a
difference that no caller has.

### C3. The clipboard answers whether it holds content, not how much

**Structure.** `ClipboardManager.getSize()` becomes `boolean hasFragment()`, and
`ScoreView.getClipboardSize()` becomes `boolean hasClipboardContent()`.

**Evidence.** `ide_find_references`: `getSize` has one caller (`ui/component/ScoreView.java:896`),
and `getClipboardSize` has one (`ui/action/PasteAction.java:53`), which tests `> 0`.

**The structure this rules out.** The `int` stays. Its con: `ClipboardManager`, outside
`songscribe.dom`, keeps reading `Fragment.elements()`, so C4 cannot close it.

### C4. `Fragment.elements()` becomes package-private

**Evidence.** After C1 and C3 it has no reader outside `songscribe.dom`
(`ide_find_references` on `Fragment#elements()`: `ClipboardManager.java:45` and
`ScoreViewController.java:740` are the two). Its test readers are in `songscribe.dom`.

### C5. `DetachedRun` and `Line.adoptKeyOfDroppedLeadingBars` become package-private

**Evidence.** `ide_find_references`: every user of `DetachedRun` is in `songscribe.dom`, its tests
included; `adoptKeyOfDroppedLeadingBars` is called from `Line.java:627` and
`FragmentPaste.java:168`.

### C6. `FragmentPaste.Outcome.NeedsBreathMarkRemoval` holds the paste, not a `Supplier`

**Structure.** `record NeedsBreathMarkRemoval(FragmentPaste withoutBreathMark)`, made with the
outcome. The rest of the sealed `Outcome` stays as it is, its public record constructors included:
only `Fragment.pasteAt` can make the `FragmentPaste` that they wrap.

**Evidence.** The reduction behind the supplier changes nothing and reads the same line as the rest
of the preparation (`dom/FragmentPaste.java:115-116`, `:257-272`), so there is nothing to defer. Its
one reader calls it at once (`ScoreViewController.java:753`).

**The structure this rules out.** The `Supplier`. Its con: each `get()` gives another paste over the
same element instances, and each of them can `land()`, which puts one element on a line twice.

### C7. `PasteSpanReconciliation` becomes a final class that only `reconcile` creates

**Structure.** A final class with a private constructor, with the same three list accessors.

**Evidence.** It carries the invariant that the kept and the dropped lists partition the fragment's
spans and belong to `line` (`dom/PasteSpanReconciliation.java:122-123`). One place makes one
(`:178`).

**The structure this rules out.** The record. Its con: the canonical constructor of a record is as
visible as the record, so any class of `songscribe.dom` can pair a line with lists that
`reconcile` did not make, and `settle()` then adds a span that the straddle rule drops.

### C8. One place copies a run with its spans, and a span copies itself onto the clones

**Structure.** `Span` gets the package-private operation of `Fragment.cloneOnto`
(`dom/Fragment.java:197-208`): a copy of this span on the clones that a map gives for its two
endpoints, or `null` when one has no clone. A package-private record nested in `Fragment` holds the
clones, their spans and the map from original to clone, and one factory makes it from the
originals, the source spans and the function that clones an element. `capture` passes
`cloneForCapture` and reads the map for `untieClippedTies`; `FragmentPaste.prepare` passes
`StaffElement::clone`. `Fragment.cloneSpans` goes into the factory.

**Evidence.** The same sequence, clone each element into an identity map and then clone the spans
through it, stands in `Fragment.java:111-134` and `dom/FragmentPaste.java:90-99`. The copy of one
span is a function of the span and the map alone.

**The structure this rules out.** Only `cloneSpans` stays shared. Its con: the two element loops are
one algorithm written twice, and a change to one, such as the identity map, misses the other.

### C9. The fragment column of the straddle rule becomes an exhaustive `switch`

**Structure.** The `instanceof` chain at `dom/PasteSpanReconciliation.java:166-169` becomes a
`switch` expression over the sealed `Span` with no `default`: `Tuplet`, `Beam` and `Ending` answer
their flag, `Trill` answers `false`, and `Hairpin` tests the kept kinds.

**Evidence.** A sixth span kind compiles at `:166-169`, and its fragment spans are kept without a
decision, while the other two `switch`es of the file refuse to compile.

**The structure this rules out.** The chain. Its con is the evidence.

### C10. *A paste lands at most once, on the line as it was* stays a contract

**Structure.** `FragmentPaste.land` and `PastePreparation.Ready.landing` keep the precondition
(`dom/FragmentPaste.java:40-41`, `ScoreViewController.java:705-708`). No flag and no check.

**Evidence.** Each production caller runs the landing once, in the edit that follows the preparation
(`ScoreViewController.java:835-836`, `PasteModeManager.java:91-92`).

**The structures this rules out.** A flag that makes a second `land()` throw: no caller can reach
it. Fresh clones inside `land()`: the starting-mark step holds the element that the preparation saw
(`dom/StartingMark.java`, `atStartOf` and `apply`), which can be a pasted one, and `apply` would
then find it on no line.

### C11. Guards and `@Nullable`s that stay

- **`Fragment.capture`, the trim of an orphan paired grace note** (`dom/Fragment.java:107`): a
  selection can end on one. Q1 decides what the caller gets when nothing is left.
- **`untieClippedTies`, the type and flag filter and `tie == null`** (`Fragment.java:164-172`):
  `NoteElement.tie()` is `null` for a note that stores a tie with no note to end on, and a range can
  cut a tie in two.
- **The `null` for a span with an endpoint that has no clone** (`Fragment.java:203`, moved by C8):
  a captured range can cut a span.
- **The breath-mark condition of `prepare`**, with `!landing.isEmpty()`
  (`dom/FragmentPaste.java:107-109`): a fragment of a barline and a key change that restates the key
  reduces to nothing.
- **`elements.isEmpty()` in `land`** (`FragmentPaste.java:183`) **and `clones.isEmpty()` in
  `refusalToLand`** (`ScoreViewController.java:793`): the same case.
- **The early returns of the two reductions** (`FragmentPaste.java:250`, `:258`, `:264`): most
  pastes have nothing to reduce.
- **`FragmentPaste.droppedLeadingBars` and `LeadingBars.movedKey`, `@Nullable`**: honestly partial;
  most pastes drop no barline, and dropped barlines can hold no key change.
- **`InsertionTarget.deleteRange()`, `@Nullable`, and its tests** (`FragmentPaste.java:129`, `:176`,
  `:187`, `:205`): an insertion at an index deletes no range.
- **`refusalToLand`'s `@Nullable` return, `startingMarkStep == null`, and
  `edit.removed().isEmpty()`** (`ScoreViewController.java:763-772`, `:799`): a paste can pass, the
  user can cancel, and a replacement is not asked the trailing breath-mark rule.

## Questions for the user

### Q1. What Copy and Cut do when only a grace note joined to the next note is selected

**Decision:** The user answered "Leave it for now." The app keeps what it does now, which is the first
answer: the clipboard is emptied. `Fragment.capture` returns `null` when nothing is left, and
`ClipboardManager.setFragment` takes that `null` to empty the clipboard.

**Circumstance.** The user selects one grace note that is joined to the note after it, and nothing
else, then chooses Copy or Cut. Such a grace note cannot be copied without its note, so nothing is
copied.

**What the app does now.** The clipboard is emptied. Copy clears the selection, and Paste becomes
unavailable: whatever was copied before is lost. Cut also removes the grace note, which Paste cannot
bring back; only Undo can. An earlier decision says that such a selection copies nothing, but none
says what then happens to what the clipboard already holds.

**Answers.**

- **The clipboard is emptied, as now.**
  - Pro: after Copy or Cut, Paste never gives older material than the last gesture.
  - Con: material copied earlier is lost to a gesture that copied nothing.
  - Structure: `Fragment.capture` returns `null` when nothing is left, and
    `ClipboardManager.setFragment` takes that `null` to empty the clipboard.
- **The clipboard keeps what it held.** Copy only clears the selection. Cut removes the grace note,
  and Paste still gives the older material.
  - Pro: nothing copied earlier is lost.
  - Con: Paste after this Cut gives something other than what was just cut.
  - Structure: `capture` returns `null`, `setFragment` takes a fragment only, and `copy` and `cut`
    do not call it for `null`.
- **Cut and Copy are unavailable for such a selection.** Delete still removes the grace note.
  - Pro: no gesture looks as if it copied and did not.
  - Con: Cut cannot be used to remove a lone joined grace note.
  - Structure: the Cut and Copy actions refuse the selection, `capture` takes as a precondition that
    something is left, and it never returns `null`.

Under each answer no `Fragment` is empty, so the clipboard has one empty form.
