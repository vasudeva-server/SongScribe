# Lyrics

Read `LyricChain` first.

## Membership

- `Lyric`
- `LyricChain`
- `LyricEdit`
- `LyricPosition`
- `LyricRun`
- `DetachedRun`
- `LyricsChange`
- `LyricEditor`
- `LyricLayoutBuilder`
- `LyricBoxLayout`
- `LyricConnectorLayout`
- `LyricBuilder`
- `StoredLyric`
- `MissingLyricCheck`

## Rules

- Lay out, paint and edit exactly one script at a time, and never treat a second script as a row
  below the first.
- Rebuild the columns in a test that exercises a second script, because columns built for the
  first one still carry its lyrics.
- Write a repair of a syllabic or melisma chain on `LyricChain`, never at a call site, because a
  lyric written straight onto an element escapes the modification bracket and undo misses it.
- Make every edit of a single lyric through `LyricChain.commit`, so the lyric editor and the
  Delete key keep the words and melismas whole by one set of rules.
- Continue a word and a melisma across a line break and never across a repeat, so the keys that
  continue a chain stop at a repeat, and Tab does not.
- Never stop a melisma on a paired grace note: an edit runs it on to the host, and a load ends a
  stored one on the lyric before the grace note and reports it.
- Give a paired grace note and its host one syllable, the grace note's: a word-final syllable on
  the grace note sustains a melisma that stops on the host, one that continues its word leaves the
  host empty, and a melisma that began before the grace note stays as it is, whether it runs past
  the host or stops on it.
- When a grace note stops being paired, remove its melisma to the former host and end its
  syllable's word.
- On a load, move a host's syllable onto its empty paired grace note, and keep the grace note's
  syllable when both hold one.
- Store no word carrier in a file, and give one back on a load to each note inside a word.
- Close a word up around deleted elements: one that lost its end ends on the syllable before the
  gap, one that lost its beginning begins on the syllable after it, one that lost only middle
  syllables stays one word, and one left with a single syllable is a single-syllable word.
- When deleted elements take a melisma's syllable, remove its carriers; when they take only notes
  under it, close it on the last note left under it, or make its syllable an ordinary one when no
  note is left.
- Delete a syllable with its note, so deleting a paired grace note leaves its host with no lyric,
  and let a deleted element with no lyric change no lyric and stop no repair beside it.
- Treat a deleted line as a gap like any other, between the line before it and the line after it.
