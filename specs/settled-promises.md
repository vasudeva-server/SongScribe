# Settled promises

How the app acts, as the user decided or accepted it. **Do not ask the user about one of these
again, under any name, unless the code breaks it, two of them contradict each other, or a circumstance
comes up that it does not mention.** Then ask, and state the promise and the circumstance. Add each promise that the user decides, one line for each, under the heading
of its subject. Replace a line only when the user changes the decision.

**Ties**

- A tie between two notes on ledger lines, above or below the staff, is drawn as a tie that curves out of the
  staff from the top or bottom staff line, when the two stems have the same direction. A tie between two notes
  in a space beyond a ledger line attaches at the sides of the noteheads, also where its ends are level with
  the next ledger line.
- A tie between two notes with stems in opposite directions is above the noteheads when the notes are
  above or on the middle line of the staff, and below the noteheads when the notes are below it. Above
  and below the staff it attaches at the sides of the noteheads, on a ledger line as in a space. The one
  exception is a dotted first note on a ledger line above the staff: the tie goes over its dot.
- A tie never crosses a stem of its two notes, nor the flag of its first note. An end that faces a stem stops
  as far from it as in LilyPond, and an end that no stem or flag blocks keeps its place at the notehead.
- Neither the middle of a tie nor either end touches one of the five staff lines. The curve can cross a staff
  line between an end and the middle. A ledger line is not a staff line here: the other lines of this list
  say where an end may be level with one.
- A tie above a dotted note on a line passes over the dot, and its ends are never on a staff line or on a ledger
  line: they are just past the line above the dot, or 1.0 staff space above the note where no line is there.
- A tie that meets no staff line is as high as a LilyPond tie of its width, which approaches 1.0 staff space.
- A tie between undotted notes on the top or bottom staff line that curves into the staff, because the stems are
  flipped, is drawn as on an inner staff line: beside the noteheads, and completely in the space next to the line.
- A tie is painted as one filled shape, its outline included, so each pixel of an edge is painted once.
- A tie, a hyphen and a melisma line that continue on the next line all stop 0.25 staff space before the
  barline in front of the accidentals, when the line ends in a cautionary key signature.
- A tie and a melisma line that continue from the line before start 1.0 staff space right of the staff
  header.
- A barline or a repeat that ends a line before a cautionary key signature stands with the accidentals at
  the end of the staff, on a line that fits. The pointer inserts nothing behind it: a note, a paste or
  another element goes in front of it.
- A click with a double barline, or any other bar, on the barline that a cautionary draws replaces it, and
  a click with a single barline changes it back.

**Stems**

- Flip Stem and Auto Stem on a tied note also turn the note at the other end of the tie, when neither note is in
  a beam. A tie never turns a beam: a beam turns only when one of its own notes is selected, and it then turns no
  note outside it, also not another beam that a tie joins to it.

**Beams**

- A level or gently sloped beam is drawn 0.013 staff space thicker than the plain beam thickness, which is 0.48
  staff space. A steeper beam is drawn thicker still, up to 0.035 staff space thicker than the plain beam
  thickness, so that it does not look thinner than a level one.

**Hairpins**

- A hairpin keeps its minimum length, 2 staff spaces, while the line has room. On a line that would otherwise
  run past the margin it gets shorter, down to almost a stroke. This holds for every hairpin, over any number
  of notes. A hairpin never makes a line too long and never causes an edit to be refused.
- A hairpin between notes that were moved together by hand keeps its minimum length, or the length that
  spacing gave it on a full line. Its right end can then pass its last note and cross the next hairpin. A
  right end beside a dynamic stays in its place, so such a hairpin gets shorter.
- A note with a dynamic that is pasted between the first and last notes of a hairpin arrives without the
  dynamic, and the Messages panel says that the dynamic was removed. When a file opens, a dynamic between the
  first and last notes of a hairpin is removed too, and the panel reports it with the same reason, "A dynamic
  cannot stand between the ends of a hairpin."

**Breath marks in a paste**

- When the copied material starts with a breath mark that cannot stand at the place of the paste, and it
  also cannot land in front of the breath mark that is there, the app shows only the alert "These elements
  may not be inserted before a breath mark." It does not ask about the copied breath mark first.
- When the copied material is a breath mark and barlines, and none of them can stand at the start of the
  song, the app shows the alert "A breath mark cannot be placed here." Nothing changes, and a selection
  stays.

**Lines and the end of a song**

