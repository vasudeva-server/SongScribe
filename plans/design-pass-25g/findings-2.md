# Findings — pass 25g, steps 2 and 3

Step 2 creates, splits, dissolves and renames no type, so this document holds both steps.
Paths are under `src/main/java/songscribe/` unless they start with `src/`.

## Class design

### Decisions

None. The one fork of the pass changes no type, and is under *Unrepresentable states and
placement*.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

1. **`ActivationGate` stays one type.** It holds two reasons to raise the glass pane of the frame:
   the application is in the background (`backgrounded`, `ui/component/ActivationGate.java:51`),
   and an overlay is up (`overlayArmed`, `:52`). A frame has one glass pane, the pane is visible
   while either reason holds (`:126`), and its one press listener reads both: while an overlay is
   up, a press is not a return of the application (`:68-72`).
   *Ruled out:* a type that owns the pane and its reasons, with `ActivationGate` and the overlay
   as its two clients. The rule at `:68-72` spans both reasons, so it would be in neither client:
   the pane type would have to know that one reason ends at a press and the other does not, which
   is all that `ActivationGate` knows today.

2. **Arming for an overlay gets no handle type.** `armForOverlay()` and `disarmForOverlay()`
   (`ui/component/ActivationGate.java:93`, `:98`) stay two calls, and the pairing stays a
   precondition in the Javadoc (`:89-92`). Query: `ide_find_references` on
   `songscribe.ui.component.ActivationGate` answers one caller of each, `AboutDialog.show`
   (`ui/dialog/AboutDialog.java:169`) and `AboutDialog.dismiss` (`:189`).
   *Ruled out:* `armForOverlay()` returns a handle whose `close()` or `dispose()` lowers the pane.
   The overlay starts in `show` and ends in `dismiss`, so it is not a try-with-resources scope
   (*Lifetime shape* in `design.md`), and nothing forces the holder to close a handle. The
   obligation that the Javadoc states — every path that takes the overlay down disarms — would
   still be a convention, in `AboutDialog.dismiss` as today.

3. **The two notifications stay two types**, `ApplicationDidBecomeActiveNotification` and
   `ApplicationDidEnterBackgroundNotification`, each an empty, non-final subclass of `Message`.
   *Ruled out:* one notification that carries the state. `AboutDialog` handles only the move to
   the background (`ui/dialog/AboutDialog.java:174`), and the bus selects a handler by the type of
   the message, so that handler would get a branch for a state that it ignores. Non-final is the
   form of 18 of the 21 direct subclasses of `Message` in `message/notification/`; nothing extends
   either type (`ide_find_references` on each answers the poster, the handlers and Javadoc links
   only).

4. **`SongDocument` stays one type.** Each field is true of one open song and of nothing else:
   the song, the report of its load, its file, its undo history, its linter, the script shown and
   whether the overflow warning was given. `ScoreView.setDocument` replaces all of them together
   (`ui/component/ScoreView.java:585`).

5. **`StartingMarkPrompt` stays a class with one static method**, the form of its sibling
   `SplitWordPrompt.confirmDeletion` (`ui/component/ScoreViewController.java:580`). Its private
   `markNameKey` (`ui/component/StartingMarkPrompt.java:78`) stays there.
   *Ruled out:* the name key as a method of `MetronomeAttachment`. The two keys,
   `CONFIRM_STARTING_TEMPO_TEMPO` and `CONFIRM_STARTING_TEMPO_BEAT`, are words made for the one
   sentence `CONFIRM_STARTING_TEMPO`, so the mapping is defined by this dialog and not by the
   attachment.

6. **No dead member.** `ide_find_references` on each public and package-private member of
   `SongDocument`, on `StartingMarkPrompt#ask` and on the three target classes answers at least
   one production caller for each. `SongDocument.setActiveScript`
   (`ui/component/SongDocument.java:116`) has one caller, `ScoreView.setActiveScript`
   (`ui/component/ScoreView.java:570`), which has none itself; `carry-forward.md` keeps that for
   pass 25v, because the user plans a control for it. It stays.

