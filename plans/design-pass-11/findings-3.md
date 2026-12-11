# Design pass 11 — step 3: unrepresentable states and placement

Target: register row 11, _Tempo and beat_. Paths are under `src/main/java/songscribe/` unless they start with `src/test` or `plans/`.

## The yield

- **Guards retired: 2.** `@Nullable`**s retired: 0.** Item 9 retires the `default` throw of `BeatChange.fromLegacyName` (`dom/BeatChange.java:72`) and the `catch (IllegalArgumentException)` around its one call (`io/StaffElementIO.java:507-512`). Items 7 and 9 each add one honestly partial `@Nullable`: a lookup that can miss.
- **Types introduced to carry an invariant the code checks at runtime today: 0.** Four items introduce a type or a kind, and each one carries an invariant that **nothing** checks today:
  
  - item 1, one attachment kind for both metronome marks: one note never holds both;
  - item 5, `QuarterNotesPerMinute`: a speed is not a beats-per-minute value;
  - item 6, `PlaybackTempo`: the playback percentage is one of five values;
  - item 8, `MetronomePrint`: the file's hide flag selects a shape, not a count.
- **Two invariants stay checked at runtime by decision**: the range of `BeatsPerMinute` (step 2, item 6) and blank text in `TempoMarking.TextOnly` (step 2, item 9).

## What it found

### The two marks on one note

- `StaffElement` holds at most one attachment of each `AttachmentKind`, and a put of a second one of a kind replaces the first (`dom/StaffElement.java`, class Javadoc). `TEMPO_CHANGE` and `BEAT_CHANGE` are two kinds (`dom/AttachmentKind.java:44-48`), so one note can hold both today.
- `DocumentValidation.attachUnique` refuses a second attachment **of the same kind** as corrupt (`io/DocumentValidation.java:46-58`). Both readers attach through it: `MeasureMapper` (`io/musicxml/MeasureMapper.java:822`, `:827`) and `StaffElementIO` (`io/StaffElementIO.java:507-509`). So a file that holds both marks on one note loads today.
- Readers of the two kinds: `TempoMap.of` (`dom/TempoMap.java:80`, `:88`), which applies the tempo change and then the beat change when both are there; `SystemStacker.stackTempo` and `stackBeatChange` (`layout/stacking/SystemStacker.java:143-169`), two methods that differ only in the kind and the margin and then call `stackMetronomeAttachment`, which switches over the sealed `MetronomeAttachment` (`:214-228`); `DirectionBuilder.buildElementTempoDirection` (`io/musicxml/DirectionBuilder.java:90`) and `buildElementMetricModulationDirection` (`:136`); the controllers' `kind()` (`ui/dialog/TempoChangeController.java:46`, `ui/dialog/BeatChangeController.java:42`); and the e2e test `AttachmentDialogE2ETest` (`:104`, `:120`).
- `AttachmentKind.field()` is the only production reader of `ElementField.TEMPO_CHANGE` and `BEAT_CHANGE` (`dom/AttachmentKind.java:44-48`). A tuplet keeps itself when a member's `TEMPO_CHANGE` or `BEAT_CHANGE` field changes (`dom/Tuplet.java:195-206`).
- `TempoChangeAction` is enabled by `SelectionCoordinator.canChangeTempo` (`ui/selection/SelectionCoordinator.java:408-416`), which refuses only the song's first element. `BeatChangeAction` has no enablement rule past its flags (`ui/action/BeatChangeAction.java`): it has no `musicSelectionDidChange` handler.

### The speed floor

