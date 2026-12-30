# Tempo Rendering (#794)

A tempo mark draws its description first and its metronome after it: `Moderate ♩ = 120`, not `♩ = 120 Moderate`. The score capitalizes the first character of the song's own tempo, and draws the whole text of a tempo change in lowercase and in the italic of the annotation font (`InstalledFonts.italicOf`). The stored text, the dialogs and the saved file keep the text as the user typed it.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Typeset the tempo mark](#-phase-1-typeset-the-tempo-mark) | ✅ Complete | — |
| 2 | [Apply the factories, write order and locale fix](#-phase-2-apply-the-factories-write-order-and-locale-fix) | ✅ Complete | — |
| 3 | [Tests](#-phase-3-tests) | ✅ Complete | — |
| 4 | [Compile and test gate](#-phase-4-compile-and-test-gate) | ✅ Complete | — |
| 5 | [Tests of what a tempo mark shows](#-phase-5-tests-of-what-a-tempo-mark-shows) | ✅ Complete | — |

## ✅ Phase 1: Typeset the tempo mark

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — adds one small type, and changes the class contract and the item geometry that stacking and hit regions depend on

### Tasks

Read `.claude/rules/ide.md`, `.claude/rules/contracts.md` and `.claude/rules/java.md` first. Task 1 is in other files; the rest are in `src/main/java/songscribe/layout/MetronomeContent.java`. That class does not compile against its callers until Phase 2; do not add an overload or an adapter to bridge that.

1. Create the enum `songscribe.util.LetterCase` in `src/main/java/songscribe/util/LetterCase.java`, with the file header from `file-header.txt`, the constants `CAPITALIZED_START` and `LOWER`, and one method `String apply(String text)`:
   - `CAPITALIZED_START`: only the first character changes, to its title case, and the rest stays as given. `very slow` gives `Very slow`, and `Very Slow` stays. Use the first code point, not the first `char`. Text that starts with a character that has no case, such as `(slowly)`, does not change, and `""` stays `""`.
   - `LOWER`: the whole text in lowercase, with `Locale.ROOT`. `A little Slower` gives `a little slower`, and `Tempo I` gives `tempo i`. Make no exception for a Roman numeral or a name.
   - State each outcome once, in the Javadoc of its constant, and that the result does not depend on the locale in the Javadoc of the enum. Give `apply` no Javadoc.
   - In `src/main/java/songscribe/ui/component/StatusBar.java`, `getDurationText` returns `LetterCase.CAPITALIZED_START.apply(element.label())` in place of its own `substring(0, 1).toUpperCase()`, which uses the default locale and the first `char`.
   - Leave `SongTitle.textFromLyricWords` as it is. It capitalizes the first letter after opening punctuation, which `CAPITALIZED_START` does not.
2. Replace the public `forTempo(Tempo, Font)` with two public factories, `forSongTempo(Tempo tempo, Font font)` and `forTempoChange(Tempo tempo, Font font)`. Both delegate to one private method that takes the tempo, a `LetterCase` and the font. That method applies the letter case to `tempo.marking().description()` once, before the `switch`, and both arms, `TempoMarking.Metronome` and `TempoMarking.TextOnly`, draw that result: neither arm reads a description from its pattern variable. `forSongTempo` passes `LetterCase.CAPITALIZED_START`, and `forTempoChange` passes `LetterCase.LOWER`. Leave no public factory that takes a `LetterCase` or draws a description as typed, so that no caller can skip the rule. Write no letter-case code in `MetronomeContent`.
3. State in the Javadoc of each factory the letter case that it draws, with a `{@link}` to its `LetterCase` constant. Keep the existing `@param font sized in document pixels`.
4. For `TempoMarking.Metronome`, append in this order: the description, when it is not empty; the note and its dot; the equals sign; the number. The number is the last item, a string of digits only. For `TempoMarking.TextOnly`, append the description only.
5. Separate the description from the note by the width of two spaces in the annotation font. Include that space in the description's `CollisionRegion`, so that no gap between two regions lets another mark nest inside the tempo mark. The drawn `TextItem` holds no trailing space. A `TextOnly` mark and a mark with no description reserve no such space.
6. Keep `appendTextAfterEquals` for the number, so that the gap on the two sides of the equals sign stays equal, in every tempo mark and beat change.
7. Delete `bpmWithDescription`, `X_HEIGHT_LETTER` and the whole `EqualsSign` record, with the `EqualsSign` parameters. The equals sign stands between a note and digits, or between two notes, so it always has the font's own placement on the text baseline. Put no field in `Builder` for the sign:
   - `noteOriginYSs(NoteValue, BBox)` calls `ReferenceInk.from(EQUALS_STR, font).centerYSs()` in its branch for a note without a stem, the only place that needs the center of the sign.
   - `appendEquals()` calls `TextMeasurement.inkBounds(EQUALS_STR, font)` once, into a local variable, and reads the width and the left bearing from it. Then inline `leftBearingSs` into `appendTextAfterEquals`, its only other caller.
   - Give `Builder` one private method that adds a `TextItem` on the text baseline, and make `appendEquals` and `appendText` add their item through it, so that no text item can have another baseline.
8. Correct the contract of `regions()`:
   - Rewrite the last `@invariant`: the region of a piece of text is the font's line box on the one text baseline that the description, the equals sign and the number share. Delete the clauses about an equals sign that stands elsewhere.
   - Add an `@invariant`: from the start of the first region to the end of the last, no horizontal gap lies between regions, so no other mark nests inside the mark.
   - Correct the comment about separate items in the tempo factory, or delete it.
9. Run `ide_optimize_imports` on each Java file you changed.

## ✅ Phase 2: Apply the factories, write order and locale fix

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — applies decided signatures and a decided order

### Tasks

Read `.claude/rules/ide.md` first.

1. In `src/main/java/songscribe/layout/stacking/SystemStacker.java`, `stackTempoMark()` calls `MetronomeContent.forSongTempo(song.getTempo(), annotationFont())`, and the `TempoChangeAttachment` case of `stackMetronomeAttachment` calls `MetronomeContent.forTempoChange(tempoChangeAttachment.getTempo(), font)`. The font stays `FontKey.ANNOTATION` for both.
2. In `src/main/java/songscribe/io/musicxml/DirectionBuilder.java`, `buildTempoDirection` adds the `<words>` direction type, when the description is not empty, before the `<metronome>` direction type, so that another program that opens the file shows the same order. Write `tempo.marking().description()` unchanged: the letter case applies to the score only. Do not change the reader: `DirectionContent.of` finds each element in either order, so older files still open.
3. Pass `Locale.ROOT` to the three letter-case calls that parse text with the default locale, which turn `i` and `I` into other letters in a Turkish locale. These parse text and do not show it, so they do not use `LetterCase`. Add no test for the locale.
   - `src/main/java/songscribe/font/InstalledFonts.java`, `findClosestSourceSans3Font`: `toLowerCase()`.
   - `src/main/java/songscribe/font/FontDescription.java`, `parseStyle`: `toLowerCase()`.
   - `src/main/java/songscribe/io/TempoIO.java`, `resolveTempoDuration`: `toUpperCase()`.

## ✅ Phase 3: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — rewrites one geometry test class with some local judgment

### Tasks

Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md` first. These are in `src/test/java/songscribe/layout/MetronomeContentTest.java`, except where a task names another file. Do not change production code to suit a test.

1. Replace the calls to the deleted `MetronomeContent.forTempo` with `forTempoChange` in `tempoContent` and in the `textOnly` row of `marks()`.
2. Delete `testEqualsSignIsCenteredOnTheXHeightOfADescription` and `testEqualsSignStandsOnTheTextBaselineWithoutADescription`. The test of the text regions, over `marks()`, asserts that every text item stands on one baseline.
3. Add a test, over every `BeatUnit`, that a tempo with a description draws the description, the note, the equals sign and the number from left to right.
4. Add one parameterized test over `marks()` for the `@invariant` of `MetronomeContent.regions()` that no horizontal gap lies between regions: each region after the first starts at or before the end of the region in front of it, within `TOLERANCE_SS`. Regions can overlap, because the number moves back by the left bearing of its first digit.
5. Create `src/test/java/songscribe/util/LetterCaseTest.java`, with the file header from `file-header.txt` and one parameterized test of `CAPITALIZED_START`, whose rows are the text as given and the text as returned: `very slow` to `Very slow`, `Very Slow` unchanged, `(slowly)` unchanged, `""` unchanged, and U+10428 (Deseret small long I) to U+10400. Add no test of `LOWER`, which is one call to the JDK.
6. Correct the class Javadoc: the description comes before the metronome, a note with a stem stands on the text baseline, and a whole note is centered on the equals sign. Delete the sentence about where the equals sign stands.
7. Run `ide_optimize_imports` on each Java file you changed.

## ✅ Phase 4: Compile and test gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — runs the project scripts, fixes what they report, and judges rendered differences

### Tasks

1. Run `./scripts/compile.sh --test`, with no pipe. It must report SUCCESS.
2. Run `./scripts/test.sh LetterCaseTest MetronomeContentTest MovedMarkHeightTest KeySignatureClearanceTest DisplacedLayoutTest MusicXmlTempoReadTest MusicXmlSchemaTest UnstorableCharacterRoundTripTest InstalledFontsTest FontDescriptionTest TempoIOTest`, with no pipe, and add any test class that Phase 3 changed. All must pass. When a test fails, correct the cause; do not weaken the test.
3. Run `./scripts/compare-rendering.sh <base>`, where `<base>` is the last commit before Phase 1 (`git log` shows it; it is `HEAD` when no phase is committed). Exit status 1 is expected, and 2 means that the comparison did not run. Examine each image that differs, in `build/compare-rendering/base` and `build/compare-rendering/current`. Each difference must be a tempo mark with a description, or a mark that moved because of one. A beat change or a tempo with no description that looks different in itself is a defect: correct it.
4. Run no e2e test: no e2e step reads the order or the letter case of a drawn tempo mark.

## ✅ Phase 5: Tests of what a tempo mark shows

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — adds tests to one class and one promise to a class Javadoc

### Tasks

These are in `MetronomeContentTest`. They need no picture of the score, because `MetronomeContent.items()` returns each text and note with its position.

1. State in the class Javadoc of `MetronomeContent` what a tempo mark shows with a description, without one, and as text only, and that two spaces of the font follow the description.
2. Add one parameterized test of the parts that a mark draws, in order. Its rows are `forSongTempo` and `forTempoChange`, each with a description, without one, and as text only.
3. Add a test, over every `BeatUnit`, that the space between the description and the note is two spaces of the font.
4. Run `./scripts/test.sh MetronomeContentTest TempoSectionTest MusicXmlTempoReadTest`. `TempoSectionTest` checks that the dialog gives back the text as typed.
