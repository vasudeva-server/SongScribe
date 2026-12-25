# Design Pass 26b — Step 2: Class design findings

Target: `ViewScale` (`src/main/java/songscribe/ui/ViewScale.java`).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line. The advisor checked C1,
C2, C3 and C6.

### C1. `IDENTITY` is renamed `NATURAL`

**Structure.** The constant `ViewScale.IDENTITY` (`ui/ViewScale.java:50`) becomes `ViewScale.NATURAL`.

**Evidence.** `factor()` of the constant is `100 / 100 * DISPLAY_FACTOR` (`ui/ViewScale.java:82`), and
`DISPLAY_FACTOR` is the physical dpi of the main display over `DocumentScale.PIXELS_PER_INCH`
(`ui/ViewScale.java:85-88`). So `IDENTITY.toViewPx(docPx)` does not return the distance it was given, which
is what "identity" promises. The Javadoc of the constant already says "natural size"
(`ui/ViewScale.java:47-48`), and its zoom is `NATURAL_ZOOM_PERCENT` (`ui/ViewScale.java:42`).

`ide_find_references` on `songscribe.ui.ViewScale#IDENTITY` gives these sites, which all take the new name:

- `ui/component/score/TitlePreview.java:59` (row 25f)
- `ui/dialog/SongSettingsTitleTab.java:216` (a `{@link}`) and `:220`
- `ui/dialog/SongSettingsAttributionTab.java:574`, `:575`, `:598`
- `src/test/java/songscribe/ui/ViewScaleTest.java:66`
- `guides/subsystems/zoom.md:28`
- `specs/184-pagination.md:51` and `:256`

**Other structure.** `LIFE_SIZE`, after the settled promise that a score at 100% is life-size. It is false
where `GraphicUtils.physicalDpi()` is empty (`util/GraphicUtils.java:82-83`), because the factor is then 1
(`ui/ViewScale.java:87`).

### C2. The public constructor becomes private, and a view starts at the default zoom by name

**Structure.**

- `ViewScale()` (`ui/ViewScale.java:54`) is deleted. The constant is built with the one remaining
  constructor, `new ViewScale(NATURAL_ZOOM_PERCENT)`, which is already private (`ui/ViewScale.java:58`).
- `ui/component/ScoreView.java:129` becomes
  `ViewScale.NATURAL.withZoomPercent(ZoomController.DEFAULT_ZOOM_PERCENT)`.
- `src/test/java/songscribe/ui/action/MockEnvHelper.java:77` returns `ViewScale.NATURAL`.

**Evidence.** `ide_find_references` on `songscribe.ui.ViewScale#ViewScale()` gives three sites:
`ui/ViewScale.java:50`, `ui/component/ScoreView.java:129` and `MockEnvHelper.java:77`. `ViewScale` is
immutable and holds one field (`ui/ViewScale.java:52`), so every `new ViewScale()` is the value of the
constant: one value has two spellings.

The zoom that a view starts at is stated twice, and nothing ties the two statements:

- `ScoreView.java:129` takes it from the constructor, so from `ViewScale.NATURAL_ZOOM_PERCENT`
  (`ui/ViewScale.java:42`, private);
- `ui/component/ZoomStatusBarPanel.java:62` starts the slider at `ZoomController.DEFAULT_ZOOM_PERCENT`
  (`ui/ZoomController.java:46`), which is also where `ZoomController.resetZoom` goes
  (`ui/ZoomController.java:65`). `ide_find_references` on
  `songscribe.ui.ZoomController#DEFAULT_ZOOM_PERCENT` gives those two sites and no other.

A change of `DEFAULT_ZOOM_PERCENT` today leaves a new view at 100% under a slider that shows the new value,
until the first `ScoreView.showDocument` resets the zoom (`ui/component/ScoreView.java:682`).
With the structure above, the three readers of the concept read one constant.

**Other structure.** Delete `DEFAULT_ZOOM_PERCENT`, and let `ScoreView.java:129`,
`ZoomController.java:65` and `ZoomStatusBarPanel.java:62` read `ViewScale.NATURAL`. Con: it merges two
concepts. Natural is the anchor of the percent scale (`ui/ViewScale.java:82`), fixed by the promise that a
score at 100% is life-size, and a preview holds it. The default is the zoom at which a document opens. A
change of the default would then move the scale of the previews too.

### C3. `ViewScale` owns the invariant that a scale has a zoom a view can show

**Decision:** `ViewScale` owns the invariant and declares the limits. `ZoomController` keeps the stops, the
default and the clamp of a gesture, and reads the limits of `ViewScale`. `ZoomAction.java:65` and
`ZoomStatusBarPanel.java:62` read the limits from `ViewScale`. Step 3 decides the form and builds it.

**Structure.** No `ViewScale` exists with a zoom outside the range that the app permits. The owner is
`ViewScale`. The limits cannot stay in `ZoomController`: it imports `ScoreView` (`ui/ZoomController.java:30`),
so `ViewScale` would then be in a cycle with both.

**Evidence.**

