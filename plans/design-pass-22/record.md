# Design Pass — `ui/edit` and its three notifications

Run by `/design-pass 22` — register row `22`, *Edit modes*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/edit/EditModeManager.java`,
`src/main/java/songscribe/ui/edit/GraceEntry.java`,
`src/main/java/songscribe/ui/edit/InsertionPointMode.java`,
`src/main/java/songscribe/ui/edit/Insertion.java`,
`src/main/java/songscribe/ui/edit/LastInsertion.java`,
`src/main/java/songscribe/ui/edit/PastePlacement.java`,
`src/main/java/songscribe/ui/edit/package-info.java`,
`src/main/java/songscribe/message/notification/GraceEntryDidChangeNotification.java`,
`src/main/java/songscribe/message/notification/InsertionPointModeDidChangeNotification.java`,
`src/main/java/songscribe/message/notification/PositionedPreviewDidChangeNotification.java`,
`src/main/java/songscribe/ui/action/NoteEntrySelection.java`.
Tests: `src/test/java/songscribe/ui/edit/LastInsertionLifetimeTest.java`. These reach the target
through the app: `src/test/java/songscribe/e2e/GraceEntryTest.java`,
`src/test/java/songscribe/e2e/LastInsertionTest.java`, and the manual check
`src/test/manual/songscribe/ui/edit/GraceNoteEntry.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | `e2e/GraceEntryTest.testTheHostCarriesNoneOfTheAccidentalChosenForItsGraceNote` is new and has not run. |
| 7 Review | ✅ | n/a | — | Result: 36 findings confirmed, 35 fixed, and one more defect found by the fixes and fixed. `PreviewElementManager` now owns the whole preview, the press decides who gets the click (`EntryGesture`), `GraceEntry.hostPreviewOn` is the one question about the host preview, and `GraceModeManager` and `PasteModeManager` are now `GraceEntry` and `PastePlacement`. The advisor kept the `@effects` clause of `NoteEntrySelection.clearNoteDecorations` (declined finding) and made `InsertionPointMode.updateTarget` require the layout. The user decided that a click where no host preview shows removes the grace note (*Settled promises*). No finding is open. The fix for a refused paste outside macOS (`MainFrame`) was not tried on another system. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. The new, changed and affected e2e methods passed. |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Where steps 2 and 3 share `findings-2.md`, both rows carry the same
marks. A gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because
the plan's dashboard holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed. An item marked *shared* stays there
for the other rows that it names, without the tag of this pass.

- *Shared with 23b, 23d, 23e, 23g, 24a, 24b, 24c, 24d, 24e, 25p, 25r, 25v.* The name of an undo step is an
  `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is turned into an `OpName` where the
  edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of
  these keeps the type. The producer of this row: `ui/edit/PastePlacement.java:87`.
- `PreviewElementManager.renewPreviewElement` (`ui/component/score/PreviewElementManager.java`) renews the
  preview note after an insertion. It does not ask what is under the pointer, because the layout does
  not hold the placed element yet. Pass 31 made this change. `e2e/GraceEntryTest.testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost`
  covers the provisional placement; no test covers the renewal after an edit.
- `e2e/GraceEntryTest` was promoted from a manual grace-mode check and is
  untriaged. Pass 13 added the grace pitch cases, and pass 18c2 the case of a grace note pressed
  between two notes; they are untriaged too.
- `ui/action/NoteEntrySelection.decorate` writes the renewed preview element through
  `ElementWrite.writeDetached`. `ui/edit/GraceEntry` holds the live grace note as a
  `dom/ProvisionalInsertion`, which commits or aborts it, and
  writes the glissando of a paired grace note through `Line.write` inside one modification bracket
  (`GraceEntry.pair`). The edit-mode pass keeps the three routes: an element setter is package-private in
  `dom`, so no other one compiles.
- *Shared with 25v.* `Insertion` (`ui/edit/Insertion.java`) holds the placed
  `StaffElement` and derives the line and the index from it, because a modification rule can delete an element
  beside it when the edit closes. `LastInsertion.songDidChange` (`ui/edit/LastInsertion.java`) keeps a pending insertion only while its element has a
  parent line. The four edits at the last insertion are statics of `MusicEditOperations` that take an `Insertion`:
  give none of them a line with an index. `e2e/LastInsertionTest`, added by pass 20b, tests the keys that make these
  edits and is untriaged.
- The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's caller: the static initializer of `ui/edit/LastInsertion`.
- *Shared with 25l, 25r.* `e2e/LineOverlayTest` was added by pass 19b. The pass also changed `e2e/ScoreDriver`:
  `awaitHostCanBePlaced` waits until a grace note can take its host, and `e2e/GraceEntryTest` and
  `e2e/ClickGestureTest` now call it (22). Those two are untriaged. `ScoreDriver.isGraceEntryInProgress` is
  true also while the mouse button is down.
- *Shared with 25v, 25z.* Pass 26c added e2e tests that are untriaged: the drag of a grace note onto the next
  note, and the click that places the host after a small movement of the mouse, in `e2e/GraceEntryTest` (22).
- *Shared with 25r.* `e2e/GraceEntryTest.testAnEndingFollowsItsNotesWhileTheHostIsPreviewed` was added by
  pass 19c, which also changed `e2e/ScoreDriver` and `e2e/HitRegionDriver`. All are untriaged. The grace entry
  that waits for its host is the subject of 22.
- `InsertionPointMode` is active when it has a client, and its line and index are one nullable `Target`.
  Add no flag beside the client.
- *Shared with 25v.* Pass 21 put every rule of what a paste lands in `dom`. `Fragment.preparePasteAt`
  (`dom/Fragment.java:131`) gives a `FragmentPaste.Outcome`, and `FragmentPaste.prepare` (`dom/FragmentPaste.java:181`)
  decides both halves of the breath-mark rule from what the paste replaces. Put no such rule back into
  `ScoreViewController.preparePaste` (`ui/component/ScoreViewController.java:732`), which keeps only the alerts, the
  confirm, the fit gate and the question about the starting mark.
- *Shared with 25v.* `FragmentPaste.land` and the landing of `ScoreViewController.PastePreparation.Ready`
  (`ui/component/ScoreViewController.java:702`) run once, on the line as it was. Pass 21 kept this as a contract, with no
  flag: each caller lands in the edit that follows the preparation. Fresh clones inside `land` are refused, because the
  step that sets the starting mark holds an element that the preparation saw.
- `PastePlacement` does not hold the fragment that it pastes. `preparePaste` reads the clipboard, which
  cannot change while the mode is pending, because every action is off then. A copy of the fragment in the singleton
  needs a nullable field and a check. The reasons why a paste stops are `ScoreViewController.PasteStopReason`
  (`ui/component/ScoreViewController.java:686`), with two values, `CANCELLED` and `DECLINED_BY_ALERT`.
- `ActionReflector` alone saves and restores the user's choices, and only when a selection starts and
  goes. `GraceEntry` calls only `reflectElement` (`GraceEntry.pair`), to show the host of a
  grace note. It saves nothing, restores nothing, and sets the enabled state of no action: `UIAction.updateEnabledState`
  works that out from the flags of each action. Pass 26e added
  `testTheGraceNoteButtonStaysDisabledWhenEscapeEndsGraceEntryDuringPlayback` to `e2e/GraceEntryTest`. It is
  untriaged, as the rest of that class is.

- Step 5 triaged `e2e/GraceEntryTest` and `e2e/LastInsertionTest`: every test is kept.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

None.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None.
