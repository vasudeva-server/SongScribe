# Design Pass — `message`: `Message`, `MessageCenter`, `MessageSubscription`, `HandlerPriority`

Run by `/design-pass 14a` — register row `14a`, *Message bus*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/message/Message.java`,
`src/main/java/songscribe/message/MessageCenter.java`,
`src/main/java/songscribe/message/MessageSubscription.java`,
`src/main/java/songscribe/message/HandlerPriority.java` (step 2 deleted
`DebugMBassador.java`). Tests:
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

None: the register tagged no item for this row.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 5.** `MessageCenter.describe` is public, and its only caller is
  `MessageCenterTestHelper:64`. `NoOpMessageBus` and `MessageCenterTestHelper` are
  test support over `MessageCenter`. `MessageSubscriptionTest` has one method.
- **→ Step 5.** `describe` (`:64-65`) and `exitOnPublicationError` (`:86-87`)
  repeat the detail and cause sequence. The visibility of `describe` and `setBus`
  follows findings-2 D1.
- **→ Rows 24–26.** 17 `addProcessListener` call sites, and 5 classes annotated
  `References.Strong`. Nobody checked whether the other 12 listeners have owners.
- **→ Row 30.** `SongScribe.java:212` reads `System.getenv("DEBUG")` directly and
  bypasses `LogUtils` (`guides/conventions/logging.md:30`).
- **→ Step 5.** `describe` has no production caller under findings-2 D1. It must
  not stay as package-private production code that only the test helper calls.
- **→ Step 5.** `PreviewElementManager.songDidChange` runs at `BELOW_LOW`, below a
  bare handler, though its Javadoc needs only "after `ScoreViewController`'s handler"
  (`ABOVE_HIGH`). Nothing shows what needs it below `LOW`; step 5 or the owner of
  `PreviewElementManager` checks. `ZoomDidChangeNotification`'s Javadoc is true as is.
- **→ Step 5.** Step 4 wrote no clause for `describe`, `setBus`, or the test-only
  `exitHandler` replacement; their visibility is step 5's.
- **→ Step 5.** `MessageCenterTestHelper.classBus` and its two
  `IllegalStateException` guards: a JUnit class-scoped `CloseableResource` may carry
  them. JUnit runs `@AfterAll` after a failed `@BeforeAll`, so `retireClassBus` can
  throw and hide the first failure. `UnitTest` is `PER_CLASS`, so the test instance
  is built before the static `@BeforeAll`; nobody checked whether a subclass field
  initializer subscribes before `installClassBus`. A process-lifetime listener
  registered on a class bus is lost when that bus retires.
- Findings-2 C7 counted 17 production `addProcessListener` call sites; the
  references query shows 15.
- `MessageCenter.post` is the only poster: a text query for `.publish(`,
  `.publishAsync(` and `.asynchronously(` finds no match in either tree.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every clause written is mechanical: handler order, synchronous delivery, weak
holding, and exit on a handler error come from MBassador and the code, not from notation.
