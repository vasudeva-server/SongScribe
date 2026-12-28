# Findings — pass 25k, step 2: class design

Paths are under `src/main/java/songscribe/`. Line numbers are 1-based.

## Decisions

### D1. The move of an overlay to another host

**Decision:** A. Delete `LineOverlayComponent.setHost`, `OverlayHost.removeOverlay` and `ScoreView.removeOverlay`, and make `host` `final`. Rewrite the last sentence of `specs/184-pagination.md:31` whole, its "`JComponent`" clause included: the move of an overlay to another host is to be written, and the cursor of the host that the overlay leaves must be computed again before the overlay takes the new host.

`LineOverlayComponent.setHost` (`ui/component/score/LineOverlayComponent.java:135`) moves an overlay from one host
to another. Nothing calls it: `ide_find_references` on `LineOverlayComponent#setHost` answers 0 usages.
`OverlayHost.removeOverlay` (`ui/component/score/OverlayHost.java:40`) has one caller, `setHost` (`:140`), and
`ide_find_references` on `ScoreView#removeOverlay` (`ui/component/ScoreView.java:935`) answers 0 usages. The app has one
host, `ScoreView`, so no caller can exist today. `specs/184-pagination.md:31` says that `LineOverlayComponent`
"supports runtime re-homing for exactly this reason", and `:339` plans to use it when pages exist.

- **A. Delete the move.** Delete `setHost`, `OverlayHost.removeOverlay` and `ScoreView.removeOverlay`. The field
  `host` (`LineOverlayComponent.java:66`) becomes `final`. Correct `specs/184-pagination.md:31`, which then states a
  capability that is gone: it says instead that the move is to be written, and that the cursor of the host that the
  overlay leaves is computed again before the overlay takes the new host, which is the one fact that only the body
  of `setHost` holds (`:142-144`).
  - Pro: no member exists that nothing can reach, and `host` cannot change after construction, so the overlay is a
    child of one host for its whole life (see C3).
  - Con: no real downside in the code. The doubt is the spec: the user planned the move, and the pass removes it
    before the plan is built.
- **B. Keep the move.**
  - Pro: the code that `specs/184-pagination.md` counts on stays.
  - Con: no caller and no test can reach `setHost` or either `removeOverlay` until a second host exists, so step 5
    can derive no test for them and step 6 reports them unreached in every pass. `host` stays mutable, so C3 cannot
    hold by construction.

I lean to A, because a member with no caller is a dead member by step 2, and the spec is corrected in the same build.

### D2. `OverlayHost`

**Decision:** A. Delete `OverlayHost` and `ScoreView.getHostComponent`. Every user that the item names takes a `ScoreView`, `getHost()` answers `ScoreView`, and `updateBounds`, `updateHostCursor` and `PreviewOverlayRegistry.repaintHost` use the `ScoreView` directly. `ScoreView.addOverlay(JComponent)` stays. Name `ScoreView` only in the two statements that name the interface, `plans/design-pass-register.md:254` ("`ScoreView` implements `OverlayHost` (25l)", and "to `OverlayHost` or `ScoreView`") and `plans/design-pass-register/carry-forward.md:44`, and reword the record's *→ Step 4* entry on "the Javadoc of `OverlayHost` and of `ScoreView.addOverlay`" to `ScoreView.addOverlay` only.

`OverlayHost` (`ui/component/score/OverlayHost.java:36`) has one implementor: `jet_brains_type_hierarchy` (sub)
answers `ScoreView` only. Its Javadoc gives the reason for the interface as the move of the host to `PageComponent`
under `specs/184-pagination.md` §4, which is not built. It puts three obligations on an implementor that no type
checks: it must be a `JComponent`, `getHostComponent()` must return `this` (`:42`), and
`isOptimizedDrawingEnabled()` must return `false`. The users of the interface are `LineOverlayComponent`
(`:66`, `:103`, `:127`), the constructors of `InsertionMarkerOverlay`, `RecordedInkOverlay`, `PreviewElementOverlay`
and `GraceGlissandoPreviewOverlay`, `PreviewOverlayRegistry.install` (`PreviewOverlayRegistry.java:47`) and
`PreviewElementManager.installOverlay` (`PreviewElementManager.java:362`). The package already names `ScoreView`:
`ScoreComponent` holds one (`ScoreComponent.java:89`). `ScoreView.addOverlay` also takes the lyric editor
(`ui/component/LyricEditor.java:259`), which is no `LineOverlayComponent`.

- **A. Dissolve `OverlayHost` into `ScoreView`.** Delete the interface and `ScoreView.getHostComponent`. Each user
  above takes a `ScoreView`. `LineOverlayComponent` uses the `ScoreView` where it calls `host.getHostComponent()`
  (`:198`, `:297`), and `PreviewOverlayRegistry.repaintHost` (`:94`) calls `repaint()` on what `getHost()` answers.
  `ScoreView.addOverlay` stays a method of `ScoreView`. This structure needs D1-A: with one host type and one host,
  a move has no destination.
  - Pro: the three obligations are facts of the one type, so none is prose. Nothing varies today, and step 2 shapes
    an interface around what varies.
  - Con: no real downside in the code. When pagination is built, the host type comes back with its second
    implementor. By the rule on cons that is later work and not a con; it is stated because the doubt is whether a
    written spec counts as what varies.
