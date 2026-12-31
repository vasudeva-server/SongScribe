# Horizontal Spacing Concepts

## Frozen gap

A gap between two columns whose natural length is its strut, so that spacing never compresses it. Modeled by `GapKind`.

## Line-closing bar

The element that ends a line and that nothing is inserted after: the bar that ends the song, or a bar in front of a cautionary key signature. Modeled by `LayoutResult`.

## Room of a rest

The part of the lyric row under the note column of a rest, its dots included, which no lyric text may enter. A hyphen and a melisma line may pass through it. Modeled by `LyricPlace`.

## Yielding room

Room that a gap between two columns keeps only while the line has it. Unlike a strut, it never makes a line too long. Modeled by `Spring`.
