# Design Pass 26a, Step 2 — Class design: theme properties

```
FlatLaf.properties                      scripts/templates/FlatLafKey.java.template
  SongScribe.x = {type}value                 final class FlatLafKey<T>
  [dark]SongScribe.x = {type}value             T get()
        │                                         │
        ├── generateFlatLafKeys ──────────────────┴──▶ build/generated-sources/…/FlatLafKey.java
        │     inputs: properties, template, script        FlatLafKey<Color> SCORE_SELECTION_COLOR, …
        │
        └── checkFlatLafKeys  (Decision 1)
              inputs: properties, src/main/java
```

## Decisions

### 1. What detects a key that nothing reads

The audit of `scripts/generate-flatlaf-keys.groovy:63-86` cannot fail today (Confirmation 5), and
`guides/conventions/flatlaf-props.md:9` promises a build failure. Three structures:

- **A. A second Gradle task, `checkFlatLafKeys`, with its own script.** Its inputs are
  `FlatLaf.properties` and `src/main/java`; it fails when a key's constant name does not appear as
  `FlatLafKey.<CONSTANT>` in a production Java file; `compileJava` depends on it. The generator
  keeps only generation.
  - Pro: a removed last usage starts the check, because the Java tree is its input, and starts no
    regeneration, because the tree is not an input of the generator.
  - Pro: a key read only by a test fails, because `src/test/java` is not searched.
  - Con: the match is textual, so a constant named only in a comment as `FlatLafKey.X` counts as
    read.
- **B. The audit stays inside the generator, and the generator's task takes `src/main/java` as an
  input.**
  - Pro: the same detection as A.
  - Con: every edit of a production Java file reruns the generation and rewrites `FlatLafKey.java`,
    whose content depends on no Java file. One task has two unrelated reasons to run.
  - Con: the textual match of A.
- **C. No audit in the build.** Rules 3 and 4 of the guide lose the promised failure.
  - Pro: nothing in the build searches Java text.
  - Con: a key whose last usage goes stays in `FlatLaf.properties` and in `FlatLafKey` with nothing
    reporting it; the constant is `public`, in a generated root, so no compiler warning names it.

I lean to A: generation and the audit read different inputs, so they are two operations, and A is
the only structure where each runs exactly when its own inputs change.

**Decision:** A, as one check shared by `FlatLafKey` and `Strings`: the inputs are the properties file
and `src/main/java`, `compileJava` depends on it, and a constant is read when `<Type>.<CONSTANT>`
appears in a production Java file. An annotation processor sees only the recompiled units, and javac
inlines the constants of `Strings`, so neither non-textual form works. The exemptions of the strings
audit (`test.`, `month.`) are deleted, because both are dead. The code is in the subproject of
Confirmation 4.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. `FlatLafKey` and `FlatLafProps` are one concept: a key with its value type — a defect

- **Structure.** `FlatLafProps` dissolves into the generated type. The template declares
  `public final class FlatLafKey<T>` with a private constructor and `public T get()`, which holds
  the body of `FlatLafProps.get` (`FlatLafProps.java:45-61`). The generator writes one
  `public static final FlatLafKey<Color|Integer|Float|Insets>` constant for each key. Every call
  `FlatLafProps.getX(FlatLafKey.K)` becomes `FlatLafKey.K.get()`. A parameter that holds a key
  states the type: `UIUtils.spacingBorder(FlatLafKey<Insets>)` (`UIUtils.java:356`),
  `BaseDialog.Tab(String, FlatLafKey<Insets>)` (`BaseDialog.java:913`), and
  `getContentPaddingKey()` returns `FlatLafKey<Insets>` (`BaseDialog.java:745`,
  `FontDialog.java:55`). `guides/conventions/flatlaf-props.md:8` is rewritten to name `get()`.
  The callers are in rows 19c, 23a, 25f, 25h, 25l, 25p, 26f4 and others that the register names as
  readers of `FlatLafProps`; the change reaches each of them and is made whole in this pass.
- **Evidence.** `FlatLafKey` has no value type (generated `FlatLafKey.java:62-70`), so
  `FlatLafProps.getInsets(FlatLafKey.SCORE_SELECTION_COLOR)` compiles and fails only at
  `FlatLafProps.java:53-58`. Every getter of `FlatLafProps` is a function of the key alone.
  `ide_find_references` on `songscribe.ui.FlatLafProps` answered 108 usages: only `getInt`,
  `getFloat`, `getColor` and `getInsets` are called, each with a key as its one argument.