- **B. Keep `OverlayHost`**, with `addOverlay` and `getHostComponent`, and `removeOverlay` as D1 settles.
  - Pro: the overlays name no concrete host, as `specs/184-pagination.md:183-198` plans.
  - Con: an implementor whose `getHostComponent()` is not the container that `addOverlay` adds to makes
    `LineOverlayComponent.updateBounds` (`LineOverlayComponent.java:208`) convert the origin of the line into the wrong component, and the
    compiler accepts it. The same holds for the other two obligations.

I lean to A for the reason of its pro, and state the doubt of its con.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. The owner of a press is state of the `LineComponent` that got the press, and not of `EntryGesture`

`EntryGesture` holds two states with two lifetimes: `taken` (`ui/component/score/EntryGesture.java:54`), which
`begin` clears (`:89`), and `owner` (`:56`), which `begin` must leave alone and which its Javadoc has to explain
(`:85-88`). `ide_find_references` on `EntryGesture#setOwner` answers 4 usages, all in `LineComponent.pressed`
(`LineComponent.java:631`, `:642`, `:652`, `:656`), and on `EntryGesture#owner()` 1 usage, in `LineComponent.clicked`
(`:428`). So one class writes and reads a process-wide value that belongs to a pair of its own events.

Structure: `LineComponent` gets a private field for the owner of its last press, which `pressed` sets and `clicked`
reads, with `ORDINARY` at the start. `EntryGesture.Owner` becomes a top-level enum `PressOwner` in
`ui/component/score`, with the same four constants, because `GraceEntry.mousePressed`
(`ui/edit/GraceEntry.java:269-300`) returns it. `EntryGesture.setOwner`, `EntryGesture.owner()` and the field are
deleted, and the sentence of the class Javadoc on the owner of a click moves to `PressOwner`.

Ruled out: the static stays. Its con is the one this entry removes: a global that one class sets and reads, in a
type whose other state has another lifetime. The field loses nothing, because the toolkit gives a click only to the
component that got its press: `java.awt.LightweightDispatcher.processMouseEvent` dispatches `MOUSE_CLICKED` only
`if (mouseOver == met)`, where `met` is the target of the press (JDK bug 4508327, in the comment there). So a click
never reads the owner of a press on another `LineComponent`.

### C2. What stays: `EntryGesture` is a class of static state with `install()`

`taken` is one fact for the process: the toolkit counts clicks for one pointer, and the listener of `install`
(`EntryGesture.java:65`) is on the default toolkit. Ruled out: an instance that `SongScribe` owns and passes down.
`PreviewElementManager.handleClick` (`PreviewElementManager.java:617`) and `takingGesture` (`:649`) are static and
call `take()`, so they would reach the instance through a static, which is the same global behind one more name.
The record's *Findings claimed* holds the reasons for `install` and for the rule it owns.

### C3. `LineOverlayComponent` owns the invariant that an overlay is a child of its host

**Decision:** as written, and the add is the last statement of the `LineOverlayComponent` constructor, after `setVisible(false)`, because `updateHostCursor` reads `isVisible()` across the children of the host.

Today each creator adds the overlay after it constructs it: `InsertionPointMode` (`ui/edit/InsertionPointMode.java:139-140`)
and `PreviewOverlayRegistry.install` (`PreviewOverlayRegistry.java:48-53`). An overlay that a creator does not add
never shows and reports nothing, because `ScoreView.validateTree` (`ScoreView.java:958`) and `retargetOverlays`
(`:965`) reach overlays only as children (`forEachLineOverlay`).

Structure: the constructor of `LineOverlayComponent` (`:103`) adds the overlay to its host, and the two creators
stop calling `addOverlay`. The order of construction in `PreviewOverlayRegistry.install` is the order of adding
today, so the z-order stays. With D1-A the overlay is then a child of its host from construction to the end.

Ruled out: the creators keep adding. Con: `new InsertionMarkerOverlay(host)` with no `addOverlay` compiles and
gives an overlay that never shows.

### C4. `LineOverlayComponent` owns the invariant that the four facts of its last placement exist together

`lastLineOriginViewPx`, `lastViewPxPerSs`, `lastPlacedInk` and `lineOriginInComponentViewPx`
(`LineOverlayComponent.java:74-83`) are written together in `updateBounds` and three of them are cleared together in
`forgetCachedGeometry`. No type holds that they are all present or all absent. The owner is `LineOverlayComponent`.
Step 3 decides the form.

### C5. Rename `InsertionPointOverlay` to `InsertionPointBanner`

`InsertionPointOverlay` (`ui/component/InsertionPointOverlay.java:47`) is the message at the top of the score while
the user picks a point. It is a child of the layered pane of `MainFrame`, not of an `OverlayHost`, and it is no
`LineOverlayComponent`. `InsertionMarkerOverlay`, which is one, is documented as "the insertion-point marker", so
the two names differ by one word and the one without "marker" is not the overlay of the insertion point.
`InsertionPointMode` already calls this component "the banner" in the Javadoc of `Client.insertionPointChosen`,
`Client.insertionPointModeDidEnd` and `preparePlacement`.

