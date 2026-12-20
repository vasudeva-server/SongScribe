# Findings 2 — Class design of the reader header

## Decisions

None. No fork of this step has two structures that each carry a real con; each structure below has
one sound form, and the entry names the con that rules out each other one.

## Confirmations

**Decision:** confirmed as written, except items 2, 5 and 6, which the advisor check corrected and which
carry their own line.

### 1. `HeaderMapper` is two concepts: the walk and the header it gives

**Defect.** One type is both the walk over the header elements, which is in progress and mutable, and
the header that the file states, which `SongMapper` holds and asks twice (`SongMapper.java:38-41`:
`storedLayout()`, then `applyTo(song)` inside `SongLoad.run`). Every field is non-final
(`HeaderMapper.java:67-112`), although nothing writes one after `read` returns: `mapScore` is called
only at `:125`, and every writer of a field is private. The banner at `:85` and the `head` prefix mark
the scratch state of the first concept inside the second.

**Structure.**

```
SongMapper.map
   │  HeaderMapper.read(score, lineWidth)
   │     one private HeaderMapper instance = the scratch state of one walk;
   │     it ends by building the value below, once
   ▼
ScoreHeader  (immutable; package-private, io.musicxml)
   ├─ storedLayout : StoredLayout          ──► SongLoad.run(storedLayout, …)
   ├─ metadata     : SongMetadata          ┐
   ├─ changes      : the RecordedChanges   │
   │                 the conversion found  ├─► applyTo(song): the Song setters of today,
   ├─ rowHeightAdjustment : Ss             │   and each change to song.report
   ├─ the four texts under the score       │
   └─ fonts        : DocumentFonts         ┘
```

- `ScoreHeader` is the new type; the name is the MusicXML name of the element group
  (`HeaderMapper.java:56`). It holds `storedLayout` and `applyTo`. Its form — record or class, and the
  form of the four texts — is step 3's.
- `HeaderMapper` keeps its name, which is true again: it only maps. Its instance does not leave
  `read`. Every field of it is then scratch state of the walk, so the banner at `:85` and the `head`
  prefix go, and `storedLayout()` and `applyTo` leave it.
- The walk builds the `SongMetadata` itself, with a list as the `Consumer<RecordedChange>` of
  `SongNumber.ofFileText` and `Credit.withFileDate` (`:409`, `:415`, `:418`). `applyTo` gives each
  change to `song.report`, at the same moment as today (`:138`), in the same order.
- `rowHeightAdjustmentSs` (`:71`, a `double` that `:139` wraps) is an `Ss` in `ScoreHeader`.

**What rules out the other structures.**

- *The value holds the head texts and converts them in `applyTo`, as today.* Con: the eleven `head*`
  values and `subtitle` move into `ScoreHeader` unconverted, so the group the banner marks only changes
  its class, and five adjacent `String`s (title, number, place, composer, lyricist) cross from the file
  boundary to `applyTo` where a transposed pair compiles.
- *No value: a static `storedLayout(score, lineWidth)` before the song, and a static
  `applyTo(score, song)` inside `SongLoad.run` with `song::report` at hand.* Con: the three layout
  values come from three places — `<page-width>` (`:200`), the `DEFAULT_REST_LENGTH` field (`:348`) and
  the `relative-y` of an attribution credit (`:285`) — so both walks go over `<defaults>`, the fields
  and the credits, and the exhaustive switch over `MiscellaneousField` (`:332-366`) is cut into two
  switches, each with empty cases for the other's constants.
- *`ScoreHeader` as the outer type, with the walk as a nested class.* No con against it; the top-level
  `HeaderMapper` is taken because it fits the package: `HeaderBuilder`, whose inverse it is (`:59`),
  `MeasureMapper` and `NoteMapper` are top-level classes named for what they do.

### 2. The walk keeps its fields and its exhaustive switches

**Decision:** the walk keeps its fields and its switches. The con below is corrected: the three switches
are statements over an enum, which javac does not check for exhaustiveness (`build.gradle.kts:153` sets
`disableAllChecks = true`, and no `MissingCasesInEnumSwitch` check is on), so a new constant compiles
unrouted today. "Every constant of `CreatorType`, `MiscellaneousField` and `CreditType` is routed" is an
invariant that no type carries. Its owner is the walk's switches, and step 3 picks a form the compiler
checks. The con against the keyed lookups is that a lookup has no such form: a constant that no
expression asks for always compiles, and its value is dropped on a load with no report.

**One sound form.** The walk routes each element through a switch with no `default` over `CreatorType`
(`:317-321`), `MiscellaneousField` (`:332-366`) and `CreditType` (`:265-289`), into one field for each
value.

The other structure is three keyed lookups — creators by `CreatorType`, fields by
`MiscellaneousField` as `fontFieldTexts` (`:83`) already is for sixteen of them, credit words by
`CreditType` — with each header value derived from them in one expression and no scratch field. Con:
it loses the compile error. Today a constant added to `MiscellaneousField`, `CreditType` or
`CreatorType` for the writer does not compile until the reader routes it. With a lookup, a constant
that no expression asks for compiles, and the value that the writer wrote is dropped on a load with no
report.

### 3. One accumulator, not one for each group

