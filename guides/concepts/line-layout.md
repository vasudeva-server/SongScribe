# Line Layout Concepts

## Skyline

A record, indexed across the line, of how far out anything reaches at each horizontal position. Modeled by `StaffExtents`.

## Outward

The direction away from the staff: toward smaller Y for marks above it, toward larger Y for marks below it. Modeled by `Direction`.

## Script

A note-attached decoration such as a staccato, an accent, a fermata or a trill. It is not the lyric script of [lyrics](lyrics.md). Modeled by `NoteAttachedStacker`.

## Support

A reservation lying under an element's inner edge that the element must clear by its padding. The staff line itself is not a support. Modeled by `StaffExtents.Support`.

## Frozen gap

A gap between two columns whose rest length is no greater than its strut, so that spacing never compresses it. Modeled by `Spring`.

## Lyric band

The room that a line keeps below its staff for the row of lyrics. It is not the drag band of [selection](selection.md). Modeled by `LyricRowGeometry`.
