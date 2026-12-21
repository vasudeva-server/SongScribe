# Check Findings

- **Status:** Fixed
- **Scope:** `/check develop..HEAD` — design pass 16d2, steps 2 to 7b, plus one settings commit
- **Diagnosis agent:** a686b703693caec70
- **Confirming agent:** ab458056ab3fe461b

Terms used in every fix. A MusicXML file is a list of measures, and each measure is a list of
children: notes, barlines, `<direction>`s, `<print>` (which starts a new line of the song) and
`<attributes>`. The reader first walks every child once (`MeasureMapper`), building the lines, notes
and barlines and producing a list of `WalkedChild` records. Passes then read that list:
`SpanPairing` pairs span marks, `DirectionMarks` binds annotations and metronome marks. A damaged mark
is "dropped": left out of the song and reported in the Messages panel through `DroppedMarks`. The
legacy format is read by `StaffElementIO`, `LineIO` and `AnnotationIO` under `src/main/java/songscribe/io/`.
Every MusicXML class named below is in `src/main/java/songscribe/io/musicxml/`, and every MusicXML test
in `src/test/java/songscribe/io/musicxml/`.

Every fix follows `.claude/rules/ide.md`, `.claude/rules/contracts.md` and
`guides/conventions/comments.md`. A fix that touches a test reads `guides/conventions/testing-common.md`
and `guides/conventions/testing-unit.md` first. A fix in the MusicXML reader reads
`guides/subsystems/musicxml.md`; a fix that drops or reports a mark also reads
`guides/subsystems/change-report.md`. No fix compiles or runs tests; the final check does.

## ✅ Fix 1: Leave the legacy annotation state at `</annotation>` whatever the annotation held

**Agent:** opus, medium

**Place.** `StaffElementIO.StaffElementReader.endElement11`, the branch for `Where.ANNOTATION`; and
`AnnotationIO.AnnotationReader.endElement11` with its private `build`.

**What is wrong.** The annotation reader's `endElement11` returns null both for "this tag does not end
the annotation" and for "the annotation ended with no text and is dropped". The element reader leaves
the annotation state only on a non-null result, so after an annotation with no text it stays in that
state for the rest of the line: the closing `</note>` and every later note are swallowed, and the line
is cut short or the file is refused.

**Change.**

- `AnnotationReader.endElement11` returns nothing. It records leaf tags as it does now.
- `AnnotationReader` gains a finishing method, called when `</annotation>` closes, that returns the
  annotation or null. Its Javadoc: null when the annotation has no text, and such an annotation is not
  attached. `build` becomes that method or is called only by it.
- In `StaffElementReader.endElement11`, the annotation branch checks itself for the closing
  `AnnotationIO.XML_ANNOTATION` tag, as the lyric branch below it checks `XML_LYRIC`. On that tag it
  sets `where` back to `Where.ELEMENT` unconditionally, calls the finishing method, and attaches the
  annotation only when one was returned. Every other tag goes to `AnnotationReader.endElement11`.

**Tests.**

- `AnnotationIOTest`: the helper that reads an annotation calls the finishing method for the result;
  `testAnAnnotationWithNoTextIsDroppedRatherThanImported` asserts the finishing method returns null.
- Add one legacy reader test, beside the other legacy line tests that read a whole document: a legacy
  line whose first note carries an `<annotation>` with no text keeps every one of its notes, and that
  note has no annotation.

**Guides.** `guides/subsystems/load.md`.

**Result:** Before, the old-format reader stayed "inside the annotation" after an annotation with no
text, so it swallowed the end of that note and every later note on the line: the line came out short,
or the file was refused. Now the end of an annotation always returns the reader to the note, whatever
the annotation held, and an annotation with no text is simply left off the note. In the code, the
annotation reader's per-tag method returns nothing, and a new `finish()` gives the annotation or null;
the note reader recognizes the closing `</annotation>` itself, as it already did for lyrics. The
reader's `inAnnotation` flag was removed: a fresh reader is made for each annotation and only ever
sees tags inside it, so the flag could no longer change anything. The new test,
`LegacyDamagedMarkTest.testAnAnnotationWithNoTextIsDroppedAndTheRestOfTheLineIsKept`, checks that the
line keeps as many elements as the same line without the annotation, and that the first note has no
annotation. `guides/subsystems/load.md` says nothing about the annotation reader, so it needed no
change.


## ✅ Fix 20: State the legacy annotation's fallback to the default, and test the placement fallback

**Agent:** sonnet, low

Uses the finishing method that Fix 1 adds to `AnnotationIO.AnnotationReader`.

**Place.** The Javadoc of that finishing method; `AnnotationIOTest`.

**What is wrong.** A malformed `<alignment>` or `<placement>` in a legacy annotation is logged and read
as the default, and no contract says so. `AnnotationIOTest` tests the alignment fallback
(`testAnAlignmentNamingNoAlignmentLeavesTheDefault`) and has no placement case.

**Change.** Add to the finishing method's Javadoc: an alignment or a placement that names none reads as
the default (`Annotation.DEFAULT_ALIGNMENT`, `Annotation.DEFAULT_PLACEMENT`). Add a placement-fallback
test in the same table shape as the alignment one, asserting `Annotation.DEFAULT_PLACEMENT`.

**Result:** The finishing method's Javadoc was silent about what a malformed alignment or placement
reads as; it now says both read as the defaults. Only the alignment fallback was tested; a new table
test (unknown word, wrong case, empty tag) now checks that a malformed placement reads as the default
placement. Not compiled or run, per the fix rules.

## ✅ Fix 10: Make `uniqueAttachment` only the refusal

**Agent:** sonnet, medium

**Place.** `songscribe.io.DocumentValidation.uniqueAttachment`; its callers `StaffElementIO`'s private
`attach` and `OriginalBodyReader` (the line that writes a `TempoChangeAttachment`);
`DocumentValidationTest`.

**What is wrong.** The method is named for an attachment but returns a `PutAttachment` write that is
not tied to the element it checked, so a caller can check one element and write another. Its `@return`
repeats the name.

**Change.**

- Rename it to `refuseSecondAttachment(StaffElement element, Attachment attachment)`, returning `void`.
  It throws when the element already carries an attachment of that kind. Javadoc: "A document that gives
  an element two attachments of one kind is damaged: the reader refuses it rather than let the second
  replace the first." No `@return`.
- Each caller calls it, then writes `new ElementWrite.PutAttachment(attachment)` itself, to the same
  element.
- Remove the doubled blank line after the method.
- Class Javadoc of `DocumentValidation`: "The refusals of a damaged document, and the conversions of the
  values a document states. Each refusal states, in the message of its `DamagedDocumentException`, what
  was damaged."

**Tests.** In `DocumentValidationTest`, `testAnAttachmentOfAnotherKindIsAccepted` puts a fermata on the
note through `ElementWrite`, then asserts only that `refuseSecondAttachment` for a dynamic does not
throw (`assertThatCode(...).doesNotThrowAnyException()`). `testASecondAttachmentOfOneKindIsRefused`
calls the new method.

**Result:** `uniqueAttachment` checked one element and handed back a write that a caller could aim at
another. It is now `refuseSecondAttachment`, which only refuses; `StaffElementIO.attach` and
`OriginalBodyReader` call it and then write the attachment to the same element themselves. A document that
gives an element two attachments of one kind is still refused, with the same message. The two tests call
the new method; the "another kind" test now asserts only that no refusal is thrown. Not compiled or run
(the final check does that).

## ✅ Fix 38: Assert the message of the second-attachment refusal

**Agent:** sonnet, low

Uses `DocumentValidation.refuseSecondAttachment` from Fix 10.

**Place.** `DocumentValidationTest.testASecondAttachmentOfOneKindIsRefused`.

**What is wrong.** The class Javadoc of the test promises that each refusal names what was damaged, and
every other refusal test in the class checks the message; this one does not.

**Change.** Add `.withMessageContaining(...)` naming the refused attachment. The message today names the
attachment's class (`FermataAttachment`); assert on that name, derived from the class
(`FermataAttachment.class.getSimpleName()`), not a literal.

**Result:** The second-attachment refusal test only checked the exception type. It now also asserts that the message contains the refused attachment's class name, taken from the class, so a refusal that stops naming what was damaged fails the test.

## ✅ Fix 3: Refuse a key number that does not fit, and convert it to a `Key` at the boundary

**Agent:** opus, medium

**Place.** `ProxyMusicAccess.keyFifths`; `MeasureMapper.mapAttributes` and `MeasureMapper.applyFifths`;
`NoteMapper.positiveCount`; `DocumentValidation`; `MusicXmlUnwrittenMarkReadTest`.

**What is wrong.** `keyFifths` turns the file's arbitrary-size `<fifths>` into an `int` with
`intValue()`, keeping the low 32 bits, so `<fifths>4294967297</fifths>` reads as G major and is saved
back as such. The raw `int` then crosses two methods of the walk before `Key.ofFifths` judges it.

**Change.**

- Add to `DocumentValidation` one member that answers whether a document's `BigInteger` fits an `int`,
  and returns it as an `int` (for example a nullable `Integer` result, null when it does not fit). Use
  it in `NoteMapper.positiveCount`, which keeps its own "positive" test and still answers null (an
  unreadable tuplet count drops the tuplet, it does not refuse the file).
