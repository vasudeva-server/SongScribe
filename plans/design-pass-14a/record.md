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

None: the register tagged no item for this row.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 2.** `MessageCenter` holds two concerns beside the bus holder: the
  publication-error policy (`exitOnPublicationError`) and error rendering
  (`describe`, `whichHandlerThrew`). Check whether they are a separate type. What
  the application does on a handler error is row 30's; where the policy lives is
  this pass's.
- **→ Step 3.** `MessageCenter.bus` is a static mutable `volatile` field set by
  `setBus`; a second `setBus` silently drops every subscription. The Javadoc says
  so, and no type prevents it.
- **→ Step 3.** `DebugMBassador<T>` is generic, and `MessageCenter` uses it only
  with `Message`.
- **→ Step 4.** `MessageSubscription.addProcessListener` states a rule about
  `@Listener(references = Strong)` that nothing enforces; `SubscriptionOwnershipTest`
  checks it only through `registersForProcess`.
- **→ Step 5.** `MessageCenter.describe` is public, and its only caller is
  `MessageCenterTestHelper:64`. `NoOpMessageBus` and `MessageCenterTestHelper` are
  test support over `MessageCenter`. `MessageSubscriptionTest` has one method.
- **→ Step 3.** `MessageCenter.exitOnPublicationError:93` has a branch for a
  `PublicationError` with no cause. Nobody checked whether MBassador can make one.
- **→ Step 3.** `Message.LOW_PRIORITY` is 0, MBassador's default for a bare
  `@Handler`. Its only use is `LOW_PRIORITY - 1` (`PreviewElementManager:91`).
  `HIGH_PRIORITY + 100` (`ScoreViewController:144`) also makes a level by
  arithmetic. The values 27 and 13 are arbitrary.
- **→ Step 3.** Placement of `addProcessListener`, a static on a type whose
  instances are owned registrations; the form of findings-2 C3 and C7.
- **→ Step 4.** `guides/conventions/messages.md` *Priority* says a bare handler
  runs after every handler that names a priority; `PreviewElementManager:91` names
  one below it. The Javadoc of `MessageCenter.describe` (`:62`) claims a caller in
  another package, and none exists.
- **→ Step 4.** MBassador swallows a throw from an error handler
  (`MessageCenterTestHelper:39-42`). `exitOnPublicationError` relies on
  `RuntimeError.exit` to call `System.exit` before its `throw`; tests replace that
  with `setExitHandlerForTesting`.
- **→ Step 5.** `describe` (`:64-65`) and `exitOnPublicationError` (`:86-87`)
  repeat the detail and cause sequence. The visibility of `describe` and `setBus`
  follows findings-2 D1.
- **→ Rows 24–26.** 17 `addProcessListener` call sites, and 5 classes annotated
  `References.Strong`. Nobody checked whether the other 12 listeners have owners.
- **→ Row 30.** `SongScribe.java:212` reads `System.getenv("DEBUG")` directly and
  bypasses `LogUtils` (`guides/conventions/logging.md:30`).
- **→ Step 3.** Under findings-2 D1 the bus exists from class initialization.
  `requireBus` (`MessageCenter.java:29-31`) today fails a post made before a bus is
  installed; under D1 a test outside `UnitTest` (the only installer,
  `UnitTest.java:115`) shares the production bus without notice. Give the state
  before a test installs its bus an owner.
- **→ Step 5.** `describe` has no production caller under findings-2 D1. It must
  not stay as package-private production code that only the test helper calls.
- **→ Step 4.** `guides/conventions/messages.md` *Priority*: `LOW` is 0, the value
  of a bare `@Handler`, so only a level below `LOW` runs after a bare handler. The
  Javadoc at `PreviewElementManager:87-90` says "after ScoreViewController's
  layout-invalidating handler", which sits at `TUPLET_INFO_CACHE_PRIORITY`; the
  level it uses is lower than that sentence needs. Check the
  `ZoomDidChangeNotification` Javadoc ("strictly less than" `APPLY_PRIORITY`) after
  findings-3 C3.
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
