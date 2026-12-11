# Design pass 11 — step 2 build: tempo and beat types

Working directory: `/Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-11`.
Paths are relative to `src/main/java/songscribe/` unless they start with `src/test` or `plans/`.

Every phase: read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring,
with Serena's `jet_brains_*` tools. Never compile outside the gate phase. Never commit. At the end
of each phase, snapshot with one Bash call:

```bash
git add -A && git stash store -m "design pass 11: step 2 build phase N" "$(git stash create)"
```

The decisions this plan builds are the **Decision:** lines in
`plans/design-pass-11/findings-1-2.md`. Where a task and a Decision line disagree, the Decision
line binds; stop and report.

These are not in this plan, and no phase builds them: how the model refuses a note that holds both
a tempo change and a beat change; how it refuses a speed below the floor; the commands that the
editor disables; the load refusals for both; and the move of the tempo-marking file conversion
(`TempoMarking.fromFile`, `TempoMarking.FromFile`) to `songscribe.io`. Step 3 of the pass builds
them. `TempoMarking.fromFile` and `FromFile` stay where they are in this plan.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [New tempo types in dom](#-phase-1-new-tempo-types-in-dom) | ✅ Complete | — |
| 2 | [Playback by score position](#-phase-2-playback-by-score-position) | ✅ Complete | — |
| 3 | [Model and UI call sites](#-phase-3-model-and-ui-call-sites) | ✅ Complete | — |
| 4 | [File readers and writer](#-phase-4-file-readers-and-writer) | ✅ Complete | — |
| 5 | [Song tempo mark as a layout slot](#-phase-5-song-tempo-mark-as-a-layout-slot) | ✅ Complete | — |
| 6 | [Gate](#-phase-6-gate) | ✅ Complete | — |
| 7 | [Manual check](#-phase-7-manual-check) | ✅ Complete | — |

## ✅ Phase 1: New tempo types in dom

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new types and the contracts that three packages rely on

### Tasks

1. Read `~/.claude/guides/design.md`, `guides/conventions/contracts.md`, `.claude/rules/java.md`
   and `guides/subsystems/song-tempo.md` before writing any Javadoc.
2. Create `dom/BeatsPerMinute.java`: a value type for the speed a tempo states, in beats of its
   own unit per minute. `MIN = 24` and `MAX = 240` are the range of a tempo, not a limit of a
   control. The constructor refuses a value outside the range with `IllegalArgumentException`.
   Add a static `isInRange(int)` so that a file reader can test a raw value and fail the load as
   corrupt before it constructs one. Accessor `value()` returns the `int`. Class Javadoc states
   the purpose and that the range is the range of a tempo.
3. Rewrite `dom/Tempo.java` as `record Tempo(BeatUnit beat, BeatsPerMinute beatsPerMinute,
   TempoMarking marking) implements Copyable<Tempo>`:
   - `DEFAULT_BPM` becomes a `BeatsPerMinute` with value 120. `DEFAULT_TYPE` is renamed
     `DEFAULT_BEAT`. `DEFAULT_MARKING` and `Tempo()` stay.
   - Replace `realTempo()` with `double quarterNotesPerMinute()`:
     `beatsPerMinute.value() * beat.ticks() / (double) BeatUnit.CROTCHET.ticks()`, with no
     integer division. Remove the import of `songscribe.midi.MidiSequenceBuilder`.
   - `haveSameBeat(Tempo a, Tempo b)`: remove both `@Nullable`s and the null branch. No producer
     gives null: `Song.tempo` is never null, and both producers of a `TEMPO` metadata change pass
     non-null values.
4. Change `dom/TempoMarking.java`: give `Metronome` a compact constructor that strips
   `description`, and make `TextOnly`'s compact constructor strip `description` before its blank
   check. Do not change `fromFile` or `FromFile`.
5. Add `double applyTo(double quarterNotesPerMinute)` to `dom/BeatChange.java`. Its contract: a
   beat change says that the old `duration` now lasts as long as the new `beat`, so the speed
   after it is the speed before it × `beat.ticks()` / `duration.ticks()`. State the worked
   example in the Javadoc: dotted crotchet = 80 is 120 quarter notes per minute, and after
   "dotted crotchet = crotchet" the speed is 80. Keep the components `duration` and `beat`, and
   add a class Javadoc that states what each component means.
6. Add `public static final int SLOWEST_TEMPO_PERCENT = 50` to `midi/PlaybackSettings.java`.
   In `midi/MidiEventFactory.java`, add `MAX_MICROSECONDS_PER_QUARTER = 0xFFFFFF`, the largest
   value that the three bytes of a MIDI SET_TEMPO message hold.
7. Write the contract of `dom/TempoMap.java` before its body. `TempoMap` is an immutable map of
   what is in force at each element of one song, built by `static TempoMap of(Song song)` in one
   forward pass over every element in score order. Queries, each by `ElementLocation`, each
   answering for the element including its own marks:
   - `BeatUnit beatAt(ElementLocation)`: the beat that beams and tuplets count in. A tempo change
     defines its `beat()`; a beat change defines its `beat()`. Before any mark, the song tempo's
     beat.
   - `double quarterNotesPerMinuteAt(ElementLocation)`: the speed. A tempo change sets it to its
     own `quarterNotesPerMinute()`; a beat change applies `BeatChange.applyTo` to the speed
     before the element. Before any mark, the song tempo's speed.
   - `boolean isBarrier(ElementLocation)`: whether the element changes the beat, that is, whether
     `beatAt` differs from the beat before the element. A beat change whose `beat` equals the beat
     before it is not a barrier.
   - `boolean speedChangesAt(ElementLocation)`: whether the speed at the element differs from the
     speed before it.
   - `public static final double MIN_QUARTER_NOTES_PER_MINUTE`, the floor: the slowest speed
     whose playback at `PlaybackSettings.SLOWEST_TEMPO_PERCENT` still fits
     `MidiEventFactory.MAX_MICROSECONDS_PER_QUARTER`. Derive it from those two constants and
     the microseconds in a minute; write the derivation as a comment.
   - The class Javadoc states that a map answers for the song as it was when the map was built,
     so a caller builds one for a run and never keeps one across an edit.
   - State no clause for an element that holds both a tempo change and a beat change. Step 3
     makes that state impossible.
8. Implement `TempoMap`. Store the answers in per-line arrays indexed by element index. Read the
   two marks with `StaffElement.findAttachment(AttachmentKind.TEMPO_CHANGE)` and
   `findAttachment(AttachmentKind.BEAT_CHANGE)`. Where an element holds both, apply the tempo
   change and then the beat change, and write no comment that presents this as a rule.

## ✅ Phase 2: Playback by score position

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — rewrites how the speed travels through three classes with a repeat path

### Tasks

1. Read `midi/MidiSequenceBuilder.java`, `midi/LineTrackBuilder.java` (every `addToTrack`
   overload), `midi/TrackPosition.java` and `midi/MidiEventFactory.java` whole before you edit.
   `dom/TempoMap.java` exists: `TempoMap.of(Song)`, `quarterNotesPerMinuteAt(ElementLocation)`
   and `speedChangesAt(ElementLocation)`.
2. Change `MidiEventFactory.addTempoEvent` so the speed arrives as `double quarterNotesPerMinute`
   and the percentage as `int`. Compute `MICROSECONDS_PER_MINUTE * PERCENT /
   (quarterNotesPerMinute * tempoChangePercent)` in `double` and round once, with `Math.round`.
   Delete the overload that takes a `Tempo`. Do not clamp: the floor in `TempoMap` keeps every
   legal song inside `MAX_MICROSECONDS_PER_QUARTER`.
3. Rewrite the speed in playback so it comes from the score position:
   - `MidiSequenceBuilder` builds one `TempoMap` for each sequence it builds.
   - `buildFromNoteToEnd(int, int)` becomes `buildFromNoteToEnd(ElementLocation start)`; update
     its callers.
   - The first tempo event of a sequence is the speed at the start location.
   - `LineTrackBuilder.addToTrack` sends a tempo event at an element where
     `speedChangesAt` is true, with `quarterNotesPerMinuteAt` of that element. It no longer
     carries a `Tempo`: remove the `Tempo initialTempo` parameter from every overload.
   - `TrackPosition` holds only `ticks`. If a record of one component is all that is left, replace
     it with the `int`.
   - In `buildSequenceWithRepeats`, at every jump back, send a tempo event with the speed at the
     section-start location, so the repeat starts at the speed written there.
   - In `addLineSkippingFirstEndings`, apply the same rule where playback skips to a later
     element: the speed at the element it lands on.
4. Update `src/test/java/songscribe/midi/MidiTieTest.java`, `MidiRepeatTest.java` and the helper
   `MidiSequences` only where a signature change breaks them. Add no test.

## ✅ Phase 3: Model and UI call sites

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — call-site updates whose shape phase 1 decided

### Tasks

1. Delete `dom/TempoResolver.java`, the field `Song.tempoResolver`, and `Song.getTempoAt` and
   `Song.beatUnitAt`, with `ide_refactor_safe_delete`. Their callers move to `TempoMap` in the
   tasks below.
2. `dom/Tuplet.java`, `Tuplet.Site.at(Line, ElementRange)`: get the beat with
   `TempoMap.of(line.getSong()).beatAt(new ElementLocation(line.index(), range.begin()))`. Update
   the `{@link Song#beatUnitAt}` in `Tuplet.Site`'s Javadoc to name `TempoMap`.
3. `dom/TupletValidator.java`:
   - `sitesFrom`: build one `TempoMap` for the call, and take each site's beat from `beatAt` of
     the anchor's location. Delete the `runningBeat` local and the fold over
     `TempoResolver.beatDefinedAt`.
   - `measure(Tuplet.Site)` builds one `TempoMap` for the song of `site.line()`, and passes it and
     the line index to `SpanMeasure`.
   - `SpanMeasure.add`: when `index != span.begin()` and `tempoMap.isBarrier(location)`, add
     `PlacementFault.BEAT_BARRIER`. Delete the `runningBeat` field and the fold.
   - Update the class Javadoc sentence that names `Song#beatUnitAt`.
4. `ui/component/ScoreViewController.redefinesBeat`: keep the call to `Tempo.haveSameBeat`.
5. `ui/dialog/TempoSection.java`: the spinner model takes `BeatsPerMinute.MIN`, `MAX` and
   `Tempo.DEFAULT_BPM.value()`; delete `BPM_MIN` and `BPM_MAX`. `setTempo` reads `beat()` and
   `beatsPerMinute().value()`; `getTempo` builds `new Tempo(tempoType.get(), new
   BeatsPerMinute(visibleTempo.get().intValue()), marking)`. Rename the two `Property` fields to
   `beat` and `beatsPerMinute`. Update the class Javadoc's links to `Tempo#beat()` and
   `Tempo#quarterNotesPerMinute()`.
6. `layout/MetronomeContent.forTempo`: read `tempo.beat()` and `tempo.beatsPerMinute().value()`.
7. `message/notification/TempoDidChangeNotification.java`: replace the constructor's `@param`
   with one that states only what the tempo is, the song's tempo to become. `Tempo` is immutable.
8. Fix every other production call site of the renamed `Tempo` members (`visibleTempo`,
   `tempoType`, `realTempo`, `DEFAULT_TYPE`) that phases 2 and 4 do not own: find them with
   `jet_brains_find_referencing_symbols` on each member.
9. Update the test fixtures that build a `Tempo` or call a deleted member:
   `src/test/java/songscribe/dom/SongFactory.java` (`DOTTED_BEAT_TEMPO`),
   `dom/AttachmentCase.java`, `ui/dialog/AttachmentDialogControllerTest.java`,
   `ui/dialog/TempoSectionTest.java`, `ui/dialog/SongSettingsControllerTest.java`,
   `dom/TupletValidatorTest.java` and `ui/clipboard/PasteSpanReconciliationTest.java`. Add no test.

## ✅ Phase 4: File readers and writer

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — conversions at the file boundary whose shape phase 1 decided

### Tasks

1. `io/musicxml/MeasureMapper.buildTempo`: after `MusicXmlUnits.parseIntOrThrow`, fail the load
   when `!BeatsPerMinute.isInRange(value)`, with `DocumentValidation.corrupt(LOG, ...)`, which
   returns the `SAXException` to throw. Build the `Tempo` with `new BeatsPerMinute(value)`.
2. `io/TempoIO.java`, `TempoReader`: the field `visibleTempo` becomes `int beatsPerMinute`,
   initialized from `Tempo.DEFAULT_BPM.value()`. Parse with `Integer.parseInt` inside a
   `try`, and on `NumberFormatException` or an out-of-range value throw
   `DocumentValidation.corrupt(LOG, ...)`. `tempoType` becomes `beat`, initialized from
   `Tempo.DEFAULT_BEAT`.
3. `io/StaffElementIO.java`: at the v2.5 beat-change path (`BeatUnit.valueOf(duration)`,
   `BeatUnit.valueOf(beat)`) and at the legacy path (`BeatChange.fromLegacyName(str)`), catch
   `IllegalArgumentException` and throw `DocumentValidation.corrupt(LOG, ...)` instead. Check
   that the enclosing methods can throw `SAXException`; where one cannot, report and stop.
4. `io/musicxml/BuildContext.java`: add a component `TempoMap tempoMap`.
   `io/musicxml/ScorePartwiseBuilder.java` builds it with `TempoMap.of(song)` where it builds the
   context.
5. `io/musicxml/DirectionBuilder.java`:
   - `buildTempoDirection`: write `<sound tempo>` from `tempo.quarterNotesPerMinute()` as a
     `BigDecimal`, and `<per-minute>` from `tempo.beatsPerMinute().value()`; read the beat unit
     from `tempo.beat()`.
   - `buildElementMetricModulationDirection(BuildContext, StaffElement)` takes the element's
     `ElementLocation` too, and gives the direction a `<sound tempo>` with
     `context.tempoMap().quarterNotesPerMinuteAt(location)`.
   - `io/musicxml/MeasureBuilder.appendElementContent` passes
     `new ElementLocation(line.index(), elementIndex)`.
6. Update `src/test/java/songscribe/io/TempoIOTest.java` and
   `io/musicxml/MusicXmlTempoReadTest.java` only where a signature change breaks them. Add no
   test.

## ✅ Phase 5: Song tempo mark as a layout slot

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — the slot's shape is decided; the rest is deletion and call-site updates

### Tasks

1. `layout/DecorationLayouts.java`: add a field for the song tempo mark's typeset, with
   `Builder.putSongTempoMark(DecorationLayout.Typeset)` and a `@Nullable` getter
   `songTempoMark()`. The slot is outside the `typesets` table, so `Builder.applyUserOffsets`
   never shifts it. Its Javadoc: `null` on every line that draws no song tempo mark.
2. `layout/stacking/SystemStacker.stackTempoMark`: put the typeset with `putSongTempoMark`.
3. `ui/renderer/SongTempoMarkRenderer.java`: it no longer implements
   `ElementRenderer<SongTempoMark>`. Give it `render(LineInvariants invariants, Graphics2D g2)`,
   which reads `decorationLayouts().songTempoMark()` and draws nothing when it is `null`.
   `ui/component/score/LineRenderer.renderSongTempoMark` calls it with no element.
4. Delete `Song.tempoMarkElement`, `Song.getTempoMarkElement()` and `dom/SongTempoMark.java`
   with `ide_refactor_safe_delete`.
5. `dom/LineElement.java`: remove `{@link SongTempoMark}` from the class Javadoc, so the sentence
   names only `Attribution` as the song-level element.

## ✅ Phase 6: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs commands and fixes what they report

### Tasks

1. Run `ide_optimize_imports` on every Java file that `git status` lists as changed.
2. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause.
3. Run `./scripts/test.sh TempoMarkingTest TupletValidatorTest PasteSpanReconciliationTest
   TempoSectionTest AttachmentDialogControllerTest SongSettingsControllerTest TempoIOTest
   MusicXmlTempoReadTest MidiTieTest MidiRepeatTest`. It must be green. Fix each failure at its
   cause; never assume a failure is pre-existing.
4. Snapshot. In `plans/design-pass-11/record.md`, step 2's *Notes* cell: replace its text with
   "Build done to the gate; phase 7 is the user's manual check."

## ✅ Phase 7: Manual check

**Status:** Complete  <br>
**Recommended model/effort:** Haiku, low — asks the user and records the answer

### Tasks

1. Ask the user to run `./scripts/run.sh` and check, then report what they see:
   - the song's tempo mark draws at the right of the first line's staff header, as before;
   - the tempo spinner in Song Settings and in the tempo-change dialog runs from 24 to 240;
   - a song at dotted crotchet = 80 with a beat change "dotted crotchet = crotchet" plays the
     crotchet after the change at 80 per minute, not at 120;
   - with repeats on, a repeated section that holds a tempo change starts again at the speed
     written at its start.
2. Record each check that fails in `plans/design-pass-11/record.md`, step 2's *Notes* cell, and
   stop. When all pass, mark step 2's row ✅ and its *Notes* cell empty.
3. Commit step 2 with `/commit`, naming design pass 11 and step 2. The commit takes every
   file the step changed, `plans/design-pass-11/` included.
