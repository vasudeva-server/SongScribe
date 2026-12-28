# Findings — step 2, class design — pass 25r, the preview element

Paths with no directory are in `src/main/java/songscribe/ui/component/score/`. Line numbers are those of the tree at
`fcfb47c10`.

This document covers step 2 alone: decisions 1 and 2 and confirmations 1 to 4 create, dissolve or move a type, so
step 3 reads the tree that they leave.

The types, with decision 1 as structure A, decision 2 as structure A, and the confirmations:

```
SongScribe.buildMainWindow
  └─ new PreviewFollower(mainFrame.getScoreView())      process listener; the zoom observation
        └─ calls ─────────────┐
ScoreView                     ▼
  └─ PreviewElementManager preview                       one for each view; no handler
        ├─ element, visibility, hover, line under the pointer     (instance fields)
        ├─ PreviewElementOverlay            ┐ built by the manager, each given the manager;
        ├─ GraceGlissandoPreviewOverlay     ┘ children of the view, as today
        ├─ PreviewCursorHider               given the PreviewElementOverlay
        ├─ PreviewEffect.of(line, slot, element)    one rule for the hover and the click
        └─ PreviewElementInserter (static)  takes a PreviewClick that the manager resolved
PreviewOverlayRegistry                                   dissolved into the manager
```

## Decisions

### 1. Who owns the state of the preview

**Decision:** structure A. `ScoreView` holds one `PreviewElementManager` in a final field with an accessor; its state is instance fields and its methods are instance methods. The manager builds the two overlays and the cursor hider as final fields, and reads its own view in place of `MainFrame.getInstance().getScoreView()`.

`PreviewElementManager` holds the element, the visibility, the hover and the line under the pointer in four
`private static` fields (`PreviewElementManager.java:98`, `:100`, `:105`, `:111`), and `PreviewOverlayRegistry` holds the
two overlays in two more (`PreviewOverlayRegistry.java:37`, `:41`). `ScoreView`'s constructor replaces the two overlays
(`ui/component/ScoreView.java:214`, `PreviewOverlayRegistry.java:50-53`). The one instance of the manager exists only to
be subscribed (`SongScribe.java:247`). Two callers make a `ScoreView`: `ui/component/MainFrame.java:232`, and
`src/test/java/songscribe/rendering/SongRenderer.java:157`, which never calls `buildMainWindow`.

**Structure A — one object for each score view.** `ScoreView` builds one `PreviewElementManager` where it now calls
`installOverlay` (`ScoreView.java:214`), keeps it in a final field, and answers it from an accessor. The four static
fields become instance fields. The manager builds its two overlays and its cursor hider and keeps them in final fields
(confirmations 2 and 3). Each overlay takes the manager through its constructor, in place of the static reads at
`RecordedInkOverlay.java:71`, `PreviewElementOverlay.java:111` and `GraceGlissandoPreviewOverlay.java:45`; the
constructor of `LineOverlayComponent` reads nothing of a subclass, so the order is safe. The manager reads its own view
in place of `MainFrame.getInstance().getScoreView()` (`PreviewElementManager.java:287`, `:314`). Every static method of
the manager becomes an instance method. Each caller reaches the instance through a view that it already holds:
`LineComponent` (`:334-366`, `:499`, `:560`, `:711`, `:718`), `LineRenderer.java:104`, `LineSelectionHandler.java:298`
and the overlays through their line or their constructor; `ui/component/ScoreInputHandler.java:97-135` and
`ui/component/ScoreViewController.java:155` through the view that each is built with; `ui/edit/EditModeManager.java:103`,
`:118` and `ui/edit/GraceEntry.java` (`:168` to `:585`) through the constructor of `EditModeManager`, which takes the view
(`ui/edit/EditModeManager.java`, `init` and the constructor) one statement after the view built its preview (`ScoreView.java:214-215`). The e2e
readers (`ScoreDriver.java:623`, `:664`, `PreviewTest`, `GraceEntryTest`, `MessagesPanelTest.java:512`) read the preview
of the main frame's view.

- Pro: a view that is discarded takes its hover, its line under the pointer and its overlays with it, which is what the
  two claimed findings on ownership ask for.
- Pro: the two `MainFrame.getInstance()` reads go, and with them the reason that a song-change handler would build the
  main window in a process that has none.