- `withZoomPercent(int)` (`ui/ViewScale.java:73`) is public and takes any `int`. At 0, `factor()` is 0
  (`ui/ViewScale.java:82`), and `toSs` and `toDocPx` then return infinity (`ui/ViewScale.java:97`, `:107`).
- The range is stated only in `ZoomController` (`ui/ZoomController.java:42-44`) and applied only in
  `ZoomController.clampZoomPercent` (`ui/ZoomController.java:134`).
- `ide_find_references` on `songscribe.ui.ViewScale#withZoomPercent` gives one production caller,
  `ScoreView.applyZoomPercentAndRelayout` (`ui/component/ScoreView.java:837`). Its value comes through the
  public `ScoreView.applyZoomPercent(int, Point)` (`ui/component/ScoreView.java:827`), which checks nothing.
  The `int` crosses `ZoomController`, `ZoomDidChangeNotification`, `ScoreView` and `ViewScale` as a
  primitive.

**Other structure.** `ZoomController` stays the owner. Con: `ScoreView.java:827` and `ViewScale.java:73` are
public and do not go through `ZoomController`, so the invariant holds only while every caller chooses to
call the controller.

### C4. The factor-of-1 branch of `zoomedFont` is deleted

**Structure.** `zoomedFont` (`ui/ViewScale.java:110-120`) loses the `if (zoomFactor == 1.0)` branch and its
comment (`:113-117`). Its body is the `deriveFont` call.

**Evidence.** `DocumentScale.PIXELS_PER_INCH` is `8.0 * 25.4 / 1.75`, which is 4064/35
(`dom/DocumentScale.java`, `util/GraphicUtils.java:75`). With a display, `factor()` is
`zoomPercent / 100 * dpi * 35 / 4064` for an integer dpi (`util/GraphicUtils.java:77`, an `OptionalInt`).
It is 1 only when `zoomPercent * dpi` is 406400 / 35, which is not an integer. So the branch is reached only
where there is no display (`util/GraphicUtils.java:82-83`), and nothing paints or lays out there. The
branch returns a font of the same size as the `deriveFont` call returns.

### C5. No member of `ViewScale` is dead

**Evidence.** `ide_find_references` on each member, production callers only:

| Member | Production callers |
|---|---|
| `IDENTITY` | `TitlePreview.java:59`, `SongSettingsTitleTab.java:220`, `SongSettingsAttributionTab.java:574`, `:575`, `:598` |
| `getZoomPercent()` | `ZoomController.java:53`, `:144`; `ScoreView.java:134`, `:830`, `:898` |
| `withZoomPercent(int)` | `ScoreView.java:837` |
| `factor()` | `LineInvariants.java:161`, `LineComponent.java:191`, `SongSettingsAttributionTab.java:598` |
| `toViewPx(Ss)` | 28 sites, among them `ScoreComponent.java:113`, `StaffLinesLayout.java:124`, `LyricEditor.java:333` |
| `toSs(ViewPx)` | `LineSelectionHandler.java:126`, `NoteDragHandler.java:168`, `PreviewElementManager.java:423`, `:465`, `InsertionPointMode.java:325` |
| `toViewPx(DocPx)` | `ScoreView.java:722`, `:747`, `:753`, `:758`; `LineRenderer.java:383`, `:384` |
| `toDocPx(ViewPx)` | `GraceModeManager.java:682` |
| `zoomedFont(Font)` | `ScoreComponent.java:164`, `TitleText.java:184`, `LyricTextRenderer.java:95`, `:103`, `LyricEditor.java:329` |

The public constructor is the one member that goes, by C2.

### C6. What stays

- **`DISPLAY_FACTOR` stays a static of `ViewScale`** (`ui/ViewScale.java:44`), read once from
  `GraphicUtils.physicalDpi()`. `ide_find_references` on `songscribe.util.GraphicUtils#physicalDpi()` gives
  `ui/ViewScale.java:86` as its only caller. Whether a scale follows the display that holds its window is
  the carry-forward item `→ Pass 25v` of the register, and the score view decides it there. A per-instance
  display factor built here would have no caller that supplies a display.
- **`withZoomPercent` stays an instance method**, though it reads no field of `this`
  (`ui/ViewScale.java:73-75`). A static factory has no real downside either. The instance form fits its
  one caller, `ScoreView.java:837`, which reads as "this scale at another zoom".
- **`ViewScale` stays a final class, not a record.** A record has a public canonical constructor, which
  gives `NATURAL` a second spelling again, as C2 states.
- **No interface or hierarchy.** Two things vary: the zoom, per view, and the display factor, per process.
  Both are values of one type. `ide_find_references` shows no site that needs a second kind of scale: a
  consumer with no view reads the constant of C1.
- **`ViewScale` and `DocumentScale` stay two types.** `DocumentScale` is the one fixed scale of every
  document (`dom/DocumentScale.java`, in `dom`), and `ViewScale` is per-view state in `ui`. The guide
  `guides/subsystems/zoom.md` keeps the zoom out of the document model.
- **`getZoomPercent()` and `factor()` both stay.** They are two values: the zoom that the user chose, and
  view pixels per document pixel, which also holds the display factor.