- A new first line takes the key of the old first line, and the old first line keeps its key.
- A line that becomes the first one keeps the key that it ran in.
- A new last line takes the final barline, with its annotation and its hand-placed position. A change
  of the kind of final barline keeps both too.
- When the last line is deleted, a closing repeat that ends the new last line stays a closing
  repeat, so `:|:` becomes `:|`. Any other ending becomes a final double barline.
- The deletion of the sole line leaves a new line in the key of the sole line, with a final double
  barline.
- A key edit that gives a key change the key in front of it deletes that key change.
- On a line that is too long for its staff, a mark clears only what it overlaps, also past the end of the staff.
  The marks that are cut off there do not push a visible mark, and give the line no extra height.

**Lyrics**

- The insertion of a line between two syllables of a word asks first, and then deletes the word.
  The deletion of a line that holds some syllables of a word asks in the same way, whether the other
  syllables are on the line before or on the line after. This holds in every script.
- The insertion of a line into a melisma stops the melisma on the last note before the line, and
  asks nothing.
- A melisma line that continues from the line before is always drawn on the new line. Where the first
  syllable leaves too little room for it, it extends to the left into the staff header.
- A word that continues from the line before draws no hyphen on the new line while the first note that can
  bear a syllable has no lyric.
- A word that crosses a line with no note that can bear a syllable, such as a line of rests, draws hyphens
  along the whole line. A rest can hold a hyphen or a melisma.
- A sideways move of a note never leaves a melisma line no room before the next syllable, or before the place
  where it crosses a line break. When the app lets the user move a note sideways, the UI prevents such a move.
  The notes of a melisma, and the note after it, also keep the smallest gap between two adjacent notes.
  A file, an edit after the load and a line that is too full are treated as they are for a tie. The reason in
  the Messages panel is "A note was moved to make room for a melisma."
- A syllable stays clear of the "?" of a missing lyric: the spacing reserves room for the "?".
- A grace note that a glissando joins to the next note shares one syllable with that note. A grace note with
  no glissando and the note after it each center their own syllable.
- A file is refused as damaged when the note after a paired grace note holds a syllable, and the grace
  note holds a syllable or a melisma that does not stop there. SongScribe never writes such a file.
- A melisma or a hyphen can pass a rest, but a rest never holds a syllable. A file in which a rest holds
  one, which an old SongScribe could write, opens without that syllable, and the Messages panel has one
  entry for each line that lost one: "One or more syllables were on rests and were removed."
