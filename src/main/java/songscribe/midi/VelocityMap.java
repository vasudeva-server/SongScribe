/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.midi;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;

/**
 * How hard each element of a song strikes, under the dynamics and accents of the score.
 *
 * <p>A snapshot of the song when the map was made; it does not follow later edits.
 */
public final class VelocityMap {

    private static final DynamicType DEFAULT_DYNAMIC = DynamicType.MEZZO_FORTE;

    private final Velocity[][] velocities;

    private VelocityMap(Velocity[][] velocities) {
        this.velocities = velocities;
    }

    /**
     * @invariant an element strikes under the {@linkplain DynamicAttachment dynamic} of the
     *     nearest element at or before it in score order that holds one, across lines, and under
     *     mezzo-forte where none does
     * @invariant an element with an accent strikes harder than its dynamic alone gives, up to
     *     {@value Velocity#MAX}
     * @invariant the order of play changes nothing: an element strikes the same way each time
     *     that it sounds, and wherever playback starts
     */
    public static VelocityMap from(Song song) {
        var lines = song.getLines();
        var velocities = new Velocity[lines.size()][];
        var inForce = DEFAULT_DYNAMIC;

        for (var lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            var line = lines.get(lineIndex);
            var elementCount = line.effectiveElementCount();
            velocities[lineIndex] = new Velocity[elementCount];

            for (var elementIndex = 0; elementIndex < elementCount; elementIndex++) {
                var element = line.getElement(elementIndex);
                var dynamic = element.findAttachment(AttachmentKind.DYNAMIC);

                if (dynamic != null) {
                    inForce = dynamic.getType();
                }

                var velocity = Velocity.of(inForce);
                var isAccented = element instanceof NoteElement note && note.hasArticulation(ArticulationType.ACCENT);
                velocities[lineIndex][elementIndex] = isAccented ? velocity.accented() : velocity;
            }
        }

        return new VelocityMap(velocities);
    }

    /**
     * @param location any element of the song of this map except the terminal that the song
     *     maintains
     */
    public Velocity velocityAt(ElementLocation location) {
        return velocities[location.lineIndex()][location.elementIndex()];
    }
}
