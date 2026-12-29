# Design Pass — `Leaf utilities, and the message bus as an object`

Run by `/design-pass <row number>` — register row `28e`, *Leaf utilities*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/util/Copyable.java`
- `src/main/java/songscribe/util/Debounce.java`
- `src/main/java/songscribe/util/LogUtils.java`
- `src/main/java/songscribe/util/ModifierState.java`
- `src/main/java/songscribe/util/RenderingQuality.java`
- `src/main/java/songscribe/ui/AcceleratorText.java`
- `src/main/java/songscribe/ui/BundledImages.java`
- `src/main/java/songscribe/ui/SvgIcons.java`
- `src/main/java/songscribe/ui/platform/MainDisplay.java`
- `src/main/java/songscribe/ui/renderer/RoundStrokes.java`
- `src/main/java/songscribe/io/musicxml/MusicXmlVersion.java`
- `src/main/resources/songscribe/strings.properties`
- the generated `songscribe.Strings`: `build.gradle.kts` (`constantClasses`, `generateConstantClasses`,
  `checkConstantClasses`), `codegen/src/main/java/songscribe/codegen/`
- the generated `songscribe.Version`: `build.gradle.kts` (`generateVersion`)
- the message bus: `src/main/java/songscribe/message/MessageCenter.java`,
  `src/main/java/songscribe/message/MessageSubscription.java`, and each sender and subscriber of it

Tests:

- `src/test/java/songscribe/message/MessageCenterTest.java`
- `src/test/java/songscribe/message/MessageSubscriptionTest.java`
- `src/test/java/songscribe/message/SubscriptionOwnershipTest.java`
- `src/test/java/songscribe/message/MessageCenterTestHelper.java`
- `src/test/java/songscribe/ui/ToolTipTest.java`
- `src/test/java/songscribe/ui/AcceleratorTextTest.java`
- `src/test/java/songscribe/io/musicxml/MusicXmlVersionTest.java`
- no test class of its own exists for a type of `util` in this target, nor for `codegen`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — |  |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | Result: no production bug; 38 of 39 findings fixed. Commands take one `ActionContext`; the bus is a library bus with no threads; a message takes only text where its pattern takes text; a whole number of 1,000 or more in a report location or the zoom has no thousands separator. The advisor decided that `MusicXmlVersion` has `isBefore` and no `Comparable`, and declined to delete the test helper `EditRelay`, because tests need several listeners on one song. `scripts/compare-rendering.sh` uses the renderer of the base when this tree's does not compile there. E2e tests new or changed and not run: `ClickGestureTest.testAReturnWithoutAClickHoldsClicksBackForAMomentAndTheNextClickEntersANote`, `SongSettingsDialogTest.testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert`. |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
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
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- The message bus becomes an object, in the pass that closes the last row with a
  static sender. `MessageCenter` builds the one production bus in a static field
  (`message/MessageCenter.java:35-36`, held by the private record `Installed`), and the
  package-private `MessageCenter.setBus` (`:45`) swaps it for the whole process for
  `src/test/java/songscribe/message/MessageCenterTestHelper.java` alone. The target:
  `SongScribe.main` builds one `new MessageCenter()`, whose public constructor fixes the
  exit-on-error policy inside `message`, and hands it to `MainFrame`, which hands it on to what it
  builds; a package-private constructor takes an `IPublicationErrorHandler` for the test helper;
  `MessageSubscription` takes the `MessageCenter` with its listener, and the process listeners move
  onto the instance. `setBus`, `Installed`, the static field, `NoOpMessageBus` and the helper's
  per-class swap then go, and each test class builds its own `MessageCenter`. Pass 14c decided
  that a request with one handler is a method call (no command goes through the bus), so the
  senders left are the notification posters. `SongScribe.buildMainWindow` calls `new MainFrame()`,
  so pass 28e adds the `MessageCenter` as a parameter of that constructor (`ui/component/MainFrame.java:124`).
  `MainFrame` subscribes itself as a process listener in the last statement of the constructor (`:172`), so that no
  handler meets a frame that is not complete: keep it there. `ui/component/Startup` and `ui/component/MessagesSplit`
  neither subscribe nor post. Pass 25z deleted the static instance of `MainFrame`: do not add one to carry the
  `MessageCenter`. A component of the score finds its window with `MainFrame.of` (`:264`).
  `ui/component/score/PreviewElementManager` is an object that `ScoreView`
  builds, so `ScoreView` hands the `MessageCenter` to its constructor here. `ui/VisibleDialogs` posts, and it is a
  singleton that the static `ui/OptionDialogs` and `ui/dialog/BaseDialog` use, so it has no constructor call to hand
  the instance through: it must receive the `MessageCenter` of `SongScribe.main`, also for an alert that shows before
  `MainFrame` exists.
  `ui/playback/PlaybackController` is an object that `ScoreView` builds, so `ScoreView` hands the
  `MessageCenter` to its constructor here. `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- `StatusBar` (`ui/component/StatusBar.java:91`), which `MainFrame` builds, and `ModeCycleButton`
  (`ui/component/ModeCycleButton.java:58`), which `MainToolbarPanel` builds, subscribe themselves in their constructors and
  live as long as the process, so each constructor takes the `MessageCenter`.
- A key of the generated `songscribe.Strings` is a `String`. Literal text passed as a title
  key to `OptionDialogs` or as the key of a `LocalizedMessage` compiles, and so does a message with more or
  fewer arguments than its pattern has placeholders. Only the generator of `Strings`
  (`build.gradle.kts:131-133`) can make a key type that no call site can construct. Pass 26c refused a key
  type declared in `ui`, because its constructor would accept any text.
- The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- 24 files under `src/test/java` call `Objects.requireNonNull`, which
  `guides/conventions/null-handling.md:47` forbids in favor of a null guard. The review of pass 25z found them when it
  corrected the call in `e2e/AppDriver`. It did not judge each call.
- `GraphicUtils.readImageResource` answers an image or throws `RuntimeError.missingResource`, because its
  two callers, `MainFrame` and `SplashWindow`, read bundled images. Do not make it `@Nullable` again.
- `Utils.getPlatformKeyString` (`util/Utils.java:106`) casts only the key codes that equal their character,
  and answers `KeyEvent.getKeyText` for any other code that it does not list. The tests are in `ui/ToolTipTest`.
- `ActivationGate` posts on the message bus (`ui/component/ActivationGate.java:93`, `:149`) and is an
  object that `MainFrame` builds (`ui/component/MainFrame.java:166`), so its constructor takes the `MessageCenter`.
- These process listeners are built by `ScoreView`, directly or through a part of it, so `ScoreView` hands
  the `MessageCenter` to their constructors: `ScoreViewRefresh` (`ui/component/ScoreView.java:224`), `ActionReflector`
  (`:176`), `LintCalloutController` (`:199`) and `LastInsertion`, which `EditModeManager` builds
  (`ui/edit/EditModeManager.java:38`). `ScoreView` also subscribes itself (`:227`).

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