- Pro: the overlays and the cursor hider are final fields, so the `@Nullable` of `PreviewOverlayRegistry.java:36`,
  `:40`, `:93` and the guards at `:66`, `:80`, `:87`, `PreviewCursorHider.java:74`, `:114` have nothing left to test.
  `PreviewCursorHider.discard` (`:136`) has no caller left, because nothing replaces an overlay.
- Con: `EditModeManager` stays one for the process, and each `ScoreView` replaces it (`ui/edit/EditModeManager.java`, `init`;
  `ScoreView.java:215`). The manager reads the grace entry and the insertion-point mode from it
  (`PreviewElementManager.java:195`, `:354`, `:513`, `:726`). With two live views, the preview of the first view would
  read the grace entry of the second. No caller makes two live views today, and the static fields have the same fault
  now.

**Structure B — one singleton, as `guides/conventions/singletons.md` states.** The manager keeps its static methods
and holds a `private static final INSTANCE` with the four fields as instance fields. The two overlays become fields of
`ScoreView`, and the manager reaches them through the view of the line under the pointer.

- Pro: no call site of the 12 files changes its form.
- Con: `hover` and `currentMouseLine` keep a `LineComponent` of a discarded view reachable from the singleton
  (`SongRenderer.java:157`, `:175`), which the claimed finding names as the fault.
- Con: the singleton has no view of its own, so `MainFrame.getInstance().getScoreView()` stays at `:287` and `:314`.
  That is the `getInstance()` route that row 25z must judge.
- Con: `INSTANCE` cannot be built by `buildMainWindow`, because `LineRenderer.java:104` and `ScoreView.java:214` read
  the manager in a process that never calls it. The instance is then built with nothing, and holds no collaborator.

I lean to A: both of its pros are what the claimed findings ask for, and its one con is a fault of `EditModeManager`
that B has too.

### 2. One rule for what the preview element does at a slot

**Decision:** structure A, with the six values as stated and `of` taking a non-null element, plus two additions. (a) `getHoveredElementLocation` (`PreviewElementManager.java:448-472`) answers a location exactly when `PreviewEffect.of` answers `REPLACES` or `REPLACES_FINAL_BAR`, and drops its own breath-mark and `canReplaceElementAt` tests (`:459`, `:467`). (b) `PreviewClick` gets a component `PreviewEffect effect`, which the manager computes with `of` when it resolves the click, never from the hover. The resolve answers null for `BLOCKED_ON_FINAL_BAR`, and `handleClick` switches on `click.effect()`.

The hover and the click each decide what the preview element may do at a slot of a line, with the same four rules
written twice. The hover: `PreviewElementManager.java:540` (the final bar that the element cannot replace), `:553` (no
insertion at the gap), `:562` (a breath mark), `:568` (no replacement of the element). The click:
`PreviewElementInserter.java:93`, `:150`, `:138`, `:144`. The comments at `PreviewElementInserter.java:90-92` and
`:148-149` state that each must mirror the other. The two already differ: the click replaces the final bar at `:125`
before it asks `canReplaceElementAt` at `:144`, and the hover asks it for every slot on an element at `:568`
(confirmation 5). The concept has no type.

**Structure A — an enum and one function, called by both.** A new enum `PreviewEffect` in this package, with
`static PreviewEffect of(Line line, PreviewSlot slot, StaffElement element)`:

- `BLOCKED_ON_FINAL_BAR` — the slot is on the final bar, and the element cannot replace it;
- `NO_INSERTION` — the slot is beside the elements, and `canInsertRunAt` refuses the element there;
- `REFUSED` — a breath mark where it may not go, or an element that `canReplaceElementAt` refuses;
- `REPLACES_FINAL_BAR`, `REPLACES`, `INSERTS`.

`placeAtMouse` takes the preview down for the first two, each as it does now (`:541`, `:554`), keeps the hover and hides
the ghost for `REFUSED`, and shows the ghost for the rest. `handleClick` does nothing for the first three and takes its
branch from the rest. `isPositionBlockedByTerminal` and `isBreathMarkInsertionBlocked`
(`PreviewElementManager.java:668`, `:685`) become private parts of `of`. The refusal of a grace note type stays in
`handleClick` (`PreviewElementInserter.java:117`): the hover shows that ghost, and only the click refuses it. The
append, the joined repeat and the insertion stay in `handleClick`, because they need the projected edit.

