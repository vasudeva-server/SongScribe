# Design Pass 33 — Load — Step 3: Unrepresentable states and placement

Paths are under `src/main/java/songscribe/` unless they start with `src/`. A reference query is
`ide_find_references` on the named symbol, over `src/**` unless it says otherwise.

**Yield.** The proposal retires 6 guards, `@Nullable` among them: C1 (three guards), C2, C3, C6. It
introduces 2 types to carry an invariant that the code checks at runtime today: `ElementInLine` and
`MarkEnds`, both in C1.

## Decisions

### D1. Where the six load-only lyric repairs live

**Decision:** Structure B. The six are private static members of `LyricLoadPass`. `LyricRun` gets
`endChainsAround(int index)`, which ends every word and melisma on both sides of the element at the
index. It is not for a load only: `repairChainsAfterReplacement` makes the same two calls, and calls
it too. The load calls it at each repeat. The con of B names no caller, because each of the six says
"Must be called during a load", so no caller outside a load can exist.

`LyricRun` holds six public default methods that only a load calls: `fillWordGaps`,
`endChainsAtRepeats`, `endWordsAtSongEnd`, `stopMelismasAtSongEnd`,
`endMelismasBeforePairedGraceNotes` and `repairGraceHostMelismas` (`dom/LyricRun.java:172`, `:156`,
`:188`, `:198`, `:273`, `:249`). Each answers one usage, in `dom/LyricLoadPass.java:41`, `:58`,
`:61`, `:62`, `:65`, `:66`. Query: each `LyricRun#<name>`, scope `src/**`, answers that one usage,
plus a Javadoc link in `GraceHostMelismaLoadTest.java:42` for `repairGraceHostMelismas`. Their
Javadoc says "Must be called during a load". Two also say "on the song's last line".
`LyricRun.lyricChain` is an abstract method, so `LyricLoadPass` reaches every member that the six
bodies use. `LyricChain.fillWordGapAfter` has one caller, `LyricRun.fillWordGaps`.

**Structure A — they stay on `LyricRun`.**

- Pro: each is a function of one run's lyric chains and is statable without naming a caller:
  "ends every word that runs across a repeat". `design.md` puts such an operation on its type.
- Con: six public members of the editing type that no editor may call. The load-only rule and the
  last-line precondition of two of them are prose, and `Line` and `DetachedRun` expose all six to
  `ui/`.

**Structure B — they become private static methods of `LyricLoadPass`.** Each takes a `LyricRun`.
`LyricChain.fillWordGapAfter` stays, because the pass calls it in the same package. The members
that edits also use stay on `LyricRun`: `stopMelismasAt` (`dom/Song.java:378`) and
`normalizeGracePair` (`ui/edit/GraceModeManager.java:572`).

- Pro: the load-only rule is carried by visibility. No editor can call a repair of a damaged file.
- Con: the pass becomes a static bag of operations that are functions of a run's chains. A caller
  that wants "end the words of this run at a repeat" outside a load finds no such method on the
  run.

## Confirmations

**Decision:** confirmed as written, except C1, C2 and C4, which have their own lines.

### C1. The anchor and the end of a pending mark are one value, `MarkEnds`

**Decision:** two types, not one. This line replaces the structure below where the two differ.

- `dom/ElementInLine` is a final class with a private constructor, `Line line()` and
  `StaffElement element()`. Its one factory is `at(Line line, int index)`. `LineDraft.append` returns
  one, from the index at which it inserts. `NoteMapper.MappedNote`, `NoteSite`, `OpenEnding` and
  `ChildSite` of the MusicXML reader hold it, so no site reads a parent line.
- `MarkEnds.of(ElementInLine anchor, ElementInLine end)` answers `null` only when the two lines
  differ. The end at or after the anchor is a precondition, because the reader walks in document
  order. `MarkEnds.in(Line, ElementRange)` stays for `LineIO`, which has already refused a corrupt
  index.
- The judge of a pending span takes no line and no range, because the mark holds them:
  `LineJudgedSpan.spanning()` and `PendingEnding.spanning(RepeatSections)`. `SpanLoadPass.place`
  takes the answer in place of a function. The split of the interface in D1 of step 2 stays.
- `MeasureMapper.through` takes two `ElementInLine` and calls `requireParentLine` no more.

