# Design Pass 14a — Step 2 findings: class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`,
`guides/` or `plans/`. A "references" query is `ide_find_references` on the named
symbol over both trees; a "text" query is `ide_search_text`, `context: code`, over
`src/main/java/songscribe/**` and `src/test/java/songscribe/**`.

## Decisions

### D1. Which type constructs the bus and owns the publication-error policy

`MessageCenter` holds a bus that it is handed (`setBus`, `message/MessageCenter.java:22`)
and never constructs one. It also declares the policy that the constructor of a bus
chooses (`exitOnPublicationError`, `:85`) and the rendering of an error (`describe`
`:63`, `whichHandlerThrew` `:70`), and calls neither. References to
`exitOnPublicationError`: `SongScribe.java:213`, `SongScribe.java:215`,
`src/test/java/songscribe/message/NoOpMessageBus.java:37`. References to `describe`:
`src/test/java/songscribe/message/MessageCenterTestHelper.java:64` and no production
site, so `describe` is dead in production under the structure of today. References to
`setBus`: `SongScribe.java:213`, `:215`, `MessageCenterTestHelper.java:65`, `:84`.
`bus` is `@Nullable` until `setBus` runs (`MessageCenter.java:17`), and `requireBus`
(`:26-34`) guards every use.

The bus holder and the policy are two concepts in one type under every structure
below except A, where the policy stops being a public member of anything.

**A. `MessageCenter` constructs the production bus itself, and the policy and the
rendering are private to `message`.** `SongScribe.setBus()` (`SongScribe.java:210-217`)
and its call at `:201` go. `setBus` becomes package-private, for
`MessageCenterTestHelper` alone, and `describe` becomes package-private with it.

- Pro: `MBassador` is no longer part of the package's public surface; no caller
  outside `message` can install a bus with another policy.
- Pro: the bus can exist from class initialization, so the owner of "a bus is present
  before any post or subscribe" is `MessageCenter` alone, and the precondition
  "Call once, before anything can post or subscribe" (`SongScribe.java:210`) has no
  caller left to break it. Step 3 decides the form.
- Pro: it agrees with the carry-forward at `plans/design-pass-register.md:266-282`:
  the answer for a fatal error is given once inside `RuntimeError.exit`, and "the
  message bus takes the same answer", so the entry point has no policy to choose.
- Con: `setBus` then has only test callers (`MessageCenterTestHelper.java:65`, `:84`),
  which is the test-only injection point that *Scope a global before you swap it* in
  `~/.claude/guides/design.md` names as a finding against the global.

**B. A new type in `message` holds the policy and the rendering as public statics;
`SongScribe` keeps constructing the bus.** `MessageCenter` keeps the holder only.