- No real downside.

**Structure B — the hover keeps the effect, and the click reads it.** `PreviewHover` gets a fourth component, the
`PreviewEffect` that `placeAtMouse` found, and `handleClick` reads it and does not ask the line again.

- Pro: the click does what the ghost showed, by construction.
- Con: `renewPreviewElement` (`PreviewElementManager.java:181-186`) changes the element and places nothing, so the
  hover then holds the effect of the element that it replaced. Only the Javadoc at `:176-179` requires that a placement
  follows before the next click. A click that came first would enter the new element by the rule of the old one.

Keeping the two lists is not sound: it is the duplication that `~/.claude/rules/development.md` forbids, and
confirmation 5 is the fault that it made.

I lean to A, and I am not certain of the six values: the advisor can state a better set.

### 3. The priority of the handler of a song change

**Decision:** structure B. `HandlerPriority.BELOW_LOW` and the `belowLow` test handler stay. The priority constant moves with the handler to `PreviewFollower`, under a name that does not state layout alone, such as `AFTER_LAYOUT_AND_CALLOUT_PRIORITY`. Its Javadoc gives both reasons: the handler runs after that of `ScoreViewController`, so the preview is placed on the new layout; and after `LintCalloutController.lintInputsDidChange` (`LintCalloutController.java:84-87`, default priority), which hides the callout, because a callout under the pointer makes `scoreView.getMousePosition()` (`PreviewElementManager.java:331`) answer null.

`PreviewElementManager.songDidChange` runs at `HandlerPriority.BELOW_LOW` (`PreviewElementManager.java:117`, `:265`).
Its reason needs only that it runs after `ScoreViewController.songDidChange`, which runs at `ABOVE_HIGH`
(`ui/component/ScoreViewController.java:119`, `:263`). `ide_find_references` on `HandlerPriority#BELOW_LOW` answers one
production use, this one, and one test use, `src/test/java/songscribe/message/MessageCenterTest.java:47`.

What `reanchorPreviewElement` reads: the hover and the line under the pointer, the layout that its `validate()` makes,
the position of the mouse and the bounds of the lyric editor (`:329-350`), the mode and `PlaybackController.isPlaying()`
(`:697-705`), the insertion-point mode (`:726`), the header and the lyric hit of the line (`LineComponent.java:369-389`),
the grace entry (`:516`), the rules of the line, and the preview element.

What the handlers at `LOW` write: `LastInsertion.songDidChange` (`ui/edit/LastInsertion.java:82-88`) its two fields;
`TupletPopupButton.songDidChange` (`ui/component/TupletPopupButton.java:70-72`) the face of its button;
`SelectionMirroredUIAction.songDidChange` (`ui/action/SelectionMirroredUIAction.java:49-51`) the checked state of its
action; `ActionReflector.songDidChange` (`ui/action/ActionReflector.java:85-95`) its last reflected range and the
checked states. The reanchor reads none of these. `SongDidChangeNotification` extends
`LintInputsDidChangeNotification`, whose handlers get it too: `ScoreView.java:800`, `ReportPanel.java:184` and
`LintCalloutController.java:85`. I did not trace those three.

**Structure A — the handler names no priority.** `AFTER_LAYOUT_INVALIDATION_PRIORITY` and `HandlerPriority.BELOW_LOW`
are deleted, with the handler `belowLow` of `MessageCenterTest`.

- Pro: `guides/conventions/messages.md:25-26` allows a priority only where the order matters, and against the four
  traced handlers it does not.
- Con: the order against the three lint handlers becomes undefined, and nothing here shows that it does not matter.
  The overlay records its ink through `line.buildInvariants()` (`PreviewElementOverlay.java:148`), which reads the
  highlights of the line, and a lint handler can change those.

**Structure B — the handler keeps `BELOW_LOW`.**

- Pro: the preview is placed after every other handler of the change, whatever they write.
- Con: the level states an order against handlers that the reanchor does not depend on, which the same rule of
  `messages.md` forbids.

