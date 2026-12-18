# Design Pass — `message`: `Message`, `MessageCenter`, `MessageSubscription`, `HandlerPriority`

Run by `/design-pass 14a` — register row `14a`, *Message bus*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/message/Message.java`,
`src/main/java/songscribe/message/MessageCenter.java`,
`src/main/java/songscribe/message/MessageSubscription.java`,
`src/main/java/songscribe/message/HandlerPriority.java` (step 2 deleted
`DebugMBassador.java`). Tests:
`src/test/java/songscribe/message/MessageCenterTest.java` (added in step 5),
`src/test/java/songscribe/message/MessageCenterTestHelper.java`,
`src/test/java/songscribe/message/MessageSubscriptionTest.java`,
`src/test/java/songscribe/message/NoOpMessageBus.java`,
`src/test/java/songscribe/message/SubscriptionOwnershipTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the message bus: `Message`, `MessageCenter`, `MessageSubscription`, `DebugMBassador`, in that order; tests `MessageSubscriptionTest`, `SubscriptionOwnershipTest` (corpus), support `MessageCenterTestHelper`, `NoOpMessageBus`; no unowned state. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | No e2e test is new or changed. |
| 6 Coverage and mutation | ✅ | n/a | — | No e2e test is new or changed. |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Adversarial review | 🔄 | n/a | — | complete only when the user says it passed; waiting for the user's first review round |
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

None: the register tagged no item for this row.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Rows 24–26.** `PreviewElementManager.songDidChange` runs at `BELOW_LOW`, and its
  Javadoc needs only "after `ScoreViewController`'s handler" (`ABOVE_HIGH`). Step 5
  checked `reanchorPreviewElement` and `EditModeManager.songDidChange`: nothing the
  reanchor reads is written by a `LOW` handler there, but the other bare
  `SongDidChangeNotification` handlers (`TupletPopupButton:79`, `TrillAction:93`) were not
  traced. The owner decides whether it can move to `LOW`.
- **→ Row 14c, then rows 24–26.** `MessageCenter` builds the one production bus in a static
  field, and `MessageCenter.setBus` swaps it for the whole process. The bus becomes an object:
  the application's entry point builds it with the exit-on-error policy and hands it to what
  posts and what listens, and a unit test builds its own bus with a policy that records a
  handler error. Row 14c makes the bus an object; rows 24–26, which own every sender and
  listener, hand it to them. `MessageCenter.setBus`, the record `MessageCenter.Installed`,
  `NoOpMessageBus` and the per-class swap in `MessageCenterTestHelper` then go. "A handler that
  throws is fatal" is one line of wiring and gets no test, before or after the conversion.
  Step 9 copies this entry into `plans/design-pass-register.md` under row 14c, because this
  file is deleted at step 9.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every clause written is mechanical: handler order, synchronous delivery, weak
holding, and exit on a handler error come from MBassador and the code, not from notation.