**Structure.** A new final class `dom/MarkEnds` holds `Line line`, `StaffElement anchor` and
`StaffElement end`, with `ElementRange range()`. Its constructor is private. `PendingBeam`,
`PendingHairpin`, `PendingTrill`, `PendingEnding` and `PendingTuplet` each hold one `MarkEnds`
component in place of the two `StaffElement` components. `PendingSpan` declares `MarkEnds ends()` in
place of `anchor()` and `end()`.

Two factories build it, and nothing else can:

- `static @Nullable MarkEnds of(StaffElement anchor, StaffElement end)` answers `null` when the two
  elements are not in one line, or the end is before the anchor. `MeasureMapper` calls it, and
  reports `MarkDamage.LINE_BREAK` on `null`. It replaces `pairsOnOneLine`
  (`io/musicxml/MeasureMapper.java:1217-1224`), which calls `requireParentLine` twice.
- `static MarkEnds in(Line line, ElementRange range)`, with the precondition
  `range.end() < line.elementCount()`. `LineIO` calls it after `DocumentValidation.requireIndexInRange`
  has thrown for a corrupt index (`io/LineIO.java:195`, `:223`, `:278`, `:412`, `:422`).

**Evidence.** Each reader builds the five records at these sites: `MeasureMapper.java:631`
(ending), `:1013` (hairpin), `:1076` (beam), `:1162` (tuplet), `:1214` (trill), and the five `LineIO`
sites above. Query: the constructor of each of the five records, scope `src/main/**`, answers those
and no other construction. Every one is a reader. The rule "same line, end at or after anchor" is
today a `@param` clause in five records (`PendingBeam.java:27`, `PendingTrill.java:28`,
`PendingEnding.java:28`, `PendingHairpin.java:27`, `PendingTuplet.java:31`).

**Guards it retires.**

- `SpanLoadPass.place` throws `IllegalArgumentException` for an anchor in no line of the song
  (`dom/SpanLoadPass.java:94-100`). No caller can produce it: the five builders above take elements
  from a line, and `MarkEnds` carries the line. The `lineIndex` local exists only for the
  `LOG.warn` at `:108-109`, which reads `line.index()` instead. `place` then calls `ends.range()`,
  and the `ElementRange` constructor can no longer fail there.
- `MeasureMapper.pairsOnOneLine` calls `requireParentLine` twice
  (`io/musicxml/MeasureMapper.java:1218`). No site can be detached: `NoteSite` holds the line. The
  two calls go with the method.

**What stays.** `of` answers `@Nullable`, which is honestly partial: a MusicXML file can end a mark
on another line, and `MeasureMapper` reports it. The `requireIndexInRange` check stays. A corrupt
legacy file produces its input. `MeasureMapper.through` (`:1264`) calls `requireParentLine` for the
report and is the reader's, not the load's.

**Why not another structure.**

- A record `MarkEnds(Line, ElementRange)` holds indices, so any caller can pass an end beyond the
  line. A bare index also goes stale when a stage replaces an element, and `PlacedLoad` states that
  marks name instances for that reason.
- A compact-constructor check in each of five records writes the rule five times, and
  `MeasureMapper` still needs a pre-check.

**Where it goes if refused.** The five records keep their `anchor` and `end`, and the guards stay.

### C2. `PendingTie` holds the line it was built in

**Decision:** `record PendingTie(ElementInLine anchor)`, over the type of C1. No second class holds a
line and an element, and no factory takes an index, because `resolveTies` has none.

**Structure.** `PendingTie` becomes a final class with a private constructor, `Line line()` and
`StaffElement anchor()`. One factory builds it: `static PendingTie in(Line line, int anchorIndex)`,
with the precondition `0 <= anchorIndex < line.elementCount()`.

**Evidence.** `TieLoadPass.run` calls `pending.anchor().requireParentLine()`
(`dom/TieLoadPass.java:49`), a throw. Query: `PendingTie` constructor, scope `src/main/**`, answers
two builders. `LineIO.createTiesFromPendingAnchors` (`io/LineIO.java:~220`) passes
`line.getElement(anchorIndex)` after `requireIndexInRange` has run. `MeasureMapper.resolveTies`
builds from a `NoteSite`, which holds its line. Neither can produce an element in no line, so the
throw is dead.

**Guard retired.** `requireParentLine` at `TieLoadPass.java:49`.

