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

package songscribe.dom;

import java.util.List;

import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.Mutation;

/**
 * The same-pitch rule, kept by every edit: no grace note sounds the same pitch as the note after
 * it, and no glissando joins two notes that sound the same pitch, as
 * {@link NoteElement#soundsSamePitchAs} defines it. An edit can bring two notes onto one pitch by
 * moving either of them, by changing an accidental, or through a key change that the chain walk
 * carries to them.
 * <p>
 * The rule judges every line of the song, not only the lines the edit touched: a grace note it
 * deletes can take away an accidental that notes on later lines sound, and the walk that
 * restamps them runs after the batch the rule is handed was taken.
 */
final class SamePitchRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, no grace note in {@code song} sounds the same pitch as the element
     *     after it; each one that did is deleted as {@link Line#deleteRange} deletes it, into the
     *     same bracket
     * @effects records to {@code report} one {@link RecordedChange#samePitchGraceNoteRemoved}
     *     entry for each line that lost a grace note
     * @effects afterwards, no note in {@code song} holds a glissando into a note that sounds the
     *     same pitch; each such glissando is removed, unreported, because the score draws nothing
     *     for it and the MusicXML writer writes nothing for it
     */
    @Override
    public void apply(Song song, List<Mutation> batch, ChangeReport.Builder report) {
        // In song order, because a deletion changes what notes sound only after it.
        for (var line : song.getLines()) {
            if (deleteSamePitchGraceNotes(line)) {
                report.record(RecordedChange.samePitchGraceNoteRemoved(line));
            }

            removeSamePitchGlissandos(line);
        }
    }

    /**
     * @return whether a grace note was deleted
     */
    private static boolean deleteSamePitchGraceNotes(Line line) {
        var deleted = false;
        var i = 0;

        while (i < line.elementCount()) {
            if (line.getElement(i).getType().isGraceNote() && line.isSamePitchAsFollower(i)) {
                line.deleteRange(line.effectiveRange(StaffElementRun.ElementRange.single(i)));
                deleted = true;

                // A grace note in front of the deleted one now leads to its follower, so it is
                // judged again. Nothing in front of it sounds differently.
                i = Math.max(i - 1, 0);
            } else {
                i++;
            }
        }

        return deleted;
    }

    private static void removeSamePitchGlissandos(Line line) {
        for (var i = 0; i < line.elementCount(); i++) {
            if (line.getElement(i) instanceof NoteElement owner && owner.hasGlissando()
                && line.isSamePitchAsFollower(i)) {
                line.modifyElement(i, ElementField.SLIDE, owner::removeSlide);
            }
        }
    }
}
