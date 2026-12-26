# Design Pass 21 — Findings of Step 2: Class Design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

### D1. The paste of a fragment at one place: one place-bound type, or a place-free value and a static method

**Decision:** Structure A. `FragmentPaste` is a final class with instances, not a record, because a record's canonical constructor is as visible as the record. It holds the line, the `InsertionTarget`, the fresh clones and their spans, the stranded spans and the dropped leading barlines. Only `Fragment` creates one, from `(line, target)`; the creation makes the fresh clones and runs the key-change reduction, the breath-mark rule and the song-start reduction, in that order. The landing is an instance method with no parameter, `land()`. No `FragmentPaste` instance exists that starts with a breath mark the line cannot take, or that has not had the song-start reduction: the creation returns a distinct sealed outcome (ready; needs the user's consent to drop the leading breath mark, with the continuation; a lone breath mark that cannot land), and step 3 chooses its exact form. The controller keeps the alerts, the confirm, the fit gate and the starting-mark question. `projectedPaste` becomes a query of the `FragmentPaste` instance alone, so the line, the target and the reduction are passed nowhere together.

The concept is *a fragment made ready to land at one place of one line*. Today three places hold
parts of it:

- `Fragment.Reduction` (`ui/clipboard/Fragment.java:314`) holds the clones, the stranded spans and
  the dropped leading barlines, and no line and no target.
- `FragmentPaste.paste(Line, InsertionTarget, Fragment.Reduction)`
  (`ui/clipboard/FragmentPaste.java:85`) is a static method of a class with no state. Its Javadoc
  (`:58-63`) requires that the reduction was made for the key at `target`, has no leading breath
  mark that `line` cannot take there, and has no leading barline at the start of the song.
- `ScoreViewController.preparePaste` (`ui/component/ScoreViewController.java:750-775`) holds the
  order of the reductions: `instantiate()`, `withoutRedundantKeyChanges(line.keyBefore(insertIndex))`,
  the breath-mark rule with its question to the user, then `withoutLeadingBars()` when
  `line.isSongStartAt(insertIndex)`.

The same three values then travel together twice more: `projectedPaste(line, target, reduction)`
(`ScoreViewController.java:802`) and `FragmentPaste.paste(line, target, landingReduction)` (`:793`).

This item assumes C1. If C1 is refused, read *the clones and their spans* below as the `Fragment`
that `Reduction` holds today; the two structures differ in the same way.

**Structure A — one place-bound type.** `Fragment.Reduction` and the static class `FragmentPaste`
dissolve into one type, named `FragmentPaste`, with instances. It holds the line, the
`InsertionTarget`, the clones and their spans, the stranded spans and the dropped leading barlines.
Only `Fragment` creates one, for a line and a target, and the creation runs the key-change
reduction and the song-start reduction itself. `paste` becomes an instance method with no
parameter. The breath-mark rule is part of the creation, and the answer of the user is its one
input from outside; step 3 decides the form in which the creation states that a question is open.
`ScoreViewController.preparePaste` keeps the alerts, the confirm, the fit gate and the starting-mark
question, and loses the sequence of reductions.

- Pro: the three preconditions of `FragmentPaste.java:58-63` have an owner. A paste cannot be made
  with a reduction that was made for another key, line or target.
- Pro: the song-start rule and the breath-mark rule leave the controller, so the rule of
  `guides/subsystems/clipboard.md` *Reduce a fragment to what lands before measuring it* is kept by
  the type and not by the order of statements in one caller.
- Con: no real downside.

**Structure B — a place-free value.** `Reduction` stays a value without line and target, and
`FragmentPaste` stays a static class. One factory on `Fragment` takes the line and the insert index
and runs the reductions in their order, so the sequence leaves the controller.

- Pro: the sequence of reductions has one owner.
- Con: `FragmentPaste.paste(line, otherTarget, reduction)` still compiles with a reduction that was
  made for another target. A key change that restates the key at `otherTarget` then lands, which
  `Fragment.withoutRedundantKeyChanges` (`Fragment.java:227-236`) exists to prevent, and at the
  start of the song a leading barline lands, which `Line.isSongStartAt` forbids.

I lean to A, because B's con is the invariant that the item is about. I am not certain of the name
or of holding the line in the type, so the item is here and not under *Confirmations*.

### D2. The package of the clipboard's model types

**Decision:** Structure B. `Fragment`, `FragmentPaste` and `PasteSpanReconciliation` move to `songscribe.dom`, with `FragmentTest` and `PasteSpanReconciliationTest`. `ClipboardManager` stays in `songscribe.ui.clipboard`: it is per-`ScoreView` state with a UI notification. The *Membership* section of `guides/subsystems/clipboard.md` and the Javadoc links of `dom/StaffElementRun.java:40` and `:74` follow.