- **Ruled out: one enum for each value type** (`ThemeColor`, `ThemeInt`, `ThemeInsets`,
  `ThemeFloat`). The read with its missing-value failure is the same for all four, so it needs a
  fifth shared type, and the one concept has four names.
- **Ruled out: keep `FlatLafProps`, with getters over `FlatLafKey<T>`.** Each getter is then
  `key.get()` under another name, on a type that owns nothing.

### 2. The value type of a key comes from a `{type}` prefix on its line — one sound form

**Decision:** Not the prefix: FlatLaf states the type. The generator registers the folder of the
properties file as a FlatLaf defaults source, loads the defaults of each look and feel that the app can
install, and takes the type of each key from its value: `Color`, `Insets`, `Integer` or `Float`. The key
set comes from the file, read with `java.util.Properties`, with `[light]` and `[dark]` stripped. The
generator fails on a key with any other bracket prefix, on a key that is missing from one look and
feel, on types that differ between them, and on a type outside the four. The properties file has no
convention for types, and the two `{integer}` prefixes stay, because they override the inference of
FlatLaf from `.padding`. Constants are in the order of the key names. The look and feels are one enum
with `create()`, in a small subproject that the app and the generator both depend on;
`AppearanceManager.createLaf` selects from it, and the generator iterates `values()`. A prefix before a
bare reference (`{color}@borderColor`) does not resolve, which rules the prefix out.

- **Structure.** Every `SongScribe.*` line of `FlatLaf.properties`, light and `[dark]`, starts its
  value with FlatLaf's own type prefix: `{integer}`, `{float}`, `{color}` or `{insets}`. The
  generator reads the prefix, maps it to `Integer`, `Float`, `Color` or `Insets`, and fails on a
  line with no prefix, on a prefix outside the four, and on a key whose lines disagree. The guide
  gains this rule.
- **Evidence.** `UIDefaultsLoader.parseValue` (`jet_brains_find_symbol` with `search_deps`)
  takes `{type}` before any inference and parses by it, so the declared type and the runtime
  type come from one token. Two keys carry it already (`FlatLaf.properties`,
  `SongScribe.score.panel.min.horizontal.padding`, `…vertical.padding`). The same method ignores
  an unknown prefix and returns the text as a string, which is why the generator rejects one.
- **Ruled out: the generator infers the type as FlatLaf does** (key suffix, then value shape). It
  copies the rules of `parseValue` into Groovy, and where the copy differs the constant has the
  wrong type and the failure is at runtime again.
- **Ruled out: a suffix convention of our own.** `…appearance.icon.size = 100` is an integer and
  `…play.button.size = 24.0` is a float.

### 3. The generator reads `[dark]` lines — a defect

**Decision:** Carried by the key set of Confirmation 2; there is no line pattern.

- **Structure.** The generator's key pattern accepts an optional `[dark]` or `[light]` before the
  key, so that the checks of Confirmation 2 cover those lines.
- **Evidence.** `generate-flatlaf-keys.groovy:25` anchors `SongScribe.` at the start of the line.
  A key defined only as `[dark]SongScribe.x` gets no constant.

### 4. Gradle owns whether the generation runs — a defect

**Decision:** For both generators, in this pass. A Java subproject beside `checks` replaces
`scripts/generate-*.groovy`. It holds the generator of `FlatLafKey`, the generator of `Strings` and the
check of Decision 1, over one shared rule for the constant names, their collisions and the template.
`JavaExec` tasks run them headless, with declared inputs and one output file each: a process of its own
keeps the static list of FlatLaf defaults sources out of the Gradle daemon. `generateVersion` stays in
the build script, with `outputs.file`. The FlatLaf version is stated once for all projects.

- **Structure.** `generateFlatLafKeys` declares three inputs — the properties file, the template
  and the script — and one output file, `FlatLafKey.java`. The script's own timestamp test
  (`generate-flatlaf-keys.groovy:17-20`) is deleted.
- **Evidence.** `build.gradle.kts:127` declares the properties file only, so an edited template or
  script starts nothing; when Gradle does run the task, `:17-20` can still skip the work.
  `build.gradle.kts:128-129` declares the directory `songscribe/ui`, which lies inside the output
  directory of `generateVersion` and `generateStrings` (`:90`, `:115`), so three tasks claim
  overlapping outputs.
