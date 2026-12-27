# Design Pass — `ui/component`: `ActivationGate`, `SongDocument`, `StartingMarkPrompt`

Run by `/design-pass 25g` — register row `25g + 25i + 25m`, *Activation gate, song document and
starting mark prompt*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/ActivationGate.java`
- `src/main/java/songscribe/ui/component/SongDocument.java`
- `src/main/java/songscribe/ui/component/StartingMarkPrompt.java`
- `src/main/java/songscribe/message/notification/ApplicationDidBecomeActiveNotification.java`
- `src/main/java/songscribe/message/notification/ApplicationDidEnterBackgroundNotification.java`

Tests: `src/test/java/songscribe/e2e/StartingMarkPromptTest.java`, and the method of
`src/test/java/songscribe/e2e/ClickGestureTest.java` that *Findings claimed* names. No other test
is named for a type of the target. A unit test of the target goes in
`src/test/java/songscribe/ui/component/`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` holds steps 2 and 3 |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | in `findings-2.md` |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `ui/component/ActivationGateTest` added; the e2e tests of *Target* are kept as they are; no test-only surface found |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `SongDocument` (`SongDocument.java:69`) builds the song's one `UndoHistory`. `carry-forward.md`
  keeps this finding for pass 25z, with the handlers of `ModifiedStateDidChangeNotification`: when
  the construction moves, correct it there.
- `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`
  (`src/test/java/songscribe/e2e/ClickGestureTest.java:108`) failed one time during pass 19b (seed
  -3666209204793921821) and passed on the next run. The click reached the application and brought it to
  the front, and then for 10 seconds no component had the focus or the glass pane still blocked clicks:
  the run did not say which. The cause is not known. The timeout message of `AppDriver.awaitReturn`
  (`src/test/java/songscribe/e2e/AppDriver.java:749`) now names the focus owner, the focused window, the
  active window and the state of the glass pane, so read it at the next failure.
- `StartingMarkPrompt` answers its question with an `Optional<StartingMark.Answer>`, which is
  empty for Cancel, by decision of pass 26c: `StartingMark.Answer` holds only what `apply` can do.

## Findings raised

- **→ Step 4.** The class Javadoc of `ActivationGate` (`ui/component/ActivationGate.java:35-44`) states
  which methods post the notifications and that the two reasons are tracked separately, which is the
  implementation. The comment at `:33`, about `MouseEvent`, stands apart from the import that it
  explains.
- **→ Step 4.** The Javadoc of `ApplicationDidBecomeActiveNotification` and of
  `ApplicationDidEnterBackgroundNotification` name their poster. What a handler needs is when each
  arrives: the first one later than the activation of the window, when the mouse position can be read
  again.
- **→ Step 4.** `SongDocument.getLintReport` (`ui/component/SongDocument.java:120`) and
  `ScoreView.getLintReport` (`ui/component/ScoreView.java:549-552`) state the same promise about the
  instance of the report.

## Domain promises decided

None: the pass wrote no promise about music.