- `ProxyMusicAccess.keyFifths` returns a `Key`: it requires `<fifths>`, refuses a number that does not
  fit an `int` with a message naming `<fifths>`, and converts through
  `DocumentValidation.convert(new TagName(MusicXmlTags.FIFTHS), fifths, Key::ofFifths)`. Keep its
  Javadoc sentence on absence.
- `MeasureMapper.applyFifths` takes the `Key` and no longer converts.

**Tests.** Add a row to `MusicXmlUnwrittenMarkReadTest` (or a refusal test beside
`testAKeyWithNoFifthsIsRefused`): a `<fifths>` one past `Integer.MAX_VALUE` is refused. Derive the
number from `Integer.MAX_VALUE`, not a literal.

**Result:** A key number too large for an `int` used to be cut down to its low 32 bits, so a file with
`<fifths>4294967297</fifths>` opened in G major and was saved back that way. Such a file is now refused,
and the message names `<fifths>`. The file's number becomes a SongScribe key in one place, where the
key is read, so the rest of the reader handles only a key that is valid. `DocumentValidation.intValueOrNull`
answers whether a file's number fits an `int`; the tuplet count uses it too and, as before, drops a tuplet
whose count does not fit rather than refusing the file. Departures: the reading method is renamed
`ProxyMusicAccess.key` and the walk's method `MeasureMapper.applyKey`, because both now deal in a key,
not a number. The refusal is the new test `testAKeyWhoseFifthsDoesNotFitAnIntIsRefused` beside
`testAKeyWithNoFifthsIsRefused`, and it also checks that the message names `<fifths>`.

## ✅ Fix 4: Create the merged repeat sign at the backward half, and stop patching the walk's output

**Agent:** opus, medium

**Place.** `MeasureMapper`: `ChildSite`, `RepeatMerge`, `flatten`, `walk`, `pairMergedRepeats`,
`repeatLeftPartner`, `walkBarline`, and the class Javadoc. `WalkedChild`: `BarlineChild.withRole`,
`BarlineRole.BackwardHalf`.

**What is wrong.** SongScribe's one "end repeat and start repeat" element is stored as a backward-repeat
barline followed by a forward-repeat barline. Today a pre-pass marks the two halves on mutable
`ChildSite`s; the walk records the backward half as placing nothing; at the forward half it creates the
merged element, reaches back into the result list by stored index, casts the entry to `BarlineChild`
and replaces it. That works only while the result list mirrors the input one for one, which is why
`OtherChild` placeholders exist.

**Change.**

- When `walkBarline` meets a backward-repeat barline (`ElementType.REPEAT_RIGHT`), it runs the existing
  look-ahead (`repeatLeftPartner`) over the sites after it. If a forward half follows, it appends
  `ElementType.REPEAT_LEFT_RIGHT` now and gives this barline the `Own` role with that element. The walk
  remembers the merged element in a field until the forward half is walked.
- The forward half (the next barline, which the look-ahead identified) gets the `ForwardHalf` role with
  the remembered element; it appends nothing. Clear the remembered element there.
- Delete `ChildSite.merge` (make `ChildSite` immutable, or a record), `RepeatMerge` and its three
  records, `pairMergedRepeats`, the `walked` parameter of `walkBarline` with its cast and comment,
  `BarlineChild.withRole`, and `BarlineRole.BackwardHalf`. The walk need no longer keep its result list
  aligned with its input; Fix 5 removes the placeholders.
- Behavior that must stay: a line break (a new-system `<print>`) or a note between the two barlines
  keeps them two signs; the merged element hosts the ending mark of both halves and the annotation
  stated before the backward half; a direction between the halves binds past the merged element.
- Add to the class Javadoc of `MeasureMapper`, beside the paragraph on where a `<key>` lands: a backward
  repeat directly followed by a forward repeat is read as one combined repeat sign; a line break or a
  note between them keeps them two signs, because a combined sign cannot straddle a line.

**Tests.** No change. `MusicXmlBarlineReadTest` and the annotation-on-a-barline cases of
`MusicXmlAnnotationTest` cover the result; `testARepeatEndedOnOneLineAndOpenedOnTheNextStaysTwoSigns`
covers the line-break case.

**Result:** Before, a pre-pass marked the two halves of a combined repeat sign, the walk let the
backward half place nothing, and at the forward half it created the combined sign and went back to
rewrite the backward half's entry in the list it had already built. Now the walk decides at the
backward half: when the look-ahead (renamed `forwardHalfFollows`, returning yes or no) finds the
forward half before any note or line break, it places the combined sign there, as the backward
half's own element, and remembers it; the next barline, which the look-ahead has shown is the
forward half, takes the remembered sign and places nothing. No entry is ever rewritten, so the walk's
list no longer has to line up one for one with the file's children. `ChildSite` is a record, and the
merge marks, `withRole` and the backward-half role are gone. What a user sees does not change: the
writer puts nothing between the two halves that adds an element to the line, so the combined sign
lands in the same place; the ending markers of both halves and the annotation before the backward
half still bind to it, and a direction between the halves still binds past it. The class Javadoc of
`MeasureMapper` states the combined-sign rule. The choice of barline role moved into a private
`barlineRole`, so `walkBarline` only wraps the role with its line and measure.

## ✅ Fix 2: Hold one waiting metronome mark, because a note holds one

**Agent:** opus, medium

**Place.** `DirectionMarks.bindMetronomes`, its Javadoc, the Javadoc of `put`, and the private record
`TempoChange`; `MusicXmlDroppedMarkReadTest`.

**What is wrong.** The pass keeps one waiting slot for a tempo change and one for a beat change, but both
are `MetronomeAttachment`s of kind `AttachmentKind.METRONOME`, and `ElementWrite.PutAttachment` replaces
an attachment of the same kind. With both before one note, the beat change silently overwrites the tempo
change, and a hidden tempo change is still reported as "hidden tempo shown".

**Change.**

- One waiting slot for the next note's metronome mark, holding either a tempo change (with its
  "shown hidden" flag) or a beat change; a small sealed type or one record serves.
- A second metronome mark of either sort before the note drops the waiting one with
  `MarkDamage.DUPLICATE` under the heading of the dropped mark's own sort (`TEMPO_CHANGES_REMOVED` or
  `BEAT_CHANGES_REMOVED`). At the end of the part the waiting mark is dropped with `MarkDamage.UNBOUND`
  under its own heading.
- "Hidden tempo shown" is recorded only when a tempo change is put on its note.
- The `put` Javadoc states: every element a direction binds to is new, and a note's one waiting
  metronome mark is put once, so no attachment of the same kind can be there to replace.
- The `bindMetronomes` sentence on a second mark states the promise: inside a line, of two metronome
  marks before one note the later is kept and the earlier is dropped and reported. (Before the first
  line a second direction is refused; leave the first-measure sentence to Fix 5.)

**Tests.** Add a row to `droppedMarkCases` in `MusicXmlDroppedMarkReadTest`: a tempo change and then a
beat change before one note make one entry, `TEMPO_CHANGES_REMOVED` with `MarkDamage.DUPLICATE`, and
the notes stay. Put a song tempo first so the tempo change is not taken as the song's tempo, as the
"two tempo changes before one note" row does.

**Result:** With a tempo change and then a beat change before one note, the beat change silently replaced
the tempo change on that note, nothing was reported, and a hidden tempo change could still be reported as
shown. The pass now keeps one waiting metronome mark (a private sealed type `WaitingMetronome`, with a
tempo change and a beat change as its two sorts, each naming its own report heading). A second mark of
either sort before the note drops the waiting one as a duplicate under the dropped mark's own heading; a
mark that no note follows is dropped as unbound under its own heading; "hidden tempo shown" is recorded
only when a tempo change lands on its note. The `put` and `bindMetronomes` Javadocs say so. A new row of
`droppedMarkCases` covers a tempo change then a beat change before one note. Not compiled or run, per the
fix rules.

## ✅ Fix 5: Keep the first-measure tempo rule, and remove the measure index from the walked children that do not need it

**Agent:** opus, medium

Comes after Fix 4 (which removes the reason for `OtherChild`) and Fix 2 (which rewrites
`bindMetronomes`).

**Place.** `WalkedChild` (the interface method `measureIndex`, the five records, `OtherChild`);
`MeasureMapper.walk` and the construction sites; `DirectionMarks.bindMetronomes`.

**What is wrong.** Every walked child stores its measure index, but only `bindMetronomes` reads it: once
to take "the first measure" from the first child, which is always measure 0, and once to ask whether a
tempo direction is in that measure. An empty-list guard exists only for that lookup, and the lookup
makes the pass depend on being handed the whole part in order. The Javadoc promises the first tempo of
the first measure is the song's tempo "wherever in the measure it sits", which no file holds.