- `TempoMap.MIN_QUARTER_NOTES_PER_MINUTE` is 60,000,000 × 100 / (16,777,215 × 50) ≈ 7.15 (`dom/TempoMap.java:54-57`). **No production code reads it**, so nothing enforces it today.
- No `Tempo` alone falls below it. The slowest tempo is quaver = 24, which is 12 quarter notes per minute (`BeatsPerMinute.MIN`, `BeatUnit.QUAVER`). Only `BeatChange.applyTo` lowers the speed past a tempo (`dom/BeatChange.java:44-46`). One beat change multiplies the speed by as little as 1/8 (semibreve = quaver), and beat changes compound.
- The same compounding raises the speed with no limit: one beat change multiplies it by as much as 8. `MidiEventFactory.addTempoEvent` rounds 60,000,000 × 100 / (speed × percentage) to an `int` (`midi/MidiEventFactory.java:60-61`). Above 40,000,000 quarter notes per minute at 150%, that is `0`, which is not a valid MIDI tempo. Decision 1 of step 2 names a floor only.
- `TempoMap` imports `midi.MidiEventFactory` and `midi.PlaybackSettings` for the floor (`dom/TempoMap.java:25-26`). Step 2 added this `dom` → `midi` dependency; the register already carries one more for `PPQ` (row 27).
- Every edit passes through one point: the outermost modification bracket of `Song.withModification` (`dom/Song.java`), which runs the modification rules when it closes and posts one `SongDidChangeNotification` with the batch. Undo replays a recorded batch mechanically (same Javadoc). No code today takes back a batch when its bracket closes.
- The producers of a speed below the floor include every edit that adds a beat change, deletes a tempo change or the note or line that holds one, deletes a beat change that raised the speed, changes a tempo change or the song's tempo, or pastes a beat change. Undo and redo return to states that existed before.
- `LintRule.Flag.BLOCKS_PLAYBACK` stops only a playback **with repeats** from starting (`lint/LintRule.java:51-55`). The overflow does not need repeats.

### The playback percentage

- `PlaybackSettings.tempoChangePercent` is an `int` (`midi/PlaybackSettings.java:34`), stored as `PlaybackController.tempoChangePercent` (`ui/playback/PlaybackController.java:90`, `:306`) and read from prefs with `Prefs.getInt` (`ui/component/ScoreView.java:465`). Nothing checks it, so a prefs file that holds `10` plays a slow song past the floor.
- The five legal values are stated in `PreferencesDialog.VALID_TEMPO_STOPS` and `TEMPO_LABELS` (`ui/dialog/PreferencesDialog.java:313-314`). `PlaybackSettings.SLOWEST_TEMPO_PERCENT` states the first of them again (`midi/PlaybackSettings.java:40`), and `MidiEventFactory.PERCENT` stands for 100% at `PreferencesDialog.java:790`.
- `ui/playback/PlaybackVolume` is the same shape done as a closed enum that implements `PrefsValue`, read with `Prefs.choiceProperty` (`PreferencesDialog.java:331`, `:375-379`).

### The speed has no type

- The speed in quarter notes per minute is a bare `double` in `Tempo.quarterNotesPerMinute()`, `BeatChange.applyTo(double)`, `TempoMap.quarterNotesPerMinuteAt`, `MidiSequenceBuilder.buildSequence` and `MidiEventFactory.addTempoEvent(Track, int, double, int)`.
- `PreferencesDialog.java:790` passes `SCALE_TEMPO_BPM`, an `int` named for beats per minute, as the speed. It compiles by widening, and it is right only because the scale's beat is a crotchet.

### The file boundary

- Both tempo readers test `BeatsPerMinute.isInRange` and then construct, so the range is checked twice per read: `MeasureMapper.java:871` then `:883`, and `TempoIO.java:116` then `:142`.
- `TempoMarking.fromFile` and `FromFile` are still in `dom` (`dom/TempoMarking.java:66-95`). Step 2, item 10 moves the conversion and its warning to `songscribe.io` and leaves the class to this step. Callers: `MeasureMapper.buildTempo` (`:877`) and `TempoIO.TempoReader.finishTempo` (`TempoIO.java:135`). `MeasureMapper` derives the hide flag from `print-object` (`:876`); `TempoIO` holds it as a `boolean` field (`TempoIO.java:71`).
- `BeatChange.fromLegacyName` holds `.mssw` spellings in `dom` (`dom/BeatChange.java:56-74`). Its one caller is `StaffElementIO` (`io/StaffElementIO.java:509`), which catches its `IllegalArgumentException` to fail the load as corrupt. `TempoIO` already holds its legacy spellings as a map, `LEGACY_TEMPO_DURATION_NAMES` (`io/TempoIO.java:47`).

### `Tempo`'s small members