Structure: the class becomes `InsertionPointBanner`, `InsertionPointMode.Client.overlayText()` becomes `bannerText()`
(1 call, `InsertionPointMode.java:162`; implementors `KeyChangeAction.java:63` and `PastePlacement.java:52`), and
`raiseOverlay`, `dropOverlay`, `PendingPlacement.overlay` and `overlayBoundsListener` take the same word. The
`FlatLafKey` constants `INSERTION_POINT_OVERLAY_*` and their property keys follow.

Ruled out: the name stays. Con: a reader who looks for the overlay of the insertion point finds this class, which no
overlay host holds and which `ScoreView.forEachLineOverlay` never reaches.

### C6. Dead extension point: `ScoreComponent.initGraphics`

`initGraphics` (`ui/component/score/ScoreComponent.java:144`) is `protected` and not final.
`jet_brains_find_implementations` answers no override, and `ide_find_references` answers 1 usage, `paintComponent`
(`:140`). Structure: delete it, and `paintComponent` sets the rendering hints and calls `render`.

### C7. `ScoreComponent.scoreView` becomes private

The field is `protected final` (`ScoreComponent.java:89`) beside the public `getScoreView()` (`:97`), so a subclass
has two ways to one value. `LineComponent` uses both: the field at `LineComponent.java:251`, `:269`, `:451`, `:455`,
`:530`, `:548`, `:667`, `:676`, `:684`, and the accessor at `:386`, `:405`, `:697`, `:744`, `:769`, `:813`, `:824`.
No other subclass reads the field (`ide_find_references` on the field: 15 usages, 6 in `ScoreComponent`, 9 in
`LineComponent`). Structure: the field is `private`, and `LineComponent` calls `getScoreView()` at the nine places.

### C8. `ScoreComponent.getSong()` becomes protected

`ide_find_references` answers 10 usages, each in a subclass of `ScoreComponent` in the same package
(`TranslationComponent`, `LyricsComponent`, `TitleComponent`, `FootnotesComponent`, `UnderLyricsComponent`,
`BanglaLyricsComponent`). Other code takes the song from the `ScoreView`.

### C9. What stays: the five mouse hooks of `ScoreComponent`

`clicked`, `pressed`, `released`, `entered` and `exited` have one override each, in `LineComponent`
(`jet_brains_find_implementations` on each), and `openEditor` has one, in `TitleComponent`. They stay on the base:
its adapter is the one mouse listener of every score component, it takes the focus on each left press
(`ScoreComponent.java:60`), and the default `clicked` (`:185`) is what a click on a text block does. Ruled out:
`LineComponent` registers a second listener for `entered` and `exited`, which the base passes through unfiltered.
Con: `LineComponent` then gets each mouse event in two listeners, and what it does on a press depends on the order
in which they were added.

### C10. What stays: `LineOverlayComponent.retarget()` has a default that does nothing

**Decision:** it does not stay. `retarget()` is declared on `RecordedInkOverlay` only. Delete `LineOverlayComponent.retarget()` and its `NoopMethodInAbstractClass` suppression; `RecordedInkOverlay.retarget()` stays, public, without `@Override`. `ScoreView.retargetOverlays` applies it to the children that are `RecordedInkOverlay`, and `forEachLineOverlay` takes the overlay class to match (`LineOverlayComponent.class` for `validateTree`, `RecordedInkOverlay.class` for `retargetOverlays`), so that one walk remains. `InsertionMarkerOverlay` is unchanged, because `InsertionPointMode` pushes its target. Reason: the operation belongs to the overlays whose target the preview manager owns, and with a default on the base, a new overlay of that kind compiles without an override and hides after a rebuild until the pointer moves.

`jet_brains_find_implementations` answers one override, `RecordedInkOverlay.retarget`, which takes its line from
`PreviewElementManager`. `InsertionMarkerOverlay` inherits the default, because `InsertionPointMode` pushes its
target (`insertionMarkerOverlay.setTarget`, in `InsertionPointMode.updateTarget`) and holds the same line in
`PendingPlacement.target`. After the line components are made again, `updateBounds` hides the marker
(`LineOverlayComponent.java:203`) until the next mouse move sets a target on a new component. Ruled out: `retarget()`
is abstract. Con: `InsertionMarkerOverlay` holds no source for a new line component, so its override could only do
nothing, or `InsertionPointMode` would have to hand it a second way in.

### C11. What stays: one base class for the line and the text blocks

`drawTextLines` and `textLinesHeightViewPx` (`ScoreComponent.java:119`, `:132`) serve `FootnotesComponent`,
`TranslationComponent` and `LyricsComponent` only (`ide_find_references`: 3 calls each). This step adds no type
between `ScoreComponent` and the text blocks: the text blocks are the target of row 25t, which reads them whole.
Where the two static methods go is a placement, which the record holds for step 3.