**Constraint.** The first-measure rule stays. SongScribe 2.0.0 (`SoftwareProvenance.MIN_VERSION`) wrote
the song's tempo inside measure 1, after `<print>` and `<attributes>` and just before the first note, in
files written before 2026-08-08 (the writer's `tempoForElement` at commit `4fc5d7e34`); the reader
accepts those files, and `MusicXmlTempoReadTest.testHidingTheMetronomeKeepsTheBeatAndTheBpm` and
`testAHiddenSongTempoIsShownAndReportedOnTheFirstLine` feed that layout. Today's writer puts it before
the first `<print>`, which the walk reads as a `LeadingDirection`.

**Change.**

- Remove `measureIndex` from the `WalkedChild` interface and from `NoteChild`, `BarlineChild` and
  `LeadingDirection`. `DirectionChild` carries instead a boolean component `inFirstMeasure` computed by
  the walk (a fact of the direction, not a mode).
- Delete `OtherChild`. The walk emits no walked child for a `<print>`, an `<attributes>` or an unknown
  child.
- The walk compares against a named constant for the position of the first measure (0); the
  `children.getFirst()` lookup and the empty-list guard in `bindMetronomes` go.
- `bindMetronomes` Javadoc, first sentence: "With no tempo before the first line, the first tempo of the
  first measure, which comes before that measure's first note, is the song's own tempo and binds to no
  note: SongScribe 2.0.0 wrote the song's tempo there before it wrote it ahead of the first line."

**Tests.** No change; `testATempoInALaterMeasureIsAChangeOnItsNoteWhenTheFirstMeasureStatesNone` stays.

**Result:** Before, every walked child (notes, barlines, directions and a placeholder for each other
child) stored the number of its measure, and the tempo pass took "the first measure" from the first
child of the list, after a guard for an empty list. Now only a direction inside a line records one fact
of its place: whether it is in the first measure, which the walk decides against a named constant for
the first measure's position. Notes, barlines and the direction before the first line carry no
measure, and the placeholder is gone: a `<print>`, an `<attributes>` or an unknown child adds nothing to
the list. The tempo pass no longer looks at the head of the list, so it no longer needs the whole part
in order. What a user sees does not change: a file from SongScribe 2.0.0 that holds the song's tempo in
the first measure still opens with that tempo as the song's tempo, and a tempo in a later measure is
still a change on its note. The `bindMetronomes` Javadoc now says where 2.0.0 put that tempo instead of
promising "wherever in the measure it sits". Not compiled or run, per the fix rules.

## ✅ Fix 21: Unpack each `<direction>` once, in the walk

**Agent:** sonnet, medium

Comes after Fix 5 (which reshapes `DirectionChild`).

**Place.** `DirectionMarks.readDirection`, `DirectionContent`, `annotationOf`, `descriptionOf`,
`bindAnnotations`, `bindMetronomes`; `MeasureMapper.walkDirection`; `WalkedChild.DirectionChild` and
`LeadingDirection`; `SpanPairing.pairHairpins`.

**What is wrong.** The annotation pass and the metronome pass each unpack every direction's placement,
words and metronome. When a direction holds several `<metronome>`s the last wins, while for several
`<words>` the first wins; the writer emits one of each per direction.

**Change.** Move the unpacking into the walk: `walkDirection` reads the direction's placement, its words
and its metronome once, and `DirectionChild` and `LeadingDirection` carry that content (a package-level
record replacing `DirectionMarks.DirectionContent`; give it a purpose Javadoc). Read the first
`<metronome>` and the first `<words>` alike. If `pairHairpins` still needs the wedges, the content
carries them too, so no pass reads the raw `Direction`. The two passes read the carried content.

**Result:** The annotation pass, the metronome pass and the hairpin pass each used to dig into the raw
`<direction>` themselves, and they disagreed: with several `<metronome>`s the last won, with several
`<words>` the first did. The walk now unpacks each direction once into a new `DirectionContent` record
(placement, first words, first metronome, every wedge), and `DirectionChild` and `LeadingDirection`
carry it; no pass reads the raw `Direction` any more. The first `<metronome>` now wins, like the first
`<words>`. The writer emits one of each, so SongScribe's own files read the same. Not compiled or run,
per the fix rules.

## ✅ Fix 26: Refuse a direction before the first line that holds more than the song's tempo

**Agent:** sonnet, medium

Uses the carried direction content from Fix 21.

**Place.** `DirectionMarks.bindMetronomes`, the `LeadingDirection` branch; `MusicXmlBeforeFirstLineReadTest`.

**What is wrong.** A direction before the first line is read only for its metronome. A `<wedge>` or an
annotation (words with a placement) in it is dropped with no report, though a direction there with no
tempo, or a second one, is refused.

**Change.** In the `LeadingDirection` branch, refuse the document (`DocumentValidation.corrupt`) when the
direction holds a wedge or annotation words, with a message naming what it found; the metronome and its
tempo description (words with no placement) are what it may hold.

**Tests.** Add a row to `refusedCases` in `MusicXmlBeforeFirstLineReadTest`: a tempo direction that also
holds a wedge, before any line, is refused.

**Result:** A wedge or an annotation's words in the direction before the first line used to vanish
with no report, because that direction was read only for its tempo. Now a document with either there
is refused as damaged, and the message names which one. The tempo and its description are still
accepted. Two new test rows cover the refusals, a tempo that also holds a wedge and a tempo that also
holds an annotation's words, using the new `metronomeWithWedge` and `metronomeWithAnnotationWords`
fixture helpers. The rows assert the document is refused as damaged, not the message text.

## ✅ Fix 31: One member for "drop the waiting mark as a duplicate, then wait with the new one"

**Agent:** sonnet, low

Comes after Fixes 2 and 21.

**Place.** `DirectionMarks.bindAnnotations` and the one metronome site of `bindMetronomes`; `DroppedMarks`.

**What is wrong.** Each site calls `dropped.dropPending(heading, MarkDamage.DUPLICATE, pending)` and then
builds `new Unbound<>(mark, line)`.

**Change.** Add one member to `DroppedMarks` that drops the pending mark as a duplicate under the given
heading and returns the new `Unbound` for the new mark and line. Use it at both sites.

**Result:** Two places in the reader each dropped a waiting mark as a duplicate and then built a new waiting
record by hand. Both now call `DroppedMarks.replacePending`, which does both steps, so the two cannot drift
apart. Reader behavior is unchanged. The member takes a function that gives the heading from the dropped
mark itself, so a tempo change replaced by a beat change is still reported under the tempo-change heading.
`DirectionMarks.dropWaiting`
stays, for the end-of-measure "unbound" drop only. Not compiled or tested; the final check does that.

## ✅ Fix 14: Cut the tempo builder's Javadoc to the meaning of null

**Agent:** haiku, low

**Place.** `DirectionMarks.buildTempo`.

**Change.** Delete the paragraph that says a hidden metronome with no description "is shown rather than
dropped ... See `MetronomePrint#marking`". Keep the `@param description` clause. The promise is already
stated on the `shownHidden` component of `BuiltTempo`.

**Result:** The Javadoc of `DirectionMarks.buildTempo` no longer repeats the promise about a hidden metronome with no description. It keeps only the `@param description` clause, which says what `null` means. That promise still stands on `BuiltTempo.shownHidden`. The method's behavior is unchanged, and the Javadoc change alone needs no new test.

## ✅ Fix 23: Read a note's one `<notations>` block

**Agent:** sonnet, low

**Place.** `NoteMapper.notationChildren`.

**What is wrong.** It merges the children of every `<notations>` block of a note, but the writer always
writes one (`NoteBuilder.notationsOf`) and only SongScribe-written files are read.

**Change.** Read the note's one `<notations>` block (none when absent). Do not add a check for a second
block.

**Result:** Reading a note's tie, tuplet, trill and articulation marks used to merge the children of every `<notations>` block on the note. It now reads only the first block, and none when the note has no block. Files SongScribe wrote have one block, so nothing changes for them.

## ✅ Fix 9: Key the movable marks by the model's articulation type

**Agent:** sonnet, medium

**Place.** `NoteMapper`: `MovableMark`, `NoteNotations`, `readNotations`, `noteWrites`,
`addAttachmentWrites`, `addArticulationWrite`.

**What is wrong.** A private enum `MovableMark` (accent, staccato, fermata) keys a map that is never
iterated; the accent and the staccato are each paired by hand with `ArticulationType`, which has exactly
those two values, and the fermata, an attachment, rides in the same map.

**Change.** `NoteNotations` holds an `EnumMap<ArticulationType, UserOffset>` and a separate nullable
fermata offset. `readNotations` fills the map by looping over `ArticulationType` with each type's tag
name; `noteWrites` loops over the map to add the articulation writes; `addAttachmentWrites` reads the
fermata offset. Take each articulation type's tag name from one table both directions can use: if the
writer already pairs `ArticulationType` with `MusicXmlTags.ACCENT` and `STACCATO`, use that table;
otherwise create one in this package and make the writer use it too. Delete `MovableMark`.

**Result:** Before, a private enum `MovableMark` keyed accent, staccato and fermata offsets in one map,
and the accent and staccato were each paired with `ArticulationType` by hand. Now the note's notations
carry a map keyed by `ArticulationType` plus a separate fermata offset; the reader loops over every
articulation type and the writes loop over the map, so a new articulation type is read and written
without touching the loop. The tag names had no shared table (the writer used a `switch` on factory
methods), so a new `ArticulationMapping` holds both the type-to-tag-name and type-to-element switches,
and `NoteBuilder` now builds its articulation elements through it. In practice the files read and
write exactly as before. Not compiled or tested here, per the fix rules; the final check does that.

## ✅ Fix 24: Ask for a falloff without building the list of names

**Agent:** haiku, low

Comes after Fix 9.

**Place.** `NoteMapper.readNotations`, the `elementNames(members).contains(MusicXmlTags.FALLOFF)` test.

**Change.** Test whether any articulation member's name is `MusicXmlTags.FALLOFF` without building a
list, inside the articulation reading that Fix 9 shaped.

**Result:** The falloff test in `NoteMapper.readNotations` now walks the articulation members and stops
at the first one named `MusicXmlTags.FALLOFF`, instead of first building a list of every member name.
The reading is the same: an articulation that carries a falloff still sets the slide to `FALL`. The
`elementNames` helper stays, because the dynamics arm still uses it. The code was not compiled or
tested here; the final check does that.

## ✅ Fix 15: Cut the reasoning out of `addAttachmentWrites`'s Javadoc

**Agent:** haiku, low

Comes after Fix 9.

**Place.** `NoteMapper.addAttachmentWrites`.

**Change.** Delete the sentence "Each is of its own kind and the element is new, so neither replaces an
attachment." Keep the first sentence only if it is still true of the method after Fix 9 (a rest's
notations can carry these marks too).