I lean to A only if the advisor's trace of the three lint handlers finds no write that the reanchor or the recording
reads; otherwise B, with the Javadoc of the constant naming that handler.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The bus handlers and the zoom observation become a type of their own, `PreviewFollower`

**Decision:** as written. The follower also holds the priority constant of decision 3, and the manager offers a restore under its own pointer line, with no parameter, in place of `restorePreviewElement(currentMouseLine)`.

A new public final class in this package. Its constructor takes the `ScoreView` of the main window, registers itself
with `MessageSubscription.addProcessListener`, and observes `scoreView.zoomPercent()` with its own `Bindings`. It holds
the seven handlers of `PreviewElementManager.java:134-141`, `:225-268`, `:352-359`. Each one calls an operation that the
manager already has: `setPreviewElement(null)` (`:159`), the restore under the pointer (`:716`), the take-down (`:407`),
the retarget (`:296`) and the reanchor (`:274`). `SongScribe.buildMainWindow` builds it in place of
`new PreviewElementManager(...)` (`SongScribe.java:247`). The manager then holds no handler, no `Bindings` and no
priority constant. It posts `PositionedPreviewDidChangeNotification` through the static `MessageCenter.post` as now,
because the bus is not an object until pass 28e.

This holds under either structure of decision 1: under B the singleton would be built at the first use by a
`ScoreView`, so it could not subscribe in its constructor either.

Ruled out:

- *The per-view manager subscribes in its constructor.* A view with no main window would then handle a song change:
  `retargetMouseLine` calls `scoreView.getMousePosition()` (`:331`), which throws `HeadlessException` in a headless
  process. The claimed finding forbids it for that view.
- *The manager keeps the handlers, and `buildMainWindow` registers it.* `guides/conventions/messages.md:36` requires a
  subscription in the constructor, and each view with no main window would hold seven handlers that nothing calls.
- *The handlers go to `ScoreViewController`.* It registers in its constructor for every view
  (`ui/component/ScoreViewController.java:144`), so it has the fault of the first alternative.

### 2. `PreviewOverlayRegistry` dissolves into `PreviewElementManager`

The two overlays become final fields of the manager, built in its constructor. `previewDidChange`, `previewDidMove`
and `repaintScoreView` (`PreviewOverlayRegistry.java:56-90`) become private methods of the manager, beside
`updateOverlays` (`PreviewElementManager.java:216`), which is their only route but for five direct calls of the manager
itself (`:168`, `:172`, `:185`, `:289`, `:404`). `install`, `installed` and `getOverlay` are deleted, with
`PreviewElementManager.installOverlay` (`:361`). Under structure B of decision 1 the two fields go to `ScoreView`
instead, and the three methods take the view.

Ruled out: *the registry stays, as an object that the manager holds.* Each of its three methods would pass the
manager's own `getCurrentInsertionLine()` (`PreviewOverlayRegistry.java:57`, `:78`) to a field. It would hold no state
and no invariant that the manager does not, and the rule that each path tells the overlays exactly once is the
manager's (`PreviewElementManager.java:216-223`).

### 3. `PreviewCursorHider` becomes an object that the manager holds

One instance for each manager, built with the manager's `PreviewElementOverlay`. Its four static fields
(`PreviewCursorHider.java:54-66`) become instance fields, and it reads its overlay from a final field in place of
`PreviewOverlayRegistry.getOverlay()` (`:72`, `:112`). `discard` (`:136`) is deleted: its one caller is
`PreviewElementManager.installOverlay` (`:362`), which exists because `install` replaces a static overlay.
`placeAtMouse` calls the instance at `:491`.

Ruled out: *its state moves into `PreviewElementOverlay`.* Both are sound. The class stays because the overlay then
holds only what the rule on cursors in the record gives it: the hidden cursor and the cursor of the score view.

### 4. The manager resolves the click, and `PreviewElementInserter` takes it as a value

**Decision:** as written, with `record PreviewClick(Line line, PreviewHover hover, StaffElement previewElement, PreviewEffect effect)`, which keeps its three methods; `effect` is as decision 2 states.

`PreviewElementInserter` stays a class of static functions with no state. `PreviewClick`
(`PreviewElementInserter.java:59-72`) becomes a record of the manager, beside `ShownPreview`, and `resolveClick`
(`:77-98`) becomes the manager's method that answers it, or null when the preview owns no click on the line.
`handleClick`, `acceptGraceNote` and `acceptHost` of the inserter take the click, or what they need of it, from the
manager's methods of the same names (`PreviewElementManager.java:614-642`), which already stand between each caller and
the inserter.

