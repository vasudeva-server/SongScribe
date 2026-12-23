/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

/**
 * Settles every glissando in a freshly parsed song: one that does not lead to a pitched note of
 * another pitch is removed, or refuses the song.
 */
final class GlissandoLoadPass {

    /**
     * Why a note loses its glissando. A line reports its removals in the order of the constants.
     */
    private enum Removal {
        GRACE_NOTE_WITHOUT_HOST {
            @Override
            RecordedChange changeOn(Line line) {
                return RecordedChange.graceGlissandoRemoved(line);
            }
        },
        WITHOUT_SECOND_NOTE {
            @Override
            RecordedChange changeOn(Line line) {
                return RecordedChange.damagedMark(
                    ChangeHeading.GLISSANDOS_REMOVED, MarkDamage.UNBOUND, ChangeLines.on(line));
            }
        },
        SAME_PITCH {
            @Override
            RecordedChange changeOn(Line line) {
                return RecordedChange.samePitchGlissandoRemoved(line);
            }
        };

        abstract RecordedChange changeOn(Line line);
    }

    private GlissandoLoadPass() {
    }

    /**
     * @param song the song to settle, after every note holds a stamped accidental and before it is
     *     installed
     * @invariant afterwards every note in {@code song} that has a glissando has a pitched note of
     *     another pitch directly after it on its line
     * @effects records to the load's report, in line order, under
     *     {@link ChangeHeading#GLISSANDOS_REMOVED}, at most three entries per line: one with
     *     {@link ChangeReason.General#GRACE_GLISSANDO_HOST} when a grace note on the line lost its
     *     glissando, then one with {@link MarkDamage#UNBOUND} when another note lost one that led to
     *     no pitched note, then one with {@link ChangeReason.General#GLISSANDO_SAME_PITCH} when
     *     another note lost one to a note of the same pitch
     * @throws SamePitchGracePairException when a glissando joins a grace note to a note of the same
     *     pitch
     */
    static void run(Song song) throws SamePitchGracePairException {
        for (var line : song.getLines()) {
            var removals = EnumSet.noneOf(Removal.class);

            for (var i = 0; i < line.elementCount(); i++) {
                if (!(line.getElement(i) instanceof NoteElement note) || !note.hasGlissando()) {
                    continue;
                }

                var removal = removalOfGlissandoAt(line, i);

                if (removal != null) {
                    note.removeSlide();
                    removals.add(removal);
                }
            }

            for (var removal : removals) {
                song.report(removal.changeOn(line));
            }
        }
    }

    /**
     * @param index the index of a note with a glissando
     * @return {@code null} when the glissando stays
     */
    private static @Nullable Removal removalOfGlissandoAt(Line line, int index) throws SamePitchGracePairException {
        var isGraceNote = line.isPairedGraceNote(index);

        if (line.hasGlissandoWithoutSecondNote(index)) {
            return isGraceNote ? Removal.GRACE_NOTE_WITHOUT_HOST : Removal.WITHOUT_SECOND_NOTE;
        }

        if (!line.isSamePitchAsFollower(index)) {
            return null;
        }

        if (isGraceNote) {
            throw new SamePitchGracePairException(new ElementLocation(line.index(), index));
        }

        return Removal.SAME_PITCH;
    }
}
