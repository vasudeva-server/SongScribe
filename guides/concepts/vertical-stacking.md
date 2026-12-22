# Vertical Stacking Concepts

## Skyline

A record, indexed across the line, of how far out anything reaches at each horizontal position. Modeled by `StaffExtents`.

## Footprint

The horizontal span that a mark takes up on the line: its left edge and its width, absolute on the line. Modeled by `Footprint`.

## Collision region

One rectangle of the space that a mark reserves, offset from the top-left corner of the mark's box. It need not be ink: a line of text reserves its line box. Modeled by `CollisionRegion`.

## Composite mark

A mark that reserves its space as a set of collision regions rather than as one footprint: a tempo mark, a beat change, the attribution or an ending. Modeled by `MarkRegions`.

## Outward

The direction away from the staff: toward smaller Y for marks above it, toward larger Y for marks below it. Modeled by `Direction`.

## Script

A note-attached decoration such as a staccato, an accent, a fermata or a trill. It is not the lyric script of [lyrics](lyrics.md). Modeled by `NoteAttachedStacker`.

## Support

A reservation lying under an element's inner edge that the element must clear by its padding. The staff line itself is not a support. Modeled by `StaffExtents.Support`.