**Result.** The Javadoc of `addAttachmentWrites` used to explain why the fermata and the dynamic do not
replace each other. That explanation is removed. The first sentence stays: `map` passes a rest's notations
to this method as well as a note's (`NoteMapper.java:168`), so it is still true. The method's behavior is
unchanged.

## ✅ Fix 22: Read the one dynamic name

**Agent:** haiku, low

**Place.** `NoteMapper.readNotations`, the `case Dynamics dynamics` arm.

**What is wrong.** It loops over every name in the `<dynamics>` and keeps the last; the model holds one
dynamic and the writer writes one name (`NoteBuilder`).

**Change.** Read the first (the one) name and build the dynamic from it; no loop.

**Result:** Before, `readNotations` looped over every name in a `<dynamics>` and kept only the last one. Now it reads the first name and builds the dynamic from it, so a note holds the one dynamic the writer writes. An empty `<dynamics>` still yields no dynamic, as before. The private helper `elementNames` had no other caller and was deleted; unused imports were removed. Not compiled or tested here; the final check does that.

## ✅ Fix 6: Build a note, a rest or a grace note as its own type in one branch

**Agent:** opus, medium

**Place.** `NoteMapper.map`, `elementTypeOf`, `noteWrites`; the model classes `NoteElement`,
`RestElement` and the grace quaver's class under `src/main/java/songscribe/dom/`.

**What is wrong.** `elementTypeOf` decides grace, rest or note and returns a general `ElementType`;
`map` then switches on the runtime class of the new element, with a third arm (`case StaffElement
other`) that cannot run and would write no dots or pitch if it did. `noteWrites` takes the whole
`NoteElement` only to read whether it is a grace note.

**Change.**

- Add typed factories to the model, where the model already creates notes of a note value: a note of a
  `NoteValue` returning `NoteElement`, a rest of a `NoteValue` returning `RestElement`, and the grace
  quaver returning its concrete class. Their constructors are package-private
  (`NoteElement.java:61`, `RestElement.java:38`).
- `NoteMapper.map` branches once on grace, rest or note (reading `<type>` through
  `ProxyMusicAccess.requireNoteTypeToken` and `NoteTypeMapping.fromMusicXml` as now), builds the typed
  element in the branch, and applies its writes. Delete the switch on the runtime class and
  `elementTypeOf`. Keep the refusal of a note with no `<type>`, grace notes included.
- `noteWrites` receives whether the note is a grace note from its branch instead of the element. Its
  `@param note` line goes.
- Do not change `ElementType`.

**Result:** Before, the reader picked a general element type for each `<note>`, made a bare element of
it, and then asked what class that element turned out to be, with a third case that could never
happen. Now `NoteValue` has `newNote()` and `newRest()`, and `NoteElement` has `newGraceQuaver()`
(a grace quaver is a `NoteElement`, so the grace factory sits there). `NoteMapper.map` reads `<type>`
first, so a note with none is still refused, grace notes included; it then takes one branch for a
grace note, a rest or a note, builds that element directly and applies its writes through a small
shared helper. `elementTypeOf` and the switch are gone. The only thing `noteWrites` did differently
for a grace note was the stem, so it no longer writes a stem and takes no note-or-grace parameter:
the grace branch adds the automatic stem itself, and the note branch adds the document's `<stem>` as
a forced stem, or the automatic one when there is none. This replaces the section's "receives whether
the note is a grace note", because any parameter that chose between the two would be a mode selector.
What the reader builds is unchanged. Not compiled or
tested here; the final check does that.

## ✅ Fix 7: Read a note's span facts in the walk, and pair from them

**Agent:** opus, medium

Comes after Fix 23.

**Place.** `NoteMapper` (`map`, its result record `MappedNote`, `beamMarker`, `startsTie`,
`tupletMarker`, `trillMarker`); `NoteSite`; `MeasureMapper.walkNote`; `SpanPairing` (`MarkerReader`,
`pairNoteSpans`, `readTies`, `pair`).

**What is wrong.** `NoteSite` keeps the raw `<note>`, and `SpanPairing` calls four `NoteMapper` readers on
it after the walk; each gathers the notations again, and `map` never calls them.

**Change.**

- `NoteMapper.map` reads the beam marker, whether the note starts a tie, the tuplet marker and the trill
  marker in the same sitting, and `MappedNote` carries them. The four readers become private.
- `NoteSite` holds the placed element and those facts, not the raw `<note>`. `MeasureMapper.walkNote`
  builds it from `MappedNote`.
- `SpanPairing.pair` takes a `Function<NoteSite, NoteMapper.SpanMarker<S>>`; delete `MarkerReader`.
  `readTies` reads the tie fact from the site.
- Delete the clause "the end note is derived from the anchor" from `startsTie`'s Javadoc; keep "Only the
  start is read."
- A note whose tuplet or trill offset is damaged is now refused during the walk; that is accepted.

**Tests.** No change.

**Result:** Before, each walked note kept its raw `<note>`, and after the walk the span pairing went
back to it four times, once for each of beams, ties, tuplets and trills, reading the notations again
each time. Now the note is read once, while it is mapped: `NoteMapper.map` reads the four span facts
and returns them in a new record, `NoteMapper.NoteSpans`, on `MappedNote`. `NoteSite` holds the
placed element and that record, not the raw `<note>`; `MeasureMapper.walkNote` builds it from the
mapped note. `SpanPairing.pair` takes a function from a note site to its marker, `MarkerReader` is
gone, `readTies` reads the tie fact from the site, and the four readers in `NoteMapper` are private.
In practice nothing changes in what a file reads as, except that a note whose tuplet or trill offset
is damaged is refused while the measure is walked rather than when spans are paired; the file is
refused either way. Span pairing no longer throws, so `pairNoteSpans` and `pair` drop
`throws SAXException`. The facts are grouped in `NoteSpans` rather than set as four separate fields,
so `MappedNote` and `NoteSite` carry one value each.

## ✅ Fix 8: Drop the raw pair of ends from the span closer

**Agent:** sonnet, low

Comes after Fix 7.

**Place.** `SpanPairing`: `Closer`, the three closers in `pairNoteSpans`, the call in `pair`,
`closeTuplet`.

**What is wrong.** `Closer.close` receives both the raw `SpanEnds` and the validated `MarkEnds` of the
same two elements. A closer runs only when both ends are on one line; beams and trills ignore the raw
pair, and `closeTuplet` uses it only to name the lines of a damage report.

**Change.** `Closer.close(S start, MarkEnds ends)`. `closeTuplet` reports an unreadable ratio on the one
line of `ends` (`ChangeLines.on` of that line). `SpanEnds` stays for `endsOnOneLine`, `closeEnding` and
`through`.

**Result:** A span closer used to receive the file's raw pair of ends and the validated pair. It now
receives only the validated pair. An unreadable tuplet ratio is reported on the one line of that
pair, which is the same line as before because a closer runs only when both ends share a line.
`MarkEnds.line()` became public so the reader can name that line.

## ✅ Fix 30: Change an open ending's last element without restating its anchor

**Agent:** haiku, low

**Place.** `SpanPairing.Anchored`; `pairEndings`.

**What is wrong.** `pairEndings` rebuilds `new Anchored(anchored.anchor(), anchored.offset(),
childLastElement)`; the two `ElementInLine` arguments compile swapped.

**Change.** Add `Anchored withLastSeen(ElementInLine lastSeen)` and use it there.

**Result:** `pairEndings` rebuilt an open ending by restating its anchor and offset, so the two same-typed element arguments could be swapped without a compile error. `Anchored.withLastSeen` now changes only the last element seen, and `pairEndings` uses it. Behavior is unchanged.


## ✅ Fix 18: State outcomes, not collaborators or step order, in the pairing Javadocs

**Agent:** sonnet, medium

Comes after Fixes 7 and 8.

**Place.** `SpanPairing`: the class Javadoc, `pendingMarks`, `applyWedges`, `pair`, `closeTuplet`,
`pairNoteSpans`.

**Change.**

- Class Javadoc, first paragraph: the pairs this class makes are not judged here, and a mark that does
  not pair is reported as damage. Remove the link to `PendingMarks` and "the load stages". Keep the
  paragraph on why a mark that does not pair, or a pair on two lines, is damage.
- `pendingMarks`: delete the `@return`.
- `applyWedges`: state the outcomes — with no hairpin open, a note carrying both a start and a stop
  bounds a one-note hairpin; otherwise back-to-back hairpins can share a note — without "applied
  before".
