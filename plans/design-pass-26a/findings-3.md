# Design Pass 26a, Step 3 — Unrepresentable states and placement: theme properties

**Guards retired: 7** — four checks and three `@Nullable`: the content padding (Confirmation 4: one
check, one `@Nullable`), the text inset (Confirmation 5: one check), the delegate of
`LeftAdjustedBorder` (Confirmation 6: two checks, one `@Nullable`).

**Types introduced to carry an invariant checked at runtime: 0.** `ThemeAwareMatteBorder.Side`
(Confirmation 7) and `AppLookAndFeel.Shade` (Confirmation 9) replace a bit mask, four adjacent
`int` parameters and a boolean, none of which has a runtime check.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. `FlatLafKey.get` keeps its missing-value check and its cast

- **Structure.** `get()` keeps the `RuntimeError.missingResource` check and `type.cast`.
- **Evidence.** `scripts/templates/FlatLafKey.java.template:29-36`. `UIManager` is a process-wide
  untyped map, and `get()` converts its value to `T`. The build proves each key and its type for
  each `AppLookAndFeel`, but not that one is installed when a key is read: a read before
  `UIUtils.initMinimalTheme` finds nothing.
- **Ruled out: delete the null check.** `Class.cast` passes null, so a missing color reaches
  `Graphics.setColor(null)` in `ThemeAwareMatteBorder.java:52`, which does not fail.
- **Ruled out: an unchecked `(T)` cast.** A value of another type fails at a distant caller.

### 2. The app's look and feels register the custom properties themselves

- **Structure.** `AppLookAndFeel` registers the defaults source `songscribe` once, in a static
  initializer. The calls in `UIUtils.initMinimalTheme` and `UnitTest.installFlatLafDefaults` are
  deleted. The generator keeps registering the folder of the properties file; its class path holds
  no file in the package `songscribe`, so the package source adds nothing there.
- **Evidence.** `UIUtils.java:698` and `UnitTest.java:157` each write
  `registerCustomDefaultsSource("songscribe")` before they install an `AppLookAndFeel`. A third
  installer that omits it compiles and exits at the first key it reads.
- **Ruled out: a `register` method on the generated `FlatLafKey`.** Each installer must still call
  it before it installs.

### 3. A theme value cannot be changed through `get()` — a defect

**Decision:** As written, and `StandardTitledBorder.getBorderInsets(Component)` also returns a copy,
because it hands out the field of the border.

- **Structure.** `FlatLafKey.get` returns a copy of an `Insets` value, of the same class
  (`Insets.clone`). The other three types are immutable.
- **Evidence.** `UIManager.get` returns the instance that the look and feel holds.
  `BaseDialog.java:1022` stores it and `getBorderInsets(Component)` (`:1059-1061`) returns it to
  Swing, so `JComponent.getInsets()` of a titled section hands out the theme's own object. A caller
  that writes a field changes every later read of the key.
- **Ruled out: copy in `StandardTitledBorder` only.** Each other holder of the result must
  remember to copy.

### 4. A dialog names the component it pads, not a nullable key

- **Structure.** `BaseDialog.getContentPaddingKey()` becomes
  `protected JComponent getPaddedComponent()`, which returns `contentPanel`. `setVisible` puts the
  border of `hasButtons() ? DIALOG_STD_BUTTONS_PADDING : DIALOG_STD_PADDING` on it, when there is no
  sidebar, with no null check. `FontDialog` returns `chooser`, and its own `setBorder` call
  (`FontDialog.java:50`) is deleted.
- **Evidence.** `ide_find_references` on `getContentPaddingKey` answered one call,
  `BaseDialog.java:641`; the one override is `FontDialog.java:55`, which returns null only to pad
  `chooser` with the key that the base method answers for a dialog with buttons
  (`StandardDialog.java:153`).
- **Ruled out: an overridable `padContent()`.** `FontDialog` repeats the border call and names the
  key that the base already selects.

### 5. The `textInset <= 0` branch of `StandardTitledBorder` is deleted

- **Structure.** `paintBorder` always adjusts the left inset.
- **Evidence.** `BaseDialog.java:1035-1040`. The value is
  `SongScribe.dialog.titled.border.text.inset = 13` of `FlatLaf.properties`; no code writes it.

### 6. The delegate of `LeftAdjustedBorder` is not nullable

- **Structure.** `delegate` is a `Border`; both `delegate != null` checks are deleted.
- **Evidence.** `BaseDialog.java:1072-1107`. The one construction, `:1049`, passes
  `TitledBorder.getBorder()`, which answers `UIManager`'s `TitledBorder.border` when the field is
  null. FlatLaf 3.7.1 defines it (`FlatLaf.properties:803` in its jar), and the app installs only
  FlatLaf look and feels.