- **Reaches another file.** `scripts/generate-strings.groovy:14-17` and `build.gradle.kts:113-123`
  have the same two faults; they are not in this row's target.

### 5. The raw-key search of the audit is deleted — a defect

- **Structure.** Whatever Decision 1 settles, the audit that remains searches only for
  `FlatLafKey.<CONSTANT>`, and only in `src/main/java`.
- **Evidence.** `generate-flatlaf-keys.groovy:72-78` searches `${basedir}/src` for
  `SongScribe\.[\w.]+`. `src` holds `FlatLaf.properties`, so every key matches itself and `:80-82`
  never finds a dead key. `ide_search_text` for `"SongScribe\.` in `src/**/*.java` answered no
  match, so no Java file holds a raw key for that search to find.

### 6. `FlatLafKey.key()` becomes private; `ThemeAwareMatteBorder` takes a key — a defect

**Decision:** One constructor, which takes a `FlatLafKey<Color>`; the gray default is deleted. A new key,
`SongScribe.toolbar.separator.color = $ToolBar.separatorColor`, serves `StatusBar` and
`MainToolbarPanel`. A second constructor with a name would keep an arbitrary default color.

- **Structure.** `ThemeAwareMatteBorder` holds a `Supplier<Color>` and has two constructors: one
  takes a `FlatLafKey<Color>` and supplies `key.get()`; one takes the name of a stock FlatLaf
  color and keeps today's lookup and default. `BaseDialog.java:826` passes
  `FlatLafKey.DIALOG_SIDEBAR_BORDER_COLOR`. The key string of `FlatLafKey` is then read only inside
  the type. This reaches row 25d (`ThemeAwareMatteBorder`) and row 23a (`BaseDialog`); it is made
  in this pass, because the item's owner is the key.
- **Evidence.** `ide_find_references` on `FlatLafKey.key()` answered four usages: three in
  `FlatLafProps.get`, and `BaseDialog.java:826`. `ThemeAwareMatteBorder.java:56-60` paints gray
  when the key is missing, where every other read of a custom key exits. The other three callers
  pass `"ToolBar.separatorColor"` (`StatusBar.java:67`, `MainToolbarPanel.java:55`, `:82`), which
  is why the name constructor stays.
- **Ruled out: the border keeps `String` only.** `key()` stays public, and any
  `FlatLafKey<Insets>` can be passed to it as a color.
- **Ruled out: the border takes `Supplier<Color>` only.** The three stock callers each repeat
  `() -> UIManager.getColor(…)` and the null default.

### 7. `TitledBorder.textInset` is a custom key outside the system — a defect

- **Structure.** The property becomes `SongScribe.dialog.titled.border.text.inset = {integer}13`,
  and `BaseDialog.StandardTitledBorder.paintBorder` reads its constant. Reaches row 23a.
- **Evidence.** `FlatLaf.properties` defines it under *Custom keys* as "Custom text inset for
  TitledBorder", against `flatlaf-props.md:7`. `BaseDialog.java:1040` reads it with
  `UIManager.getInt("TitledBorder.textInset")`, which answers 0 for a missing key.

### 8. Seven getters are dead — deletion

- `getBoolean`, `getString`, `getFont`, `getDimension`, `getBorder`, `getIcon` and `getGrayFilter`
  (`FlatLafProps.java:63-106`). The query of Confirmation 1 lists no call of any of them, in
  production or in tests. The generator's type map of Confirmation 2 therefore holds four types.

### 9. What stays

**Decision:** Confirmed, except that the border of Confirmation 6 reads no stock key.

- **`FlatLafKey` stays generated from `FlatLaf.properties`.** A hand-written key type would be a
  second list of the keys, and FlatLaf needs the file for `[dark]` values and derived colors.
- **No unit type on a key.** `TitleKind.java:91` wraps `SCORE_SUBTITLE_GAP` in `Ss`; every other
  numeric key is a pixel count handed to a Swing parameter of type `int`. A unit would need a
  second annotation that FlatLaf's syntax does not have, for one key.
- **Stock FlatLaf keys stay raw strings at their call sites** (`UIManager.getColor("Label.foreground")`
  and the like). They are not defined in this file, and FlatLaf defines when they are absent.
- **The constant-name collision check stays** (`generate-flatlaf-keys.groovy:46-48`):
  `a.b_c` and `a.b.c` are distinct keys with one constant name.
- **The name `FlatLafKey` and the package `songscribe.ui` stay.**