- `pair`: "A note carrying both a start and a stop bounds a span of one note."
- `closeTuplet`: delete "The reader judges only the pairing and the ratio's form; the tuplet load pass
  judges the rest"; keep the paragraph on when the ratio cannot be read.
- `pairNoteSpans`: keep only why the pairing runs over the whole part: a tie may cross a line, and a
  beam, tuplet or trill split across a line is one damaged mark.

**Result:** The `SpanPairing` Javadocs named the load stages, the `PendingMarks` collaborator, and the
order in which starts and stops are taken. They now state only outcomes: the class says its pairs are
not judged here and an unpaired mark is damage; `pendingMarks` has no `@return`; `applyWedges`, `pair`,
`closeTuplet` and `pairNoteSpans` say what is paired and why, without the step order or the other
passes. No behavior changed.

## ✅ Fix 29: Convert the pitch at the boundary

**Agent:** sonnet, medium

**Place.** `ProxyMusicAccess.pitch` and its callers in `NoteMapper`.

**What is wrong.** `pitch` checks that `<step>` is present, discards the value, and returns the raw
ProxyMusic `Pitch`, so the caller reads the step again.

**Change.** `pitch` returns what the model needs from a pitch (the step and the octave, as a small
package record or the model's own pitch type if one fits), built from the checked values. The callers
use it and stop reading the raw `Pitch`.

**Result:** Before, the pitch read checked that the note had a step, threw the step away and handed
back the raw ProxyMusic `Pitch`, so `NoteMapper` read the step and octave again from an object that
could in principle lack them. Now `ProxyMusicAccess.pitch` returns a `NotePitch(step, octave)` record
built from the checked values, and `NoteMapper` uses it for the staff position and the refusal
message. A note with no step is refused exactly as before; nothing the user sees changed. The
record is the package's own type rather than a model type, because no model pitch type takes a
ProxyMusic `Step`.

## ✅ Fix 19: Cut the file-access class's Javadocs to purpose and promise

**Agent:** sonnet, low

Comes after Fix 29.

**Place.** `ProxyMusicAccess`: the class Javadoc and `pitch`.

**Change.** Class Javadoc: its purpose sentence, the null-handling fact and the warning never to
wildcard-import; delete the list of what the class holds. `pitch`: state the promise "a file's `<alter>`
never changes the pitch read" if the method still ignores `<alter>`, in place of "pitch is recovered
from step and octave".

**Result:** The class Javadoc listed what the class holds, and `pitch` said the pitch came from step and octave. The class Javadoc now keeps its purpose, the null-handling fact and the wildcard-import warning. `pitch` promises that a file's `<alter>` never changes the pitch read.

## ✅ Fix 25: Give the "`<type>` states no value" refusal its own message

**Agent:** haiku, low

**Place.** `ProxyMusicAccess.requireNoteTypeToken`.

**Change.** The second `require` (the value) uses the message "`<type>` states no note type"; the first
keeps "`<note>` is missing its `<type>` element".

**Result:** A `<type>` element that is present but empty now refuses the file with "`<type>` states no
note type". Before, it reused the "`<note>` is missing its `<type>` element" message, which described a
different fault. A `<note>` with no `<type>` element still gets the original message. The refusal is
the same; only its wording changed, so the user reading the refusal sees which fault the file has.

## ✅ Fix 27: Find the first matching list member without building the list

**Agent:** haiku, low

**Place.** `ProxyMusicAccess.firstJaxbValue`.

**Change.** Loop over the members and return the first match, or null; `jaxbValues` keeps the list form
for its callers.

**Result:** `firstJaxbValue` used to build the whole list of matching members through `jaxbValues` and
then take the first. It now stops at the first match. The name-and-type test that both methods need is
one private helper, `jaxbValue`, so the test is not repeated. `jaxbValues` still returns the full list,
with the same members in the same order. The method's behavior is unchanged; only the work done on a
long list changes.

## ✅ Fix 28: Read the ending number through the package's one lookup

**Agent:** sonnet, low

**Place.** `ProxyMusicAccess.endingMarker` (the `XmlToken.forToken` lookup with its hand-written refusal).

**Change.** Read the number through `MusicXmlLookup.read`, refusing through `DocumentValidation.corrupt`,
as `NoteTypeMapping`, `StemMapping` and `WedgeTypeMapping` do. Keep the refusal's meaning: an ending
number SongScribe does not write refuses the file (the "volta ending numbered other than 1 or 2" row of
`MusicXmlUnwrittenMarkReadTest` covers it).

**Result:** The ending number used to be matched by a hand-written loop with its own refusal message.
It now goes through the same lookup as the stem, note type and wedge, via `EndingNumber.fromMusicXml`,
so a number other than 1 or 2 still refuses the file, with the package's standard wording. A missing
number attribute now refuses as an absent required attribute. Not compiled or run, per the fix rules.

## ✅ Fix 12: Delete the copy of the guide's absence rule from `require`

**Agent:** haiku, low

**Place.** `ProxyMusicAccess.require`.

**Change.** Delete "An absent value is a damaged document, never a default: the default would be saved
back as if the file had stated it." Keep the `@param detail`. The rule lives in
`guides/subsystems/musicxml.md`.

**Result:** The Javadoc of `ProxyMusicAccess.require` opened with the rule that an absent value is a damaged document, never a default. That sentence is gone; the Javadoc now holds only the `@param detail` line. The rule is still stated once, in `guides/subsystems/musicxml.md`, so the behavior is unchanged: a missing value still throws `DamagedDocumentException`.

## ✅ Fix 16: Point `read(byte[])` at the reader's contract

**Agent:** haiku, low

**Place.** `MusicXmlReader.read(byte[])`.

**Change.** Give it a one-line Javadoc: it reads a document already in memory, under the contract of
`{@link #read(File)}`, which it shares but for the `IOException`. The full contract stays on
`read(File)`.

**Result:** `MusicXmlReader.read(byte[])` had no Javadoc, so a reader of it could not tell what it accepts or refuses. It now has one that points to the contract of `read(File)`, with the one difference that it never throws `IOException`. No behavior changed; the full contract stays on `read(File)`. The final check ran `./scripts/compile.sh --test`, which succeeded; this section names no test class.
## ✅ Fix 17: State what a walked child is, and what `ForwardHalf` promises

**Agent:** sonnet, low

Comes after Fixes 4 and 5.

**Place.** `WalkedChild`: the interface Javadoc and `BarlineRole.ForwardHalf`.

**Change.** Interface Javadoc: one child of a measure, and what it became in the song (drop "with what
the walk of the measures built from it"). `ForwardHalf`: the backward and forward halves of a merged
repeat share one element; this half places nothing new and hosts no annotation, because an annotation
stated before the pair belongs to the backward half. Drop "binds past".

**Result:** The `WalkedChild` Javadoc described a walk of the measures; it now says a walked child is one child of a measure and what it became in the song. The `ForwardHalf` Javadoc said a direction "binds past" the merged element; it now says the two halves of a merged repeat share one element, so this half places nothing new and hosts no annotation. Comment-only change.

## ✅ Fix 51: Give each undocumented nested record of this change a purpose Javadoc

**Agent:** sonnet, low

Comes after Fixes 4, 5, 7 and 21, which delete or reshape some of these records.

**Place.** `NoteMapper.TupletStart` and `NoteMapper.UnreadableTupletTime`; `DirectionMarks.DirectionContent`
(or the record that replaces it in Fix 21); `WalkedChild.BarlineChild` and `WalkedChild.DirectionChild`;
`WalkedChild.BarlineRole.Own`; `ProxyMusicAccess.EndingMarker`.

**What is wrong.** `.claude/rules/contracts.md` requires every type to have a Javadoc that states its
purpose, and these nested records have none.

**Change.** Give each one a one-sentence purpose Javadoc. Skip a record that the earlier fixes deleted;
document the type that replaced it.

**Result:** Before, a dozen nested types in the MusicXML reader files had no sentence saying what they
are for. Now each has one: `TupletStart`, `UnreadableTupletTime`, `ReadDynamic`, `BarlineChild`,
`DirectionChild`, `BarlineRole.Own`, `EndingMarker`, and in `SpanPairing` the `WedgeStart`, `Open`,
`OpenEnding` and `Closer` types. `TupletRatio`, `AwaitingNote` and `Anchored` had only `@param` lines
and got a purpose sentence. `DirectionContent` already had one. Behavior is unchanged; nothing was compiled.

## ✅ Fix 11: State once, by rule, what the reader drops and what it refuses

**Agent:** opus, medium

Comes after Fixes 4 and 26 (which change what `MeasureMapper.map` and a leading direction do).

**Place.** The Javadoc of `MusicXmlReader.read(File)`; the Javadoc of `MeasureMapper.map`; the class
Javadoc of `DroppedMarks`.

**What is wrong.** The three Javadocs each state that a damaged span mark is dropped, and the public
contract lists drops and refusals kind by kind, wrongly: it calls a tuplet of 8 and a tuplet with no
ratio refusals though the reader drops them; it omits marks dropped on a rest, duplicate and unbound
direction marks, the derived tuplet ratio, and the single entry for retired accidentals; it names only a
note and a barline as refused before the first line; and no contract states the round trip the round-trip
tests derive from.

**Change.** Rewrite the contract of `read(File)` so that it states:

- A mark attached to notes that the song cannot keep as the file states it — a span mark that does not
  pair or does not fit on one line, a mark on an element that cannot carry it, a second mark of one kind
  before one element, a direction mark that no element follows, a tuplet whose ratio cannot be read —
  is dropped; the notes stay, and each drop makes one entry in the loaded song's report.
- A lyric whose number names no script is dropped, and each line that lost one is reported once.
- A syllable or an annotation with blank text is dropped with no report.
- A retired accidental reads as its replacement, and the load makes one entry for the whole song, naming
  no line.
- A hidden tempo with no description is shown, and each line that held one is reported.
- A tuplet whose ratio the file does not state keeps the ratio its beat gives, and is reported as
  updated.
- Before the first line, a document may hold only its attributes and one direction stating the song's
  tempo.
- A song that `MusicXmlWriter` wrote reads back with the same marks and an empty report.
- `@throws DamagedDocumentException`: the document is not well-formed; or it damages what the song is
  built from — a note, a barline, a key or a line, or a value of one of those that every SongScribe
  since `SoftwareProvenance.MIN_VERSION` writes, or one that its domain type refuses; or it holds before
  the first line anything but what the clause above allows.
- Keep the other `@throws` clauses and the sentence on telling refusals apart.

Reduce `MeasureMapper.map`'s Javadoc to its `@return`. Cut `DroppedMarks`'s class Javadoc to: "A damaged
mark does not refuse the document: it is dropped, the notes it sat on are kept, and the user is told what
was dropped." Record in `plans/design-pass-16d2/record.md`, under the promises the pass decided, that a
tuplet number outside the grades is dropped and reported.

**Guides.** `guides/subsystems/load.md`.

**Result:** The reader's public contract (`MusicXmlReader.read(File)`) used to list drops and refusals
one kind at a time, and wrongly: it called a tuplet of 8 or a tuplet with no ratio a refusal, though the
reader drops both, and it left out several drops. It now states, by rule, every drop the reader makes and
what each puts in the Messages panel, what a document may hold before the first line, that a song
SongScribe saved reads back unchanged with no messages, and when a document is refused as damaged.
`MeasureMapper.map` now has only its `@return`, `DroppedMarks` has the one-sentence class Javadoc the
section gives, and the record lists the tuplet-of-8 promise. Two departures from the wording above, both
to match the code: before the first line, `<attributes>` may not state a key (a key there is refused);
and the damaged-document clause covers any missing or out-of-range value outside the listed drops, not
only one of a note, a barline, a key or a line, because a missing header font or a `<metronome>` with no
`<beat-unit>` is refused too. The Found paragraph of Fix 16 is corrected and deleted: `read(File)` and
`read(byte[])` declared `throws SAXException`, which hid which refusals a caller can get; they now
declare the four refusal types by name. To make that compile, every reader method under them
(`SongMapper`, `MeasureMapper`, `NoteMapper`, `SpanPairing`, `DirectionMarks`) that declared
`throws SAXException` now declares `throws DamagedDocumentException`, which is the only refusal those
methods could throw. No behavior changed.

## ✅ Fix 13: Give the three word tables full contracts and tests over their whole refused sets

**Agent:** opus, medium

**Place.** `NoteTypeMapping.fromMusicXml`, `BeatUnitMapping.fromMusicXml`, `DynamicMapping.fromMusicXml`;
new test classes `NoteTypeMappingTest`, `BeatUnitMappingTest`, `DynamicMappingTest`;
`MusicXmlUnwrittenMarkReadTest`.

**What is wrong.** Each method refuses a fixed set — the MusicXML words minus what SongScribe writes —
and the suite samples each with one refused word through the reader (`64th`, a doubled dot, `sf`).
Their `@throws` clauses sit outside any full contract. `BeatUnitMapping.fromMusicXml`'s `@param token`
and `@param dotCount` repeat the names.

**Change.**

- Give each method a full contract: the words it accepts (those its `toMusicXml` writes), the result
  for each, and `@throws DamagedDocumentException` for every other word (for the beat unit, every other
  word and dot count pair). Keep each `@param element`, which names the tag the refusal message reports.
  Delete `BeatUnitMapping`'s `@param token` and `@param dotCount`.
- Add a parameterized test for each in this package, over its whole refused set, as
  `AccidentalMappingTest.testEveryOtherGlyphIsRefused` and
  `BarlineStyleMappingTest.testEveryPairThatIsNotWrittenIsRefused` do. Take the dynamic names from the
  ProxyMusic `Dynamics` element list. Write the MusicXML note-type words once, from the standard, with a
  row asserting the list holds every word the writer writes; the beat-unit cases are those words crossed
  with the dot counts, minus the `BeatUnit` pairs.
- Keep one row per element in `MusicXmlUnwrittenMarkReadTest`, as proof that the reader routes each
  element through its table.

**Result:** Before, the three readers of note types, beat units and dynamics each refused a fixed set
of words, but nothing promised exactly which, and the suite tried one refused word for each through
a whole document. Now each reader's Javadoc promises that it reads back every word SongScribe writes
as the value that wrote it, and refuses every other word (for a beat unit, every other word and dot
count). Three new test classes check both halves over the whole set: `NoteTypeMappingTest` against
the fourteen note-type words of the MusicXML standard (with a check that the list holds every word
SongScribe writes), `BeatUnitMappingTest` against each of those words with no dot up to one more dot
than any beat unit writes, and `DynamicMappingTest` against every dynamic that MusicXML allows,
read from ProxyMusic's own list. In practice, a later change that let the reader accept a word the
writer never writes, or refuse one it does, now fails a test. Two departures: `DynamicMapping` gains
`elementName`, the name a dynamic is written as, which its reading table and the test share instead
of each computing it; and `MusicXmlUnwrittenMarkReadTest` gains a row for a note whose own `<type>`
is unknown, because no row proved that the note's type goes through the table (the existing rows
cover `<normal-type>`, `<beat-unit>`, `<metronome-type>`, the beat-unit dots and `<dynamics>`, and
all stay).

## ✅ Fix 32: Assert where the ending starts and ends, and name the barline tests for their outcomes

**Agent:** sonnet, low

**Place.** `MusicXmlBarlineReadTest`.

**What is wrong.** `testAnEndingWhoseMarksSitOnBarlinesThatShowIsRead` checks only that one ending exists;
an ending anchored on the wrong barline, or ended on the wrong element, would pass. Two test names say
"is read", which names no outcome.

**Change.** In that test also assert, through the `Ending`'s public API, that it starts on the first
barline and ends on the final barline. Rename it to
`testAnEndingBetweenVisibleBarlinesSpansFromItsStartBarlineToItsStopBarline`, and
`testARepeatThatEndsTheSongIsRead` to `testABackwardRepeatThatEndsTheSongStaysARightRepeat`.

**Result:** The ending test only checked that one ending existed, so an ending anchored on the wrong
barline would have passed. It now also checks that the ending opens on the first barline and that its
end bar is the song's last element. Both tests carry the new names. Not compiled or run: the final check
does that, and the `ElementType` import and the `getType()` call are unverified until then.

## ✅ Fix 33: Test the parser's refusal of a misspelled word at the parser, and correct its example

**Agent:** sonnet, low

**Place.** `MusicXmlUnwrittenMarkReadTest` (the five "that is no MusicXML word" rows and their `GARBLED_*`
constants); `MusicXmlParserTest.refusedDocumentCases`; the Javadoc of the validation handler in
`MusicXmlParser` that says a misspelled `<bar-style>` "would load as a song with no barline there".

**What is wrong.** The refusal of a word off its schema list is `MusicXmlParser.parse`'s clause. The
library stores such a word as null, and the bar style, the step and the hairpin type are values the
reader already requires, so their rows would stay green if the parser stopped refusing. The parser's
test has no row for the clause. The parser Javadoc's example is false: the reader refuses a `<bar-style>`
that states no style.

**Change.** Add one row to `MusicXmlParserTest.refusedDocumentCases`: a misspelled `<accidental>` word.
Delete the five rows and their now unused constants from `MusicXmlUnwrittenMarkReadTest`. In the parser
Javadoc, use the misspelled accidental as the example: it would load with the accidental silently gone.

**Result:** The parser's test had no row for the refusal of a word off the schema list, and five rows in the unwritten-mark test seemed to cover it but would have stayed green without it. `MusicXmlParserTest.refusedDocumentCases` now has a misspelled-accidental row, which only the parser's clause can refuse. The five rows, their constants and the unused repeat helper are gone, and the parser Javadoc's example is now the accidental that would load silently gone. Nothing was compiled or run; the final check does that.

## ✅ Fix 34: Put the hidden tempo change on a second line

**Agent:** sonnet, low

**Place.** `MusicXmlTempoReadTest.testAHiddenTempoChangeIsShownAndReportedOnItsLine`.

**What is wrong.** With one line, a reader that reported every hidden tempo change on the first line, or
took it as the song's tempo, would make the expected entry.

**Change.** Put the hidden tempo change and its note on a second line (a measure that starts a new
system) and expect the "hidden tempos shown" entry on line 1; also assert the song's tempo is the
visible one.

**Result:** The test used one line, so a reader that reported a hidden tempo change on the first line, or took it as the song's tempo, would still have passed. It now puts the hidden tempo change and its note in a measure that starts a second line, expects the "hidden tempos shown" entry on line 2, and asserts the song's tempo is the visible one. No deviation from the section.

## ✅ Fix 36: Assert that blank text makes no report entry

**Agent:** sonnet, low

Comes after Fix 11, whose "blank text is dropped with no report" clause these tests derive from.

**Place.** `MusicXmlBlankTextReadTest`.

**Change.** Merge the two tests into one parameterized test with two rows (a blank syllable, a blank
annotation). Read with `parseResult`, and assert that the mark is absent, its note stays, and the report
is empty.

**Result:** The two blank-text tests are now one parameterized test with two rows. Before, they only checked that the mark was gone. Now each row reads the document with `parseResult` and also checks that the note stays and the change report is empty, so a blank syllable or annotation is dropped with no report entry.

## ✅ Fix 37: Build a document with no line without deleting text, and guard every text deletion

**Agent:** sonnet, medium

**Place.** `MusicXmlRoundTripSupport.scoreWithMeasureBody` and `scoreWithMeasureBodyBeforeAnyLine`;
`MusicXmlBeforeFirstLineReadTest.refusedCases` (the "a key" case); `MusicXmlUnwrittenMarkReadTest`
(`testAKeyWithNoFifthsIsRefused`, `testADocumentWithNoPartIsRefused`).

**What is wrong.** A document with no line is made by deleting the new-system `<print>` (and the key)
from one that has them; the "a key" case repeats half of that deletion by hand. These deletions, and the
two in `MusicXmlUnwrittenMarkReadTest`, do not check that the text was there, so a change to the
fixture would let a case be refused for another reason and still pass. `withoutPart` already guards the
same pattern.

**Change.** Give the support file a way to build the score with or without the new-system `<print>` and
with or without the `<key>`, and build `scoreWithMeasureBodyBeforeAnyLine` and the "a key" case from it.
Where a fixture still deletes text, it first checks that the text is present, as `withoutPart` does.

**Result:** Before, a document with no line was made by deleting the new-system `<print>` and the
`<key>` from a full document, and the "a key" case deleted half of that by hand, none of it checking the
text was there. Now `MusicXmlRoundTripSupport` builds the document from the start with or without each
(`scoreWithMeasureBodyBeforeAnyLine`, and a new `scoreWithKeyBeforeAnyLine` that the "a key" case uses),
so nothing is deleted. A new `replacingPresent` throws when the target text is absent;
`testAKeyWithNoFifthsIsRefused` uses it, and `testADocumentWithNoPartIsRefused` asserts the part pattern
matches before removing it. `testAKeyWhoseFifthsDoesNotFitAnIntIsRefused` got the same guard, being
the same pattern. Nothing compiled or run.

## ✅ Fix 39: Read the legacy document directly in the legacy-key test

**Agent:** haiku, low

**Place.** `FileWithNoLineReadTest.testTheLineTakesTheKeyThatALegacyDocumentStates`.

**Change.** Replace the `ReaderCase.ofEachReader(...).toList().getLast()` selection with
`XmlFixtures.readLegacy(LEGACY_DOCUMENT)`, as `ReaderCase` itself reads it.

**Result:** The legacy-key test used to pick the legacy reader out of a list of two reader cases, taking the last one. It now calls the legacy reader directly and checks the starting key of the song it returns. The test checks the same thing as before, with no dependence on the order of the list.

## ✅ Fix 41: Derive the secondary-beam case from the writer

**Agent:** sonnet, medium

Comes after Fix 11, whose round-trip clause it derives from.

**Place.** `MusicXmlSecondaryBeamReadTest`.

**What is wrong.** It hand-writes eighth notes with second-level beams and a lone second-level `begin`,
markup the writer never produces (eighths carry no second level; a one-note level is written as a hook
by `NoteSpanBuilder`).

**Change.** Build a song with a beamed group of sixteenths, one with a hook and one without, write it
with `MusicXmlWriter`, read it back, and assert one beam over the same notes on each and an empty
report. Delete the hand-written markup.

**Result:** The test used to feed the reader hand-written eighth notes with second-level beams, markup
the writer never produces. It now builds two songs — a beamed run of three sixteenths (the secondary
level shared by all) and a dotted eighth followed by a sixteenth (the sixteenth carries a hook) — writes
each with `MusicXmlWriter`, reads it back, and asserts one beam over the same range of notes and an
empty report. In practice the test now covers exactly the secondary-beam markup SongScribe files
contain. Not compiled or run: the final check does that.

## ✅ Fix 42: One round trip over every slide kind

**Agent:** sonnet, low

Comes after Fix 11, whose round-trip clause it derives from.

**Place.** `MusicXmlFallTest`, `MusicXmlGlissandoTest`.

**Change.** Replace both classes with one class holding one `@ParameterizedTest` over
`@EnumSource(Slide.class)`: three notes, the first two carrying the slide and the last none, written and
read back with the same slides and an empty report. Delete the two old classes.

**Result:** Two classes each tested one slide kind (fall, glissando) on its own. One class, `MusicXmlSlideTest`, now runs the same three-note write-and-read for every `Slide` value, so a new slide kind is covered without a new test. The two old classes are deleted.

## ✅ Fix 43: Move the schema-tolerance case to the parser's test

**Agent:** haiku, low

**Place.** `MusicXmlUnwrittenMarkReadTest.testAnElementThatTheSchemaDoesNotAllowInItsPlaceIsTolerated`
and the second paragraph of its class Javadoc; `MusicXmlParserTest.acceptedDocumentCases`.

**Change.** Add the case (a `<words>` inside a note) as a row of `acceptedDocumentCases`; delete the test
and the paragraph from `MusicXmlUnwrittenMarkReadTest`.

**Result.** The reader's tolerance of a `<words>` element in a note is now tested as an accepted document
in `MusicXmlParserTest`, where the other accepted documents are. `MusicXmlUnwrittenMarkReadTest` no longer
holds that test, its Javadoc paragraph, or the `MISPLACED_WORDS` constant that only the test used; the
class Javadoc now states only the refusal rule. Behavior is unchanged. Imports were optimized in both
files. Neither file was compiled or run, per the fix procedure.

## ✅ Fix 44: Correct three test-class Javadocs

**Agent:** sonnet, low

Comes after Fixes 5 and 11, whose wording these follow.

**Place.** The class Javadocs of `MusicXmlBeforeFirstLineReadTest`, `MusicXmlTempoReadTest`,
`MusicXmlUnwrittenMarkReadTest`.

**Change.**

- `MusicXmlBeforeFirstLineReadTest`: before the first line a document may hold its attributes and one
  direction stating the song's tempo; a key, a barline, a note, a second direction, or a direction that
  is no tempo or holds more than one, there, is refused. (Drop "the only child that it may hold is the
  song's own tempo", which every fixture's `<attributes>` contradicts.)
- `MusicXmlTempoReadTest`: replace "A tempo that precedes the first line is the song's tempo" with the
  first-measure rule as Fix 5 words it.
- `MusicXmlUnwrittenMarkReadTest`: name the clauses of `MusicXmlReader.read` its rows derive from (a
  value every SongScribe writes is missing; a value its domain type refuses) and drop "The corpus is one
  document for each such mark".

**Result:** The three test-class Javadocs now match the reader's contract. The before-first-line class says a document may hold its attributes and one tempo direction there, and refuses a key, barline, note, second direction, or a direction that is no tempo or holds more than one. The tempo class states the first-measure rule instead of "a tempo before the first line". The unwritten-mark class names the two refusal clauses (a value every SongScribe writes is missing; a value its domain type refuses) and drops the corpus sentence. Not compiled or run.

## ✅ Fix 45: Assert that the cross-line table covers every span kind

**Agent:** sonnet, low

**Place.** `MusicXmlDroppedMarkReadTest.crossLineCases`.

**Change.** Add a test asserting that the set of the table's `spanType`s equals the leaves of
`Span.class.getPermittedSubclasses()`, walked until empty, as *Asserting that a table is exhaustive* in
`guides/conventions/testing-unit.md` prescribes.

**Result:** Nothing checked that the cross-line table had a row for every span kind, so a new kind of span would have gone untested without any failure. `testCrossLineCasesCoverEverySpanKind` now fails if the table's span types differ from the leaves of `Span`'s permitted subclasses. Not compiled or run yet; the final check does that.

## ✅ Fix 46: Add the unpaired tuplet rows

**Agent:** sonnet, low

**Place.** `MusicXmlDroppedMarkReadTest.droppedMarkCases`.

**Change.** Add two rows: a three-note triplet whose last note lacks `<tuplet type="stop">`, expecting
one `TUPLETS_REMOVED` entry with `MarkDamage.NO_END`; and one whose first note lacks
`<tuplet type="start">`, expecting `MarkDamage.NO_START`. Each keeps its three notes.

**Result:** Nothing tested a triplet that is missing its stop or its start. Two rows in `droppedMarkCases` now read a three-note triplet without `<tuplet type="stop">` (expecting `TUPLETS_REMOVED` with `NO_END`) and one without `<tuplet type="start">` (`NO_START`); each keeps its three notes. Not compiled or run yet; the final check does that.

## ✅ Fix 48: One barline builder in the test support

**Agent:** sonnet, low

**Place.** `MusicXmlBarlineReadTest` (`shownBarline`, `plainBarline`, `endingMark`),
`MusicXmlBeforeFirstLineReadTest.singleBarline`, `MusicXmlDroppedMarkReadTest.RIGHT_REPEAT`,
`MusicXmlUnwrittenMarkReadTest` (`REPEAT`, `ATTR_DIRECTION`), `MusicXmlRoundTripSupport.invisibleBarline`.

**Change.** Add one builder to `MusicXmlRoundTripSupport` taking the location, the bar style, an
optional repeat direction and an optional ending mark (`EndingNumber` and type). `invisibleBarline`
calls it with `BarStyle.NONE`. Add the `repeat` tag and the `direction` attribute as named constants
(in `MusicXmlTags` if the reader names them, else in the support file). Replace every local copy above
with calls to the builder and delete the copies.

**Result:** Five test files each wrote out a barline's markup by hand, with its own copy of the `repeat`
tag and the `direction` attribute. Now `MusicXmlRoundTripSupport.barline` builds every one of them, from a
location, a bar style, an optional repeat direction and ending markup, and `invisibleBarline` calls it
with `BarStyle.NONE`. The `repeat` tag and the `direction` attribute are private constants in the support
file, because the reader does not name them. The ending takes the markup that the new `endingMark` returns
rather than an `EndingNumber`, because one test passes a number token that is not a valid `EndingNumber`.
`MusicXmlUnwrittenMarkReadTest` had no `REPEAT` or `ATTR_DIRECTION` left to remove. Nothing was compiled or run.

## ✅ Fix 49: Use the production tag names and the tuplet grades in the fixtures

**Agent:** sonnet, low

Comes after Fix 48.

**Place.** `MusicXmlRoundTripSupport` (`STEP`, `NOTE_TYPE`, `NORMAL_TYPE`, `WEDGE`, `BEAT_UNIT`,
`BAR_STYLE`, `SYLLABIC`, `FIFTHS`, `ATTR_NUMBER`, and the `"metronome-type"` literal in
`metronomeNote`); `MusicXmlUnwrittenMarkReadTest.METRONOME_TYPE`;
`MusicXmlRetiredAccidentalReadTest.ACCIDENTAL`; `MusicXmlDroppedMarkReadTest` (`TRIPLET_ACTUAL_NOTES`,
`TUPLET_ACTUAL_NOTES_BELOW_GRADES`, `TUPLET_ACTUAL_NOTES_ABOVE_GRADES`).

**Change.** Delete each support or test copy and use `MusicXmlTags` (`STEP`, `TYPE`, `NORMAL_TYPE`,
`WEDGE`, `BEAT_UNIT`, `BAR_STYLE`, `SYLLABIC`, `FIFTHS`, `ATTR_NUMBER`, `METRONOME_TYPE`, `ACCIDENTAL`).
Derive the tuplet numbers from `TupletGrade`: the triplet's from `TupletGrade.TRIPLET.number()`, the one
below every grade from the first grade's number minus one, the one above from the last grade's number
plus one.

**Result:** The test support file and four tests each kept their own copies of MusicXML tag names, so a
renamed production tag would not have failed them. They now read `MusicXmlTags`, and the
dropped-mark test's tuplet numbers come from `TupletGrade` (triplet, first grade minus one, last grade
plus one). The below-grades number changed from 1 to 2, the first grade's 3 minus one. Also corrected the
generics error in the span-kind coverage test by typing both sides as `List<Class<?>>`. The triplet
constant in `MusicXmlUnwrittenMarkReadTest` is left for Fix 50.

