# Design Pass 33 — Load — Step 2: Class design

Paths are under `src/main/java/songscribe/` unless they start with `src/`. A reference query is
`ide_find_references` on the named symbol, over the whole project unless it says otherwise.

## Decisions

### D1. How a pending ending gets the repeat sections it is judged against

**Decision:** Structure D. `PendingSpan` keeps `anchor()` and `end()`. A sealed sub-interface, which
the beam, the hairpin and the trill implement, declares `spanning(Line, ElementRange)`.
`PendingEnding` has only the method that takes the sections. `SpanLoadPass` has `run` and
`runEndings`. A judge passed by the caller was also checked and refused: the call sites could then
pass a judge that drops the offset of a trill, and `KeyedLoad.stamp` would hold the repeat model.

`PendingSpan` has one variation point, `spanning(Line, ElementRange)` (`dom/PendingSpan.java`).
Three kinds are judged from the line and the range alone. An ending also needs the
`RepeatSections` of the song. `SpanLoadPass.run` builds the sections once and tests the type of each
pending span: `pending instanceof PendingEnding ending` sends an ending to the three-argument
`PendingEnding.spanning(line, range, sections)` (`dom/SpanLoadPass.java:73-82`). So the interface
method of `PendingEnding` is never called. Query: `PendingEnding#spanning(Line, ElementRange)`
answers one usage, a Javadoc `{@link}` in `PendingEnding.java:43`. The only other route to it is
`pending::spanning` in `SpanLoadPass.placeAsStated`, which `run` never reaches with an ending.
`KeyedLoad.stamp` and `StampedLoad.place` call `run` once for each kind, each with a list of one
kind (`dom/KeyedLoad.java:36-38`, `dom/StampedLoad.java:41-43`).

**Structure A — as today.** The pass tests the type and holds the sections.

- Con: `PendingEnding.spanning(Line, ElementRange)` is a member that nothing calls, and it cannot be
  deleted, because the sealed interface requires it.
- Con: the one method that `PendingSpan` exists to vary is bypassed for one of its four kinds, in
  `SpanLoadPass.run`. A new kind that needs a fact about the whole song adds a second type test
  there.

**Structure B — an ending builds its own sections.** `PendingEnding.spanning(Line, ElementRange)`
stays as it is, with `RepeatSections.of(line.getSong())`. The three-argument overload of
`PendingEnding` and the type test in `SpanLoadPass.run` go. `run` calls `pending.spanning` for
every kind.

