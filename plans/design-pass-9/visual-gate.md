# Design pass 9 — Lyrics: visual gate

Each line names what to open, what to look at, and what a regression looks like.

## The first note and its syllable

1. **A line whose first note has an accidental, beside a line whose first note has none, both after a key signature.** The visible gap from the key signature's right edge to the first ink (the accidental, or the bare notehead) is the same on both lines. Regression: the accidental touches or overlaps the key signature, or the two gaps differ.
2. **The same pair after a bare clef (C major).** The first ink stands the same distance from the clef on both lines. Regression: the accidental crowds the clef.
3. **A line whose first note has a wide syllable.** The syllable starts a little right of the clef or key signature, and can hang below the first-note gap. The note moves right only when the syllable would otherwise reach the header. Regression: the syllable overlaps the clef or key signature, or a short syllable pushes the note right.
4. **Insert a note, with an accidental and then with a lyric, at the start of a line, in insertion mode.** The preview stands where the note lands on commit. Regression: the note jumps sideways when the insertion commits.
5. **An empty line in insertion mode: hover over it.** The insertion marker stands where the first note lands. Regression: the marker is to the left of where the note appears.

## Words and melismas across a line break

6. **A word whose syllable is the last one on a line and continues on the next line.** A hyphen runs from the syllable's end to the left edge of the closing barline, or to the staff's right margin when no barline closes the line. It ends where the half of a tie that leaves the line ends. Regression: no hyphen, a hyphen that crosses the barline or is cut off at the staff edge, or a hyphen that ends at the last note.
7. **The same word where the next line's first note has no syllable.** A hyphen runs from that note's notehead (not its accidental) to the next syllable. Regression: no hyphen, a hyphen drawn over the clef or key signature, or a hyphen that starts at the accidental.
8. **A melisma that runs on to the next line.** On the first line the extender runs to the barline's left edge or the staff's right margin. On the next line it starts just past the clef or key signature, the same distance as a continued tie, and ends on its stop. Regression: the extender on the next line is drawn across the header, or the first line's extender stops at its last note.
9. **A line whose last syllable starts a melisma or a hyphen into the next line, on a crowded line.** The line leaves room after the syllable: at least a hyphen's width, or the minimum melisma length, before the end of the staff. Regression: the syllable or its connector is cut off at the staff's right edge.
10. **A paired grace note (a grace note with a slide to its host) with a syllable that starts a melisma.** The extender ends past the host's notehead, and the space after the pair is as before. Regression: the extender stops on the grace note, or the pair's spacing changes.

## Playback, lint and editing

11. **Play a song with a melisma that crosses a line break.** While the notes under the melisma play on the second line, the opening syllable on the first line, its extender, and the entering extender on the second line stay highlighted. When the next syllable plays, the first line's highlight clears. Stop clears every highlight. Regression: a highlight stays on an earlier line, or the note with the same index on another line highlights.
12. **With the Messages panel open, a song with a melisma that crosses a line break, followed by an empty note.** The notes the melisma covers on the second line carry no missing-lyric mark, and the empty note after it does. Regression: a missing-lyric mark at the start of the second line.
13. **Double-click a syllable, then double-click the host of a paired grace note.** The first opens the lyric editor on that syllable. The second opens it on the grace note. Regression: the editor opens on the host, or does not open on the syllable.
14. **The lyric editor at a line's ends.** Run `./scripts/test.sh e2e LyricEditorAcrossLineBreakTest LyricEditorAtRepeatTest LyricEditorLineFitTest`. Regression: a test fails, for example because `-` or `_` on a line's last note, or `_` on a line's first note, does nothing.

## Loaded songs

15. **Open `examples/Jatra Pathe.mssw`, and a `.musicxml` file saved before this pass that has lyrics.** Hyphens, compound joins and melismas show as before. Regression: a missing hyphen or extender, or a non-breaking hyphen (‑) or a blank character visible inside a syllable.
