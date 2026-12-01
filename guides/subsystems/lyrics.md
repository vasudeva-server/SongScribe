# Lyrics

Read `LyricChain` first.

## Membership

- `Lyric`
- `LyricChain`
- `LyricPosition`
- `LyricRun`
- `EditableRun`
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
- Continue a word and a melisma across a line break and never across a repeat, so the keys that
  continue a chain stop at a repeat, and Tab does not.
- Never stop a melisma on a paired grace note: an edit runs it on to the host, and a load ends a
  stored one on the lyric before the grace note and reports it.
