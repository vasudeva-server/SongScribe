# Design pass 11 — steps 1 and 2: inventory and class design

Target: register row 11, _Tempo and beat_. Paths are under `src/main/java/songscribe/` unless they start with `src/test`.

## What it found

### The types

`dom/Tempo.java` — `record Tempo(int visibleTempo, BeatUnit tempoType, TempoMarking marking) implements Copyable<Tempo>`.

- `visibleTempo` is a bare `int` with no range. Its producers:
  
  - `ui/dialog/TempoSection.getTempo` (`TempoSection.java:186`), from a spinner bounded by `BPM_MIN = 40` and `BPM_MAX = 220` (`TempoSection.java:71-72`).
  - `io/musicxml/MeasureMapper.buildTempo` (`MeasureMapper.java:850`), from `MusicXmlUnits.parseIntOrThrow` (`:868`) on `<per-minute>`. Any `int` parses, including `0` and negative values.
  - `io/TempoIO.TempoReader` (legacy, `TempoIO.java:67`, `Integer.parseInt` on `XML_VISIBLE_TEMPO`). Any `int` parses.
  - `Tempo()` → `DEFAULT_BPM = 120`.
- The consumer that a bad value breaks: `midi/MidiEventFactory.addTempoEvent(Track, int, Tempo, int)` (`MidiEventFactory.java:48-55`) passes `realTempo() * tempoChangePercent / PERCENT` to `addTempoEvent(Track, int, int)`, which computes `MICROSECONDS_PER_MINUTE / quarterNoteBpm`. A `visibleTempo` of `0`, or one small enough that `realTempo()` truncates to `0`, throws `ArithmeticException` at playback. A negative value gives a negative MIDI tempo. The SET_TEMPO message holds 3 bytes, so a very slow tempo overflows it.
- `realTempo()` (`Tempo.java:51`) is the speed in quarter notes per minute: `visibleTempo * tempoType.ticks() / MidiSequenceBuilder.PPQ`, by integer division, so it truncates. For `QUAVER_DOTTED` the factor is ¾, so 41 BPM gives 30, not 30.75. Its callers: `MidiEventFactory.addTempoEvent` (`:54`) and `DirectionBuilder.buildTempoDirection` (`DirectionBuilder.java:80`), which writes it as `<sound tempo>`. The name says "real"; the value is quarter notes per minute.
- `Tempo` imports `midi.MidiSequenceBuilder` for `PPQ`. `BeatUnit` and `NoteValue` also depend on `MidiSequenceBuilder.PPQ` (`NoteValue.java:28`), so the `dom` → `midi` dependency is not this target's alone.
- The component names `visibleTempo` and `tempoType` are the names of the legacy file tags (`XML_VISIBLE_TEMPO`). `TempoResolver` and `TupletValidator` call the same value a "beat" and a `BeatUnit`.
- `copy()` returns `this`. `Copyable` (`util/Copyable.java`) is the bound of the dialog interface, so an immutable type answers `this` by the interface's own contract.
- `haveSameBeat(@Nullable Tempo a, @Nullable Tempo b)` (`Tempo.java:68`). Its one caller is `ScoreViewController.redefinesBeat` (`ui/component/ScoreViewController.java:594-597`), which casts `MetadataChange.oldValue()` and `newValue()` to `Tempo`. A `TEMPO` metadata change is built only by `Song.setTempo` (`Song.java:540`, through `mutateMetadata` with `this.tempo` and the non-null parameter) and `Song.tempoDidChange` (`Song.java:1029`, with `currentTempo = tempo` and the notification's non-null tempo). `Song.tempo` is never null (`Song.java:135`). No producer gives a null, so both `@Nullable`s and the null branch are dead. The nullability comes from `MetadataChange`'s untyped `@Nullable Object` components (`message/mutation/MetadataChange.java:24`).
- `DEFAULT_BPM`, `DEFAULT_TYPE` and `DEFAULT_MARKING` are public. Readers: `TempoIO` (`:67-68`, `:85-86`), `TempoSection` (`:76`), and the test fixture `SongFactory.DOTTED_BEAT_TEMPO` (`src/test/.../dom/SongFactory.java`).

`dom/TempoMarking.java` — `sealed interface TempoMarking` with `record Metronome(String description)` and `record TextOnly(String description)`, plus `record FromFile(TempoMarking marking, boolean repaired)` and `static FromFile fromFile(String description, boolean hideMetronome)`.

- `Metronome.description` uses `""` for "no description" (`TempoMarking.java:37`). Its readers branch on `isEmpty()`: `MetronomeContent.bpmWithDescription` (`layout/MetronomeContent.java`) and `DirectionBuilder.buildTempoDirection` (`DirectionBuilder.java:73`), which writes no `<words>` for `""`.
- `TextOnly`'s compact constructor throws `IllegalArgumentException` on blank text (`TempoMarking.java:51-55`). Producers: `fromFile`, which never passes blank text, and `TempoSection.getTempo` (`TempoSection.java:187-190`), where two bindings keep the checkbox and a blank description apart. The class Javadoc of `TempoSection` says the guard fires only if a binding is wrong.
- Neither record strips its text. `fromFile` strips (`TempoMarking.java:78`). `TempoSection.getTempo` passes the combo text as it is. So `Metronome(" x ")` and `TextOnly(" x ")` exist when the dialog gives padded text. `DirectionBuilder` writes the padded text, and a read strips it.
- `fromFile` and `FromFile` serve only the file readers: `MeasureMapper.buildTempo` (`MeasureMapper.java:871`) and `TempoIO.TempoReader.finishTempo` (`TempoIO.java:120`). Each reader reads `repaired` once, to log a warning. Both readers already hold the two raw values separately and default the description to `""`.
- `FromFile.repaired` is a `boolean` that reports an outcome, not a mode.
- `hideMetronome` is a boolean parameter that states what the file says about the glyph.

`dom/TempoResolver.java` — `final class TempoResolver`, one per `Song` (`Song.java:210`), package-private constructor, holds only the `Song`.

- `getTempoAt(int lineIndex, int noteIndex)` and `beatUnitAt(int lineIndex, int elementIndex)` take two adjacent `int`s that a call site can transpose. Each is reached only through a `Song` delegate of the same signature (`Song.getTempoAt` `:273`, `Song.beatUnitAt` `:277`). `ElementLocation` exists in `dom` for this pair.
  
  - `Song.getTempoAt` has one caller: `MidiSequenceBuilder.buildFromNoteToEnd` (`midi/MidiSequenceBuilder.java:78`).
  - `Song.beatUnitAt` has two: `Tuplet.Site.at` (`dom/Tuplet.java:64`), and `TupletValidator.sitesFrom` (`dom/TupletValidator.java:327`), which holds an `ElementLocation from` and unpacks it to call.
  - The parameter is `noteIndex` in one and `elementIndex` in the other, for the same thing.
- `beatDefinedAt(StaffElement)` (static, `@Nullable BeatUnit`, `:65`) is the precedence rule: a beat change wins over a tempo change on one element. It reads only the element's attachments. Callers: `TempoResolver.beatUnitAt`, `TempoResolver.isBeatChange`, `TupletValidator.sitesFrom` (`:334`) and `TupletValidator.SpanMeasure.add` (`:381`). The null is honestly partial: most elements define no beat.
- `isBeatChange(StaffElement, BeatUnit runningBeat)` (static, `:85`). One caller: `TupletValidator.SpanMeasure.add` (`:377`). A `BeatChangeAttachment` is a barrier whatever its beat; a tempo change is a barrier only when its beat unit differs from `runningBeat`.
- `getTempoAt` walks back for `TEMPO_CHANGE` only. `beatUnitAt` walks back for either kind.
- `walkBackFrom` returns a `Found<T>(value, lineIndex, elementIndex)`. Both callers read only `value()`; `lineIndex` and `elementIndex` are never read.
- `walkBackFrom` has no guard on `elementIndex`. Its callers pass a location that exists.
- `beatUnitAt` is uncached, and its Javadoc says why. `TupletValidator`'s class Javadoc (`:52`) and `Tuplet.Site` (`:54`) carry the beat forward because of the cost of that walk.

`dom/SongTempoMark.java` — `final class SongTempoMark extends LineElement`, empty.

- One instance per `Song` (`Song.java:163`), exposed by `Song.getTempoMarkElement()` (`:411`). Readers: `SystemStacker.stackTempoMark` (`layout/stacking/SystemStacker.java:118`), which uses it as the key of `decorationLayouts().putTypeset`, and `LineRenderer` (`ui/component/score/LineRenderer.java:190`), which passes it to `SongTempoMarkRenderer`. The renderer uses it only as the key of `decorationLayouts().getTypeset`.
- `LineElement` carries `userXOffsetSs` and `userYOffsetSs` with setters. The mark is never selectable and never hit-tested (class Javadoc, and `SongTempoMarkRenderer`'s), so nothing writes its offsets, and they stay `0`. They are read: `stackTempoMark` puts the mark in the typeset table, and `DecorationLayouts.Builder.applyUserOffsets` shifts every entry of that table by its key's offsets (`VerticalStackingCalculator.calculate` runs it after `SystemStacker.stack`). So a call to the public `setUserXOffsetSs` on the mark would move it.
- `Attribution` is the other song-level `LineElement`, and its offset is used (`SystemStacker.java:121-123`).

`dom/BeatChange.java` — `record BeatChange(BeatUnit duration, BeatUnit beat) implements Copyable<BeatChange>`, with no Javadoc.

- Two adjacent `BeatUnit` components that a call site can transpose. Producers: `BeatChangeDialog.gather` (`ui/dialog/BeatChangeDialog.java:97`), `MeasureMapper.buildBeatChange` (`MeasureMapper.java:913`), `StaffElementIO.StaffElementReader.startElement11` (legacy, `io/StaffElementIO.java:366`), `fromLegacyName`, `BeatChangeDialog.DEFAULT_BEAT_CHANGE` (`:56-57`), and the tests `AttachmentCase` and `AttachmentDialogControllerTest`.
- Meaning, from the readers: `duration` is the note value on the left of the "=", and `beat` is the beat after the change. `TempoResolver.beatDefinedAt` reads only `beat()`. `MetronomeContent.forBeatChange` draws `duration`, "=", `beat`. `DirectionBuilder` writes them as the first and the second `<metronome-note>`.
- `duration == beat` is accepted. A legacy name maps to `QUAVER = QUAVER` (`BeatChange.java:36-37`).
- `fromLegacyName(String)` (`:34`) has one caller, the legacy reader (`StaffElementIO.applyElementTag`, `io/StaffElementIO.java:503`). It lives in `dom` and holds legacy file spellings. Its `default` branch throws `IllegalArgumentException`, not a `DocumentValidation.corrupt` exception. The v2.5 path beside it (`StaffElementIO.java:366`) calls `BeatUnit.valueOf` on file text, which also throws `IllegalArgumentException`.
- `copy()` returns `this`, as for `Tempo`.

### Behavior across the types

- **Playback ignores a beat change.** `LineTrackBuilder.addToTrack` (`midi/LineTrackBuilder.java:193-198`) changes the MIDI tempo only at a `TEMPO_CHANGE`. `Song.getTempoAt` also walks back for `TEMPO_CHANGE` only. So after a metric modulation such as "dotted crotchet = crotchet", playback keeps the quarter-note speed of the last tempo, and the beat that beams and tuplets use changes. Whether a beat change changes the playback speed is a domain question that no file answers.
- **The song tempo has two write routes.** `Song.setTempo` (`Song.java:540`) records through `mutateMetadata`. `Song.tempoDidChange` (`Song.java:1029`), the handler of `TempoDidChangeNotification`, compares, then records through `applyChange(new MetadataChange(...))`. `SongSettingsController.applyTempo` (`ui/dialog/SongSettingsController.java:157`) makes the same equality check before it posts the notification.
- `TempoDidChangeNotification`**'s constructor Javadoc is stale** (`message/notification/TempoDidChangeNotification.java:33-36`): "must be a copy detached from the song's own instance; the receiver copies its values onto the live one". `Tempo` is an immutable record, and `Song.tempoDidChange` assigns the instance.
- `ScoreViewController.redefinesBeat` **casts** the untyped `MetadataChange` values to `Tempo` (`ScoreViewController.java:596`). `MetadataChange` is row 13's.

### `@Nullable`s in the target

| Where | Answer |
| --- | --- |
| `Tempo.haveSameBeat`, both parameters | No producer gives null (above). Dead. |
| `TempoResolver.beatDefinedAt`, return | Honestly partial. |
| `TempoResolver.walkBackFrom`, return | Honestly partial: the walk can reach the start of the song. Both callers answer the song's tempo then. |
| `TempoResolver.BackwardProbe.examine`, return | Honestly partial. |

### Guards in the target

| Guard | Callers that can produce the value |
|---|---|
| `TempoMarking.TextOnly` compact constructor, blank text | None in production: `fromFile` cannot, and `TempoSection`'s two bindings prevent it. |
| `BeatChange.fromLegacyName`, `default` branch | The legacy reader, on a corrupt `.mssw` file. It throws `IllegalArgumentException`, not the reader's corrupt-file exception. |

No guard checks `Tempo.visibleTempo`. A file can give `0` or a negative value (above).

### Methods whose callers rely on a promise the design does not enforce

- `TempoResolver.beatDefinedAt`: the precedence of a beat change over a tempo change on one element. Callers: `beatUnitAt`, `isBeatChange`, `TupletValidator.sitesFrom`, `TupletValidator.SpanMeasure.add`.
- `TempoResolver.isBeatChange`: a beat change is always a barrier, and a tempo change is a barrier only when its beat differs. Caller: `TupletValidator.SpanMeasure.add`.
- `TempoResolver.beatUnitAt` / `Song.beatUnitAt`: the beat in force at an element, including the element's own definition. Callers: `Tuplet.Site.at`, `TupletValidator.sitesFrom`.
- `TempoResolver.getTempoAt` / `Song.getTempoAt`: the tempo in force at an element, from tempo changes only. Caller: `MidiSequenceBuilder.buildFromNoteToEnd`.
- `TempoMarking.fromFile`: the repair of the pair that draws nothing, and the strip. Callers: `MeasureMapper.buildTempo`, `TempoIO.TempoReader.finishTempo`.
- `Tempo.realTempo`: quarter notes per minute. Callers: `MidiEventFactory.addTempoEvent`, `DirectionBuilder.buildTempoDirection`.

### Methods a test derives from

- `TempoMarking.fromFile` — `TempoMarkingTest.testFromFileStatesTheMarkingAndWhetherItRepairedThePair` and `testFromFileCasesReachEveryKindOfMarking`.
- `TempoMarking.TextOnly` constructor — `TempoMarkingTest.testTextOnlyRefusesBlankText`.

### Tests

| Class | Cases | What it covers |
|---|---|---|
| `src/test/java/songscribe/dom/TempoMarkingTest.java` (target) | 3 methods, 11 cases: a 7-row table over `fromFile`, an exhaustiveness check that the table reaches every permitted subclass, and 3 blank strings into `TextOnly` | `fromFile`'s domain; the `TextOnly` guard. |

Tests outside the target that build or read these types:

| Class | Owner row | What it covers here |
|---|---|---|
| `src/test/java/songscribe/io/TempoIOTest.java` | 17 (legacy, skipped) | The legacy reader's use of `fromFile`. |
| `src/test/java/songscribe/io/musicxml/MusicXmlTempoReadTest.java` | 16 | The MusicXML reader's use of `fromFile`. |
| `src/test/java/songscribe/ui/dialog/TempoSectionTest.java` | 23 | `TempoSection` round trip of a `Tempo`. |
| `src/test/java/songscribe/ui/dialog/AttachmentDialogControllerTest.java` | 23 | Builds `Tempo` and `BeatChange` values. |
| `src/test/java/songscribe/ui/dialog/SongSettingsControllerTest.java` | 23 | One undo step for a tempo edit. |
| `src/test/java/songscribe/dom/AttachmentCase.java` | 10 | Fixtures. |

No test covers `TempoResolver`, `Tempo.realTempo`, `Tempo.haveSameBeat` or `BeatChange`.

### Guides

- `guides/subsystems/song-tempo.md` — membership and one rule: the command that adds a tempo change on the song's first element is unavailable, and the model tracks no first element. It does not list `BeatChange` or `BeatChangeAttachment`.
- No guide states the tuplet beat barrier that `TempoResolver.isBeatChange` serves, or the precedence rule of `beatDefinedAt`. `song-tempo.md` is the only guide that names `TempoResolver`.

## What needs deciding

Each item is decided on its own. Items 1 to 5 are the architecture gate for "what is in force at an element"; item 1 is the question the others turn on.

### The architecture gate: what is in force at an element

**Summary.** Two things run along the song: the tempo that playback uses, and the beat that beams and tuplets count in. `TempoResolver` answers both by a backward walk (`TempoResolver.java:36-58`). Three other walkers carry the same state forward by hand: `TupletValidator.sitesFrom` (`TupletValidator.java:334-338`), `TupletValidator.SpanMeasure.add` (`:377-385`) and `LineTrackBuilder.addToTrack` (`midi/LineTrackBuilder.java:193-198`). The rule for what one element does to the running beat is two static methods on `TempoResolver` (`:65`, `:85`) that hold no song. No type states what a `BeatChange` means for speed, and the code disagrees with itself only if the answer to item 1 is "it changes the speed".

- **Boundaries and ownership.** `Song` owns the one `TempoResolver` and is the only route to it. `TupletValidator` and `Tuplet` (row 7) and `MidiSequenceBuilder` (row 27) consume it.
- **Variation axes.** What a tempo draws (`TempoMarking`, two shapes). What an element says about the beat (a tempo change, a beat change, both, neither).
- **Types carrying invariants.** Proposed: `RunningBeat` carries the precedence rule and the barrier rule (item 2); `ElementLocation` carries the address (item 3).

Today:

```
Song ──owns──> TempoResolver ── getTempoAt(int, int)  : Tempo      <── MidiSequenceBuilder
                             ── beatUnitAt(int, int)  : BeatUnit   <── Tuplet.Site.at, TupletValidator.sitesFrom
                             ── static beatDefinedAt(StaffElement) <── sitesFrom, SpanMeasure.add  (each folds by hand)
                             ── static isBeatChange(StaffElement, BeatUnit) <── SpanMeasure.add
LineTrackBuilder.addToTrack ── folds TEMPO_CHANGE by hand, ignores BEAT_CHANGE
```

Proposed, if item 1 is answered "notation only":

```
Song ──owns──> TempoResolver ── tempoAt(ElementLocation) : Tempo
                             ── beatAt(ElementLocation)  : BeatUnit
RunningBeat(BeatUnit) ── beat() : BeatUnit
                      ── advance(StaffElement) : boolean   // was it a barrier; then takes the element's beat
                      <── TupletValidator.sitesFrom, SpanMeasure.add
                      ── static definedBy(StaffElement) : @Nullable BeatUnit   <── TempoResolver's backward walk
```

Proposed, if item 1 is answered "it changes the speed":

```
Song ──owns──> TempoResolver ── pulseAt(ElementLocation) : Pulse
Pulse(BeatUnit beat, double quarterNotesPerMinute) ── advance(StaffElement) : boolean
      <── TupletValidator.sitesFrom, SpanMeasure.add, LineTrackBuilder.addToTrack (row 27)
```

1. **Decision:** A beat change changes the speed. It says that the old `duration` now lasts as long as the new `beat`, so after it the speed in quarter notes per minute is the speed before it × `beat.ticks()` / `duration.ticks()`: ♩. = 80, then ♩. = ♩, gives ♩ = 80. Playback and the MusicXML writer both follow it, and the writer gives a beat-change direction a `<sound tempo>` with the speed in force after the change. A beat change whose `beat` equals the beat in force is not a tuplet barrier. One note never holds both a tempo change and a beat change: the editor disables the command that adds a beat change on a note that has a tempo change, and the command that adds a tempo change on a note that has a beat change, and a file that holds both fails to load as corrupt. No speed in force falls below what MIDI can play at the slowest playback percentage, so no playback overflows MIDI's tempo message: an edit that would cause it is refused, and a file that holds it fails to load as corrupt. How the model refuses both states is step 3's question.
  
  <span id="rd-c1">**What a beat change means for speed**</span>**.** A `BeatChange` reads "`duration` = `beat`", for example "dotted crotchet = crotchet". The model reads only `beat()` (`TempoResolver.java:69`). `duration()` is read only to draw it (`layout/MetronomeContent.java:87`), to write it (`io/musicxml/DirectionBuilder.java:156`) and to fill the dialog (`ui/dialog/BeatChangeDialog.java:91`). Playback changes speed only at a `TEMPO_CHANGE` (`LineTrackBuilder.java:193-198`), and `getTempoAt` walks back for `TEMPO_CHANGE` only (`TempoResolver.java:37-38`). No file says which of these is intended. The question: **does a beat change only name the unit that beams and tuplets count in, or does it also say that the old** `duration` **now lasts as long as the new** `beat`**?**
  
  - **Notation only.**
    
    - The two queries stay two: tempo in force for playback, beat in force for notation. `getTempoAt` and `addToTrack` are right as they are.
    - `duration` is a drawn value that the notator chooses. It is stored because nothing derives it.
    - `duration == beat` is legal ("quaver = quaver" names the beat and nothing else).
    - `isBeatChange` answers `true` for a beat change whose `beat` equals the running beat (`TempoResolver.java:86-88`). That beat change changes nothing a tuplet measures, yet it splits the tuplet. Whether that stays is a domain promise: **→ Step 4.**
    - Buys: no change to playback. Costs: a song with "dotted crotchet = crotchet" and no tempo change plays the new crotchet at the old crotchet's speed, which is not what the drawn mark says to a musician.
  - **It changes the speed.**
    
    - The speed in force is no longer a `Tempo`. After a beat change it is the old quarter-note speed × `beat.ticks()` / `duration.ticks()`, a value no `Tempo` on any element holds. So `getTempoAt` returning `Tempo` (`TempoResolver.java:36`) and `TrackPosition.tempo` (`LineTrackBuilder.addToTrack`) are the wrong type.
    - The correct structure is one in-force value, `Pulse(BeatUnit beat, double quarterNotesPerMinute)` in `dom`, with one fold over both attachment kinds. `TempoResolver` has one query, `pulseAt(ElementLocation)`. `LineTrackBuilder` (row 27) folds the same `Pulse` and emits a MIDI tempo event at a beat change too.
    - `duration` is model state, because the speed depends on it.
    - `duration == beat` leaves the speed as it is and only names the beat. It stays legal, and the legacy name `QUAVER_EQUALS_QUAVER` (`BeatChange.java:36-37`) needs it.
    - "Always a barrier" holds for every beat change that changes the speed.
    - Buys: playback follows the drawn mark. Costs: every existing song with a beat change plays differently after the change than it does today.
2. **Decision:** Shape E. `TempoMap` in `dom` is an immutable map that `TempoMap.of(Song)` builds in one forward pass. It answers, by `ElementLocation`, the beat in force, the speed in force, whether the element is a tuplet barrier, and whether the speed changes there. Every consumer — the tuplet code, playback and the MusicXML writer — builds one for a run and asks it by location; no consumer seeds or folds. The beat and the speed are separate values, and no `Pulse` type exists. Each mark's effect is on its own type: `Tempo.quarterNotesPerMinute()` and `BeatChange.applyTo(double)`. The rule that a mark on a tuplet's anchor does not split it stays in the tuplet code. A repeat starts its section at the speed written there.
  
  <span id="rd-c2">**The rule for one element is a second concept inside** `TempoResolver`</span>**.** `beatDefinedAt` (`TempoResolver.java:65-79`) and `isBeatChange` (`:85-93`) read one element and no song. The song walk (`:36-58`, `:98-122`) is the other concept. The forward fold "if the element defines a beat, it becomes the running beat" is written twice (`TupletValidator.java:334-338`, `:381-385`), and `SpanMeasure.add` keeps "ask the barrier before the element redefines the beat" by statement order and a comment (`:375-377`).
  
  - **A** `RunningBeat` **type in** `dom`**.** A final class that holds the running `BeatUnit`. Members: `RunningBeat(BeatUnit)`, `beat()`, and `advance(StaffElement)`, which answers whether the element is a barrier against the beat before it and then takes the element's beat. `isBeatChange` becomes private to it. `beatDefinedAt` becomes its package-private static `definedBy(StaffElement)`, which `TempoResolver`'s backward walk still passes as its probe (`TempoResolver.java:51`). `TempoResolver` keeps only the backward walk. `sitesFrom` and `SpanMeasure` each hold one `RunningBeat`. Under the second answer to item 1, this type is `Pulse` and `LineTrackBuilder` holds one too.
    
    - Pro: the precedence rule, the barrier rule and their order have one owner, and no walker can apply one without the others.
    - Con: `sitesFrom` needs only the beat, so it discards what `advance` answers (`TupletValidator.java:334-338`). `SpanMeasure.add` discards it too for the anchor (`index != span.begin()`, `:377`).
  - **Keep two static methods; each walker folds by hand.**
    
    - Pro: `sitesFrom` calls only what it uses.
    - Con: the fold stays written at `TupletValidator.java:334-338` and `:381-385`. The order in `SpanMeasure.add` stays a comment. `LineTrackBuilder.addToTrack` already writes the same kind of fold for the tempo (`LineTrackBuilder.java:193-198`), and under the second answer to item 1 it would write this one too.
    - Where the two statics then live is placement: **→ Step 3.**
3. **Decision:** All of it in this pass. `TempoMap`'s queries take an `ElementLocation`, `MidiSequenceBuilder.buildFromNoteToEnd` takes one, and `Tuplet.Site.at` builds one. The `Song` delegates go with `TempoResolver` (item 5).
  
  `ElementLocation` **is the address, not two** `int`**s.** `getTempoAt(int lineIndex, int noteIndex)` (`TempoResolver.java:36`) and `beatUnitAt(int lineIndex, int elementIndex)` (`:50`) take a pair a call site can transpose, under two names for the second one. `TupletValidator.sitesFrom` already holds an `ElementLocation` and unpacks it (`TupletValidator.java:327`). The correct structure: both queries take one `ElementLocation`. That reaches three other rows, and it is proposed whole:
  
  - row 12: the `Song` delegates `getTempoAt` and `beatUnitAt` (`Song.java:273`, `:277`);
  - row 7: `Tuplet.Site.at` (`Tuplet.java:64`) builds the location from `line.index()` and `range.begin()`; `sitesFrom` passes `from`;
  - row 27: `MidiSequenceBuilder.buildFromNoteToEnd(int lineIndex, int startNote)` (`midi/MidiSequenceBuilder.java:77`) is the same pair one layer out.
  
  To decide: <span id="rd-c3">execute all of it in this pass</span>, or change the target's two methods and the `Song` delegates now and tag `buildFromNoteToEnd`'s own signature to row 27. No real downside to the structure itself.
4. **Decision:** Superseded by item 2: `TempoResolver` is deleted, and `Found` and `BackwardProbe` with it.
  
  <span id="rd-c4">`Found` **dissolves**</span>**.** `walkBackFrom` returns `Found<T>(value, lineIndex, elementIndex)` (`TempoResolver.java:124`). Both callers read only `value()` (`:44`, `:54`). The correct structure: `walkBackFrom` returns `@Nullable T`, and `Found` is deleted. No real downside. Under the second answer to item 1 the walk has one caller and one probe, so `BackwardProbe` (`:126-129`) dissolves into the walk as well. Under the first answer it has two probes and stays.
5. **Decision:** Superseded by item 2: `TempoResolver`, `Song.getTempoAt` and `Song.beatUnitAt` are deleted, and `TempoMap` replaces them. No caller keeps a map across an edit, so a backward query beside the map would compute the same answer twice. The row 12 tag is withdrawn.
  
  `TempoResolver` **stays a type of its own, reached through** `Song`**.** It holds only the `Song` (`TempoResolver.java:30`), and every caller reaches it through a `Song` delegate of the same signature. This pass does not merge it into `Song` and does not expose it from `Song`. Which of those is right is a question about `Song`'s surface: **→ Row 12.**

### Tempo

6. **Decision:** A `BeatsPerMinute` value type in `dom`, whose range 24 to 240 is the range of a tempo. A file outside it fails to load as corrupt. `TempoSection`'s spinner takes its bounds from `BeatsPerMinute`, and `BPM_MIN` and `BPM_MAX` are deleted.
  
  **Beats per minute has no type, and nothing owns its range.** `Tempo.visibleTempo` is an `int`. The dialog gives 40 to 220 (`ui/dialog/TempoSection.java:71-72`). The MusicXML reader gives any `int` (`io/musicxml/MeasureMapper.java:868`). `MidiEventFactory.addTempoEvent` divides by the speed derived from it (`midi/MidiEventFactory.java:48-55`), so a file with `0` throws `ArithmeticException` at playback, not at load.
  
  Which type owns the range:
  
  - <span id="rd-c5">**A** `BeatsPerMinute` **value type in** `dom`,</span> with `MIN` and `MAX` and a constructor that refuses a value outside them. `Tempo` holds one, as the component `beatsPerMinute`. `MeasureMapper.buildTempo` converts `<per-minute>` into it and fails the load as corrupt when it cannot. `TempoSection`'s spinner takes its bounds from `MIN` and `MAX`, and `BPM_MIN`/`BPM_MAX` are deleted. The `int` comes out only where it is drawn (`MetronomeContent.java:107`) and written (`DirectionBuilder.java:111`).
    
    - No real downside.
  - `Tempo`**'s compact constructor checks the range**, and `Tempo` holds `MIN_BPM` and `MAX_BPM`. The component is `int beatsPerMinute`.
    
    - Con: `visibleTempo()` stays an `int` beside `realTempo()`, also an `int`. They are two speeds in two units, and `MidiEventFactory.addTempoEvent(Track, int, int)` takes the second by position. A caller that passes `visibleTempo()` there compiles.
  
  The question inside either: **is 40 to 220 the range of a tempo, or only the range of the spinner?**
  
  - <span id="rd-c6">**The range of a tempo**</span>**.** `MIN` is 40 and `MAX` is 220. A file outside them does not open. That holds only if no SongScribe version ever wrote a value outside them; I cannot tell that from the code.
  - **Only the spinner's.** The domain range is what playback can carry, and `TempoSection` keeps 40 and 220 as its own limits. A MIDI tempo holds 3 bytes, so the quarter-note speed must be at least 4. For the shortest unit, `QUAVER`, that is 8 beats per minute at 100% playback speed. The upper bound is then a number the user states.
7. **Decision:** As proposed. `MidiEventFactory.addTempoEvent` changes in this pass, not in row 27.
  
  **The quarter-note speed truncates.** `Tempo.realTempo()` (`Tempo.java:51-53`) divides `int`s, so a dotted quaver at 41 gives 30, not 30.75, and a quaver at an odd speed loses a half. `MidiEventFactory.addTempoEvent` truncates again after the playback percentage (`MidiEventFactory.java:54`). The Javadoc of `realTempo` promises that "playback runs at the written tempo whatever unit it counts", so this is a defect. The value is also why `Tempo` imports `midi.MidiSequenceBuilder`.
  
  The correct structure: <span id="rd-c7">`Tempo.quarterNotesPerMinute()` answers the exact value as a `double`</span>: beats per minute × `beat.ticks()` / `BeatUnit.CROTCHET.ticks()`. `Tempo` no longer imports `midi`. `DirectionBuilder.buildTempoDirection` (`DirectionBuilder.java:80`) writes it as the decimal that `<sound tempo>` already is. `MidiEventFactory.addTempoEvent` applies the percentage to the `double` and rounds once, when it computes the microseconds. Under the second answer to item 1 this value is the speed that `Pulse` holds. No real downside.
  
  `MidiEventFactory` is row 27's. To decide: <span id="rd-c8">change `addTempoEvent` in this pass</span>, or tag its half to row 27. If it is tagged, playback keeps one of the two truncations until row 27.
8. **Decision:** As proposed: `Tempo(BeatUnit beat, BeatsPerMinute beatsPerMinute, TempoMarking marking)`.
  
  <span id="rd-c9">`Tempo`**'s components are named for the legacy file tags**</span>**.** `visibleTempo` and `tempoType` are `XML_VISIBLE_TEMPO` and `XML_TEMPO_TYPE` (`io/TempoIO.java`). Every reader of `tempoType()` calls the value a beat (`TempoResolver.java:57`, `:75`; `Tempo.haveSameBeat`, `Tempo.java:77`; `TempoSection`'s class Javadoc). The correct structure: `Tempo(BeatUnit beat, BeatsPerMinute beatsPerMinute, TempoMarking marking)`, with the second component's type as item 6 decides. `realTempo` takes the name in item 7. No real downside.

### `TempoMarking`

9. **Decision:** No `TempoText`. The description stays a `String`, and both records strip it in their constructors.
  
  **A description has no type, and** `""` **stands for "none".** `Metronome.description` is `""` for no description (`TempoMarking.java:36-39`), and its readers compare for it (`DirectionBuilder.java:73`, `MetronomeContent.bpmWithDescription`). `TextOnly` refuses blank text at runtime (`TempoMarking.java:51-55`). Neither record strips, and `TempoSection.getTempo` passes the combo's value as it is (`TempoSection.java:187-190`). I did not read `OtherValueComboBox`, so I do not know whether its "other" prompt can give padded or all-space text. If it can, the dialog builds `Metronome(" ")`, which draws a trailing gap, is written as padded `<words>`, and reads back stripped, so the song differs after a save and a load. That is then a defect, and the type fixes it. If it cannot, the type still replaces the sentinel and the guard.
  
  The correct structure: a `TempoText` value type in `dom`, stripped and never blank, with one conversion from a raw string that answers `null` for blank text. `TextOnly` holds a `TempoText`, and its guard is deleted. Step 3 settles its form.
  
  The fork is the shape of "a metronome with no description":
  
  - `Metronome(@Nullable TempoText description)`**.** `TempoMarking.description()` on the interface becomes `@Nullable`.
    
    - Con: the three readers that test `isEmpty()` today test for `null` instead (`DirectionBuilder.java:71-75`, `MetronomeContent.bpmWithDescription`, `TempoSection.setTempo` at `:174`). The compiler makes them test; it does not remove the branch.
  - **Three shapes:** `Metronome()`**,** `DescribedMetronome(TempoText)`**,** `TextOnly(TempoText)`**.**`TempoMarking.description()` leaves the interface.
    
    - Pro: no `null` and no sentinel; every reader is an exhaustive switch.
    - Con: `MetronomeContent.forTempo` draws the glyph, the "=" and the speed for two of the three shapes (`MetronomeContent.java:100-110`), so its switch has two arms over one drawing, or the two shapes need a common sealed parent. `TempoSection.setTempo` (`:174-175`) reads `description()` off the interface for all shapes and must switch instead.
  - <span id="rd-c10">**Keep** `String`**, and strip in both record constructors**</span>**.**
    
    - Con: `""` stays a sentinel that `DirectionBuilder.java:73` and `bpmWithDescription` compare for, and `TextOnly`'s blank check stays a runtime guard.
10. **Decision:** The conversion and its warning move to `songscribe.io`, and `FromFile` and `TempoMarking.fromFile` are deleted. Taken as the only option with no real downside: under the first, each reader works the repair out again to log it; under the third, `dom` keeps a type whose second component serves one log line in each reader. Step 3 names the class.
  
  <span id="rd-c11">`FromFile`**, and where the file's pair becomes a marking**</span>**.** `fromFile` returns `FromFile(marking, repaired)` (`TempoMarking.java:58`, `:77-87`). Each reader reads `repaired` once, to log (`MeasureMapper.java:871-875`, `TempoIO.TempoReader.finishTempo`). With item 9's `TempoText`, what is left of `fromFile` is one choice: a hidden metronome with a text is `TextOnly`, and anything else is a metronome.
  
  - **A total factory on** `TempoMarking` that takes the `@Nullable TempoText` and the file's hide wish and returns a `TempoMarking`. `FromFile` is deleted.
    
    - Con: each reader then works out "was it repaired" itself to log it, so the test "the file hid it and the result is a metronome" is written in `MeasureMapper.buildTempo` and in `TempoIO.TempoReader.finishTempo`.
  - **The conversion and its warning move to** `songscribe.io`, which `io/musicxml` already calls for shared reader rules (`io/DocumentValidation.java:33-36`). The conversion logs the repair itself. `FromFile` and `TempoMarking.fromFile` are deleted, and `dom` holds no file rule. Step 3 names the class it lands in.
    
    - No real downside.
  - **Keep** `FromFile` **in** `dom`**.**
    
    - Con: `dom` keeps a type whose second component exists for one log line in each of two readers.
  
  The second option edits `TempoIO`, and row 17 is marked "Skip this", so that edit is made in this pass or by no pass.
  
  The parameter `hideMetronome` is a `boolean` that selects a shape: **→ Step 3.**

### `BeatChange`

11. **Decision:** `BeatChange(BeatUnit duration, BeatUnit beat)` keeps its components and their names: `duration` is the musically correct name. It gains `applyTo` (item 2).
  
  <span id="rd-c12">`BeatChange`**'s two components, and the name** `duration`</span>**.** `BeatChange(BeatUnit duration, BeatUnit beat)` takes two values of one type, and `duration` is the retired name of `BeatUnit` itself. The correct structure: the left component is renamed for what item 1 decides it is. Notation only: `BeatChange(BeatUnit written, BeatUnit beat)`, the value drawn on the left. It changes the speed: `BeatChange(BeatUnit previous, BeatUnit beat)`, the old value that the new beat equals. The record keeps two `BeatUnit` components. Deliberately not done: a separate type for each side. `BeatChangeDialog.gather` (`BeatChangeDialog.java:97`) and `MeasureMapper.buildBeatChange` (`MeasureMapper.java:913`) each hold two plain `BeatUnit`s from two like sources, so a wrapper per side moves the transposition to the two wrap calls and retires nothing.

### `SongTempoMark`

12. **Decision:** No: the notator cannot move the song's tempo mark. `SongTempoMark` is deleted, and `DecorationLayouts` gets a slot for the mark outside the table that user offsets shift. It is built in this pass.
  
  `SongTempoMark` **is a** `LineElement` **only to be a map key.** It is an empty subclass (`SongTempoMark.java`). `LineElement`'s Javadoc says what its subtypes share is the notator's manual offset; this mark has none that anyone can set. But the offset is live: `SystemStacker.stackTempoMark` puts the mark in the typeset table (`layout/stacking/SystemStacker.java:117-118`), and `DecorationLayouts.Builder.applyUserOffsets` shifts every entry of that table by its key's offsets. `VerticalStackingCalculator.calculate` runs it after `SystemStacker.stack` (`layout/stacking/VerticalStackingCalculator.java:193-195`). So a call to the public `setUserXOffsetSs` on the mark would move it, with no hit target to move it back and no file field to keep it. No generic lookup reaches the mark: `getDecorationLayoutsByType` is called for `Hairpin`, `Trill` and `Attribution` only, and `getDecorationLayout` for articulations and annotations only.
  
  The question: <span id="rd-c13">**should the notator be able to move the song's tempo mark?**</span>
  
  - **No: the type dissolves.** `DecorationLayouts` gets one slot for the mark's typeset (a `Builder.putSongTempoMark(Typeset)` and a `@Nullable songTempoMark()`), outside the table that `applyUserOffsets` shifts. `Song.getTempoMarkElement()` and its field are deleted (row 12). `SongTempoMarkRenderer` (row 19) reads the slot and is no longer an `ElementRenderer<SongTempoMark>`; `LineRenderer.renderSongTempoMark` (`ui/component/score/LineRenderer.java:190`, row 25) calls it with no element. `LineElement`'s Javadoc no longer names the mark. `DecorationLayouts` is row 18's, so to decide too: execute here, or tag to row 18.
    
    - No real downside.
  - **Yes: it stays a** `LineElement` **and becomes a real one.** It gets a hit target and a selection (rows 18, 20, 25) and its offset is written and read (row 16).
    
    - No real downside in the structure. It is a feature that the application does not have today.
  - **Leave it as it is.**
    
    - Con: the mark keeps public offset setters whose effect on the drawing nothing can undo or save, and `LineElement`'s stated common property is false for one subtype.

### Deliberately not abstracted

13. **Decision:** Approved as stated.
  
  **One** `Tempo` **type for the song's tempo and for a tempo change.** Both hold the same three values and are edited by the same `TempoSection`. No `SongTempo` and `TempoChange` pair.
14. **Decision:** Approved as stated.
  
  `Tempo` **is not split into what sounds and what is drawn.** `ScoreViewController.redefinesBeat` reads only the beat, and playback reads only the beat and the speed, but the three values are stored, edited and undone as one, and a `TextOnly` tempo still has a beat and a speed (`TempoMarking.java:42-44`).
15. **Decision:** Approved, for a different reason: one note never holds both marks (item 1), so no precedence rule exists, and each mark's effect is on its own type (item 2).
  
  **No shared "defines a beat" interface over** `TempoChangeAttachment` **and** `BeatChangeAttachment`**.** `MetronomeAttachment` stays an empty sealed parent (row 10). The precedence rule needs both attachments of one element at once, so a per-attachment method would not carry it; item 2's owner does.
16. **Decision:** Approved: `TempoMap` is built for each run and never kept on `Song`.
  
  **No cache of the beat in force.** `beatUnitAt` walks back on every call (`TempoResolver.java:47-58`), and `Tuplet.Site` and `TupletValidator` carry the beat forward to avoid repeating the walk. No cache is proposed, because a cache needs invalidation by every edit that adds, moves or removes a tempo or beat attachment.
17. **Decision:** Approved as stated.
  
  **No tracking of the song's first element.** `guides/subsystems/song-tempo.md` states the rule, and nothing here changes it.
18. **Decision:** Approved as stated.
  
  `copy()` **answers** `this` **on** `Tempo` **and** `BeatChange`**.** `util.Copyable` says an immutable type does so. The two records keep the interface.

### <span id="rd-c14">For a later step or another row</span>

**Decision:** Every defect in this list is fixed in this pass: the dead `@Nullable`s of `Tempo.haveSameBeat`, the stale Javadoc of `TempoDidChangeNotification`, the `IllegalArgumentException`s that a corrupt legacy file raises (`BeatChange.fromLegacyName`, `BeatUnit.valueOf` in `StaffElementIO`, and `Integer.parseInt` in `TempoIO`, which item 6 makes a conversion into `BeatsPerMinute`), and the SET_TEMPO overflow, which a playback percentage below 100 can still cause. Every structure change goes to its row's carry-forward list: the two write routes and `Attribution`'s offset (row 12), `MetadataChange`'s untyped values (row 13), the owner of `PPQ` and `addTempoEvent`'s adjacent `int`s (row 27). The step 3 entries stay with step 3. The step 4 entry on precedence is retired by item 1. The step 9 entry stays.

- **→ Step 3.** `Tempo.haveSameBeat` (`Tempo.java:68-78`): both `@Nullable`s and the null branch are dead. With item 8's `beat` component, its one caller can compare two beats itself.
- **→ Step 3.** `BeatChange.fromLegacyName` (`BeatChange.java:34`) holds legacy file spellings in `dom` and throws `IllegalArgumentException` for a corrupt file. Its one caller is `io/StaffElementIO`. Row 17 is marked "Skip this", so no later pass takes the reader's side.
- **→ Step 3.** `Tempo.DEFAULT_BPM`, `DEFAULT_TYPE`, `DEFAULT_MARKING` and `Tempo()` state the default tempo twice (`Tempo.java:37-45`).
- **→ Step 4.** The precedence of a beat change over a tempo change on one element (`TempoResolver.java:60-64`) is a domain promise that no guide states.
- **→ Step 9.** `guides/subsystems/song-tempo.md` lists neither `BeatChange` nor `BeatChangeAttachment`, and will not list a type this step adds.
- **→ Row 12.** The song's tempo has two write routes, `Song.setTempo` (`Song.java:540`) and `Song.tempoDidChange` (`Song.java:1029`), and the equality check is made twice.
- **→ Row 12.** `Attribution.getUserXOffsetSs` is overridden to answer `0.0` while the inherited setter still stores a value: a `LineElement` that refuses half of what `LineElement` is. It is the same symptom as item 12.
- **→ Row 13.** `MetadataChange` holds untyped `@Nullable Object` values (`message/mutation/MetadataChange.java:24`), so `ScoreViewController.redefinesBeat` casts them to `Tempo` (`ui/component/ScoreViewController.java:596`).
- **→ Row 14.** `TempoDidChangeNotification`'s constructor Javadoc (`message/notification/TempoDidChangeNotification.java:33-36`) describes a mutable `Tempo`.
- **→ Row 27.** `dom` imports `midi` for `MidiSequenceBuilder.PPQ` (`NoteValue.java:28`). The tick resolution is a fact about note values, so `dom` owns it and `midi` reads it.
- **→ Row 27.** `MidiEventFactory.addTempoEvent(Track, int ticks, int quarterNoteBpm)` takes two adjacent `int`s, and nothing bounds the speed after the playback percentage, so a slow tempo at a low percentage overflows the 3 bytes of SET_TEMPO.
- **→ Row 17 (marked "Skip this").** `TempoIO.TempoReader` reads the speed with `Integer.parseInt` (`io/TempoIO.java:67`), and `StaffElementIO` calls `BeatUnit.valueOf` on file text (`io/StaffElementIO.java:366`). Under item 6 the first must convert into the speed type. No pass is scheduled to take either.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: |-
      Does this answer the question?

      Effective playback speed is obtained by converting the given tempo (BPM + beat-note value) into an absolute time scale—most commonly an equivalent “quarter notes per minute” (or milliseconds per beat / per tick)—so that every note’s written duration can be turned into real time.

      ### Core relationship
      Tempo is stated as  
      “**note-value** = **BPM**”  
      (e.g. ♩ = 120, ♪ = 90, dotted-crotchet = 60).

      - BPM is the number of *those* note-values that occur in one minute.  
      - Therefore the real duration of one beat is simply  

        \[
        \text{duration of one beat (seconds)} = \frac{60}{\text{BPM}}
        \]

        (or \(60000/\text{BPM}\) in milliseconds).

      Any other written note is then scaled by the ratio of its duration to the beat-note’s duration.

      ### Normalising to a common unit (usual in software)
      Most playback engines (including MuseScore-style logic) work internally with a single reference—almost always **quarter-note BPM** (or ticks based on a fixed PPQ).

      Let \(V\) be the beat note expressed as a fraction of a whole note:

      - crotchet / quarter → \(V = 1/4 = 0.25\)
      - quaver / eighth → \(V = 1/8 = 0.125\)
      - minim / half → \(V = 1/2 = 0.5\)
      - dotted crotchet → \(V = 3/8 = 0.375\)
      - etc.

      Then the equivalent quarter-note tempo is

      \[
      \text{effective QPM} = \text{BPM} \times V \times 4
      \]

      Examples:

      | Written tempo              | \(V\)   | Effective QPM |
      |----------------------------|---------|---------------|
      | ♩ = 120                    | 0.25    | 120           |
      | ♪ = 120                    | 0.125   | 60            |
      | dotted ♩ = 60              | 0.375   | 90            |
      | ♩. = 80 (dotted quarter)   | 0.375   | 120           |

      Once you have the effective QPM you can compute:

      - milliseconds per quarter note = \(60000 / \text{effective QPM}\)
      - milliseconds for any note = (that value) × (note’s duration in quarter-note units)
      - or, if the sequencer uses ticks: ticks-per-second = PPQ × effective-QPM / 60

      ### Practical calculation inside a notation app
      1. Parse the tempo marking → obtain BPM and the beat-note value \(V\).
      2. Convert to a reference duration (ms per beat or ms per quarter).
      3. For every note (or rest) multiply its rhythmic length (in beat-units or quarter-units) by that reference duration.
      4. Accumulate the resulting absolute times to drive the playback clock / MIDI events / audio scheduling.

      That conversion from “BPM + which note gets the beat” into a uniform real-time scale *is* the effective playback speed.
    by: user
    at: "2026-12-11T03:53:28.045Z"
  rd-c2:
    body: Ask the advisor to explore this further
    by: user
    at: "2026-12-11T03:55:23.498Z"
  rd-c3:
    body: yes
    by: user
    at: "2026-12-11T03:56:03.386Z"
  rd-c4:
    body: agreed
    by: user
    at: "2026-12-11T03:58:09.777Z"
  rd-c5:
    body: agreed
    by: user
    at: "2026-12-11T03:59:29.759Z"
  rd-c6:
    body: range is 24..240
    by: user
    at: "2026-12-11T04:02:52.310Z"
  rd-c7:
    body: agreed
    by: user
    at: "2026-12-11T04:04:22.537Z"
  rd-c8:
    body: yes
    by: user
    at: "2026-12-11T04:04:35.275Z"
  rd-c9:
    body: proposed rename accepted
    by: user
    at: "2026-12-11T04:05:03.967Z"
  rd-c10:
    body: this
    by: user
    at: "2026-12-11T04:08:47.755Z"
  rd-c11:
    body: Is this legacy IO? If so, don't care.
    by: user
    at: "2026-12-11T04:10:50.984Z"
  rd-c12:
    body: fine for two components, keep duration, that's conceptually correct from a musical perspective
    by: user
    at: "2026-12-11T04:16:21.613Z"
  rd-c13:
    body: no
    by: user
    at: "2026-12-11T04:17:52.025Z"
  rd-c14:
    body: fix anything you find now
    by: user
    at: "2026-12-11T04:18:45.172Z"