- Pro: every kind is judged through the interface, and no member is dead.
- Con: the load builds the repeat model once for each pending ending. Commit `b2ed9b57` ("fix:
  build the repeat model once per load pass and paste") added the overload to stop exactly that.
  The result is the same, because `RepeatSections` reads elements, and the placement of a span
  changes none.

**Structure C — the interface takes what a judgment can need.** `PendingSpan.spanning` takes the
sections as a third parameter: `spanning(Line, ElementRange, RepeatSections)`. `SpanLoadPass.run`
builds them once and passes them to every kind. The two-argument method and the type test go.

- Pro: every kind is judged through the interface, no member is dead, and the model is built once
  for each run.
- Con: `PendingBeam`, `PendingHairpin` and `PendingTrill` each take a parameter that they do not
  read.
- Con: `run` builds the repeat model for a list of beams, hairpins or trills, where nothing reads
  it. That is three unused walks of the song in each load.

**Structure D — the pass has an entry for endings.** `PendingSpan` keeps `anchor()` and `end()`,
and loses `spanning`. A sub-interface, for example `SelfJudgedSpan`, declares
`spanning(Line, ElementRange)`, and `PendingBeam`, `PendingHairpin` and `PendingTrill` implement
it. `SpanLoadPass` has `run(Song, List<? extends SelfJudgedSpan<?>>)` and
`runEndings(Song, List<PendingEnding>)`. The second builds the sections once.
`PendingEnding` has only the three-argument method. `KeyedLoad.stamp` calls `runEndings` for
`marks.endings()`.

- Pro: no type test, no dead member, one build of the model, and no unread parameter. The
  signature of each entry states what its kind is judged against.
- Con: none found in the code. It is in *Decisions* because it adds a type, and I am not certain
  that the split of the interface is better than Structure A's one type test.

I lean to D, because it is the only structure in which each kind's method takes exactly what the
kind reads.

### D2. Which type holds a user offset

**Decision:** Structure A. `LineElement` holds one `UserOffset`, and `setUserOffset` is public. The
setters for one axis go. `UserOffset.horizontal(xSs)` and `UserOffset.vertical(ySs)` give an offset on
one axis, so no call site writes a 0. `PendingTrill`, `PendingTuplet` and `PendingEnding` each hold one
`double yOffsetSs`, and convert it with `vertical`. Each write of one axis is the only write to an
element that the same method built, so no write clears the other axis.

`UserOffset` (`dom/UserOffset.java`) states the concept: how far the user moved an element from
the place that layout gives it, on both axes. `LineElement` owns that state and does not use the
type. It holds two `double` fields and gives `getUserXOffsetSs`, `getUserYOffsetSs`,
`setUserXOffsetSs` and `setUserYOffsetSs` (`dom/LineElement.java`). `UserOffset` is used in three
production places: `LineElement.setUserOffset`, which unpacks it, and the components of
`PendingEnding` and `PendingHairpin`. Query: `UserOffset` answers those, the two readers
(`io/musicxml/MeasureMapper.java:632`, `:1015`, `io/LineIO.java:225`, `:412`) and tests.
`PendingTrill` and `PendingTuplet` carry a bare `double yOffsetSs`. A reader of both offsets passes
them as two adjacent `double`s: `layout/DecorationLayouts.java:246`.

Every production write of an offset is in a load. Query: `LineElement#setUserXOffsetSs`, production
scope, answers `LineElement.setUserOffset` and `io/musicxml/NoteMapper.java:175`.
`LineElement#setUserYOffsetSs`, production scope, answers `LineElement.setUserOffset`,
`PendingTrill.java:40`, `TupletLoadPass.java:137` and `io/ReadAnnotation.java:64`.

**Structure A — `LineElement` holds a `UserOffset`.** One field replaces the two. `getUserOffset()`
answers it, and `setUserOffset` stores it. The per-axis getters stay, and read the field. The
per-axis setters go, and each of the four callers above passes a `UserOffset`.
`copyBaseStateFrom` copies one field. `UserOffset` then belongs with `LineElement`, not with the
load.

- Pro: the concept has one type, and its owner holds it.
- Pro: a consumer can take the pair as one value. `DecorationLayouts.shiftByUserOffsets` can then
  stop passing two adjacent `double`s. That change is row 18's.
- Con: none found in the code. It is in *Decisions* because the change is to `LineElement`, which
  an earlier pass reviewed, and its other consumer is layout, which a later row owns.

**Structure B — `UserOffset` stays a carrier of the load.** `LineElement` keeps two fields.
`UserOffset` stays the parameter object of a pending mark that has both axes.

- Pro: `PendingHairpin` cannot take its two offsets transposed (`MeasureMapper.java:1015`).
- Con: the pair has two forms. `UserOffset.java` documents the concept, and `LineElement.java`
  documents it again under "The offsets".
- Con: `LineElement.setUserOffset` exists only to unpack the type into the two fields.

**Structure C — `UserOffset` dissolves.** `PendingHairpin` takes `xOffsetSs` and `yOffsetSs`.

- Con: `MeasureMapper.buildHairpin` (`:1015`) then passes two adjacent `double`s, which a call
  site can transpose and the compiler accepts.

I lean to A, because B's two cons are the tell of a concept with two types, and A has no con in the
code.

## Confirmations

**Decision:** confirmed as written, except C9, which has its own line.

### C1. The four phase types stay, one type for each phase

`RawLoad`, `KeyedLoad`, `StampedLoad` and `PlacedLoad` are each one concept: the song at one point
of the load, named by what is true of it. Each transition returns the next type, so
`SongLoad.run` cannot run them out of order (`dom/SongLoad.java:75`). The three reasons that the
transitions carry are real constraints between stages: `RawLoad.settle`, `KeyedLoad.stamp`,
`StampedLoad.place`. `PlacedLoad` holds no marks, which is what its Javadoc states: the marks end
there.

The other structure is four private methods of `SongLoad` called in sequence. Its con: nothing
then stops an edit of `run` from calling the tie placement before the stamp, which makes
`Tie.judge` compare notes that have no sounding alteration (`dom/KeyedLoad.java`, Javadoc of
`stamp`).

Each phase is built at one site. Queries: `RawLoad` answers `SongLoad.java:75`; `KeyedLoad` answers
`RawLoad.java:46`; `StampedLoad` answers `KeyedLoad.java:40`; `PlacedLoad` answers
`StampedLoad.java:44`. The other usages are declarations and Javadoc links.

### C2. The lyric repairs of a load get a type: `LyricLoadPass`

`PlacedLoad` is two concepts. It is the last phase, and it is also the load pass of the lyrics.
Every other stage of `repair` is one call to a pass or to the owner of a rule: `AttachmentLoadPass`,
`GlissandoLoadPass`, `TerminalLoadPass`, `BreathMarkLoadPass`, `MetronomeMarks.settle`. The lyric
stage is written out in the phase: six calls to `LyricRun` methods (`dom/PlacedLoad.java:68`,
`:73`, `:76`, `:77`, `:80`, `:81`), the choice of which repair is reported under which
`RecordedChange`, the choice that two are not reported, and two private helpers,
`repairLyricsReported` and `lyricsOf`, that find the changed lines.

The structure: `dom/LyricLoadPass`, a final class in the form of the other passes. It holds the
six calls, the reporting choices and the two helpers. `PlacedLoad.repair` calls it. `PlacedLoad`
keeps `song` and the order of the stages, and nothing else. Whether the pass has one entry or two
depends on the order that step 3 settles for `fillWordGaps`, which today stands two stages ahead
of the other five.

The con that rules out the structure of today: the report entries of the lyric repairs have no
member whose contract can state them. `repair` documents the order of the stages, and the helpers
are private. Each other pass states its entries in the `@effects` of its `run`. Four test classes
check the lyric entries today with no contract to derive from: `RepeatLyricLoadTest`,
`SongEndChainLoadTest`, `PairedGraceMelismaLoadTest` and `GraceHostMelismaLoadTest`
(`src/test/java/songscribe/dom/`).

Only the load calls the six methods. Queries: `LyricRun#fillWordGaps`, `#endChainsAtRepeats`,
`#endWordsAtSongEnd`, `#stopMelismasAtSongEnd`, `#endMelismasBeforePairedGraceNotes` and
`#repairGraceHostMelismas` each answer one code usage, in `PlacedLoad.repair`.

### C3. `LeadingBarLoadPass` dissolves into `SongStartRule`

`LeadingBarLoadPass` is not a concept of its own. Its `run` calls
`SongStartRule.removeLeadingBars(song)` and logs the count at `info`
(`dom/LeadingBarLoadPass.java:39-44`). The rule, its contract and its report entries are all
`SongStartRule`'s, and the Javadoc of `run` says only "as `SongStartRule#removeLeadingBars`".

The structure: `PlacedLoad.repair` calls `SongStartRule.removeLeadingBars(song)`, as it calls
`MetronomeMarks.settle(song)`. `LeadingBarLoadPass` is deleted. `removeLeadingBars` returns
nothing, because the log was the only reader of its count. Query:
`SongStartRule#removeLeadingBars` answers two calls: `SongStartRule.apply` (`:65`), which drops the
result, and `LeadingBarLoadPass.run` (`:40`).

The log line goes with the class. It is not a con: the change report holds one entry for each line
that lost a barline, and `guides/conventions/logging.md` keeps `info` for a lifecycle milestone.

### C4. The passes are not abstracted behind an interface

No `LoadPass` interface exists, and none is added. What would vary is nothing that a caller
selects. The stages run in one fixed order, each for a stated reason (`RawLoad.settle`,
`KeyedLoad.stamp`, `StampedLoad.place`, `PlacedLoad.repair`). Their inputs differ: `TupletLoadPass`,
`SpanLoadPass` and `TieLoadPass` each take a list of a different mark, and the repairs take the song
alone. `RawLoad.settle` and `PlacedLoad.repair` throw different refusals. The con of an interface:
a list of passes would turn the nine order reasons of `PlacedLoad.repair` into the order of a list
literal, and would need one signature for stages that take different things.

`TerminalLoadPass` and `AttachmentLoadPass` each stay a type. Each holds a rule that no other type
holds, with its own report entry: a final double barline that is not last
(`dom/TerminalLoadPass.java`), and an attachment on an element that cannot hold it
(`dom/AttachmentLoadPass.java`).

### C5. `SongLoad.run` keeps the form of a callback

A reader gives `run` a `SongBuild`, and `run` owns both ends of the load: `Song.newInLoad` before
the build and `openForEditing` after the stages (`dom/SongLoad.java:71-77`). `SongBuild` has two
exception parameters because the two readers throw different checked exceptions:
`io/LegacySongLoader.java:84` gives `SAXException` and `IOException`, and
`io/musicxml/SongMapper.java:56` gives `SAXException`. Those are the only production callers of
`run`; the query `SongLoad#run` answers them and three test callers.

The other structure is two calls, `begin` and `finish`, with the reader's code between them. Its
con: a reader can then return without `finish` and keep a song that is in a load, in which no
edit records an undo entry (`dom/LoadSession.java`, class Javadoc).

### C6. The refusals stay a sealed type with two cases

`RefusedSongException` permits `StrandedKeyChangeException` and `SpeedOutOfRangeException`. What
varies is what the user is told, and the one consumer branches on it with no default arm:
`SongLoadResult.refused` (`io/SongLoadResult.java:92-97`). A stranded key change gets its own
alert with the line number (`ui/component/ScoreView.java:386`). A speed out of range is shown as a
damaged file. `dom` cannot build the `SAXException` of a damaged file itself, so the second type
is needed.

`KeyInheritance.settleAfterParsing` throws its refusal, and `MetronomeMarks.settle` returns a
nullable location that `PlacedLoad.repair` turns into one (`dom/PlacedLoad.java:86-90`). That
difference stays: `settle` also runs in an edit, where an out-of-range speed is not a refused
file.

### C7. `SongLoadResult.Success` holds the `LoadedSong`

"A loaded song with the report of its load" has two types with the same two components:
`SongLoad.LoadedSong(Song, ChangeReport)` (`dom/SongLoad.java:48`) and
`SongLoadResult.Success(Song, ChangeReport)` (`io/SongLoadResult.java:41`). `Success.loaded`
copies one into the other (`:43-45`). Both production producers of a `Success` go through it:
`io/LegacySongLoader.java:91` and `io/musicxml/MusicXmlReader.java:53`. Query:
`SongLoadResult.Success`, production scope, answers no other construction.

The structure: `record Success(SongLoad.LoadedSong loaded)`. The factory `loaded` goes. The one
reader, `ScoreView.openFile` (`ui/component/ScoreView.java:316`), matches the nested record.

The con that rules out the structure of today: a component added to `LoadedSong` is dropped at
`SongLoadResult.java:44` with no compile error. `LoadedSong` cannot dissolve into `Success`
instead, because `dom` does not see `io`.

### C8. The marks have one type each, and `PendingMarks` is one concept

`PendingMarks` is what a reader hands to the load: one list for each kind of mark. Its six
components have six different element types, so no call site can transpose two
(`io/musicxml/MeasureMapper.java:265`, `io/LineIO.java:286`). `PendingBeam` and `PendingTrill` are
each one kind of `PendingSpan`. `PendingTie` is not a `PendingSpan`, and stays apart: a tie has no
end to state, and `Tie` is not a `Span`, so `TieLoadPass` judges it with `Tie.judge` and not with a
`spanning` factory (`dom/TieLoadPass.java`). `PendingMarks.NONE` has a production reader,
`io/OriginalBodyReader.java:140`.

### C9. The owner of each invariant that no type carries today

**Decision:** confirmed, with one change. The rule that the anchor and the end of a mark are on one
line, the end at or after the anchor, has one owner: a value type for the pair, which is a component
of all four pending spans and of `PendingTuplet`. Step 3 builds it.

Step 3 decides the form of each.

- **A phase exists only as the result of the transition before it.** Owner: the phase types. Today
  each is a record whose constructor every class of `dom` can call.
- **A song in a load is opened for editing once, after the stages.** Owner: `LoadSession`, which
  already holds the song and the report. Today `Song.openForEditing` states it as a precondition,
  and `SongLoad.run` calls it on the song (`dom/SongLoad.java:77`).
- **A `LoadedSong` is the result of a load.** Owner: `SongLoad`. Today the record has a public
  constructor.
- **The anchor and the end of a pending mark are on one line of the song, the end at or after the
  anchor.** Owner: the pending mark, that is `PendingSpan` and `PendingTuplet`. Today each record
  states it as a `@param` clause, `MeasureMapper.pairsOnOneLine` checks it for one reader, and
  `SpanLoadPass.place` throws `IllegalArgumentException` for an anchor in no line.
- **An ending has no horizontal offset.** Owner: `PendingEnding`. Today it takes a `UserOffset`, and
  both readers pass zero for X: `MeasureMapper.java:632`, with a comment that the writer states
  none, and `LineIO.java:412`. This follows D2.

### C10. Dead members

- `SpeedOutOfRangeException.location()` and its field `location`. Query:
  `SpeedOutOfRangeException#location()` answers one usage, `SongLoadTest.java:425`. The one
  production consumer of the exception reads `getMessage()` (`io/SongLoadResult.java:96`). Both are
  deleted. The constructor keeps its `ElementLocation` parameter, which the message is built from.
- `PendingEnding.spanning(Line, ElementRange)`: see D1, which decides what replaces it.
- `StrandedKeyChangeException.lineNumber()` is not dead: `ScoreView.java:386` reads it.