**Why not another structure.** `PendingTie.on(StaffElement)` that reads `requireParentLine` moves
the dead throw to the readers and retires nothing. A `(Line, StaffElement)` record lets a call site
pass an anchor of another line.

### C3. `TieLoadPass.tieableAnchor` and its `@Nullable` go

`tieableAnchor` answers `null` for an anchor that cannot carry a tie (`dom/TieLoadPass.java:62-67`).
Its one caller tests the answer with `instanceof NoteElement`. The answer is partial only because
the helper hides a two-part condition. The structure: `run` tests
`pending.anchor() instanceof NoteElement note && note.canCarryTie()` itself, and the helper goes.
Query: `TieLoadPass#tieableAnchor` answers one usage, `TieLoadPass.java:51`. **`@Nullable` retired.**

### C4. The phase types cannot be built outside `SongLoad`

**Decision:** the four stay records, nested and private in `SongLoad`. A private nested record has a
private canonical constructor. The builders are then limited to one file, not to the transition
before each phase, which is the most that Java gives.

**Structure.** `RawLoad`, `KeyedLoad`, `StampedLoad` and `PlacedLoad` become private static nested
final classes of `SongLoad`, each with a private constructor. A transition builds the next phase,
and a nested class reaches its sibling's private constructor. `SongLoad.run` builds the first one.
Each keeps its transition method and its fields.

**Evidence.** Each is a package-private record today, so any class of `dom` can build any phase.
Queries: `RawLoad` constructor answers `SongLoad.java:75`; `KeyedLoad` answers `RawLoad.java:46`;
`StampedLoad` answers `KeyedLoad.java:40`; `PlacedLoad` answers `StampedLoad.java:44`. Each has one
site. That is a convention. A new `new KeyedLoad(song, marks)` anywhere in `dom` skips
`RawLoad.settle`, and its stranding check (`dom/RawLoad.java:31-39`).

**Why not another structure.** A constructor that takes the previous phase is still callable with
any phase.

**Where it goes if refused.** The records stay, and the invariant is a convention.

### C5. `LoadedSong` is a class with a private constructor

**Structure.** `SongLoad.LoadedSong` becomes a final nested class with a private constructor,
`song()` and `report()`. Only `SongLoad.run` builds it.

**Evidence.** Query: `LoadedSong` constructor answers one construction, `dom/SongLoad.java:80`. The
record has a public constructor, so a caller can wrap an edited song with any report and call it
loaded. `ScoreView.openFile` reads it with a record pattern
(`ui/component/ScoreView.java:317`); it reads the two accessors instead.

**Why not another structure.** A record cannot hide its canonical constructor, and the pattern at
`ScoreView.java:317` is the one reader that needs it.

### C6. `SongLoad.run` opens the song once, after the stages, not in a `finally`

**Structure.** `song.openForEditing()` moves out of `finally` and runs after `repair()`
(`dom/SongLoad.java:74-78`). `LoadSession` stays the owner: `run` holds the only reference to it.

**Evidence.** When `build` or a stage throws, `run` rethrows. The song is a local of `run` and
`build` receives it, so no caller holds it afterwards, and opening it changes nothing observable.
Query: `Song#openForEditing`, scope `src/main/**`, answers one call, `SongLoad.java:77`.
`Song.newInLoad` answers one call, `SongLoad.java:71`.

**Guard retired.** The `finally` arm, which runs `openForEditing` on a path that no one reads.

**What stays.** "Once" stays a precondition on `Song.openForEditing` (`dom/Song.java:129`). A second
call needs a `LoadSession` or a `Song` still in a load. `SongLoad.run` is the only holder, and a
type that forbids a second call would be a guard that no caller reaches. The test route that builds a
song with `Song.newInLoad` is `SongFactory.java:183-192`, which is step 5's.

### C7. `fillWordGaps` moves after `GlissandoLoadPass`, into the lyric repair

**Investigation, against `TerminalLoadPass`.** No element sequence loads differently.

- `fillWordGap` collects the notes between a syllable and the next syllable of its chain
  (`dom/LyricChain.java`, `fillWordGap`). A note is collected only when
  `LyricPosition.canBearSyllable` holds, and that needs `ElementType.bearsSyllableText`, which is
  `isNote`.