## ✅ Fix 50: Build tempo, metronome-note and triplet fixtures through the support helpers

**Agent:** sonnet, low

Comes after Fix 49.

**Place.** `MusicXmlTempoReadTest.hiddenMetronome`; `MusicXmlUnwrittenMarkReadTest` (the hand-built
`<metronome-note>` in the "a beat change with one note" row, and `tempoBody`); the triplet constants in
`MusicXmlTupletReadTest` and `MusicXmlUnwrittenMarkReadTest`; `MusicXmlRoundTripSupport.metronome`,
`tempo` and `metronomeNote`.

**Change.** Give the support helpers what these cases need: a metronome with the `print-object="no"`
attribute, and a tempo with beat-unit dots. Make `metronomeNote` package-visible. Declare the triplet's
actual and normal notes once in the support file. Replace the hand-written markup with the helpers.

**Result:** Three tests wrote tempo and metronome markup by hand, and three each kept their own triplet
numbers (the unwritten-mark test and the tuplet test used a literal 3). Now `MusicXmlRoundTripSupport` has
`hiddenMetronome` (a metronome with `print-object="no"`), a `tempo` overload that takes a dot count, a
package-visible `metronomeNote`, and one `TRIPLET_ACTUAL_NOTES` (from `TupletGrade.TRIPLET`) and
`TRIPLET_NORMAL_NOTES`. The tempo, unwritten-mark, tuplet and dropped-mark tests use them, and the dot rows
pass counts rather than a markup string. `MusicXmlTempoReadTest.hiddenMetronome()` stays as a one-line
call that fixes the tempo. Imports are optimized on every changed file and on the files of Fix 49 that
I could identify; no inspection errors. Nothing was compiled or run.