**What stays.** The scratch state is not split into a metadata accumulator, a layout accumulator and a
font accumulator. `applyMiscField`'s one switch (`:332-366`) writes into all three groups (the dates,
the place and the sources; the rest length; the font fields), and `mapCredit` (`:265-289`) writes the
subtitle, the four texts, the fonts and the attribution offset. A type for each group cuts each switch
across three types, and the class has one reason to change: the header vocabulary of the file.

`fontFieldTexts` (`:83`) stays a map in that accumulator: a font needs both fields of its
`FontFields` pair, which arrive as two elements in any order, so `applyFontFields` (`:388-399`) can
pair them only after the walk.

### 4. The reader states by hand which credits carry the attribution offset

**Defect.** `CreditType.Style.Shift.ATTRIBUTION` already states which credits take the attribution
offset, and the writer asks it (`HeaderBuilder.addCredit`, `style.takesAttributionOffset()`).
`ide_find_references` on `CreditType.Style#takesAttributionOffset` answers that one call site only.
The reader lists the same seven constants by hand (`HeaderMapper.java:279-285`), so a credit type that
gets or loses `Style.ATTRIBUTION` is written with the offset and read without it, or the reverse.

**Fix.** `mapCredit` reads the offset when `creditType.style.takesAttributionOffset()`, before the
switch. The switch then routes only the text of a credit: the five canonical cases, and the eight
display-only constants in one empty case.

### 5. Reading a font from `<defaults>` and from a credit stays

**Decision:** stays, as written, with one limit: `HeaderBuilder.addCredit` writes no credit for a blank
text (`HeaderBuilder.java:329`), so in such an older file a role with a blank text keeps the default
font. `SoftwareProvenance.check` admits every version from `MIN_VERSION` 2.0.0 within the major, and
`SupportedFeature` gates only four features of the body, so such a file passes the gate.

**What stays.** `applyFont` and `FontAttributes` (`:370-386`), called at `:210`, `:217` and `:262`.
Today's writer writes both `FontFields` of every `FontKey` (`HeaderBuilder.buildMiscellaneous`, the
loop over `FontKey.values()`), and `applyFontFields` runs last (`:157`), so for a file of today every
font these three calls set is replaced. They are live for a file of an older SongScribe:
`git log -S'ANNOTATION_FONT_SIZE' -- src/main/java/songscribe/io/musicxml` answers `bf78ec65d`
(2026-12-16) as the first commit, and the writer of `843bd09a3` (2026-07-05,
`writeMiscellaneousFields`) wrote only the two sub-attribution fields. Such a file passes the
provenance gate and states the other seven fonts only in `<defaults>` and on its credits.

### 6. A line-width type owns "the line width is positive"

**Decision:** the owner is a new value type for the line width, beside `LineRest`, not `StoredLayout`.
`LineRest` validates itself and the walk converts its failure (`HeaderMapper.java:231-239`); the line
width does the same. With `StoredLayout` as owner, its check at `:131` cannot tell the width the file
states from the fallback of the caller, so `applyLineWidth` keeps its own check: one range in two places.
The new type is the type of the `StoredLayout` component and of the fallback of `read`. Step 3 decides
its form, and how the refusal of a damaged file converts from it.

**Owner of an invariant no type carries.** `StoredLayout` states it as a precondition in its Javadoc
(`StoredLayout.java`, `@param lineWidth must be positive`), and `HeaderMapper.applyLineWidth`
(`:221-229`) checks only the width that the file states. The width that the caller passes for a file
that states none (`:114-116`) reaches `new StoredLayout` (`:131`) unchecked, as does
`StoredLayout.ofNewSong`. `ide_find_references` on the constructor answers two production sites:
`StoredLayout.java:32` and `HeaderMapper.java:131`. The owner is `StoredLayout`; step 3 decides the
form, and whether the refusal of a damaged file (`DocumentValidation.corrupt`, settled in *Spacing* of
the register) converts from it as `:234-238` does for `LineRest`.

### 7. Nothing is abstracted over the two readers, or over the reader and the writer

**What stays.** Nothing varies in this system: there is one header vocabulary and one walk, so there is
no interface or hierarchy.

- No type is shared with the legacy reader, which builds its own `SongMetadata`
  (`SongIO.java:247`, from `ide_find_references` on `Song#setMetadata`). The legacy path is read-only
  and takes no new structure; both readers already meet in `SongLoad`.
- The reader and the writer share only the vocabulary types (`CreatorType`, `CreditType`,
  `MiscellaneousField`, `FontFields`, `XmlToken`). `HeaderBuilder` is static methods over a
  `BuildContext` with no state to mirror.

### 8. No dead member

`jet_brains_run_inspections` on `HeaderMapper.java` at `WARNING` answers no unused declaration. The
three non-private members (`read`, `storedLayout`, `applyTo`) are each called at
`SongMapper.java:38-41`, and `ide_find_references` on `HeaderMapper` answers no test
(`findings-1.md`, *Confirmations*). `CreditType.fontKey` is read by both halves (`HeaderMapper.java:262`,
`HeaderBuilder.addCredit`), and `FontFields.name()` and `size()` likewise (`:391-392`,
`HeaderBuilder.buildMiscellaneous`).
