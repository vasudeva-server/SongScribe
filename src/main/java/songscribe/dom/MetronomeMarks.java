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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.TempoMap.PlacedMark;
import songscribe.message.mutation.ElementField;

/**
 * The rules that the tempo changes and beat changes of a whole song keep, because the effect of a
 * mark reaches every element after it: the song's first element holds no mark, no mark is
 * redundant, and no mark takes the speed out of range.
 */
final class MetronomeMarks {

    private MetronomeMarks() {
    }

    /**
     * Removes the marks that the song cannot keep, and judges the speeds that the other marks give.
     *
     * <p>Nothing that removes or replaces an element can follow this in the same edit or load,
     * because it can make another mark redundant or leave a mark on the first element.
     *
     * <p>The removal of a redundant mark is reported, although the mark told the performer nothing,
     * because the score no longer shows a mark that the user wrote.
     *
     * @param song in a load, or in an open modification bracket
     * @return the first element, in song order, whose mark takes the speed out of range, or
     *     {@code null} when every speed in the song is in range
     * @effects afterwards the song's {@linkplain Song#firstElement() first element} holds no mark,
     *     and the song's own tempo is as before
     * @effects afterwards {@link TempoMap#redundantMarks()} of {@link TempoMap#of TempoMap.of(song)}
     *     is empty
     * @effects every mark that was neither on the first element nor redundant once the first
     *     element held none is still on its element
     * @effects reports one {@link RecordedChange#attachmentRemoved} entry for each removed mark,
     *     in song order
     * @effects in an edit, the removals belong to the open bracket, so a reversal of the edit
     *     restores each removed mark
     */
    static @Nullable ElementLocation settle(Song song) {
        // Before the map is built, because this removal can change the speeds.
        removeFromFirstElement(song);

        var tempoMap = TempoMap.of(song);

        for (var redundant : tempoMap.redundantMarks()) {
            remove(song, redundant, redundancyReasonKey(redundant.mark()));
        }

        return tempoMap.firstOutOfRange();
    }

    private static void removeFromFirstElement(Song song) {
        var lineIndex = song.firstNonEmptyLineIndex();

        if (lineIndex == null) {
            return;
        }

        var location = new ElementLocation(lineIndex, 0);
        var mark = song.elementAt(location).findAttachment(AttachmentKind.METRONOME);

        if (mark != null) {
            remove(song, new PlacedMark(location, mark), Strings.REPORT_REASON_MARK_FIRST_ELEMENT);
        }
    }

    private static String redundancyReasonKey(MetronomeAttachment mark) {
        return switch (mark) {
            case TempoChangeAttachment _ -> Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT;
            case BeatChangeAttachment _ -> Strings.REPORT_REASON_BEAT_CHANGE_REDUNDANT;
        };
    }

    /**
     * Reports nothing.
     */
    static void removeUnreported(Line line, int elementIndex) {
        var element = line.getElement(elementIndex);

        line.modifyElement(
            elementIndex,
            ElementField.METRONOME,
            () -> element.removeAttachment(AttachmentKind.METRONOME));
    }

    private static void remove(Song song, PlacedMark placed, String reasonKey) {
        var location = placed.location();
        var line = song.getLine(location.lineIndex());

        removeUnreported(line, location.elementIndex());
        song.report(RecordedChange.attachmentRemoved(line, placed.mark(), reasonKey));
    }
}