- The default tempo is stated as three constants and a constructor that assembles them (`dom/Tempo.java:34-42`). Readers: `Song.java:135` and `TempoChangeDialog.java:49` call `new Tempo()`; `TempoIO.java:68-69`, `:86-87` and `TempoSection.java:74` read the parts; `src/test/java/songscribe/dom/SongFactory.java:53` and `AttachmentCase.java:57` build from them.
- `Tempo.haveSameBeat(Tempo, Tempo)` compares one component (`dom/Tempo.java:57-59`). Its one caller is `ScoreViewController.redefinesBeat` (`ui/component/ScoreViewController.java:599`), whose own Javadoc already states why the beat alone matters.

## What needs deciding

Each item is decided on its own. Where an item depends on another, it says what it becomes if that one is refused.

### The two marks

1. **Decision:** One kind. `AttachmentKind.METRONOME` and `ElementField.METRONOME` replace the two kinds and the two fields, all of it in this pass. `kind()` is declared once, on `MetronomeAttachment`.

   **One attachment kind for both metronome marks.** Decision 1 of step 2: one note never holds both a tempo change and a beat change, and a file that holds both fails to load as corrupt. The question is which structure carries it.
  
  - **One kind.** `AttachmentKind.METRONOME`, typed `AttachmentKind<MetronomeAttachment>`, replaces `TEMPO_CHANGE` and `BEAT_CHANGE`, and `ElementField.METRONOME` replaces the two fields. Both attachment classes answer `METRONOME` from `kind()`. The state "both" has no representation. `attachUnique` then refuses a file that holds both with no new code, because both marks are one kind. `TempoMap.of`, `SystemStacker` and `DirectionBuilder` each read the one slot and switch over the sealed `MetronomeAttachment`: `stackTempo` and `stackBeatChange` become one method, and `TempoMap.of` loses its order for an element with both. Each controller's `read()` narrows the slot to its own class.
    
    - Con: a put of a beat change on a note that holds a tempo change replaces it with no refusal, by `StaffElement`'s put-replaces rule. Only the disabled commands of item 2 stop the editor from doing that.
  - **Two kinds, and a refusal on the put.** `StaffElement.putAttachment` throws when the other metronome kind is there, and `attachUnique` tests the other kind too.
    
    - Con: the state stays representable, and the refusal is a runtime guard in `putAttachment` that every producer must avoid. `TempoMap.of` keeps a branch for an element with both, which the guard makes dead. `stackTempo` and `stackBeatChange` stay two methods.
  
  `ElementField` is in `message/mutation`, which rows 13 and 14 own. Execute that part here, or carry it to row 13?
2. **Decision:** As proposed. A beat change never stands on the song's first element: `canChangeBeat` refuses it. This is a rule of the command, like the tempo-change rule in `song-tempo.md`; the model tracks no first element.

   **Where "this note can take a tempo change, or a beat change" lives.** Decision 1 of step 2 disables each command on a note that holds the other mark. `canChangeTempo` is in `SelectionCoordinator` (`ui/selection/SelectionCoordinator.java:408`), and `BeatChangeAction` has no rule. The correct structure: `SelectionCoordinator` holds both, `canChangeTempo` and a new `canChangeBeat`, each refusing a note whose metronome slot holds the other class; `BeatChangeAction` gets the `musicSelectionDidChange` handler that `TempoChangeAction` has. A note that holds a mark of the command's own class stays enabled, because the command edits it. If item 1 is refused, each rule reads the other kind instead of the slot.
  
  The question: <span id="rd-c1">**may a beat change stand on the song's first element?**</span> `canChangeTempo` refuses the first element because the song's own tempo is there (`guides/subsystems/song-tempo.md`). A beat change there changes the beat and the speed from the first note, which the song's tempo can state directly. If no, `canChangeBeat` refuses the first element too.