`Fragment`, `FragmentPaste` and `PasteSpanReconciliation` import only `songscribe.dom` and
`java.util` (`ui/clipboard/Fragment.java:23-40`, `FragmentPaste.java:23-30`,
`PasteSpanReconciliation.java:23-41`). `ClipboardManager` imports `songscribe.message`
(`ClipboardManager.java:25-26`). None of the four imports Swing or another `ui` package.

**Structure A — they stay in `songscribe.ui.clipboard`.**

- Pro: the system is one directory, as the register row names it.
- Con: `DetachedRun` and `Line.adoptKeyOfDroppedLeadingBars` stay public only for the paste.
  `DetachedRun` has no production user outside itself but `Fragment` (`Fragment.java:128`, `:220`),
  and `adoptKeyOfDroppedLeadingBars` has no caller outside `Line` but `FragmentPaste.java:89`
  (`ide_find_references`, production).
- Con: `dom` points upward into `ui`: `dom/StaffElementRun.java:40` and `:74` link
  `songscribe.dom.Fragment` in Javadoc.

**Structure B — the three model types move to `songscribe.dom`; `ClipboardManager` stays.**

- Pro: an edit of a `Line` that reads only the document model is in the package of the document
  model, as `binding/` holds the Swing-free graph and `ui/binding/` only the views.
- Pro: an edit of a line is already in `dom`: `dom/KeyEdit.java:217`, `:288` builds a
  `KeyChangeStranding.ofMidLineEdit` and calls `line.insertRun`, as `FragmentPaste.java:101`, `:135`
  does.
- Pro: `DetachedRun` and `Line.adoptKeyOfDroppedLeadingBars` can stop being public.
- Con: no real downside.

**Structure C — the whole system moves to a new package `songscribe.clipboard`.**

- Pro: the system stays one directory, and no class without a `ui` import is under `ui`.
- Con: `DetachedRun` and `Line.adoptKeyOfDroppedLeadingBars` stay public only for the paste, as
  under structure A.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `Fragment` is two concepts, and splits

**Structure.** `Fragment` stays the content of the clipboard: clones that are never on a line,
made only by `Fragment.capture`. The fresh clones of one paste are a second type. Under D1 A that
type is `FragmentPaste`; under D1 B it is `Fragment.Reduction`, which then holds the elements and
the spans itself and no `Fragment`. `instantiate()` stops being a public step that returns a
`Fragment`: the creation of the second type makes the clones. `keyAtEndUnder`,
`withoutRedundantKeyChanges`, `without` and `run` go to the second type, because each has a caller
only on fresh clones.

**Evidence.** The class Javadoc states the two roles: *The stored `Fragment` is never itself
inserted* (`ui/clipboard/Fragment.java:47-49`), and `FragmentPaste.paste` requires *a fresh
instantiation, which this paste consumes* (`FragmentPaste.java:58-59`). Both are one type, so
`FragmentPaste.paste(line, target, new Fragment.Reduction(clipboardManager.getFragment(), List.of()))`
compiles. `line.insertRun` (`FragmentPaste.java:135`) then puts the stored elements on the line, and
each later edit of those notes changes what the clipboard holds. `instantiate()` has one production
caller, which calls `withoutRedundantKeyChanges` on the result at once
(`ide_find_references` on `Fragment#instantiate`, production: `ScoreViewController.java:750`).
`keyAtEndUnder` has one caller, on the fragment of a reduction (`FragmentPaste.java:100`).

**The structure this rules out.** `Fragment` stays one type for both roles, and only the
constructor of `Reduction` closes, so `paste` takes nothing but a reduction that `instantiate()`
made. Its con: `Reduction.fragment()` still returns a `Fragment` whose elements are on a line after
the paste, and `clipboardManager.setFragment(reduction.fragment())` compiles. The invariant *the
stored fragment is never inserted* stays a convention at `ClipboardManager.setFragment`
(`ClipboardManager.java:51`).

### C2. `PasteSpanReconciliation.LostSpan` dissolves

**Structure.** `targetSpansToRemove` and `fragmentSpansDropped` become `List<Span<?>>`. The reason
is stated where the list is used: `ChangeReason.General.PASTE_STRADDLED` at the removal of a
destination span (`FragmentPaste.java:122-124`), and `PASTE_FRAGMENT_DROPPED` at the report entry
of a dropped fragment span (`PasteSpanReconciliation.java:239-241`).