Ruled out: *the inserter becomes an object that holds the manager.* It would read the hover and the element in two
calls again (`:83-84`) and keep the test at `:86` for a pair that the manager knows is there whenever
`isPreviewClickTarget` holds (`PreviewElementManager.java:697-714`).

### 5. A defect: no ghost over the final bar of a song that holds nothing else

**Decision:** the fix as written, and it also reaches `getHoveredElementLocation` through addition (a) of decision 2, so the replacement highlight is right over the final bar.

In a song whose only element is its final bar, with a barline or a repeat as the preview element, the pointer on the
final bar shows no ghost, and the click replaces the final bar. `placeAtMouse` asks `canReplaceElementAt` for the slot
(`PreviewElementManager.java:568-569`), which refuses a bar at the start of the song
(`dom/StaffElementRun.java`, `canReplaceElementAt`; `dom/Line.java`, `isSongStartAt`), and hides the ghost (`:596`).
`handleClick` replaces the final bar at `PreviewElementInserter.java:125-135`, before the same test at `:144`. The class
Javadoc of `dom/SongStartRule.java` settles which is right: the final bar is exempt from the rule. Derived from the
code, and not run.

Fix: `PreviewEffect.of` answers `REPLACES_FINAL_BAR` for a slot on the final bar that the element can replace, before
it asks `canReplaceElementAt`. Under structure B of decision 2 the fix is the same function. Step 5 adds the case to
`BarlineClickTest`.

### 6. Dead: `setAltPressed(true)`, and two static forwarders of `LineComponent`

`PreviewElementManager.setAltPressed` (`:429-433`) does nothing for `true`. `ide_find_references` on
`LineComponent#setAltPressed(boolean)` answers two calls, `ui/component/ScoreInputHandler.java:117` (`true`) and `:135`
(`false`). The call at `:117` is deleted, and the call at `:135` becomes the manager's restore under the pointer.
`setAltPressed` is deleted from both classes.

`LineComponent.clearPreviewElement` (`LineComponent.java:333-335`) is a static forwarder.
`ide_find_references` answers three calls: `LineComponent.java:362` and `ScoreInputHandler.java:97`, `:116`. Each calls
the manager of its view, and the forwarder is deleted.

### 7. The owner of each invariant that no type carries

Step 3 decides the form.

- *A hover is there only while an element is.* `setPreviewElement(null)` takes the hover down (`:162-163`), and nothing
  else clears the element. The owner is `PreviewElementManager`. The tests that it would retire: `:388`, `:459`, `:553`,
  `:568`, `:598`, `:677`, and `PreviewElementInserter.java:86`.
- *An accepted insertion lands at most once, and before its line changes* (`AcceptedInsertion.java:35-38`). The owner is
  `AcceptedInsertion`.

### 8. What stays

- **`PreviewElementManager` keeps its name**, and stays the one owner of the element, the place, the visibility and the
  report to the status bar, as the record's rule states.
- **`RecordedInkOverlay` and its two subclasses.** What varies is the source of the ink (`inkSource`), and
  `previewDidMove` is on `PreviewElementOverlay` alone, because the glissando never only moves
  (`PreviewOverlayRegistry.java:73-76`). `retarget` stays on `RecordedInkOverlay` alone.
- **`OverlayUpdate`, `PreviewHover`, `ShownPreview`** stay as they are. Decision 2 does not add to `PreviewHover` under
  its structure A.
- **`AcceptedInsertion`** stays one type for the insertion that lands in a bracket and the one that lands
  provisionally. Both are the same accepted place.
- **No interface over the manager** for the overlays or the follower: each has one implementation and one user.
- **The follower is a process listener with no end.** Its owner is the process: the main window that it serves is never
  discarded. `SongScribe.buildMainWindow` keeps its rule of one call for each process.
- **`EntryGesture` stays static.** Its state is the application's, not a view's: the next first press anywhere ends the
  gesture (`EntryGesture.java`, class Javadoc).
- **`MessageCenter.post` stays a static call** in the manager, until pass 28e makes the bus an object.