3. **Decision:** The speed in force has a floor and a ceiling (item 4). The beat-change dialog refuses a beat change whose own result is out of range. Every other edit stands: a `ModificationRule` at the close of the outermost bracket walks the song forward once, removes each beat change whose result is out of range, and reports each removal. This changes Decision 1 of step 2, which refused the edit. A file that holds a beat change out of range fails to load as corrupt.

   **How the model refuses a speed out of range.** Decision 1 of step 2: an edit that would cause a speed below the floor is refused, and a file that holds one fails to load as corrupt. The load half has one place: the reader builds a `TempoMap` once after the parse and fails the load when a speed is out of range. The edit half has three structures:
  
  - **Refuse at the outermost bracket.** When the outermost bracket of `Song.withModification` closes, it builds a `TempoMap`. When a speed is out of range, it takes the batch back by replaying it in reverse, posts nothing, and tells the user. One place catches every producer, undo and redo included.
    
    - Con: `withModification` has no take-back today, so the bracket gains one. The user learns of the refusal after the gesture, not before it: the dialog has closed, or the paste has run.
  - **Refuse at each producer's point of input.** The tempo, beat-change and song-settings dialogs refuse the value in their validation, by building a map of the song with the value. Delete, cut, line delete and paste each test the result before they change the song.
    
    - Con: each producer predicts the result on its own, so a new producer that forgets the test makes the state again with nothing to stop it. Undo of a song-tempo edit is a producer no dialog sees.
  - **A lint rule, not a refusal.** A rule marks each element where the speed leaves the range, with a flag that blocks every playback. `BLOCKS_PLAYBACK` blocks only playback with repeats, so this needs a new flag or a wider one.
    
    - Con: the edit is not refused, so this reverses part of Decision 1, and the song holds the state until the user fixes it.
  
  Whichever is chosen, `TempoMap` answers whether every speed is in range, and where the first one is not.
  
  The question: <span id="rd-c2">**does the range have a ceiling as well?** </span>The same compounding that reaches the floor also reaches speeds whose MIDI tempo rounds to `0` (see _The speed floor_). If yes, the ceiling is what MIDI can play at the fastest playback percentage, and the same refusal covers it.
4. **Decision:** Neither option as written. `dom` owns the range in its own terms: the slowest and the fastest speed that a `Tempo` can state, derived from `BeatsPerMinute.MIN` and `MAX` and the shortest and longest `BeatUnit`, 12 to 960 quarter notes per minute. It lives on `QuarterNotesPerMinute` (item 5). `TempoMap.MIN_QUARTER_NOTES_PER_MINUTE` and its `midi` imports are deleted. MIDI can play the whole range at every `PlaybackTempo` (item 6).

   **Who owns the playable range.** `TempoMap` imports `midi` for the floor (`dom/TempoMap.java:25-26`).
  
  - `dom` **owns it.** The range is stated in `dom` as a fact about the song: the slowest and fastest speed a song may hold. Its comment gives the derivation from MIDI's 3-byte tempo and the playback percentages, and `midi` reads the range from `dom`. With item 5 the range lives on `QuarterNotesPerMinute`; with item 6, `PlaybackTempo` must then be in `dom` or a package `dom` may read.
    
    - Con: the derivation names `midi` facts in a comment that the compiler does not check. A change to `MAX_MICROSECONDS_PER_QUARTER` or to the slowest percentage does not change the range.
  - `midi` **owns it.** `midi` holds the range, and only code that may import `midi` refuses.
    
    - Con: `dom` cannot refuse, so item 3's bracket structure is not possible; only the per-producer and lint structures remain, in `ui`, `io` and `lint`.

### Types

5. **Decision:** As proposed. The type also states the range of item 4 and answers whether a speed is in it. Its constructor does not refuse.

   `QuarterNotesPerMinute`**, a value type for the speed.** A record in `dom` over a `double`. `Tempo.quarterNotesPerMinute()`, `BeatChange.applyTo`, `TempoMap.quarterNotesPerMinuteAt`, `MidiSequenceBuilder.buildSequence` and `MidiEventFactory.addTempoEvent` take or answer it, and the `double` comes out only where MIDI computes microseconds and where `DirectionBuilder` writes `<sound tempo>`. `PreferencesDialog.java:790` then states its speed as a `QuarterNotesPerMinute`, so an `int` beats-per-minute no longer compiles there. Its constructor does not refuse a speed out of range: under item 3's bracket and lint structures, `TempoMap.of` builds such a speed before the refusal. No real downside found.
6. **Decision:** As proposed, all of it in this pass.

   `PlaybackTempo`**, a closed enum for the playback percentage.** Five constants, 50 to 150, implementing `PrefsValue` as `PlaybackVolume` does. `PlaybackSettings`, `PlaybackController` and `MidiEventFactory.addTempoEvent` hold it; prefs read it with `Prefs.getChoice`; `PreferencesDialog` takes the stops and labels from it; `SLOWEST_TEMPO_PERCENT` becomes its first constant, and `MidiEventFactory.PERCENT` at `PreferencesDialog.java:790` becomes its 100% constant. A prefs file with any other value reads as the default, so no playback runs at an unlisted percentage. No real downside found.
  
  `midi`, `prefs` and `ui/playback` are row 27's and other rows'. Execute here, or carry to row 27?