### 7. `ThemeAwareMatteBorder` takes the set of sides that it draws

- **Structure.** A nested `enum Side { TOP, LEFT, BOTTOM, RIGHT }`, and one constructor,
  `ThemeAwareMatteBorder(Set<Side> sides, FlatLafKey<Color> colorKey)`. The width of a line is a
  named constant, 1, in the border.
- **Evidence.** `ThemeAwareMatteBorder.java:42` has four adjacent `int` parameters and five in all.
  `ide_search_text` for `new ThemeAwareMatteBorder` answered four calls (`StatusBar.java:66`,
  `BaseDialog.java:820`, `MainToolbarPanel.java:56` and `:83`); every width in them is 0 or 1.
- **Ruled out: an `Insets` parameter.** `new Insets(top, left, bottom, right)` is the same four
  adjacent `int`s, so a transposed call still compiles.

### 8. `createToolbarPanel` takes the same set, not a bit mask

- **Structure.** `MainToolbarPanel.createToolbarPanel(Set<ThemeAwareMatteBorder.Side>)`, passed on
  to the border. `LEFT_BORDER`, `RIGHT_BORDER` and `NO_BORDER` are deleted. If Confirmation 7 is
  refused, the bit mask stays.
- **Evidence.** `MainToolbarPanel.java:47-48` and `:79-90`: an `int` selects the sides, and any
  `int` compiles.

### 9. The choice between light and dark is an enum — a defect

**Decision:** `Shade` is a top-level enum of `songscribe.lookandfeel`. `SystemThemeDetector` answers it:
`isDark()` becomes `shade()`, its listeners take a `Shade`, and the one conversion is where it reads the
setting of the operating system. `AppearanceManager` holds no boolean for it.

- **Structure.** `enum Shade { LIGHT, DARK }`, nested in `AppLookAndFeel`. `resolveIsDark` becomes
  `resolveShade`, and `applyTheme` takes a `Shade`. The boolean of `SystemThemeDetector` is
  converted where `AppearanceManager` receives it.
- **Evidence.** `AppearanceManager.java:111`, `createLaf(boolean isDark)`, and `:99` and `:119`:
  a boolean selects a mode, against `.claude/rules/java.md`, *Boolean "type" parameters*.
- **Ruled out: reuse `Appearance`.** It holds `SYSTEM`, which names no look and feel.

### 10. The selection of a look and feel is on `AppLookAndFeel`

- **Structure.** `AppLookAndFeel.forPlatform(Shade)` returns the constant for the shade and the
  platform (`SystemInfo.isMacOS`). `AppearanceManager.createLaf` is deleted, and its two callers
  call `AppLookAndFeel.forPlatform(shade).create()`. If Confirmation 9 is refused, the parameter is
  the boolean.
- **Evidence.** `AppearanceManager.java:111-117` is a function of the enum's constants, the platform
  and the shade, and names nothing of `AppearanceManager`.
- **Ruled out: keep it in `AppearanceManager`.** A fifth constant of the enum is selected in a
  class of another project.

### 11. What stays

- **`FlatLafKeys` stays a class of static functions.** Its members concern one thing, the custom
  keys of `FlatLaf.properties`, and `ConstantClass.FLAT_LAF_KEY` is their one caller. Ruled out:
  move them into the body of that constant. The loading of look and feels then sits in the enum
  that `STRINGS` shares, and the move retires no guard.
- **Keys and constant names stay `String`.** A transposition of the two in a `formatted` call of
  `ConstantClass.java:50-52` or `:78` writes a dotted name as a Java identifier, and the compile of
  the app fails.
- **The positional arguments of the two `main` methods stay.** A command line is positional,
  `GenerateConstantClass.java:36-39` and `CheckConstantUse.java:34-36` convert each argument at
  once, and one call in `build.gradle.kts` writes each list.
- **The checks of the generator stay**, because each converts a line of a file that a person edits:
  the form of a string key (`ConstantClass.java:63-69`), one constant name for two keys
  (`:107-114`), the selector (`FlatLafKeys.java:67-72`), a key with no value (`:92-96`), two types
  for one key (`:101-106`) and a type outside the four (`:113-121`). The `continue` at `:63-65`
  skips the keys that are not custom.
- **`UIUtils.spacingBorder(FlatLafKey<Insets>)` stays where it is.** Java cannot declare a member
  of `FlatLafKey<T>` for `T = Insets` only.
- **`@Nullable Component` in `ThemeAwareMatteBorder.java:51`, `:72` and `:77` stays.** It is the
  parameter of a Swing method that the class overrides.
- **The four side checks of `paintBorder` stay**, as tests of membership in the set of
  Confirmation 7.
- **`restoreBorder` can be null** (`BaseDialog.java:1046-1047`): null makes `TitledBorder` read the
  current `UIManager` border again.