- Pro: `MessageCenter` is one concept; `setBus` keeps a production caller.
- Con: the application's policy is still declared in the package that does not choose
  it, against `MessageCenter.java:12-13` ("Whoever constructs the bus chooses the
  publication-error policy"), and `describe` still has no production caller.
- Con: the new type is a static holder of two functions over a third-party type,
  with one production function used at one site.

**C. The policy moves to `SongScribe`, which constructs the bus; `message` keeps the
rendering, public.** `NoOpMessageBus.java:37` passes a handler of its own.

- Pro: `MessageCenter.java:12-13` becomes true by structure, and `describe` gains its
  production caller in another package, which is what its Javadoc at `:62` claims.
- Con: `SongScribe` is row 30's type. *One system per pass* gives an item that spans
  two systems to the later one, so this pass would only record the move, and
  `MessageCenter` stays two concepts until row 30 runs.
- Con: `bus` stays `@Nullable` with the `requireBus` guard, because the entry point
  still installs it.

Lean: A. The con of A is present in B and C as well — the test helper swaps the
global through `setBus` in all three — and only A removes the `@Nullable` state and
the public `MBassador` parameter. Not certain: it rests on reading
`plans/design-pass-register.md:281-282` as "row 30 changes `RuntimeError.exit`, not
the bus policy".

**Decision:** A. `MessageCenter` constructs the production bus in its static
initializer, with `exitOnPublicationError` as its error handler; this loads nothing
from `RuntimeError` until a handler throws. `SongScribe.setBus()` and its call go.
`setBus`, `exitOnPublicationError`, `describe` and `whichHandlerThrew` stop being
public. The con stated for A is not a con of A: the test swap through `setBus` is the
same in A, B and C, and it runs from `@BeforeAll` to `@AfterAll`
(`MessageCenterTestHelper.java:65`, `:84`), which a scope cannot carry, so step 5
decides its form. A has one real con, which step 3 owns: `requireBus`
(`MessageCenter.java:29-31`) fails a post made before a bus is installed, and under A a
test that does not install a bus shares the production bus instead.

## Confirmations

**Decision:** Confirmed as written, except C2, which carries its own line.

### C1. Handler priority gets its own type; `Message` keeps only what a message is

`Message` (`message/Message.java:4-6`) declares `HIGH_PRIORITY`, `MEDIUM_PRIORITY` and
`LOW_PRIORITY`. A priority is a property of a `@Handler`, not of a message. References:
`HIGH_PRIORITY` 11 (9 in `@Handler(priority = …)` or its Javadoc, plus
`message/notification/ZoomDidChangeNotification.java:42` and
`ui/component/ScoreViewController.java:144`); `MEDIUM_PRIORITY` 15, all in
`@Handler(priority = …)`; `LOW_PRIORITY` 1, `ui/component/score/PreviewElementManager.java:91`.
No reference reads a priority from a message instance.

Structure: a `final` constants type in `message` (working name `HandlerPriority`)
holds the three values, and `Message` holds none. It is a constants type and not an
enum because `Handler.priority()` is `int` (`jet_brains_find_symbol Handler/priority`,
`search_deps`: `int priority() default 0;`), and an annotation attribute takes only a
compile-time constant. Step 3 decides the values and the form.

Ruled out — leave them on `Message`: `Message` is then two concepts, and every one of
its subclasses (`jet_brains_type_hierarchy`, sub, depth 1) inherits the three names,
so `SaveCommand.HIGH_PRIORITY` compiles and reads as a property of the command.

### C2. `DebugMBassador` dissolves into `MessageCenter.post`

**Decision:** Dissolve, as stated below, with the log line at DEBUG as now
(`DebugMBassador.java:40`) and the gate `LogUtils.isEnvVarSet("DEBUG")`. Two things
change for a developer, and neither for a user of the app: the line is tagged
`[MessageCenter]` in place of `[DebugMBassador]` (`logback.xml:14` prints
`%logger{0}`), and `DEBUG=0` no longer turns the log on, because `LogUtils` accepts
only `1` or `true`. The documented `DEBUG=1` (`scripts/run.sh:12`) is unaffected.

`DebugMBassador` (`message/DebugMBassador.java:30-43`) exists to log a message before
dispatch. Its one reference outside itself is `SongScribe.java:213`, chosen by a raw
`System.getenv("DEBUG")` at `:212`. The call it intercepts is made by
`MessageCenter.post` (`message/MessageCenter.java:47`), which
`src/test/java/songscribe/message/NoOpMessageBus.java:31-32` states is the only way
anything posts.

Structure: `MessageCenter.post` logs the message before it dispatches, behind a gate
in `util/LogUtils` in the form `guides/conventions/logging.md:30-39` prescribes, read
from the same `DEBUG` variable, so what a developer sees in the log is unchanged.
`DebugMBassador` is deleted, and the bus is constructed in one expression.

Ruled out — keep the subclass: the variation "log each post" is then carried by
subclassing a third-party class to intercept a call one line below its only caller, it
makes whoever constructs the bus branch and name the policy twice
(`SongScribe.java:212-216`), and the gate bypasses `LogUtils`, against
`guides/conventions/logging.md:30-31`. The record's Step 3 fact about its type
parameter `T` goes with the type.

### C3. `Message` is never instantiated; `Message` owns that invariant

Text query `new Message\(\)` (regex): no match in either tree. Every message is a
subclass (`jet_brains_type_hierarchy`, sub). `Message` is concrete
(`message/Message.java:3`), so a bare `Message`, which no handler names, can be
posted. Owner: `Message`. Step 3 decides the form.

### C4. `Message.toString` stays

References: `super.toString()` at
`message/notification/ModeDidChangeNotification.java:41`,
`message/notification/ElementTypeWasSelectedNotification.java:40`,
`message/command/ToggleTupletCommand.java:40`,
`message/notification/SongDidChangeNotification.java:113`. It is also what the log
line of C2 prints.

### C5. `Message` stays the single root; no `Command` or `Notification` supertype is added here

The hierarchy query shows every command and most notifications extending `Message`
directly, told apart by package and name suffix (`guides/conventions/messages.md`,
*Naming*). Whether a request with one handler goes through the bus at all is row
14c's question (`plans/design-pass-register.md`, row 14c), and a supertype added now
would be shaped before that answer.

### C6. `MessageSubscription` is one concept; the process-lifetime registration gets no type

What varies between registrations is lifetime: ended by its owner (the instance,
`message/MessageSubscription.java:49-52`, `:68-70`) or never ended
(`addProcessListener`, `:58-60`). A process-lifetime registration has nothing to hold
and nothing to end, so a second type would have no state and no operation. Where
`addProcessListener` is placed is step 3's.

### C7. `MessageSubscription.addProcessListener` owns "a process listener stays reachable"

The rule at `message/MessageSubscription.java:54-57` — a process-lifetime listener
with no owner is annotated `@Listener(references = References.Strong)` — is carried by
no type. `addProcessListener` has 17 production call sites (references query); text
query `References.Strong` finds 5 annotated classes
(`ui/component/score/LintCalloutController.java:57`,
`ui/platform/mac/MacNativeMenuController.java:48`, `ui/menu/MenuController.java:65`,
`ui/action/Actions.java:405`, `ui/component/score/PreviewElementManager.java:65`).
Owner: `addProcessListener`, the one place that knows a registration has no owner to
keep it alive. Step 3 decides the form.

### C8. "A class with `@Handler` methods registers" has no type owner, and stays a corpus test

`MessageSubscription(Object)` (`message/MessageSubscription.java:49`) takes any object,
because the bus finds handlers by annotation. A marker supertype could not force the
constructor call that registers, so no type can carry the rule.
`src/test/java/songscribe/message/SubscriptionOwnershipTest.java:143-153` states it
over the compiled classes.

### C9. Bus delivery is not abstracted behind an interface of this project

`MessageCenter` types the bus as `MBassador<Message>` (`message/MessageCenter.java:17`).
The only other implementation is test support
(`src/test/java/songscribe/message/NoOpMessageBus.java:34`), which subclasses it. An
interface over the bus would have one production implementation.
