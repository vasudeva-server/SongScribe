# Design Pass — `ui/clipboard`, `ClipboardDidChangeNotification`

Run by `/design-pass 21` — register row `21`, *Clipboard*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/clipboard/ClipboardManager.java`
- `src/main/java/songscribe/dom/Fragment.java`
- `src/main/java/songscribe/dom/FragmentPaste.java`
- `src/main/java/songscribe/dom/PasteSpanReconciliation.java`
- `src/main/java/songscribe/ui/clipboard/package-info.java`
- `src/main/java/songscribe/message/notification/ClipboardDidChangeNotification.java`

Tests:

- `src/test/java/songscribe/dom/FragmentTest.java`
- `src/test/java/songscribe/dom/PasteSpanReconciliationTest.java`
- `src/test/java/songscribe/dom/FragmentPasteFactory.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: C1 splits a type, so step 3 has its own document. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | 🔄 | n/a | — | Result: 37 findings, all fixed, none declined, no workaround. `FragmentPaste.prepare` decides both halves of the breath-mark rule, from what the paste replaces; the outcome `BeforeBreathMark` is new. The user decided two cases (*Breath marks in a paste* in *Settled promises*): only the alert when both halves refuse, and an alert for a breath mark and a barline at the start of the song. The advisor decided that the reasons in the Javadoc of `ScoreViewController.editWasRefused` are comments in its body. The dead conversion of the final barline in a copy is gone. No e2e test shows either breath-mark alert of a paste. |
| 8a Suite gate | ⏳ | n/a | — | No test ran after the review, only the compile. E2e methods that reach the changed behavior: `PasteBreathMarkPromptTest.testRemoveAndPastePastesTheNoteWithoutTheBreathMarkInOneUndoStep`, `KeyChangeTest.testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrandsAndOneUndoRestoresIt`, `SpeedRangeTest.testARefusedPasteOverATempoChangeKeepsItTheSelectionAndLeavesNoPasteMode`. |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- **Untriaged tests (step 5).** `dom/FragmentTest` (the glissando of a copied note, and the
  bar in front of a key change that restates the key) and `dom/PasteSpanReconciliationTest`
  (one test of an accepted span in place of two) were changed by pass 12c. Pass 12d also changed
  `FragmentTest`, for the leading barline that a reduced fragment drops.
- **Missing test (step 5).** The paste that leaves out a leading breath mark
  (`FragmentPaste.Outcome.NeedsBreathMarkRemoval`, `dom/FragmentPaste.java`), added by pass 31,
  has no test.

## Findings raised

- **→ Step 3.** An empty clipboard has two forms: a `null` fragment (`ui/clipboard/ClipboardManager.java:37`)
  and a `Fragment` with no elements, which `Fragment.capture` returns for a lone paired grace note
  (`dom/Fragment.java:107-108`). `ScoreViewController.preparePaste` tests both
  (`ui/component/ScoreViewController.java:740`). A copy or a cut of such a selection replaces the
  content of the clipboard with nothing. A form that changes this changes how the app acts.
- **→ Step 3.** `ClipboardManager.getSize` returns an `int` that crosses `ScoreView.getClipboardSize`
  (`ui/component/ScoreView.java:895`) to its one reader, `ui/action/PasteAction.java:53`, which
  tests `> 0`.
- **→ Step 3.** `FragmentInsertOutcome.EMPTY` (`ui/component/ScoreViewController.java:741`):
  name the callers that can reach `preparePaste` with an empty clipboard. `paste()` states that the
  clipboard holds an element (`:816`).
- **→ Step 3.** The canonical constructor of a record is as visible as the record, so a public
  record cannot keep its construction to one factory.
- **→ Step 3.** `FragmentPaste.Outcome` (`dom/FragmentPaste.java`) has a provisional form: step 3
  chooses the exact one. Nothing stops `FragmentPaste.land` from running twice, or the continuation
  of `NeedsBreathMarkRemoval` from giving two pastes that share their clones.
- **→ Step 3.** The fragment column of the straddle policy is an `instanceof` chain
  (`dom/PasteSpanReconciliation.java:166-169`), not exhaustive over the span kinds: a sixth
  kind compiles there, and its fragment spans are silently kept.
- **→ Step 3.** The model types are in `songscribe.dom`, so `DetachedRun` and
  `Line.adoptKeyOfDroppedLeadingBars` need not be public for the paste.
- **→ Step 3.** `Fragment.elements()` (`dom/Fragment.java`) is public, so code outside `dom` can
  reach the stored elements of the clipboard. Its production readers outside `dom` read only
  the empty test (`ui/component/ScoreViewController.java:740`) and the size
  (`ui/clipboard/ClipboardManager.java:45`).
- **→ Step 4.** The last `@invariant` of `FragmentPaste.land` states that an entry has no place
  when no element of its span landed. `FragmentPaste.reportStranded` names the line in every
  entry.
- **→ Step 4.** `ClipboardManager`'s Javadoc calls it app-global
  (`ui/clipboard/ClipboardManager.java:33`); `ScoreView` creates one for each instance of itself
  (`ui/component/ScoreView.java:182`).
- **→ Step 4.** `ClipboardManager`'s Javadoc (`ui/clipboard/ClipboardManager.java:33-34`) states that a
  clone's `line` back-reference keeps a `Song` reachable. The elements of a `Fragment` are never on a
  line (`dom/Fragment.java:35-36`).
- **→ Step 5.** `PasteSpanReconciliation#fragmentSpansKept` and `#fragmentSpansDropped` are read in
  production only inside `PasteSpanReconciliation.java`; the other reader is
  `src/test/java/songscribe/dom/PasteSpanReconciliationTest.java`.

## Domain promises decided