**Evidence.** The reason is a function of the list that holds the span. `reconcile` states it as an
invariant: every destination span has `PASTE_STRADDLED`, and every dropped fragment span has
`PASTE_FRAGMENT_DROPPED` (`PasteSpanReconciliation.java:143-145`). `LostSpan` is built in two places,
each with one constant (`:194`, `:276`). `LostSpan#reason` is read in two places, one for each list
(`ide_find_references`: `PasteSpanReconciliation.java:240`, `FragmentPaste.java:123`).

**The structure this rules out.** `LostSpan` stays. Its con: `new LostSpan(destinationSpan,
PASTE_FRAGMENT_DROPPED)` compiles, and the pair is then reported to the user with the wrong reason.
The invariant at `:143-145` is a runtime promise about a value that the list already carries.

### C3. `ClipboardManager.isEmpty` and `ClipboardManager.clear` are dead, and are deleted

**Evidence.** `ide_find_references` on `songscribe.ui.clipboard.ClipboardManager#isEmpty`, all
project files: 0 usages. The same query on `ClipboardManager#clear`: 0 usages.
`ui/clipboard/ClipboardManager.java:47-49` and `:56-59`.

### C4. `PasteSpanReconciliation` stays a record between two phases

**Decision:** the type stays, and the reconciliation also holds the line it was made for: `settle()` takes no parameter. Today `settle(Line)` (`PasteSpanReconciliation.java:232`) accepts a line other than the one `reconcile` read; it is the same `Line` object before and after the insertion (`FragmentPaste.java:120`, `:137`).

**Structure.** `reconcile` makes the record from the line before the paste changes it, and `settle`
reads the record after the elements are in. The type is the state between the two phases.

**Evidence.** The straddle rule reads indices of the line before the deletion and the insertion,
and the target rule reads each span through the line of its anchor after the insertion
(`FragmentPaste.java:36-42`, `:120`, `:137`). The spans kept and dropped by the first phase are the
input of the second (`PasteSpanReconciliation.java:239`, `:243`).

**The structure this rules out.** Two static functions, where the caller carries the kept and the
dropped lists from the first to the second. Its con: `FragmentPaste.paste` could pass the lists of
one reconciliation to the settlement of another line, or pass all the fragment's spans in place of
the kept ones, and a tuplet whose kind the straddle rule dropped is then added.

### C5. `ClipboardManager` stays a type of its own

**Structure.** It holds the fragment and posts `ClipboardDidChangeNotification` on each change.

**Evidence.** `ScoreView` creates it and hands it to `ScoreViewController`
(`ui/component/ScoreView.java:182`, `ui/component/ScoreViewController.java:122-130`). Both writes
are in the controller (`ScoreViewController.java:487`, `:554`), and the one read of its size is in
the view (`ScoreView.java:896`).

**The structure this rules out.** A field of `ScoreViewController` in its place. Its con: each of
the two writes must then post the notification itself, and a third write that does not leaves the
Paste action disabled while the clipboard holds a fragment
(`ui/action/ScoreFocusedEditAction.java:50-53`).

### C6. `ClipboardDidChangeNotification` stays a message with no payload

**Evidence.** Its two handlers read no field of it: `ui/action/ScoreFocusedEditAction.java:51-53`
calls `updateEnabledState()`, which reads the clipboard through `ScoreView.getClipboardSize`
(`ui/action/PasteAction.java:53`).

### C7. What varies is the span kind, and it stays a `switch` over the sealed `Span`

**Decision:** confirmed: the two exhaustive `switch`es stay, and `Span` gets no method for the paste.

**Structure.** `reconcile` and `settle` each hold one exhaustive `switch` over `Tuplet`, `Beam`,
`Trill`, `Hairpin` and `Ending` (`PasteSpanReconciliation.java:163-181`, `:244-254`). No interface
or method of `Span` is added for the paste.

**Evidence.** Neither `switch` has a `default`, so a sixth span kind does not compile until both
rules name it. The straddle policy of a kind is a rule of the paste and not of the span
(`PasteSpanReconciliation.java:59-67`). In `settle` each kind calls its own factory with different
arguments: `Tuplet.spanningStated` takes a `Tuplet.Site` with the `TempoMap`, the grade and the
ratio, `Ending.spanning` takes the `RepeatSections`, and `Hairpin.spanning` takes the kind
(`:245-253`).

**The structure this rules out.** An abstract method of `Span` that builds the span again where it
stands. Its con: the method needs the union of the arguments of every kind, so `Beam` and `Trill`
receive a `TempoMap` and `RepeatSections` that they do not read.