- The walk stops only at a repeat (`ElementType.bearsLyricChain` is `!isRepeat`).
- `TerminalLoadPass` removes a `FINAL_DOUBLE_BARLINE` that is not last (`dom/TerminalLoadPass.java:51-54`).
  It replaces the last element only when `ElementType.isReplaceableByTerminal` holds, which names
  single, double and repeat barlines. It adds a barline after any other last element
  (`TerminalMaintainer.endInTerminal`). A barline is not a note and so is never in a gap.
- The replacement can turn a last `REPEAT_LEFT` into a final barline
  (`TerminalMaintainer.endInTerminal`). It is the song's last element, so no chain goes past it. A barline added after the last
  note gives the word no next syllable in either order.
- `LoadSession.repairsItself` is `false`, so the removal triggers no lyric maintenance.

So the order of the two is no constraint. A test cannot fail on it.

**Investigation, against `GlissandoLoadPass`.** A sequence loads differently. Take note N1 with a
syllable that starts a word, then grace note G1 with a glissando, then grace note G2, then note N2
with a syllable.

- Fill first: `NoteElement.isPairedGraceNote` is `isGraceNote && hasGlissando`, so G1 is a paired
  grace note. G1 takes the carrier. G2 follows a paired grace note, so `StaffElement.canBearSyllable`
  is false and G2 is skipped.
- `GlissandoLoadPass` then removes G1's glissando, because
  `StaffElementRun.hasGlissandoWithoutSecondNote` wants a pitched note next, and G2 is
  `Kind.GRACE_NOTE`, which `ElementType.isPitchedNote` rejects (`dom/GlissandoLoadPass.java:45-51`).
  G2 now stands inside a word with no carrier. No lyric repair writes it.
- Glissando first: G1 is no longer paired, so fill gives both G1 and G2 the carrier.

**Can a file hold it.** A file that SongScribe wrote cannot: every edit that puts another element
after a glissando note removes the glissando (`Line.settleGlissandoOutOf`, `dom/Line.java:567`;
`DetachedRun.removeGlissandoOutOfEnd`, `dom/DetachedRun.java:52`), and the writer states a glissando
as a pair. A hand-edited MusicXML file can hold it, because `MeasureMapper.resolveSlides` sets a
glissando on any pair of marked notes (`io/musicxml/MeasureMapper.java:1038`). A legacy file can
hold it, because `StaffElementIO` sets the slide from the tag with no check
(`io/StaffElementIO.java:598`). Not checked: whether SongWriter wrote such a file.

**The defect and its fix.** The order word gaps, then glissandos is wrong for the one sequence
above. The structure: `LyricLoadPass` has one entry, `repair`, which fills the word gaps first and
then runs its five repairs. `PlacedLoad.repair` calls it once, after `TerminalLoadPass`, and has no
call to `LyricLoadPass.fillWordGaps`. The stage "word gaps" is then ahead of the repairs, and after
the glissando stage, which is the one real constraint. Terminal and fill commute, so the place
after `TerminalLoadPass` costs nothing.

**Evidence of the old order.** `dom/PlacedLoad.java:54-57`.

**Why not another structure.** Keeping fill before the glissando stage keeps the sequence above
wrong. Placing the glissando stage before fill and leaving fill as its own call keeps two calls
that no constraint separates.

### C8. `TupletLoadPass.Counts` and `Placement`, and the removed count of `BreathMarkLoadPass`, go

**Structure.** `TupletLoadPass.run` and `place` return nothing. The `Counts` record, the `Placement`
enum and the `LOG.info` that reads them go. `BreathMarkLoadPass.removeUnhostedBreathMarks` returns
nothing, and the `LOG.info` and the counter go.

**Evidence.** `Counts` is read only by the `LOG.info` at `dom/TupletLoadPass.java:80-82`.
`Placement` is read only by the switch that fills `Counts` (`:104-109`). In `BreathMarkLoadPass` the
counter is read only by the log (`dom/BreathMarkLoadPass.java:55-60`). Each stage already holds one
change report entry for each thing it dropped or updated, which is what `guides/subsystems/change-report.md`
makes the record of a load. `SpanLoadPass` keeps its per-span `LOG.warn`, which names the reason.

### C9. `RefusedSongException.message` stays