## Unrepresentable states and placement

**Guards retired: 5** — two `@Nullable` and three null guards, all in decision 1.
**Types introduced: 0.**

### Decisions

1. **How `ActivationGate` holds its pane and its timer.**

   **Decision:** structure C, not A or B: an instance that `MainFrame` owns, built without the frame
   and attached to it in `showWindow`.
   - `ActivationGate` has a public no-argument constructor. Its fields are private instance fields:
     `private final JPanel glassPane` (with its press listener), `private final Debounce
     cmdTabDebounce`, both built in the constructor, and `private boolean backgrounded` and
     `private boolean overlayArmed`. No field is `@Nullable`, and the three null guards go. Every
     method is an instance method.
   - `install(JFrame)` stays as an instance method, called where it is today
     (`ui/component/MainFrame.java:408`), with its precondition unchanged. Its body is only
     `frame.setGlassPane(glassPane)` and then `updateGlassPane()`.
   - `MainFrame` holds the gate in a `private final` field, built in its constructor before
     `installBackgroundHandlers()`, and has an accessor for it. `AboutDialog` takes the gate from
     the `MainFrame` that `show(MainFrame)` receives (`ui/dialog/AboutDialog.java:156`, `:163`) and
     keeps it in a `final` field for `dismiss` (`:189`).

   It retires the two `@Nullable` and the three guards and corrects the defect below, leaves no
   process-wide mutable state, sets the glass pane at the same moment as today, and gives the gate
   the constructor through which pass 28e hands in the message bus
   (`plans/design-pass-register/carry-forward.md`, → Pass 28e). The gate is a part of the frame and
   not a singleton, so `guides/conventions/singletons.md` does not apply to it.

   Today `glassPane` and `cmdTabDebounce` are `@Nullable` statics
   (`ui/component/ActivationGate.java:49-50`) that `install(JFrame)` sets (`:59`, `:79`), and three
   methods guard them (`:108`, `:114`, `:125`). Production reaches the guards:
   `MainFrame.installBackgroundHandlers` runs in the constructor (`ui/component/MainFrame.java:248`),
   and `install` runs in `showWindow` (`:408`), after the splash. When the user leaves the
   application during the splash, `activate()` sets `backgrounded` with no pane to raise, and
   `appRaisedToForeground()` does nothing because the timer is null. `backgrounded` then stays
   true, `ApplicationDidBecomeActiveNotification` is never posted for that return, and `install`
   builds a pane that is hidden although `backgrounded` is true. Both structures below correct
   this, and both retire the two `@Nullable` and the three guards.

   - **A — a static class whose pane and timer are built with the class.** `GLASS_PANE` and
     `CMD_TAB_DEBOUNCE` become `private static final`, built in their initializers: neither needs
     the frame. `install(JFrame)` only calls `frame.setGlassPane(GLASS_PANE)` and then
     `updateGlassPane()`, because `JRootPane.setGlassPane` gives the new pane the visibility of
     the pane that it replaces. The static API and every caller stay as they are.
     *Pro:* it is the form of the other process-wide parts that `MainFrame` starts
     (`Actions.initialize(this)`, `PlaybackController.initialize(this)`, `MenuController.init(this)`,
     `ui/component/MainFrame.java:238-246`), and of `guides/conventions/singletons.md`, which gives
     a singleton static methods.
     *Con:* the two booleans stay process-wide mutable state, so a unit test of the class in
     `src/test/java/songscribe/ui/component/` cannot start from a fresh gate.
   - **B — an instance that `MainFrame` owns.** `ActivationGate` gets a constructor
     `ActivationGate(JFrame)` that builds the pane and the timer and sets the glass pane.
     `MainFrame` holds it in a `final` field, built in its constructor before
     `installBackgroundHandlers()`, and gives it to `AboutDialog` through an accessor, which
     `AboutDialog.show(MainFrame)` (`ui/dialog/AboutDialog.java:156`) can call.
     *Pro:* no static state, and the gate cannot be used before it has its frame.
     *Con:* the glass pane is set before the frame is visible, against the precondition of
     `install` (`ui/component/ActivationGate.java:57`: "Call after the frame is visible and its
     content is fully initialized"). No file gives the reason of that precondition
     (`git log -S'Call after the frame is visible' -- src` answers only `331c68884`, a Javadoc
     commit), so what breaks is not known, and `showWindow` works around a macOS defect of the
     first frame at `ui/component/MainFrame.java:407`. Keeping `install` for the frame brings the
     second phase back.

   I lean to A: it keeps `install` where its precondition puts it, and it is the form of the
   surrounding code. I am not certain, because A keeps static state.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

1. **The four static fields of `ActivationGate` become private, and `deactivate()` too.**

   **Decision:** by structure C of decision 1, the four fields are private instance fields,
   `deactivate()` (renamed by entry 2) is private, and `ui/component/MainFrame.java:526` calls the
   instance method `boolean isBackgrounded()` on its gate. The entry of
   `plans/design-pass-register/carry-forward.md` (→ Pass 25z) that names
   `ActivationGate.backgrounded` then names that method.

   `glassPane`, `cmdTabDebounce`, `backgrounded` and `overlayArmed`
   (`ui/component/ActivationGate.java:49-52`) are package-private and not final, so a class of
   `ui/component` can set `backgrounded` without the pane following, which `updateGlassPane`
   (`:124`) exists to prevent. Query: `ide_find_references` on
   `songscribe.ui.component.ActivationGate` answers one use of a field from outside,
   `!ActivationGate.backgrounded` (`ui/component/MainFrame.java:526`), and no use of `deactivate`
   from outside. `MainFrame` reads a new `static boolean isBackgrounded()` instead.
   *Ruled out:* `appRaisedToForeground()` returns early while the application is not in the
   background, so that `MainFrame` needs no query. On a system without `APP_EVENT_FOREGROUND`, the
   first `windowActivated` of the frame has no opposite window and `backgrounded` is false, so it
   starts the timer, and `ApplicationDidBecomeActiveNotification` is posted 300 ms later
   (`ui/component/MainFrame.java:526-530`). The early return would end that post, on a path that
   `carry-forward.md` (→ Pass 25z) says was not tried on another system.

2. **`activate()` becomes `appMovedToBackground()`, and `deactivate()` becomes `becomeActive()`.**

   **Decision:** as written, and both are instance methods (decision 1).

   The two names state what happens to the pane, and mean the opposite of what happens to the
   application: `activate()` posts `ApplicationDidEnterBackgroundNotification`
   (`ui/component/ActivationGate.java:86`), and `deactivate()` posts
   `ApplicationDidBecomeActiveNotification` (`:121`). The sibling `appRaisedToForeground()` (`:107`)
   and both callers (`ui/component/MainFrame.java:513`, `:540`) already speak of the application.
   Renamed with `relatedRenamingStrategy: "none"`; the comment at `ui/component/MainFrame.java:494`
   names `ActivationGate.activate()` and follows.

3. **A duplication in `MainFrame`, outside the target.**

   **Decision:** as written, and the body of `applicationMovedToBackground()` is
   `cancelPendingPlacement(); activationGate.appMovedToBackground();`.

   `cancelPendingPlacement();
   ActivationGate.activate();` stands twice, at `ui/component/MainFrame.java:512-513` and
   `:539-540`: the two ways a system reports the same event. Both become one private method of
   `MainFrame`, `applicationMovedToBackground()`, which the two listeners call.

4. **The overflow warning is one operation on `SongDocument`.** `isOverflowWarningShown()` and
   `setOverflowWarningShown(boolean)` (`ui/component/SongDocument.java:126`, `:130`) become
   `boolean claimOverflowWarning()`: true the first time for a document, and false afterwards.
   Query: `ide_find_references` on each answers one caller, `LineComponent.warnLineOverflows`
   (`ui/component/score/LineComponent.java:273`, `:277`), which reads the flag, returns when it is
   set, and sets it to `true`. No caller passes `false`, so the setter admits a state — warned,
   then not warned — that the document never has, and the rule "one warning for a document" is in
   the caller. The caller becomes `if (!document.claimOverflowWarning()) return;`.

5. **The constructor `SongDocument(Song, ChangeReport, @Nullable File)` stays public, with three
   parameters** (`ui/component/SongDocument.java:65`). Production builds a document in two ways:
   `blank()` (`:73`), and `ScoreView.openFile` from a `SongLoad.LoadedSong`
   (`ui/component/ScoreView.java:295`).
   *Ruled out:* a constructor or a factory that takes the `LoadedSong`, which would carry that the
   report is the report of the load of that song (`dom/SongLoad.java:45-48`), with the three
   parameter form private. `ScoreDriver.newDocument` (`src/test/java/songscribe/e2e/ScoreDriver.java:157`)
   builds a song that was not loaded, at the line width of the tests, with a file, and
   `LoadedSong` has a private constructor (`dom/SongLoad.java:56`). Production would then need a
   factory that only the tests call. `ScoreView.java:295` also keeps the expression
   `format.isSaveFormat() ? file : null`: `ScoreDriver.loadFixture` (`ScoreDriver.java:168`) opens
   a loaded song with no file whatever its format, so a factory that derives the file from the
   format could not build it.

6. **`@Nullable File file` stays, and `requireFile()` stays** (`ui/component/SongDocument.java:48`,
   `:65`, `:86`, `:93-99`). The nullable is honestly partial: a new song, and a song opened from a
   file in a format that a save does not write, have no file until the first save
   (`markSavedTo`, `:102`). `requireFile()` has one caller, `MainFrame.revertToSaved`
   (`ui/component/MainFrame.java:1043`), which has one caller, `RevertToSavedAction.performAction`
   (`ui/action/RevertToSavedAction.java:68`); the action is enabled only while `getFile()` is not
   null (`:53`). The producer is prevented there, and the throw is the form that
   `guides/conventions/null-handling.md` gives for an impossible state.
   *Ruled out:* the action reads the file and passes it to `revertToSaved(File)`. `getFile()` is
   nullable in `performAction` as well, so the same guard moves into the action, and
   `MainFrame.revertToSaved` gains a parameter that can name a file other than the document's.

7. **`StartingMarkPrompt.ask` keeps its `@Nullable` parameter and its `@Nullable` return**
   (`ui/component/StartingMarkPrompt.java:53`, guard `:54`, return `:75`). The parameter is
   honestly partial: `StartingMark.ofEdit` and `ofLineDeletion` are lookups that can miss
   (`dom/StartingMark.java`, `@return {@code null} when ... holds no mark`), and each of the four
   callers passes the result straight in (`ui/component/ScoreViewController.java:493`, `:583`,
   `:745`; `ui/component/score/PreviewElementInserter.java:164`). The return is honestly partial
   too: the user can cancel, and each caller returns on null before it opens its bracket.
   *Ruled out, for the parameter:* a non-null parameter. Each of the four callers would write the
   same branch, with the same empty step for "no mark".
   *Ruled out, for the return:* `Optional<Runnable>`, which `guides/conventions/null-handling.md`
   refuses as a return where no stream forces it; and a `StartingMark` for "no mark" so that
   `ofEdit` is total, which is a sentinel (`design.md`, *`@Nullable` is a design flag*).
   The `Optional<StartingMark.Answer>` inside `ask` is settled by pass 26c, as the record states.

8. **`SongDocument.setActiveScript` stays package-private, and `activeScript` stays a field of
   the document** (`ui/component/SongDocument.java:54`, `:116`): `ScoreView.setDocument` promises
   that a new document shows `Script.LATIN` (`ui/component/ScoreView.java:581-583`), which a field
   of the document with that initial value carries.
