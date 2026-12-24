# Grace Note Entry

Exercises: `GraceModeManager`, `LineRenderer`

## The end of the line while the grace note waits for its host

Each check starts with a click that places a grace note in the middle of a line that fits the staff,
and looks at the line before the click that places the host.

1. On a line that ends in a barline in front of the accidentals of the next line's key, the notes after the host preview move right, and the barline stays in place.
2. On the last line of a song that ends in a right repeat, the notes after the host preview move right, and the repeat stays in place.
3. An annotation on the barline of check 1 stays in place with the barline.
4. An annotation on the right repeat of check 2 stays in place with the repeat.