`RefusedSongException` holds a `message` field and overrides `getMessage()` to return it
(`dom/RefusedSongException.java:29-41`). The override gives a non-null type: `Throwable.getMessage`
is `@Nullable` under NullAway. The one consumer branches and calls `getMessage()`
(`io/SongLoadResult.java:85-97`). The other structure is `Objects.requireNonNull(super.getMessage())`
in the override. Its con: a runtime null guard that no constructor can fail, because
`RefusedSongException(String)` always passes a non-null message. The field stays.

### C10. `PendingTuplet.statedRatio` stays `@Nullable`

`null` means that the file states no ratio and the load derives one
(`dom/PendingTuplet.java:33`; `TupletLoadPass.java:126-128`). Both readers produce it: MusicXML when
`<normal-type>` is absent (`io/musicxml/MeasureMapper.java:1140`), and `LineIO` always
(`io/LineIO.java:279`). It is honestly partial: the file states it or does not. A sealed pair of
"stated" and "derived" has the same two cases and one more type.

### C11. `TupletLoadPass.pendingAnchoredAt` and the `startLineIndex` guard stay

`pendingAnchoredAt` answers `@Nullable` for an index with no pending tuplet
(`dom/TupletLoadPass.java:150-158`). It is the callback of `TupletValidator.sitesFrom`, a lookup
that misses for most indices. The `startLineIndex == null` return (`:88-90`) is reached by a song
whose lines are all empty. Such a song comes from an empty file, and `RawLoad.settle` adds an empty
line to it. Both stay.

### C12. `MetronomeMarks.settle`'s `@Nullable ElementLocation` and the `outOfRange` test stay

`settle` answers `null` when every speed is in range (`dom/MetronomeMarks.java`, `settle`), and
`PlacedLoad.repair` turns a location into a refusal (`dom/PlacedLoad.java:61-65`). `settle` also runs
in an edit, where the out-of-range speed is not a refused file. `findings-2.md` C6 settles it. It is
honestly partial.

### C13. The cast in `GlissandoLoadPass.run` stays

`(NoteElement) line.getElement(i)` follows `hasGlissandoWithoutSecondNote`, whose test includes
`instanceof NoteElement` (`dom/GlissandoLoadPass.java:49`; `dom/StaffElementRun.java:257`). The cast
cannot fail. The other structure is a predicate that answers the note. Its con: the two other
callers (`Line.settleGlissandoOutOf`, `DetachedRun.removeGlissandoOutOfEnd`) use the index only, and
take a note that they do not read.

### C14. `LyricLoadPass.repairReported` keeps the comparison of the song before and after

The six repairs report nothing, so the pass compares the lyrics of the whole song before and after
(`dom/LyricLoadPass.java:74-96`). `StaffElement.getLyrics` answers a copy, so the snapshot cannot
alias. The other structure is that `LoadSession.modifyElement` records the line of each
`ElementField.LYRIC` write. Its con: a repair that writes a lyric and writes it back, or writes the
value that is already there, reports a line that did not change. `fillWordGap` guards against the
second with `carrier.equals` (`LyricChain`, `fillWordGap`), and the comparison is exact in both
cases.

### C15. `UserOffset` and the pending offsets stay as step 2 left them

`PendingTrill`, `PendingTuplet` and `PendingEnding` hold `double yOffsetSs` and convert with
`UserOffset.vertical`. `PendingHairpin` holds a `UserOffset`. This is `findings-2.md` D2. `UserOffset`
has no guard. `horizontal` has one production caller, `io/musicxml/NoteMapper.java:176`. `NONE` is
read by `LineElement` and `LineIO:225`.

### C16. The guards that readers reach, and the checked refusals, stay

- `DocumentValidation.requireIndexInRange` (`io/DocumentValidation.java`) throws for a corrupt
  index in a legacy file. A damaged file produces it.
- The `ElementRange` constructor throws for `begin > end`
  (`dom/StaffElementRun.java`, `ElementRange`). Editing code outside the load builds ranges, and no
  load call can fail it after C1.
- `RawLoad.settle`'s empty-song branch (`dom/RawLoad.java:41-43`) converts a file with no line. A
  file produces it.
- `StrandedKeyChangeException` and `SpeedOutOfRangeException` stay sealed under
  `RefusedSongException` (`findings-2.md` C6). `SpeedOutOfRangeException` takes an
  `ElementLocation` that its message reads.
