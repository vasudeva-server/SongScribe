# Design Pass — `message/command`, and `message`: `SelectableMessage`

Run by `/design-pass 14c` — register row `14c`, *Commands*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/message/command/` (26 command classes and
`package-info.java`), `src/main/java/songscribe/message/SelectableMessage.java`. Tests: none —
`src/test/java/songscribe/message/command/` does not exist, and no test file is named for
`SelectableMessage`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the command requests: the 26 commands and `SelectableMessage`, no tests; no order to set; no state without an owner. |
| 2 Class design | ✅ | ✅ | — | Findings agent: a5efe8839c33be650. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- **→ Pass 14c.** `ScoreViewController.handleFirstSecondEnding` posts a `DeselectCommand`, which
  `ScoreViewController.handleDeselect` handles: a class sends a command to itself through the bus.
- **→ Pass 14c.** The message bus becomes an object. `MessageCenter` builds the one production
  bus in a static field (`message/MessageCenter.java:35-36`, held by the private record
  `Installed`, `:27`), and the package-private `MessageCenter.setBus` (`:45`) swaps it for the
  whole process; its only callers are `src/test/java/songscribe/message/MessageCenterTestHelper.java:82`
  and `:131`. Convert it whole in pass 14c: a public constructor that fixes the exit-on-error
  policy inside `message` (`MessageCenter.exitOnPublicationError` stays private, because pass 14a
  decided that no caller outside `message` installs a bus with another policy), the one instance
  built in `SongScribe.main`, and every sender and listener handed that instance, in whichever row
  owns it — senders and listeners sit in `dom/EditSession`, `undo/UndoHistory`, `prefs/Prefs`,
  `prefs/RecentDocumentsManager`, `ui/clipboard/ClipboardManager`, `ui/dialog/BaseDialog`,
  `ui/edit/EditModeManager`, `ui/edit/GraceModeManager`, `ui/edit/InsertionPointMode` as well as
  in rows 24–26. A package-private constructor takes the error handler, for
  `MessageCenterTestHelper`. `setBus`, `Installed`, `NoOpMessageBus` and the per-class swap in
  `MessageCenterTestHelper` then go. It waits for 14c because 14c decides whether a request with
  one handler goes through the bus, which decides which command post sites stay senders. "A
  handler that throws is fatal" is one line of wiring and gets no test, before or after the
  conversion. Pass 30's entry on the fatal-error path is unaffected.
- **→ Pass 14c.** `Message` is the single root and is `abstract` (`message/Message.java:7`). Pass
  14a added no `Command` or `Notification` supertype: every command and most notifications extend
  `Message` directly, told apart by package and name suffix. Pass 14c adds such a supertype only
  after it decides whether a request with one handler goes through the bus.

Outcomes (`findings-2.md`): the self-post is a direct call (C2). The bus as an object went back
to the register, tagged **→ Pass 28** with one line for rows 23–26 and 28 (D2). No `Command` or
`Notification` supertype (C1).

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 2.** `ToggleLoopPlaybackCommand.java:26` and `TogglePlayWithRepeatsCommand.java:26`
  are the same class: each holds a `boolean selected` and implements `SelectableMessage`. No code
  uses `SelectableMessage` as a type; the `MainFrame` handlers (`MainFrame.java:1100`, `:1105`)
  call `isSelected()` on the concrete class, and only to call `Prefs.put(...)`.
- **→ Step 2.** 19 commands are empty `extends Message {}` bodies (for example
  `DeselectCommand.java:25`, `SaveCommand.java:25`).
- **→ Step 2.** `PasteboardOpCommand.java:25` carries an `Operation` enum, posted by
  `PasteboardAction`'s `CutAction`, `CopyAction`, `PasteAction` and `DeleteAction`.
  `ScoreViewController` also has private `handleCopy`, `handleCut`, `handlePaste` and
  `handleDelete`. Check whether they duplicate the dispatch.
- **→ Step 5.** The target has no tests.
- **→ Step 3.** `ScoreViewController.java:671-676`: the `InsertionPointMode.isActive()` guard in
  `handlePasteboardOp` is commented as protection for "any non-action dispatch path". If a
  request is a method call, name the caller that can reach it, or delete the guard.
- **→ Step 3.** Placement of `InsertLineCommand.Type` and `PasteboardOpCommand.Operation` when
  their commands go; the form of the preference-bound toggle (`SelectableUIAction`'s
  eight-parameter constructor, `@Nullable PrefsKey`).
- **→ Step 3.** `ScoreViewController.java:257-262`, `:319-333`: `getRange() == null` early
  returns in handlers whose actions carry `REQUIRES_SELECTION` flags.
- **→ Step 3.** `Actions.java:379`: the static `resetToDefaults` reaches the controller only
  through `MainFrame.getInstance()` when a request is a method call.
- **→ Step 4.** The `UpdatePreviewElementCommand` Javadoc ("superclass…; `ScoreView` listens")
  is false on both counts. `guides/conventions/messages.md:5`, `:11-12` state `*Command`
  conventions. `guides/subsystems/messages.md` lists the members of the bus subsystem.
- **→ Step 5.** `NoOpMessageBus` and the swap in `MessageCenterTestHelper` stay while the bus
  is a process-global.
- **→ Step 4.** The `UIAction.performAction` Javadoc tells a selectable action to call
  `toggleOnKeyboardShortcut(e)`, which exists only on the nested `Selectable` interface.
- **→ Step 4.** `ScoreViewController`'s comments on `pasteboardIsUnavailable` and in `paste()`
  name `handlePasteboardOp`, which no longer exists (`ScoreViewController.java:~1073`).
- **→ Step 4.** `SelectableUIAction.java:101-103` carries the "must call super" Javadoc that
  `findings-3.md` C1 deletes with its method.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