## ✅ Fix 52: State that a legacy annotation with no text is dropped without a report

**Agent:** haiku, low

**Place.** The Javadoc of `AnnotationIO.AnnotationReader.finish`.

**What is wrong.** The `@return` says an annotation with no text "is not attached", but not that the
user is not told. A reader comparing it with a legacy dynamic of an unknown type, which is dropped and
reported (`LegacyDamagedMarkTest.testADynamicOfAnUnknownTypeIsDroppedAndReported`), cannot tell that
leaving this one out of the report is the rule. The MusicXML reader's contract (`MusicXmlReader.read`)
states the same rule: blank text is dropped with no report, because nothing the user can see is lost.

**Change.** End the `@return` clause with: "such an annotation is not attached, and is dropped without
a report: nothing the user can see is lost." Change no code.

**Result:** The `@return` of `AnnotationIO.AnnotationReader.finish` said an annotation with no text is not attached, but not that the user is not told. It now also says such an annotation is dropped without a report, because nothing the user can see is lost. The code is unchanged. Not compiled or run, per the fix rules.

## ✅ Fix 53: Delete `offset()` from the open-ending interface

**Agent:** haiku, low

**Place.** `SpanPairing.OpenEnding`, the abstract method `offset()`.

**What is wrong.** Nothing calls `offset()` through `OpenEnding` (`ide_find_references` finds no
usage). `pairEndings` reads the offset only on the concrete records, `AwaitingNote` and `Anchored`, after
it has matched the record's type. So the interface promises a member that no caller of the interface
needs, and every future kind of open ending would have to carry an offset for it.

