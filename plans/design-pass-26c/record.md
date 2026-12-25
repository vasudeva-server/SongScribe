# Design Pass — `LocalizedMessage`, `OptionDialogs`, `Mode`, `Output`

Run by `/design-pass 26c` — register row `26c + 26d + 26f7`, *Alerts, mode and output*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/LocalizedMessage.java`,
`src/main/java/songscribe/ui/OptionDialogs.java`, `src/main/java/songscribe/ui/Mode.java`,
`src/main/java/songscribe/ui/Output.java`. Tests: `src/test/java/songscribe/ui/OutputTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone: D1 dissolves `Confirm` into `Choice`, with the named buttons that the user decided. The user approved the edit of the *Required Reading* line of `CLAUDE.md`, and it is made. The `SaveFileTest` methods that press a button of the lint question or of Revert to Saved are affected at step 8. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | The split-word and starting-tempo questions have a new button order on screen (Q1 of `findings-3.md`), so the e2e methods that reach them are affected at step 8. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `OutputTest` is kept as it is. `OptionDialogs.setSuppressDialogs` stays for pass 30, with no Javadoc. |
| 6 Coverage and mutation | ✅ | n/a | — | Coverage of `OutputTest` ran once; no mutation run. |
| 7 Review | ✅ | n/a | — | Result: all 40 findings, and 4 that the fixes found, are fixed; none declined, no workaround. New behavior: a late startup error of the sound is shown, and a late fatal one quits (the user decided); a link of the About window that does not open shows an alert; the first click after a grace note always places its host. The advisor decided that one method sends a sound setting to every channel. To propose to the user in the report: a GitHub issue to try Alt-N in the lyric editor on Windows and Linux. For step 8, not run yet: unit `StartupErrorQueueTest`, `OutputTest`, `KeyChangeDialogControllerTest`, `StrandedKeyChangeRemovalTest`; e2e new or changed in `SaveFileTest`, `PasteBreathMarkPromptTest`, `SplitWordPromptTest`, `StartingMarkPromptTest`, `SongTempoDialogTest`, `SongSettingsDialogTest`, `GraceEntryTest`, and the helpers of `DialogDriver`. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

None. No item of `carry-forward.md` is tagged for this row.

## Findings raised

Paths are under `src/main/java/songscribe/`. Line numbers are those of the tree before step 2
is built.

- **→ Step 3.** The form of the answer of a choice dialog, on the owner that C3 of
  `findings-2.md` names. Step 2 built `Choice<A>` with a list of `Button<A>(label, answer)`,
  a `dismissedAnswer`, a `suppressedAnswer` and the factory `Choice.actionOrCancel`, which takes
  the record `ActionOrCancel`, in
  `ui/OptionDialogs.java`; step 3 decides whether that form stands. `Choice.defaultButton` is
  an `int` behind the guard `Objects.checkIndex`, and callers pass it as `0` or `1`. Four
  call sites answer a `Boolean` (`Output.confirm`, `MainFrame.revertToSaved`,
  `SplitWordPrompt.confirm` and `ScoreViewController.confirmRemoveLeadingBreathMark`),
  `StartingMarkPrompt` an `Optional<StartingMark.Answer>`, and `MainFrame.showSaveDialog` a
  private enum.
- **→ Step 3.** The six prompts with named buttons list them in different orders relative to
  Cancel. The two questions of `Choice.actionOrCancel` list the action first and Cancel second
  (Save, Cancel for `Output`; Revert, Cancel for revert), the reverse of the order of
  `SplitWordPrompt`. The other four list: Cancel, Continue (`ui/component/SplitWordPrompt.java:70`); Cancel, Update, Remove
  (`ui/component/StartingMarkPrompt.java:67-70`); Remove and Paste, Cancel
  (`ui/component/ScoreViewController.java:793`); Save, Don't Save, Cancel
  (`ui/component/MainFrame.java:825-829`). `OptionPane.isYesLast` on macOS reverses the listed
  order on screen, so Cancel is rightmost in the first two of these four, and leftmost in the
  other two and in the two questions of the factory (not seen in the running app). Whether both layouts are intended is a question of how the app
  looks. If one order is the rule, the one `Choice` type of D1 owns it.
- **→ Step 3.** Two `catch (HeadlessException e)` blocks in `ui/OptionDialogs.java` (`:136`
  and `:163` of the tree with step 2 built) follow a return on `isSuppressed()`, which is true
  when `GraphicsEnvironment.isHeadless()` is (`:236`). Find whether a caller can reach one.
- **→ Step 3.** `Output` states its strings as overridden methods of each constant, and
  `consent` is `@Nullable` (`ui/Output.java`): null selects "refused", and a `Consent` (the key
  of the question and the key of the action's button) selects "ask". `confirm` builds one
  sentence from resolved parts: it resolves `blockedOutputKey` and `Consent.questionKey` with
  `Strings.get` and passes the text, or `""`, as arguments of `ALERT_OUTPUT_WITH_ERRORS`, where a nested `LocalizedMessage` or a
  whole pattern for each case would leave the text unresolved until it is shown.
- **→ Step 3.** `OptionDialogs.showMessageDialog` takes a message type, a logger and a
  `boolean beep` (`ui/OptionDialogs.java:197-204`), and its four callers pass them as three
  distinct fixed triples (`:83-105`). The boolean selects a mode.
- **→ Step 3.** A message with no argument has two spellings, `new LocalizedMessage(key)`
  (`ui/LocalizedMessage.java:52`) and `LocalizedMessage.of(key)` (`:60`).
- **→ Step 3.** `@Nullable Component parent` on every show method of `OptionDialogs`: null
  stands for the active window (`:55-56`, `:247`).
- **→ Step 4.** `Mode` has no type Javadoc (`ui/Mode.java:23`). The Javadoc of
  `Output.confirm` names its caller (`ui/Output.java:71`).
- **→ Step 4.** C8 of `findings-3.md` deletes the constructor `LocalizedMessage(String)`, whose
  `@param key` requires a pattern with no placeholders (`ui/LocalizedMessage.java:49-50`); the
  Javadoc of `LocalizedMessage.of` is where that precondition is decided.
- **→ Step 5.** `OptionDialogs.setSuppressDialogs` has test callers only. C8 of
  `findings-2.md` leaves it to pass 30, as `carry-forward.md:87-99` states.
- **→ Step 9.** For row 28e: a key of `songscribe.Strings` is a `String`, so literal text
  passed as a title key or a message key compiles (C5 of `findings-2.md`). Only the
  generator of `Strings` can make a key type that no call site can construct.

## Domain promises decided

None.
