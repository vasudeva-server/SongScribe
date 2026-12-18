# Design Pass 14a — Step 3 findings: unrepresentable states and placement

Guards retired: 3, all in C1 (`MessageCenter.java:61-63` `cause != null`, `:79-81`
`cause != null`, `:85` `getMessage() != null`); none of them a `@Nullable`.
Types introduced to carry an invariant the code now checks at runtime: 0. C2 makes
`Message` abstract and C3 gives `HandlerPriority` its relative levels; neither is a
new type.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`,
`guides/` or `plans/`. A "references" query is `ide_find_references` on the named
symbol; a "text" query is `ide_search_text`, `context: code`, over
`src/main/java/songscribe/**` and `src/test/java/songscribe/**`.

## Decisions

### D1. Who guarantees that a process-lifetime listener stays reachable

`MessageSubscription.addProcessListener` (`message/MessageSubscription.java:58`)
registers a listener the bus holds weakly. Its Javadoc (`:54-57`) says a listener with
no owner of its own is annotated `@Listener(references = References.Strong)`. Nothing
checks it. References query, production: 15 call sites (`ReportPanel:179`,
`TupletPopupButton:49`, `PreviewElementManager:97`, `ScoreView:260`,
`NonDurationActionGroup:43`, `Actions:409`, `DurationActionGroup:36`,
`ScoreViewController:173`, `LintCalloutController:78`, `MacNativeMenuController:60`,
`EditModeManager:110`, `StatusBar:92`, `MainFrame:244`, `MenuController:86`,
`ModeCycleButton:61`). Five classes carry `References.Strong` (findings-2 C7); the
other ten rely on something else holding them: `MainFrame` builds `ReportPanel`
(`MainFrame.java:157`), `ScoreView` (`:249`) and `StatusBar` (`:648`); `ScoreView`
builds `ScoreViewController` (`ScoreView.java:253`); `Actions` holds the two action
groups in static fields (`Actions.java:207`, `:249`); `EditModeManager` holds itself in
`INSTANCE` (`EditModeManager.java:68`). `SubscriptionOwnershipTest:143-153` checks that
a handler class registers, and does not check how the bus holds it.
Whether those ten have owners is rows 24–26's.

**A. The rule stays a convention.** `addProcessListener` and the annotation stay as
they are.

- Pro: no process-global state in `MessageSubscription`.
- Con: a process listener with no holder and no annotation compiles, registers, and
  silently stops receiving after a collection. `SubscriptionOwnershipTest:147` accepts
  it, because `registersForProcess` only looks for the call.

**B. `addProcessListener` keeps the listener reachable itself.** `MessageSubscription`
holds process listeners in a static strong collection, and the five
`@Listener(references = Strong)` annotations are deleted.

- Pro: the rule is carried by the one method that names the lifetime, so no listener
  can be registered for the process and be collected.
- Con: the collection outlives each per-class bus
  (`MessageCenterTestHelper.retireClassBus:84`). `ReportPanelStatusTest.java:56`
  constructs a `ReportPanel` per test, and `ReportPanel:179` registers it, so each of
  those panels (a Swing component graph) stays reachable for the life of the test JVM
  where today it is collectible.
- Con: `MessageSubscription` gains static mutable state.

**C. `addProcessListener` throws when the listener's class lacks the annotation.**

- Con: ten of the fifteen production call sites above lack it, so each throws at
  construction, and the application does not start.

**Decision:** B, with the strong holder scoped to the bus. `MessageCenter` keeps a
thread-safe strong set of process listeners beside `bus`, and `setBus` discards the set
with the bus it replaces. `addProcessListener` stays the entry on `MessageSubscription`
and calls a package-private `MessageCenter` method. The five
`@Listener(references = References.Strong)` annotations go. B's first con is a con of a
holder on `MessageSubscription`, not of B: scoped to the bus, the panels of
`ReportPanelStatusTest.java:56` are released at `retireClassBus`
(`MessageCenterTestHelper.java:84`), as the five annotated classes are today. "Static
mutable state" names no case that breaks: `MessageCenter.java:20` already holds one. No
production behavior changes, because each of the 15 registering classes is built once.

## Confirmations

**Decision:** Confirmed as written, except C3 and C5, which carry their own lines.

### C1. The branch for a `PublicationError` with no cause is dead; its three guards go

`MessageCenter.describe` (`message/MessageCenter.java:59-64`) tests `cause != null`,
and `exitOnPublicationError` (`:77-86`) tests `cause != null` and then
`error.getMessage() != null`. The record's step 3 fact asks whether MBassador can make
one. Every site in MBassador 1.3.2 that builds a `PublicationError` supplies a
throwable: `MBassador.publish` (`MBassador.java:68`) and `SyncMessageBus.publish`
(`SyncMessageBus.java:50`) call `setCause(e)` inside `catch (Throwable e)`;
`ReflectiveHandlerInvocation.invoke` (`:31`, `:35`, `:40`, `:44`) and
`ElFilter.evalExpression` (`:66`) pass the caught exception to the constructor; the
four `InternalPublicationError` sites (`AbstractSyncAsyncMessageBus.java:72`, `:90`,
`:102`) pass the caught throwable
(references query on `PublicationError` and `InternalPublicationError`,
`scope: project_and_libraries`, sources jar). No site passes null. The tree builds none
(text query `PublicationError`: only the imports and handler signatures in
`MessageCenter`, `NoOpMessageBus`, `MessageCenterTestHelper`).

Structure: `describe` renders the detail of `whichHandlerThrew` and always the cause;
`exitOnPublicationError` calls `RuntimeError.exit(detail, error.getCause())`
unconditionally; the `getMessage()` fallback goes. `exitOnPublicationError` and
`describe` then share one rendering of the detail instead of repeating the detail and
cause sequence. Owner: `MessageCenter` stays the owner, because the operation is a
function of a library type (`PublicationError`) that this project cannot extend, and
the policy that reads it is `MessageCenter`'s (findings-2 D1).

Ruled out — keep the branch: it is a guard for a value no caller produces
(`~/.claude/guides/design.md`, *Guards*), and its `else` hands `RuntimeError.exit` a
message with no cause, which it reports as if a handler had failed with nothing.

### C2. `Message` becomes `abstract`

Findings-2 C3 settled that `Message` owns "never instantiated" and left the form to
this step. Text query `new Message\(`: no match in either tree.
`message/Message.java:3` declares `public class Message`; make it
`public abstract class Message`. A bare `Message` then cannot be constructed or
posted, so `MessageCenter.post(Message)` no longer accepts a message that no handler
names. No guard exists for this today, and none is added.

Ruled out — a runtime check in `post`: a caller that never exists would have a
guard (`design.md`, *Guards*), where the compiler now refuses it.

### C3. `HandlerPriority` names the relative levels; the call sites stop doing arithmetic

**Decision:** As written, with consecutive values -1 to 3 and the role names kept as
aliases at their owners. Two statements below are corrected. The order of the handlers
of every message is unchanged because the map from old values to new is monotone, and
the only merge (127 and 28 to `ABOVE_HIGH`) joins handlers of different messages
(`ScoreViewController.java:433`, `:438`, `:464` against `LintCalloutController.java:96`);
the "four messages" sentence is wrong and this argument replaces it. The `+ 1` and
`- 1` are not magic numbers; the reason to remove the site arithmetic is that, on a
consecutive ladder, it can land on a named level.

Today the ladder is `HIGH = 27`, `MEDIUM = 13`, `LOW = 0`
(`message/HandlerPriority.java:6-8`), and three sites build a level above or below it
with a literal: `ZoomDidChangeNotification.java:45` (`APPLY_PRIORITY + 1`),
`ui/component/ScoreViewController.java:144` (`HIGH + 100`) and
`ui/component/score/PreviewElementManager.java:91` (`LOW - 1`). Text query
`priority\s*=\s*(?!HandlerPriority\.)`: 29 `@Handler(priority = …)` sites, and none
uses a raw literal; the only other names are `TUPLET_INFO_CACHE_PRIORITY` (3 handlers
at `ScoreViewController:433`, `:438`, `:464`), `AFTER_LAYOUT_INVALIDATION_PRIORITY`
(`PreviewElementManager:165`), `ZoomDidChangeNotification.BEFORE_APPLY_PRIORITY`
(`LintCalloutController:96`) and `ZoomDidChangeNotification.APPLY_PRIORITY`
(`ScoreView:947`). `100` and `27`/`13` are magic numbers whose size means nothing.

Structure: `HandlerPriority` holds the five levels in order, each a constant
expression of its neighbor: `BELOW_LOW`, `LOW` (0, the value of a bare `@Handler`),
`MEDIUM`, `HIGH`, `ABOVE_HIGH`, with consecutive values from -1 to 3. `ZoomDidChange…
BEFORE_APPLY_PRIORITY`, `ScoreViewController.TUPLET_INFO_CACHE_PRIORITY` and
`PreviewElementManager.AFTER_LAYOUT_INVALIDATION_PRIORITY` become aliases of
`ABOVE_HIGH`, `ABOVE_HIGH` and `BELOW_LOW`, which keeps the name of the role at its
one site. It stays `int` constants, not an enum, because `Handler.priority()` is
`int` (findings-2 C1). Order is unchanged for every pair of handlers of one message: the
handlers of `MusicSelectionDidChangeNotification`, `DocumentDidLoadNotification`,
`SongDidChangeNotification` and `ZoomDidChangeNotification` that name a priority are
the 29 above, and no two of them sit at the same new level unless they sat at the same
level before.

Ruled out — keep the arithmetic at the call sites: `100` and `1` there are numbers in
logic whose only meaning is "above `HIGH`", stated three times in three types.

### C4. `MessageSubscription.addProcessListener` stays on `MessageSubscription`

Findings-2 C7 left its placement to this step. It constructs nothing, on a type whose
instances are owned registrations. Moving it to `MessageCenter` would make
`MessageCenter` a second public entry for joining the bus, against
`message/MessageCenter.java:12-13` ("A listener joins and leaves it only through
`MessageSubscription`") and against `subscribe`'s promise (`:47-50`) that
`MessageSubscription` is the only caller. `MessageSubscription` is where a reader looks
for "how do I join", and it is the type whose Javadoc (`:25-27`) already states the two
lifetimes. References query on `addProcessListener`, test scope: only the Javadoc of
`SubscriptionOwnershipTest:42`, `:130`, which names `MessageSubscription`.

Ruled out — a type for the process-lifetime registration: findings-2 C6. Whether the
strong-reference rule moves into the method is D1.

### C5. The bus before a test class installs its own stays; nothing produces a post in that state

**Decision:** Corrected. "Nothing posts in that state" is unproven: `UnitTest` is
`PER_CLASS`, so the static and field initializers of a subclass run before
`installClassBus` (`UnitTest.java:87-89`, `:95`), and for the first class in the JVM
they reach the production bus, whose error handler exits. The static block of
`UnitTest` (`:90`) puts `NoOpMessageBus` in force through `MessageCenterTestHelper`, so
the state before the first install is the state between classes, with the same owner.
No e2e class extends `UnitTest`, so e2e tests keep the production bus. The ruling on a
session listener stands.

Under findings-2 D1 the production bus exists from class initialization, and its only
replacement is `MessageCenterTestHelper.installClassBus`
(`src/test/java/songscribe/message/MessageCenterTestHelper.java:58-66`), whose single
caller is `src/test/java/songscribe/UnitTest.java:115`, the last statement of the
first `@BeforeAll` that every unit test class runs. Before it, `UnitTest.java:101-113`
calls `installFlatLafDefaults` (reads `UIManager` and registers a `FlatLaf` source; the
body posts nothing, `jet_brains_find_symbol` with body) and `logBanner`. Between classes
the state is `NoOpMessageBus` (`MessageCenterTestHelper.java:84`), so a post from leaked
work reaches nobody. The e2e tests do not call `installClassBus`, so they run the
production bus on purpose.

Structure: `MessageCenterTestHelper` is the owner of the bus a unit test sees from
`installClassBus` on, and nothing owns the state before the first call, because nothing
posts in it.

Ruled out — install `NoOpMessageBus` at the start of the test session (a JUnit
`LauncherSessionListener`): `build.gradle.kts:285-291` runs `e2eTest` on the same
`sourceSets["test"]` classes and runtime classpath, so the listener would put a bus that
delivers nothing under the real application in every e2e test.

### C6. `MessageCenter.setBus` keeps its behavior; a second call dropping subscriptions is its purpose

The record's step 3 fact: a second `setBus` silently drops every subscription. After
findings-2 D1 it is package-private (`message/MessageCenter.java:25`), and the
references query shows two callers, both in `MessageCenterTestHelper` (`:65`, `:84`),
which swaps the bus to discard a finished class's listeners. The drop is what the call
is for, and the Javadoc (`:24`) states it. No type could prevent it without preventing
the swap. The form of the swap is step 5's (findings-2 D1).

### C7. The `@Nullable` and guards in test support stay in this step

`MessageCenterTestHelper.classBus` (`:40`) is `@Nullable`, and `installClassBus` and
`retireClassBus` throw `IllegalStateException` on the two wrong orders (`:53-56`,
`:75-79`). The state is honestly partial across the `@BeforeAll` to `@AfterAll`
interval, and a caller can produce both orders: JUnit runs `@AfterAll` after a failed
`@BeforeAll`, so `retireClassBus` can be called with no bus installed. They stay, and
the form of the helper is step 5's (findings-2 D1).

### C8. The `<null>` branches of `whichHandlerThrew` stay

`message/MessageCenter.java:72-74` print `<null>` for a missing listener, handler or
message. They are reachable: `MBassador.publish` (`MBassador.java:68`),
`SyncMessageBus.publish` (`:50`) and `InternalPublicationError` (3-argument
constructor, `PublicationError.java:~57`) build errors with a publication and a cause
but no handler or listener, and `setPublication` does not set the message. A failure
of the dispatch itself, not of a handler, reaches `exitOnPublicationError` with all
three null, and the report must still render.

### C9. `MessageSubscription(Object)` and `post(Message)` need no guard

`MessageSubscription.java:49` takes any object. The package is `@NullMarked`, so a null
listener is a compile-time error, and a listener with no `@Handler` is the corpus rule
of findings-2 C8, which no type carries. `MessageCenter.post` takes a `Message` and
checks nothing. Neither has a guard to keep or to delete.
