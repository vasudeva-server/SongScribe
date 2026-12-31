# Lyrics

Read `LyricChain` first, or [Lyric Layout](lyric-layout.md) for the lyric row on the page.

## Membership

- `Script`
- `Lyric`
- `SyllableEnd`
- `SyllableText`
- `Syllabic`
- `SyllabicSequence`
- `LyricChain`
- `LyricAt`
- `LyricEdit`
- `LyricWrite`
- `LyricPosition`
- `AtRepeat`
- `GracePairLyrics`
- `LyricRun`
- `LyricLoadPass`
- `ConflictingHostSyllableException`
- `SplitWords`
- `SplitWordPrompt`
- `LyricsChange`
- `LyricsField`
- `ActiveScriptDidChangeNotification`
- `LyricEditor`
- `EditLyricAction`
- `LinePlace`
- `LineStarts`
- `LineStartToggle`
- `LineStartPrompt`
- `LineStartAction`
- `LyricBuilder`
- `SyllabicMapping`
- `LyricNumbers`
- `StoredLyric`
- `LegacyLyricsImporter`
- `CompleteLyricsCheck`

## Rules

- Lay out, paint and edit exactly one script at a time, and never treat a second script as a row
  below the first.
- Read a lyric in a rule about a run through the run and never from the element, because the
  projection of an edit holds lyrics that its elements do not hold yet.
- Read a line start from the run of the note or rest and never from a lyric, because it belongs to
  every script and can stand on an element that has no syllable.
- Move, stop and start a line start as a consequence of an edit, and add or remove its barline, only
  in `LineStarts.settle`, because it runs on the song and on every projection alike, and a write
  inside a chain walk cannot move the elements under the walk.
- Make every edit of a single lyric through `LyricChain.commit`, so the lyric editor and the
  Delete key keep the words and melismas whole by one set of rules.
- Ask through `SplitWordPrompt` before a command inserts or deletes a line, because the edit deletes
  each word that it splits.
- Continue a word and a melisma across a line break and never across a repeat, so the keys that
  continue a chain stop at a repeat, and Tab does not.
- Give no focus to a control of the main window that must work while a lyric is edited, because a loss
  of focus ends the edit.
