# Design pass 19a, step 3 — unrepresentable states and placement: findings

**Guards retired: 0** (`@Nullable` among them: 0). **Types introduced to carry an invariant: 0.**
The one `@Nullable` stays (C9), and neither type holds a guard. C1 to C6 move an invariant from a
convention to the compiler, with an annotation and no new type.

Paths are relative to `src/main/java/songscribe/` unless they start at `src/` or name the build file.
Line numbers are 1-based.

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `GraphicsState.save` cannot be called outside a try-with-resources

**Decision:** confirmed for C1 to C6. The private constructors carry no annotation, because
`ClipScope.narrow` assigns to a local before it returns, which the check rejects. The lambda form is ruled out
because D1 of step 2 settled an `AutoCloseable` scope, and because the blocks of C3 to C6 use the
resource.

Annotate `util/GraphicsState.java:50` with `@MustBeClosed`. In `build.gradle.kts`, add
`error("MustBeClosedChecker")` to the `options.errorprone` block, and declare
`com.google.errorprone:error_prone_annotations:2.42.0` as `compileOnly` and `testCompileOnly`.

Evidence: today a bare `GraphicsState.save(g2);` compiles and never restores. The build runs Error
Prone with `disableAllChecks = true` and enables only `NullAway` and `MissingCasesInEnumSwitch`
(`build.gradle.kts:152-161`). `MustBeClosedChecker` is in the `error_prone_core` 2.42.0 that the
build already uses, with severity `ERROR`. `ide_find_references` on `GraphicsState#save(Graphics2D)`
answered 48 calls in Java, each the resource of a try-with-resources, so no call site changes. That
the checker accepts `try (var _ = …)` is not verified by a compile.

Ruled out: a method that takes the block as a lambda,
`GraphicsState.restoring(g2, () -> …)`. It does not compile at a block that assigns a local declared
outside it (`ui/component/score/TranslationComponent.java:69-77`), and `design.md` names the
`AutoCloseable` scope as the form. Leaving the convention: the bare call compiles.

### C2. `ClipScope.narrow` cannot be called outside a try-with-resources

Annotate `util/ClipScope.java:48` with `@MustBeClosed`, with the check that C1 enables. If C1 is
refused, this item falls with it.

Evidence: `ide_find_references` on `ClipScope#narrow(Graphics2D, Shape)` answered one Java call,
`ui/renderer/BeamGroupRenderer.java:273`, in a try-with-resources. A bare call would leave the clip
narrowed for all later painting on that graphics.

### C3. `Beam.holdDirections` gets the same annotation

Annotate `dom/Beam.java:302` with `@MustBeClosed`.

Evidence: a bare call leaves `heldDirection` set on every beam. Its one call,
`layout/LayoutEngine.java:150`, is in a try-with-resources. The constructor of `DirectionHold`
(`dom/Beam.java:546`) is private.

### C4. The constructor of `ProvisionalStamps` gets the same annotation

Annotate the constructor at `dom/ProvisionalStamps.java:44` with `@MustBeClosed`.

Evidence: the class Javadoc (lines 33-34) asks for a try-with-resources because no undo step can
take back a state left on a note, and nothing enforces it. `ide_find_references` on the class shows
three constructions, `layout/EditFitGate.java:108`, `layout/InsertionSpacingCalculator.java:63` and
`src/test/java/songscribe/layout/MeasuredLineTest.java:137`, each in a try-with-resources.

### C5. The constructors of the test scope `SongUndo` get the same annotation

Annotate `src/test/java/songscribe/undo/SongUndo.java:47` and `:54` with `@MustBeClosed`.

Evidence: the class is `AutoCloseable` and holds a subscription. A search of the code for
`new SongUndo(` found only try-with-resources statements.

### C6. The constructor of `FileInputSource` gets the same annotation

Annotate the constructor of `io/FileInputSource.java:36` with `@MustBeClosed`.

Evidence: it opens a file stream. `ide_find_references` on the class shows one construction,
`io/LegacySongLoader.java:49`, in a try-with-resources. With C3 to C5, this covers every type that a
search of both trees for `AutoCloseable` and `Closeable` found.

### C7. Defect: the two scopes restore the transform in two ways

Move the conditional restore at `util/GraphicsState.java:56-59` into one package-private static
method of `GraphicsState`, `restoreTransform(Graphics2D, AffineTransform)`, and call it from
`GraphicsState.close` and from `ClipScope.close` (`util/ClipScope.java:57`), still before `setClip`.
`GraphicsState` owns the rule of how a saved transform goes back.

Evidence: `GraphicsState` skips `setTransform` when the transform is unchanged, because
`SunGraphics2D.setTransform` drops its cached font data. `ClipScope` sets it on every close, so each
partial beam drops that data.

Ruled out: a `GraphicsState` held inside `ClipScope`, which also puts back the paint, font and
stroke, and so changes what a `ClipScope` block may leave set.

### C8. A width measurement takes its font as a parameter, not through the graphics

**Decision:** as written, and the same rule applies to the methods beside it.
`ScoreComponent.resolveContentX` becomes `(String, Font, FontRenderContext)`. `getTextWidth` of
`LyricsComponent` and `TranslationComponent` takes a `FontRenderContext`, and
`TextPanel.calculateUnionWidth` takes one, which its caller reads once. `drawTextLines` keeps `g2`,
because it draws.

Change `ScoreComponent.textBlockWidth(String, Graphics2D)`
(`ui/component/score/ScoreComponent.java:214`) to
`textBlockWidth(String, Font, FontRenderContext)`. Delete the two scopes that exist only to hand it
a font, in `LyricsComponent.getTextWidth` (`:54-57`) and `TranslationComponent.getTextWidth`
(`:69-77`), where the local `maxWidth` then needs no block. `resolveContentX` (`:197`) and
`ui/component/score/FootnotesComponent.java:66` pass the font and context that they draw with. The
method stays on `ScoreComponent`, and its sentence about the font set on `g2` goes.

Evidence: the method reads `g2.getFont()` (line 216), so "the font to measure in is already set" is
a precondition that no type carries. Under *Reach* in `design.md`, a value read one or two calls
deep is a parameter, with no scope and no setter. `textLinesHeight(String, Font)` (line 249) already
takes it so. `ide_find_references` on the method answered five calls, the ones named here.

### C9. What stays: the `@Nullable` clip of `ClipScope`

`util/ClipScope.java:39` stays. It is honestly partial: `Graphics.getClip` answers null when nothing
clips, `setClip(null)` restores exactly that, and the field is never exposed.
`ui/renderer/RecordingGraphics2D.java:149` sets such a clip.

### C10. What stays: the two types, their operations and their package

`save` and `close` stay on `GraphicsState`, and `narrow` and `close` on `ClipScope`, both in
`songscribe.util`. Each operation reads and writes only the state that its type holds.

Evidence: the calls come from `ui/renderer`, `ui/component`, `ui/component/score`, `ui/dialog` and
`util/GraphicUtils.java:293,327` (C1 query). A move under `ui/` makes `util.GraphicUtils` depend on
the UI package.

### C11. What stays: the copies made with `create()` and `dispose()`

`ui/component/score/LineOverlayComponent.java:255` (decided in step 2),
`ui/component/ReportPanel.java:356`, `ui/component/ChevronMenuButton.java:107` and
`ui/component/InsertionPointOverlay.java:115` keep their copies. A disposed copy restores every
property, those that neither scope holds included, so no operation moves from them onto a scope. No
other code saves and restores paint state by hand: a search of `src/main/java` for the state getters,
`RecordingGraphics2D` apart, found no read outside the two scopes that is written back.
