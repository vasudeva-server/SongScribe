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

package songscribe.layout;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

import songscribe.dom.AccidentalChain;
import songscribe.dom.Line;
import songscribe.dom.LineStartToggle;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalStamps;
import songscribe.dom.SongPreview;

/**
 * The fit gate for an edit that is checked before it is made: answers whether every line that the
 * edit changes still fits, with the accidentals and the lyrics that the edit leaves.
 *
 * <p>An accidental chain, a word, a melisma and a tie cross line breaks, so an edit can change a line
 * that it does not write on. Such a line is measured as the edit leaves it, and only when the
 * edit changes what one of its notes draws. A line that the edit leaves as it was never refuses the
 * edit, however full it is.
 */
public final class EditFitGate {

    /**
     * What an edit leaves, and what its chain walk decided.
     *
     * @param editedLines every line that the edit writes on; the first of them, in this order, that
     *                    has no room is the one that a refusal names
     * @param restamps    the walk's decisions for the edit, naming each note at most once;
     *                    {@link AccidentalChain.Restamp#line} is the live line each note is on or is
     *                    about to land on
     */
    record Edit(
        SongPreview song, List<Line> editedLines, List<AccidentalChain.Restamp> restamps) {

        static Edit of(ProjectedEdit edit) {
            return new Edit(edit.settledSong(), List.of(edit.line()), edit.walk());
        }

        static Edit of(LineStartToggle toggle) {
            var settledSong = toggle.settledSong();

            return new Edit(settledSong, List.of(toggle.line()), settledSong.walk());
        }
    }

    /** Whether an edit fits, and which kind of line refuses it. */
    public sealed interface Verdict {

        /** Every line that the edit changes has room. */
        record Fits() implements Verdict {}

        /** A line that the edit writes on has no room. */
        record EditedLineFull(Line line) implements Verdict {}

        /** A line that the edit does not write on has no room. */
        record OtherLineFull() implements Verdict {}
    }

    private EditFitGate() {}

    /**
     * Call before the edit's modification bracket opens, so that a refusal records nothing.
     *
     * @return {@link Verdict.EditedLineFull} with the line that the edit is made on when it has no
     *         room as the edit leaves it; otherwise {@link Verdict.OtherLineFull} when another line
     *         that the edit changes has no room, whether for an accidental or for the mark of a
     *         missing lyric; otherwise {@link Verdict.Fits}
     * @effects nothing is recorded. A refusal leaves each detached note, one on no line, in the
     *          state it held on entry. {@link Verdict.Fits} leaves it stamped as the projection
     *          decided, so a replacement or a pasted clone lands with a sounding alteration
     * @invariant a live note — one on a line — holds on return the state it held on entry, whatever
     *            the verdict
     */
    public static Verdict judge(ProjectedEdit edit, LyricMeasurement lyricMeasurement) {
        return judge(Edit.of(edit), lyricMeasurement);
    }

    /**
     * As {@link #judge(ProjectedEdit, LyricMeasurement)}, for a line start that moves or is new.
     */
    public static Verdict judge(LineStartToggle toggle, LyricMeasurement lyricMeasurement) {
        return judge(Edit.of(toggle), lyricMeasurement);
    }

    /**
     * As {@link #judge(ProjectedEdit, LyricMeasurement)}, for an edit that can write on several lines:
     * {@link Verdict.EditedLineFull} holds the first of {@link Edit#editedLines} that has no room.
     */
    static Verdict judge(Edit edit, LyricMeasurement lyricMeasurement) {
        try (var stamps = new ProvisionalStamps(edit.restamps())) {
            for (var line : edit.editedLines()) {
                if (!lineFits(edit.song(), line, lyricMeasurement)) {
                    return new Verdict.EditedLineFull(line);
                }
            }

            if (!otherLinesFit(edit, stamps, lyricMeasurement)) {
                return new Verdict.OtherLineFull();
            }

            stamps.releaseDetached();
            return new Verdict.Fits();
        }
    }

    private static boolean lineFits(SongPreview song, Line line, LyricMeasurement lyricMeasurement) {
        return MeasuredLine.from(song.projectedLine(line), lyricMeasurement).fits();
    }

    private static boolean otherLinesFit(Edit edit, ProvisionalStamps stamps, LyricMeasurement lyricMeasurement) {
        var song = edit.song();
        var changed = Collections.<Line>newSetFromMap(new IdentityHashMap<>());

        stamps.stamps().stream()
            .filter(AccidentalChain.ProvisionalStamp::changesDrawnAccidental)
            .map(stamp -> stamp.restamp().line())
            .forEach(changed::add);

        // Asked only now, with the stamps in place.
        for (var projectedLine : song.linesWithChangedLyrics(lyricMeasurement.script())) {
            changed.add(projectedLine.line());
        }

        edit.editedLines().forEach(changed::remove);

        return changed.stream().allMatch(line -> lineFits(song, line, lyricMeasurement));
    }
}