**Change.** Delete `UserOffset offset();` from `OpenEnding`. The record components `AwaitingNote.offset`
and `Anchored.offset` stay; they are read on the records. `line()` stays, because `dropOpenEnding` reads
it through the interface.

**Result:** The `OpenEnding` interface declared an `offset()` that every open ending had to provide, though no caller used it through the interface. Now the interface declares only `line()`. The `offset` components of `AwaitingNote` and `Anchored` remain, and `pairEndings` still reads them on the records after matching the type, so ending pairing and the damage reports behave as before.

## ✅ Final check

**Agent:** opus, medium

Run `./scripts/test.sh unit`: the fixes reach more than 20 unit test targets.

Unit test classes that cover the fixes: `AnnotationIOTest`, `DocumentValidationTest`,
`FileWithNoLineReadTest`, `MusicXmlAnnotationTest`, `MusicXmlBarlineReadTest`,
`MusicXmlBeforeFirstLineReadTest`, `MusicXmlBlankTextReadTest`, `MusicXmlDroppedMarkReadTest`,
`MusicXmlRetiredAccidentalReadTest`, `MusicXmlSecondaryBeamReadTest`, `MusicXmlTempoReadTest`,
`MusicXmlTupletReadTest`, `MusicXmlUnwrittenMarkReadTest`, `MusicXmlParserTest`, `AccidentalMappingTest`,
`BarlineStyleMappingTest`, the new `NoteTypeMappingTest`, `BeatUnitMappingTest`, `DynamicMappingTest`,
`MusicXmlSlideTest`, `LegacyDamagedMarkTest` (which holds
the legacy reader test Fix 1 adds), and every other round-trip and corpus test under `src/test/java/songscribe/io/` (Fixes 4 to 9
change how every MusicXML note, barline and direction is read).

E2e: none is necessary. No fix changes a dialog, the score view, or an edit; every change is in the file
readers, whose behavior the unit suite above reaches through whole documents, and the only behavior
changes are for damaged files no e2e test opens.

Then run `ide_optimize_imports` on every changed Java file, and the `jet_brains_run_inspections` tool on
each changed production file.

**Result:** Every test class this section names exists in the tree, and the retired
`MusicXmlFallTest` and `MusicXmlGlissandoTest` are gone, so the selection matched. `./scripts/test.sh unit`
built both trees and passed all 4563 unit tests on the first run; nothing failed and nothing was
corrected. Optimizing the imports of the 49 changed Java files changed only the order of two static
imports in `MovedMarkCase`. The inspections found no error in the 26 changed production files. Their
warnings are style notes (wildcard generalization, nested switches, broad `throws SAXException`), and
the two "parameter never used" warnings, in `DirectionMarks` and `SpanPairing`, are lambda parameters
that the functional interface requires, not defects.
