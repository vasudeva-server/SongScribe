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

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A tempo change or beat change that an edit would leave on the song's first element, where the
 * song's own tempo applies and no mark can stand. It is known before the edit, so that the user
 * can decide what becomes of it.
 */
public final class StartingMark {

    public enum Answer {
        /** The song keeps its tempo, and the mark is lost. */
        REMOVE,
        /** The song starts at the tempo that the mark states, and the mark is lost. */
        UPDATE
    }

    private final StaffElement element;
    private final MetronomeAttachment mark;

    private StartingMark(StaffElement element, MetronomeAttachment mark) {
        this.element = element;
        this.mark = mark;
    }

    /**
     * The mark that {@code edit} leaves on the song's first element. An edit that empties its line
     * passes the start of the song to the next line that has elements. A barline that the edit
     * leaves first in the song does not count, and neither does the key change behind it, because
     * the song removes both ({@link SongStartRule}).
     *
     * <p>A deletion that a modification rule adds to the edit is not foreseen, except that one.
     *
     * @param edit not made yet
     * @return {@code null} when the element that becomes, or stays, the first one holds no mark,
     *     or when the edit leaves the song with no element
     */
    public static @Nullable StartingMark ofEdit(ProjectedEdit edit) {
        var editedLine = edit.line();

        return atStartOf(editedLine.getSong().getLines().stream()
            .map(line -> line == editedLine ? edit.projectedLine() : line)
            .toList());
    }

    /**
     * As {@link #ofEdit}, for the deletion of the whole of {@code line}.
     *
     * @param line one of its song's lines, not deleted yet
     * @return {@code null} in the cases that {@link #ofEdit} states
     */
    public static @Nullable StartingMark ofLineDeletion(Line line) {
        return atStartOf(line.getSong().getLines().stream()
            .filter(other -> other != line)
            .toList());
    }

    private static @Nullable StartingMark atStartOf(List<? extends StaffElementRun> runs) {
        for (var run : runs) {
            var leadingBars = run.leadingBars();
            var index = leadingBars == null ? 0 : leadingBars.ranges().getLast().range().end() + 1;

            if (run.hasIndex(index)) {
                var element = run.getElement(index);
                var mark = element.findAttachment(AttachmentKind.METRONOME);

                return mark == null ? null : new StartingMark(element, mark);
            }
        }

        return null;
    }

    public MetronomeAttachment mark() {
        return mark;
    }

    /**
     * Settles the mark as the user answered.
     *
     * <p>The edit that this mark was predicted from is made, and its modification bracket is still
     * open, so that one undo step reverses both.
     *
     * @effects the element that held the mark holds none, and nothing is reported
     * @effects after {@link Answer#REMOVE}, the song's tempo is as before
     * @effects after {@link Answer#UPDATE} of a tempo change, the song's tempo is the
     *     {@link Tempo} of the change, with its marking
     * @effects after {@link Answer#UPDATE} of a beat change, the song's tempo has the new beat, the
     *     speed that {@link BeatChange#applyTo} gives for the song's speed, as
     *     {@link QuarterNotesPerMinute#wholeBeatsPerMinute} states it, and the marking that it had:
     *     at crotchet = 100, "dotted crotchet = crotchet" gives crotchet = 67
     */
    public void apply(Answer answer) {
        var line = element.requireParentLine();
        MetronomeMarks.removeUnreported(line, line.getElementIndex(element));

        if (answer == Answer.UPDATE) {
            var song = line.getSong();
            song.setTempo(startingTempo(song.getTempo()));
        }
    }

    private Tempo startingTempo(Tempo songTempo) {
        return switch (mark) {
            case TempoChangeAttachment tempoChange -> tempoChange.getTempo();
            case BeatChangeAttachment attachment -> {
                var beatChange = attachment.getBeatChange();
                var beat = beatChange.beat();
                var speed = beatChange.applyTo(songTempo.quarterNotesPerMinute());

                yield new Tempo(beat, speed.wholeBeatsPerMinute(beat), songTempo.marking());
            }
        };
    }
}
