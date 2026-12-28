# Design Pass — Lint marks and Messages panel

Run by `/design-pass 25n` — register row `25n + 25o`, *Lint marks and Messages panel*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/score/LintCallout.java`
- `src/main/java/songscribe/ui/component/score/LintCalloutController.java`
- `src/main/java/songscribe/ui/component/score/LintToolTipPlacement.java`
- `src/main/java/songscribe/ui/component/ReportPanel.java`
- `src/main/java/songscribe/message/notification/LintCalloutWasDismissedNotification.java`
- `src/main/java/songscribe/message/notification/LintMarkWasHoveredNotification.java`
- `src/main/java/songscribe/message/notification/LintMarkSelectionDidChangeNotification.java`

Tests:

- `src/test/java/songscribe/ui/component/score/LintToolTipPlacementTest.java`
- `src/test/java/songscribe/ui/component/ReportPanelStatusTest.java`
- `src/test/java/songscribe/e2e/LintToolTipPositionTest.java`
- `src/test/java/songscribe/e2e/ChangeReportTest.java`
- `src/test/java/songscribe/e2e/MessagesPanelTest.java`
- `src/test/java/songscribe/e2e/MessagesPanelDriver.java` (the driver)

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` holds steps 2 and 3 |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | in `findings-2.md` |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `ui/component/ReportPanelStatusTest` was changed by pass 15b and is untriaged.
- `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for redo, and
  the case for it in `ReportPanel.lintInputsDidChange` (`ui/component/ReportPanel.java:184`) is its only
  reader. That case reads neither the song nor the batch: it clears the change report. A direction (undo or redo) on the message is state with
  no reader, so pass 15b refused it. Add one only together with a handler that branches on it. The poster is
  `EditSession.deliver` (`dom/EditSession.java:209`); both replays reach it through `DeliveredEdit.undo` and
  `DeliveredEdit.redo` (`dom/DeliveredEdit.java:63`, `:76`).
- `e2e/ChangeReportTest` is untriaged: its subject is the change report in the Messages panel. Pass 20b added
  `testADynamicNotePastedInsideAHairpinArrivesWithoutItAndOneUndoRemovesTheNote` and
  `testATupletOverTwoTupletsReplacesThemReportsItAndOneUndoRestoresThem` to it, untriaged too.
- `ui/component/ReportPanel` reads `report/ReportRow` and is not reviewed; `ReportStatus` is reviewed (pass 32),
  so this row takes `ReportPanel` alone. Pass 32 settled the rows it reads; do not reopen them. A row holds its
  source (`ChangeRow(ReportedChange)`, `LintRow(LintFinding)`) and derives every text from it, so a test or a
  caller never builds a row from texts. `ReportRow.location()` is `@Nullable` on purpose: a change may have no
  place (`ReportedChange.where()`), and `CellRenderer` (`getListCellRendererComponent`) hides the place line for
  `null`. `LintRow.location()` is total and stays answerable after an edit removes the element, because
  `LintFinding.location()` holds the place from when the finding was made. `ReportPanel.showRows` restores the
  selection of a change row by record equality of `ReportedChange` (`heading`, `reason`, `where`): an equal row
  of the new report is the same row to the user, and it has no other identity. Its `index >= 0` guard is reached
  by an edit that removes the change. `showSelectedMark` passes `null` to `LintMarkSelectionDidChangeNotification`
  for a row that is not a lint row. The badge `switch` over `ReportRow` in `CellRenderer` is exhaustive, so a new
  variant must be handled there and in `ReportStatus.from`. The panel's Javadoc states that a load whose
  `ReportStatus` is `EMPTY` hides the panel.
- `MessagesPanelDriver` (the driver), `MessagesPanelTest` and `ChangeReportTest` were promoted from manual checks
  and are untriaged against the design regime. Pass 32 changed and added the parts of them that check a row's
  drawn text and place, with the fixture `SongFixture.RETIRED_ACCIDENTAL`; the rest of each is untriaged.
- The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`). A pass that
  judges one of its callers decides only whether the listener has an owner, not whether it stays reachable. The
  callers here: `ui/component/score/LintCalloutController.java:60` and `ui/component/ReportPanel.java:176`.
- `LintCalloutController` and `ReportPanel` read the notifications below. `DocumentDidLoadNotification` and
  `ActiveScriptDidChangeNotification` hold no song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the song because no
  handler of the three read it; the song is on `SongDidChangeNotification`, which is posted with the mutations of
  that song. A handler of a load reaches the new song through the view. A pass gives either notification a song
  only together with a handler that reads it.
- `LintMarkGeometry.boundsSs` (`layout`) is the one rule for the rectangle of a lint mark, and the e2e driver of
  the Messages panel calls it. `LintMarkHit` stays package-private.
- `LintToolTipPlacement.Request.arrange` (`ui/component/score/LintToolTipPlacement.java`) moves the tooltip onto the
  screen with `UsableArea.clamp`, the one rule for what stays on the usable screen, dialogs included. Add no
  second one.

## Findings raised

- **→ Step 4.** The Javadoc of `LintToolTipPlacement.Request`
  (`ui/component/score/LintToolTipPlacement.java:62-68`) states that `usableScreen` *must be non-empty*. Its one
  production producer is `UsableArea.of(GraphicsConfiguration)` in `LintToolTipPlacement.place`, which measures
  a real screen. Judge whether the clause is a precondition a caller can break.
  The same Javadoc opens *What `arrange` places*, and `arrange` is now a method of `Request` itself.
- **→ Step 4.** The Javadoc of `LintCallout` calls it *the tooltip of one lint mark*, and the Javadoc of
  `ReportPanel` names what a load, an undo and a redo leave. Both are written against the types as they were
  before step 3.

## Domain promises decided
