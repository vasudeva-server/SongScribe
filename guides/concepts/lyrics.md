# Lyrics Concepts

## Script

A writing system in which a song's lyrics are written. A song holds the same lyrics in several
scripts, and the score view shows exactly one, the active script, at a time; scripts are
languages, not stanzas.
It is not the note-attached script of [vertical stacking](vertical-stacking.md). Modeled by `Script`.

## Syllabic chain

The run of syllables that make up one word, joined by hyphens, with a word carrier on each note
between two of them. Modeled by `SyllableEnd` and `Lyric.Carrier.Kind`.

## Melisma chain

A start followed by text-less carriers and a close, which draws the extender under a syllable
sung across several notes. Modeled by `SyllableEnd` and `Lyric.Carrier.Kind`.

## Bearing syllable text

Being a place where a syllable can be sung. Only a note or a grace note bears one, and a note
with a paired grace note in front of it does not, because that syllable is the grace note's.
Modeled by `ElementType`.

## Carrying a chain onward

Letting a word or a melisma run past an element. Every element except a repeat carries a chain,
so a rest, a barline, a breath mark or a key change carries one without taking a syllable.
Modeled by `ElementType`.

## Lyric band

The room that a line keeps below its staff for the row of lyrics. It is not the drag band of
[selection](selection.md). Modeled by `LyricRowGeometry`.