7. **Decision:** As proposed.

   `BeatsPerMinute` **converts at the file boundary.** Replace `isInRange(int)` with `static @Nullable BeatsPerMinute of(int)`, which answers `null` out of range. Each reader converts once and fails the load on `null`, so no reader holds an `int` that it tested and then passes on. The constructor keeps its check for code that constructs from a value it knows: the spinner (bounded by `MIN` and `MAX`) and the default. No real downside found.
8. **Decision:** The enum `MetronomePrint` in `songscribe.io` owns the conversion itself, as an operation on its value; there is no `TempoMarkings` class. `TempoMarking.fromFile` and `FromFile` are deleted.

   `MetronomePrint`**, an enum for the file's hide flag, and the class the marking conversion lands in.** The conversion is `TempoMarking` from the file's description and hide flag, with the repair and its warning (step 2, item 10). The flag becomes `enum MetronomePrint { SHOWN, HIDDEN }` in `songscribe.io`: `MeasureMapper` maps `print-object`, and `TempoIO` holds a `MetronomePrint` field. The class:
  
  - **A new final class in** `songscribe.io`, `TempoMarkings`, with one static method that takes the description, the `MetronomePrint` and the reader's `Logger`. No real downside found.
  - `DocumentValidation`**.** Con: every other member refuses a document (`corrupt`, `attachUnique`, `requireIndexInRange`), and this one repairs and accepts.
  - `TempoIO`**.** Con: the MusicXML reader then imports a legacy read-only class for its current read path.
  - `MeasureMapper`**.** Con: the legacy reader then imports `io.musicxml`.
  
  `TempoMarkingTest` pins `fromFile`; step 5 moves or rewrites it.

### Placement

9. **Decision:** As proposed.

   `BeatChange.fromLegacyName` **moves to** `StaffElementIO`, as a private map of legacy spellings like `TempoIO.LEGACY_TEMPO_DURATION_NAMES`. A miss answers `null` and fails the load as corrupt. `dom` then holds no `.mssw` spelling, and the `default` throw and the `catch` at `StaffElementIO.java:507-512` are deleted. No real downside found.
10. **Decision:** As proposed.

   **One default tempo.** `Tempo.DEFAULT`, one constant, replaces `DEFAULT_BPM`, `DEFAULT_BEAT`, `DEFAULT_MARKING` and the no-argument constructor. `Song`, `TempoChangeDialog` and the test fixtures use `Tempo.DEFAULT`; `TempoIO` and `TempoSection` read its components. The comment on why the description is not localized stays on the constant. No real downside found.
11. **Decision:** As proposed.

   `Tempo.haveSameBeat` **is deleted.** Its one caller compares `oldTempo.beat()` with `newTempo.beat()` itself, and its Javadoc already states why the beat alone matters (`ScoreViewController.java:588-592`). No real downside found.
12. **Decision:** The exhaustive switch over `MetronomeAttachment`, in `TempoMap.of`.

   **The rule for what one mark does to the beat and the speed.** It has one reader, `TempoMap.of`.

- **An exhaustive switch over** `MetronomeAttachment` **in** `TempoMap.of`, using `Tempo.quarterNotesPerMinute()` and `BeatChange.applyTo` as decision 2 of step 2 placed them. No real downside found.
- **An abstract method on** `MetronomeAttachment` that answers the beat and the speed after the mark, given those before it. Con: it reverses decision 15 of step 2, which put no shared behavior on the two attachments, and it needs a type for the pair that decision 2 refused (`Pulse`).

If item 1 is refused, `TempoMap.of` keeps reading two kinds, and no switch exists to place.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: no
    by: user
    at: "2026-12-11T23:06:14.715Z"
  rd-c2:
    body: if MIDI does, then yes
    by: user
    at: "2026-12-11T23:06:53.538Z"
  rd-c3:
    body: For the decisions with multiple options, each of which has a con, ask the advisor to explore more deeply and more broadly and make a suggestion
    by: user
    at: "2026-12-11T23:07:41.855Z"
    scope: document