- A melisma that does not continue through a rest to another note stops at the note before the rest
  (GitHub issue #789, not done yet: a melisma can still end on the rest).
- Undo and Redo are disabled while the lyric editor is open. They do not close it.
- A syllable that moves from a note to the paired grace note in front of it keeps its melisma, which
  ends on the same note as before. This holds for an edit and for a load.
- The title that Song Settings takes from the lyrics joins the syllables of a word with no hyphen,
  except between the parts of a compound word or where the text of a syllable has one. A melisma
  ends its word.
- A title from lyric words capitalizes each word after the first, and each part of a hyphenated word
  after its first part. It drops a comma, semicolon, colon, hyphen, dash, period or ellipsis from its
  end, and keeps a question mark, an exclamation mark and a closing quotation mark or bracket.
- The lyrics of a line keep their gap from the lowest note head, stem, tie, staccato or accent, and ignore
  accidentals. A sharp or a natural on a low note can enter the row of lyrics.
- When the lyric in the lyric editor does not fit on its line and the user clicks another note, one alert shows.
  Then the lyric goes back to what it was, the editor closes, and the clicked note is selected.
- A paste into the lyric editor keeps only the first word. An apostrophe between two letters, straight or curly, is
  a part of the word, so "don't cry" gives "don't". An apostrophe before or after the word is left out.

**Page and display**

- At 100% zoom, the whole score, the page and the notes together, is life-size on the display that is the
  main one when the app starts. The size does not change when the window moves to another display, or when
  the main display changes while the app runs.
  A song holds the same number of staff spaces across its page on every display, so the main display
  never decides whether a file opens or where its margins fall.
- Every zoom control works while a lyric is edited and while the app waits for the user to pick a spot: the
  buttons, the shortcuts, the slider, the percent menu, Cmd+scroll and the pinch.
- A sideways scroll with Cmd held zooms the score, as a vertical one does. The user knows that sideways drift
  adds to the zoom on macOS, and chose to leave it.
- While the score has the keyboard focus, Page Up and Page Down scroll it by the height of the window. A selected
  note can scroll out of view.
- A staff space is 1.75 mm. The app keeps no rule for a file made before this scale: every such file
  was made during development and is converted outside the app.
- A file whose line is too wide for the narrowest page size at its least margin is refused with a
  message of its own, not as damaged. The app never narrows the line and never opens the file at
  another width.
- The gap around the equals sign of a metronome mark is the same on both sides, and it is the same in
  every tempo mark and beat change.
- The attribution block stands as low as its lines permit. Each of its lines keeps its own clearance
  from the marks below it, so a mark beside a short line does not push the block up.
- The insertion preview draws a note's stem as the note gets it on insertion.
- On a line with room, the insertion preview after the last element stands where the element lands. The
  preview of a grace note's host stands where the host lands, so its glissando has the length that it has
  after placement.
- The insertion preview always hides where an insertion cannot be done at that position.
- With the grace note tool and the pointer on a note or another element, no preview shows, the element does not
  turn red, and a click enters nothing. A grace note is entered from the gap in front of the note.
- A click with the breath mark tool between two notes that a glissando joins enters the breath mark and removes
  the glissando, as a paste of a breath mark does.
- While a grace note waits for its host between the two notes of a glissando, that glissando is hidden. It
  comes back when the user cancels.
- During the preview of a grace note's host, every mark follows its notes as they slide right. Each end of a
  beam, tie, tuplet bracket, trill, ending, hairpin, lyric hyphen or lyric extender moves with its own note,
  so a mark that spans the insertion point stretches.
- During that preview, each note after the grace note slides by one distance, the distance that the next note
  moves. The grace note and the notes in front of it stay still. On a line with crowded lyrics the notes can
  move again when the host lands, and the user left this as it is.
- When the first click of a double-click closes a dialog, an alert or the About window that lies over the staff,
  the second click always acts on the score, so in note entry it enters a note. An earlier click on the score
  changes nothing about this. The user called a check of a file window of the system unimportant, so add no test
  and no manual check for it.
- When a window of the app closes over a staff, or the user comes back to the app, the insertion preview comes back
  under a pointer at rest, also when a floating window of another application lies there. After any other action,
  such as a zoom or an edit by keyboard, the preview stays away under such a window.
- When the app starts with the pointer at rest on a staff, the insertion preview differs between systems:
  outside macOS it shows about 0.3 seconds after the window opens. The user left this as
  it is: do not ask again, and do not change it without a request.
- When a file opens, a glissando between two ordinary notes that sound the same pitch is removed, and the
  Messages panel reports it with the reason "Its two notes sound the same pitch."
- A fall starts 0.4 staff space right of its note's head, or of its last dot. LilyPond's 0.5 is too wide.

**Spacing**

- When an edit is refused because it leaves another line too long, one text serves every cause, an
  accidental or the "?" of a missing lyric: "This change would make another line too long."
- The space between two neighboring elements is at least one staff space. A file with a smaller value
  is refused as damaged.
- After an unbeamed note with a flag, the direction of the next note's stem does not change the space
  between the two notes, as in LilyPond. This does not apply to a grace note.
- Where two stems point the same way, a lower second note stands closer and a higher one farther, also
  when the second note has an accidental. LilyPond makes no such adjustment before an accidental. The
  space of two waves comes first: where a glissando joins the two notes, a lower second note stands no
  closer than that space, so it can stand as far away as a level one. This applies to a grace note and
  its main note, and to two ordinary notes.
- A glissando is a row of waves with the shape of Finale Maestro's smallest, fastest vibrato wave, not
  Bravura's. Each wave is 0.67 staff space long and 0.37 high, and the row turns to the slope between its two
  notes. The waves are never stretched or squeezed. As many as fit are drawn, centered between the notes.
- A glissando stops at least 0.3 staff space from the edge of the notehead, measured at the middle of its
  height, or from the accidental or the last dot. It never touches a ledger line: it stays at least 0.13
  staff space from each. It keeps the 0.3 gap where that already leaves 0.13, and only otherwise moves away
  from the ledger line. Each end counts by itself: only the end at the note whose ledger lines are in the way
  moves, so the gaps at the two ends can differ. Both ends move only where that brings the glissando too close
  to the other note's ledger lines. The waves are centered in the space that is left.
- Two notes that a glissando joins always stand far enough apart for two waves, also on a full line. That is
  2.13 staff spaces from ink to ink, and up to 2.64 where the notes have ledger lines. A line that fitted with
  the straight glissando can then be too long, and the user accepted that. The preview of a grace note held
  over the next note can show one wave, because those notes do not have that space yet. It can show none when
  the next note has an accidental, or when a note has ledger lines on a crowded line.
- A file whose line width is not positive, or that holds a number that is not finite, is refused as
  damaged.
- A song keeps the row height adjustment that its file states, through open, undo and save. Nothing on
  screen uses it, and it gets an effect only when a UI edits it. Do not ask again before that UI exists.
- A hairpin, an ending bracket, a trill line, a tempo text or an annotation clears the sharps, flats and
  naturals of a key change inside a line, of a cautionary key signature and of the key signature that opens a
  line, as it clears the accidentals of notes. The mark then stands higher, and the lines can move farther apart.
- The signs of a key change, of a cautionary key signature or of the key signature that opens a line do not move
  the lines of a song apart, or the first line down, on their own. Only a mark that goes higher to clear them does. The credits above the first
  line ignore the signs, and so they can stand closer to a sign than to a note.
- An annotation above the staff does not clear the clef. A long centered or right-aligned text on the first
  note of a line can overlap the top of the clef, and it stays close to its note.

**Marks SongScribe never writes**

- A file is refused when it holds a mark that SongScribe never writes: an unknown note type, beat
  unit, accidental glyph, barline style, dynamic or stem direction, a hairpin of type `continue`, or a volta ending numbered
  other than 1 or 2, or a word that is not on the MusicXML list for its element, or an absent value
  that SongScribe always writes (a note's type or pitch letter, the type of an ending or a hairpin, the
  style of a barline, the beat unit and speed of a tempo mark, the two notes of a beat change, a lyric's
  number, an annotation's `halign`, a key's `<fifths>`, the `<part>`; in the header, `<defaults>`, `<page-layout>`, `<page-width>`, `<miscellaneous>`, `<word-font>`,
  `<lyric-font>`, a credit's `<credit-type>` or `<credit-words>`, and a font element's `font-family` or
  `font-size`). The app does not open it with the mark dropped.
- Before its first line a file may hold only attributes that state no key and one direction that
  states the song's tempo. Anything else there — a note, a barline, a key, a second direction, or a
  hairpin or an annotation in that direction — refuses the file.

**The Open and Save As windows**

- The file type label in the Save As window names only the extension that a save adds: "SongScribe MusicXML
  files (*.musicxml)". The Open window names each extension that it opens.
- When the user types a name without `.musicxml` in the Save As window on Linux or Windows, and a file of that
  name with `.musicxml` added exists, an alert asks while the window stays open: "“Song.musicxml” already
  exists. Do you want to replace it?", with the buttons Replace and Cancel. Cancel goes back to the window.
  On macOS the window adds the extension itself, and its own prompt is the only one.

**Files that cannot open**

- A MusicXML file that SongScribe refuses for its content shows one alert, "Invalid format": a file that
  is not well formed, holds a damaged value, or holds a mark SongScribe never writes. "Damaged" is shown
  only for an old `.mssw` file. Every "refused as damaged" line above holds, for a MusicXML file, as this
  alert. A file of other software, of an unsupported version, or with a stranded key change keeps its own
  alert. A file of other software or of an unsupported version shows its own alert whatever the file
  holds after its header.
- A `.musicxml` file written by a SongScribe of a newer major version than the running app's shows the
  newer-version alert, the same as a newer `.mssw` file, whatever the file holds after its header. A
  newer minor or patch version opens.
- A file that no longer exists when the open reads it shows "The file … could not be opened because it
  no longer exists". Every other file that cannot be read shows the permission alert.
- Every alert for a file that cannot open has the title "File Error", a file of an unsupported SongScribe
  version included.
- A missing file chosen from Open Recent asks to save first when the open song has unsaved changes, as every
  other open does, and then shows the missing-file alert; the file leaves the Open Recent menu.
- At start-up, a most recent file that is missing shows the same missing-file alert as any other open, and
  the file leaves the Open Recent menu at once.
- When the command line names several files and some do not exist, an alert names each missing file, and then
  the first file that exists opens. A single file that does not exist shows the missing-file alert.

**Alerts and confirms**

- No dialog has Yes and No buttons. Each button names what it does: the question before a save of a song with
  lint errors has Save and Cancel, and Revert to Saved has Revert and Cancel.
- In every question, Cancel stands on the same side, the usual one of the platform: on the Mac it is left of
  the buttons that go ahead, and on Windows and Linux it is the rightmost button.
- When the app finds after its window is open that the file of instrument sounds is missing or cannot be read,
  it shows "A sound resource is missing. Please reinstall the application." and quits, as at startup. It asks
  no question about unsaved changes.
- After a fatal error, the app shows its one alert and quits. It asks no question about unsaved changes, and they
  are lost, because the error may have damaged the song in memory. The file on disk stays as it was.

**Lists of notes in dialogs**

- In the list of beat units of the tempo and beat change dialogs, each note starts at the horizontal center of
  its row, in the closed combo box and in the open list. A note that would be cut off there moves left.

**Fonts**

- A new song starts with the built-in fonts. The user has no preference for them.
- A font size below 6 or above 128 refuses the file as damaged. No old song holds such a size.
- A decimal font size, such as 12.5, is rounded to the nearest whole size wherever the file states it:
  in `<defaults>`, a credit or a font field. A half rounds up, so 12.5 gives 13. The range check
  applies to the rounded size, so 5.6 opens as 6. The file opens.
- A role whose font fields state the name without the size, or the reverse, refuses the file as
  damaged. A role that states neither takes the font of `<defaults>`, of its credit, or the default.
- A song keeps the font name its file states when no installed font has that name, and a save writes
  that name back.

**Credits and dates**

- Roles that one person holds in one form share a credit, in the order Words, Music, Arrangement,
  Translation. The Javadoc of `Attribution` and `CreditForm` states the layout of the credits.
- Words and music by Sri Chinmoy alone are always credited "by".
- A blank composer is Sri Chinmoy, and a blank lyricist is the composer.
- No edit moves the credits. Only a file gives them an offset, up or down and never sideways, and no
  drag of the credits is planned.
- A song by Sri Chinmoy alone is from 1940 to 2007. A song by any other name, one that holds him and
  another person included, is from 1000 to 9999.
- When a composer or a lyricist becomes Sri Chinmoy, and the year of that person's date is then out of
  range, Song Settings warns the user and clears the date. The dialog stays open. The same holds when
  a blank lyricist takes the composer. A words date that the dialog hides is cleared with no warning.
- A load drops a date whose year is out of the range of its person, and the change report names it. An
  old `.mssw` file names no person, so the range is that of Sri Chinmoy.
- The score shows "1975", "May 1975" and "May 4, 1975".
- A damaged date in a file keeps each part that is valid, and the change report names the change. A day
  past the end of the month becomes the last day. A year that is not four digits gives no date.

**Grace notes**

- The head of a grace note is the ordinary black notehead, `noteheadBlack`, drawn at the size that the
  head share of `NotePartScales.GRACE` owns. Do not use the font's `noteheadBlackSmall`: it is wider than
  the ordinary head.
- The stem of a grace note is 2.8 staff spaces long, as in LilyPond.
- The flag of a grace note is the ordinary flag drawn at 67%, the proportion in LilyPond.
- The gap between a grace note and its accidental is the same as for an ordinary note.
- A file is refused as damaged when a glissando joins a grace note to a host of the same pitch, whatever
  its lyrics.
- A grace note with no glissando may sound the pitch of the note after it, and the app keeps it, on a load
  and after an edit. The app will later support grace notes that are not paired with a host.
- Toggle Glissando on the host of a grace note removes the glissando and keeps the grace note.
- When an edit deletes a paired grace note at the pitch of its host, the Messages panel gives the reason "A
  glissando cannot join a grace note to a note of the same pitch."
- Copy or Cut of a selection that holds only a paired grace note empties the clipboard. The user left this
  as it is for now: do not ask again, and do not change it without a request.
- While a grace note waits for its host, a click to the right of it on its line where no preview of the
  host shows, such as on a lyric, removes the grace note, with no alert and no undo step.
- While a grace note is selected, every duration button in the toolbar is greyed out, and none shows pressed,
  the grace note button included.

**Dots**

- The dots of a rest are centered in the space above the middle line, wherever the rest stands.
- The gap between a rest and its first dot is measured from the rest's ink at the height of the dot, not
  from its bounding box, so the gap is the same for every rest.

**Song text**

- Text with nothing visible is no text, as text of ordinary spaces is, for every song text: an
  annotation, a text-only tempo mark, a credited name, a place, a title, a subtitle, a syllable, the
  lyrics text below the score, the Bangla lyrics, the translation and the footnotes. Text has nothing
  visible when it holds only spaces of any kind, no-break spaces included, and characters that draw
  nothing, such as zero-width characters. Beside visible text such characters stay, at the ends of the
  text too.
- No empty line stands ahead of the text of a title. Enter in front of a one-line title, Enter in an
  empty title, or a space typed in place of the first line beeps and changes nothing. The line that the
  user is about to type may be empty, and a space typed into an empty title stays. A deletion is never
  refused: an empty first line that it leaves goes when the user types on the second line or leaves the
  field.
- Titles, subtitles and the credits are centered or aligned by the ink as it is painted, with kerning. The
  user saw the images from before and after, and accepted the few pixels that the text moved.
- A title can break between lines at a wide space, such as an em space, a thin space or the ideographic
  space of a Japanese keyboard. Where the line does not break there, the gap is drawn as typed. A
  no-break space holds its two words together.
- The file name that Save suggests for a song that was never saved holds one space in place of each
  run of white space, line breaks included, and of the characters of the title that a file name cannot
  hold (`/ \ : * ? < > |`): "AC/DC" and "AC / DC" both suggest "AC DC".
- A song always has a title. A file with no title, or with one that shows nothing, opens with the title
  "Untitled", and the Messages panel says that the title was added.

**Attachments and playback**

- An annotation above the staff keeps only the first of its lines. A paste of several lines into its text
  in the annotation dialog puts in the first line, with no beep.
- A fermata plays its note for half again its written length.
- Each dynamic sounds at a fixed share of the master velocity of the song.
- After a repeat, each note plays at the speed written at its own place in the score.
- Playback ends where the written length of the last note or rest ends.
- When a note has a grace note that slides into it and also its own glissando or fall, the slide from the
  grace note keeps its full length. The note's own slide gives up the time.
- When a note is tied into a first ending that playback skips, the note stops at the end of its own
  time, and the first note of the second ending is struck, also at the same pitch.
- A playback that starts at a selected note inside a chain of tied notes strikes the selected note.
- With Loop on and exactly one element selected, Play starts at that element and goes to the end of the
  song. Then the song repeats from its beginning, and not from the selected element, until the user stops it.
  The user decided this for a note or a rest. The same rule for a bar line or another element follows from it.
- During playback of a chain of tied notes, only the note whose time it is gets the playback highlight, also
  where a tie crosses a line break. The syllable under the first note of the chain stays highlighted while
  any note of the chain has its time.
- During playback, the hyphen at the start of a line, where a word continues from the line above, is
  highlighted for as long as the syllable on the line above is, and not with the first note of its own line. A
  selection of that first note does not color it. A continued melisma line acts the same way.
- During playback, every articulation and decoration that lights up with a note, a slide and a tie included, is
  drawn in the playing color while the note plays, also when the mark itself is selected. A beam, a tuplet, a
  hairpin and an ending do not light up with a note, so a selected one keeps the selection color.
- File > Save is dimmed during playback, as Save As is, also for a song that already has a file.
- Playback cannot start while a placed grace note waits for its host: Play is dimmed, and Space does nothing.
- How a grace note with no glissando sounds in playback is not decided. It waits for the support of
  unpaired grace notes (GitHub issue #877).
- When a note that is selected, moved, entered or played by a click on an instrument starts while an earlier
  such note still sounds, the earlier one stops, whatever its pitch. The new note sounds for its full length.
- In Preferences, a click on the instrument that is already selected plays one note on it. While the
  instrument scale plays, that click does nothing, and the scale goes on without a restart.
- In Preferences, the label and the tooltip of the scale button name what the next click does, to play
  the scale or to stop it. They follow the scale however it started or stopped. The words are in
  `strings.properties`, and the user approved them.
- The instrument scale of Preferences and the playback of the score never sound together: the Instruments
  tab stops the score when it is shown. The scale stops at a change of tab, when the window closes, and when
  the window loses the focus. It stays silent when the user comes back.

**Preferences**

- The Settings window blocks the app while it is open, as every other dialog does.
- A song that the user opens from the Finder while a dialog is open waits. It opens when the user closes the
  dialog with OK or Cancel, after the usual question about unsaved changes.

- A preferences file that is empty, is not JSON or does not hold a JSON object does not stop the app: it
  starts with the default settings. A preference that holds a damaged list reads as its default, and the
  other preferences keep their values.
- The settings file `props` of an older version supplies only the settings that the new version has not
  saved. A value that the new version saved wins, also when the file cannot be deleted or the older version
  writes it again.
- A preferences file that cannot be read is replaced at the next write. The app keeps no copy of it, and shows
  no message.
- When the folder of the preferences file cannot be created, an alert at start names that folder and says that
  preferences cannot be saved, on every system.

**Endings**

- A breath mark on the last note of a second ending does not change its bracket: the bracket runs to the bar
  after the breath mark, and closes there with a stroke down. At a single barline it stays open, as it does
  with no breath mark.
- A first and second ending made over a selection ignores the breath marks, grace notes and key changes at
  the two ends of the selection.
- The label of an ending, "1." or "2.", is one string with a visible gap between the number and the period. The
  gap comes from the tracking of a derived font (`TextAttribute.TRACKING`, 0.05), and the app never moves the
  period by hand.

**The prompt for another tempo description**

- The window that `Other…` opens in the list of tempo descriptions has the title "Tempo", from the "Tempo"
  dialog and from the "Tempo Change" dialog.

**Marks moved by hand**

- The user will move marks by hand again. Nothing in the app moves one today.
- A mark that stands on a note or spans several notes moves sideways, and up or down.
- A line is less high when the user moves its highest articulation toward the staff.
- A note, a rest, a key change inside a line and a breath mark move sideways only.
- The tempo at the start of the song cannot be moved.
- A mark that an old `.mssw` file holds moved up or down appears in its normal place.
- A mark that a MusicXML file holds moved up or down is read as MusicXML defines it, upward for a
  positive value, whatever version wrote the file. Versions before pass 33 wrote the opposite sign; the
  user confirmed that no file of theirs holds a moved mark, so nothing converts an old file.
- A file whose sideways offset would carry a beamed note closer to a neighbor of its beam than the
  smallest gap between two adjacent notes opens with the offset limited to that gap. The Messages panel
  shows "A note's position was changed" with the reason "The file moved a beamed note too close to the
  next note of its beam, so it was moved back to the smallest gap.", and the song opens modified. The app
  does not end.
- After the song is open, a lyric script switch or an edit that brings such a note within the gap again
  only limits where the note is drawn, silently; the stored offset does not change.
- A file whose sideways offset would leave the tie of a note no room, to the other note or to the place
  where the tie crosses a line break, is treated in the same two ways. Two tied notes on a line keep at
  least the smallest gap between two adjacent notes. On a line that fits, the part of a tie at a line break
  keeps at least 0.5 staff space. The reason is "A tied note was moved to make room for the tie."
- When the app lets the user move a note sideways, the UI prevents a move that leaves a tie of the note no
  room.
- A file whose sideways offset would leave the glissando of a note less room than two waves is treated in the
  same two ways as for a tie: the note stops where the glissando has room for two waves. The reason is "A note
  was moved to make room for a glissando." A beamed note that also has a glissando stops at that larger
  distance, with that reason.
- On a line that a file makes too full, a tie that has no room because its note stands past the end of the
  staff is not drawn. It stays in the song.

**Dragging notes**

- While the user holds the mouse button in a drag of notes, a command does nothing, from the keyboard, the menus or the
  toolbar. The drag goes on, and commands act again after the release. A quit is the exception, Cmd+Q and the close
  button of the window included: it ends the drag, records the move and asks whether to save.
- While the user drags a note or a selection to another pitch, the accidental signs stay as they were.
  The song decides them once, at the release.

**Tuplets**

- A tuplet is never offered on a selection that holds a bar or a breath mark, at its end or inside it. A
  tuplet therefore never begins or ends on one, and a saved tuplet always has both brackets on notes.
- A tuplet holds at least one note, and a rest may stand at any place in it: "rest, rest, note" is offered
  as a triplet, and three rests are not. A note changed into a rest of the same value keeps the tuplet
  while one note remains. A loaded or pasted tuplet of rests only is dropped with the reason "The tuplet
  held no notes, only rests."
- A loaded or pasted tuplet that begins or ends on anything but a note or a rest is dropped with the
  reason "A tuplet must consist of only notes and/or rests." A grace note at either end is refused in
  the same way, so a tuplet's bracket always starts and stops on a main note or a rest.
- A loaded tuplet whose number is not a tuplet grade, or whose ratio cannot be read, is dropped and
  reported; its notes stay and the file opens.
- A load takes a barline, a repeat, a breath mark, a tempo change or a beat change out of the inside of a tuplet, and
  reports the removal. The tuplet stays. A key change behind such a barline goes with it. The
  later notes sound as before, and their accidental signs are added or removed to fit the key now in force: after a
  key change to one sharp goes from a song with no sharps or flats, a later F♯ still sounds F♯ and shows a sharp
  sign. A repeat goes although the song then plays in a different order.
- A fermata may not be placed on a note inside an existing tuplet: the command is disabled there. Where a fermata
  and a tuplet still meet, the tuplet stays, and the fermata is removed. A load or a paste reports the removal,
  with the reason "A fermata inside a tuplet makes its timing impossible to determine." A new tuplet over a note
  with a fermata removes it with no report, as a new hairpin does with a dynamic.
- When the selection holds a whole tuplet and at least one more note, or crosses one end of a tuplet, the
  tuplet menu offers each number that fits the whole selection, and the new tuplet replaces the one inside
  it. Where the selection crosses one end, the notes of the old tuplet outside the selection become ordinary
  notes. A selection of only some of the notes inside one tuplet offers nothing.
- The tuplet menu checks a number only when the selection is exactly that tuplet. A click on the checked
  number does nothing. That number is available and not gray, in the Notation menu and in the toolbar, also
  when the beat of the song changed after the tuplet was made and the app would not offer the number for a new
  tuplet. A change of the beat never removes a tuplet: it keeps its own ratio.
- The horizontal place of a tuplet's number depends on its bracket. In a bracket, the ink of the number is
  centered in the gap, for every digit. With no bracket, above or below a beam, the number is drawn from half
  the width of its ink left of the center of the beam, with no correction for where the ink of the digit
  starts: do not center the ink. The user saw both placements and chose so. The clickable area follows the
  ink that is drawn, and the room above the notes holds the ink of the tallest digit.
- A mark placed after a tuplet, such as a tempo mark, a dynamic, a hairpin or an ending, keeps its normal
  gap from the whole bracket, the two arms included, and not only from the part over the notes.
- Over a slope that rises past its edge, such as a tuplet bracket or a tie, a hairpin, an ending, a tempo mark,
  a beat change, an annotation or the attribution keeps its gap from the height that the slope reaches 0.75
  staff space beyond that edge. A dynamic keeps its gap only from the part of the slope directly under it.
  The difference is intended.

**Trills**

- A trill over a selection that starts or ends with a grace note goes on the main notes, and the grace note
  stays outside it.
- The gap between a trill and what is below it is measured from the lowest ink of the "tr" sign.

**The menus and the toolbars**

- On Windows and Linux the File, Edit, Notation and Window menus are at the top of the main window, with Quit in
  File and Preferences in Edit. A Help menu comes last, with About in it (GitHub issue #227). On macOS, About is only
  in the application menu.
- A menu that a button opens below itself, in the toolbar or in the status bar, starts at the left edge of the
  visible face of the button, the rounded area that turns gray or blue, and not at the invisible edge of the button.
- The accidental group of the toolbar has four buttons: double flat, flat, natural and sharp. The double sharp
  is only in the Accidental menu and on its shortcut.
- On macOS, a tooltip shows the symbols of a shortcut in the order of the menu bar: Control, Option, Shift,
  Command. Redo is ⇧⌘Z.

**Undo names**

- When an edit has no name of its own, its changes of the highest rank name it. Changes of one kind
  name it together, so two notes taken out are "Remove Notes". Note changes of mixed kinds are
  "Edit Notes", and line changes of mixed kinds "Edit Lines". Of changes to different kinds of thing,
  such as a beam and a tuplet, or the tempo and the fonts, the first change names the edit.
- A step that takes something out of the song is named "Remove …", whatever it takes: "Remove
  Note", "Remove Beam", "Remove Lyric", "Remove Ending".
- "Add Key Change" and "Remove Key Change" name only a key change inside a line that an edit adds or takes
  out. That includes an OK in the Key Change dialog that chooses the key in force before the key change, which
  takes it out. A change to a key change that stays inside a line is "Edit Key". So is every change to the key
  at the start of a line, also when the line gets a key of its own or goes back to the key of the line before.
- In the lyric editor, clearing a melisma line from a note is "Remove Lyric". Emptying a syllable and
  typing `_`, so that the note gets a melisma line, is "Edit Lyric".
