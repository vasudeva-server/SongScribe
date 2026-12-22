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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

import songscribe.dom.AccidentalChain;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProjectedSong;
import songscribe.dom.StaffElement;

/**
 * The fit gate for an edit that is checked before it is made: answers whether every line that the
 * edit changes still fits, with the accidentals and the lyrics that the edit leaves, and guarantees
 * that a refusal leaves every note exactly as it was.
 *
 * <p>The gate is called before the edit's modification bracket opens; the live notes it stamped are
 * put back before it returns, so the song's own chain walk finds them as they stood.
 *
 * <p>An accidental chain, a word, a melisma and a tie cross line breaks, so an edit can change a line
 * outside {@link Edit#editedLines}. Such a line is measured as the edit leaves it, and only when the
 * edit changes what one of its notes draws. A line that the edit leaves as it was never refuses the
 * edit, however full it is.
 */
public final class EditFitGate {

    private record Stamped(Line line, AccidentalChain.ProvisionalStamp provisional, boolean drawnChanged) {
    }

    /**
     * What an edit leaves, and what its chain walk decided.
     *
     * @param editedLines every line that the edit's own fit check measures
     * @param restamps    the walk's decisions for the edit, naming each note at most once;
     *                    {@link AccidentalChain.Restamp#line} is the live line each note is on or is
     *                    about to land on
     * @param detached    elements not on any line — a preview note, a selection action's stand-in, a
     *                    replacement, a pasted clone — that the edit will place on one of
     *                    {@code editedLines}
     */
    public record Edit(
        ProjectedSong projectedSong, List<Line> editedLines, List<AccidentalChain.Restamp> restamps,
        List<? extends StaffElement> detached) {

        public static Edit of(ProjectedEdit edit) {
            var detached = edit.inserted().stream().filter(element -> element.getParentLine() == null).toList();

            return new Edit(edit.projectedSong(), List.of(edit.line()), edit.walk(), detached);
        }
    }

    public enum Verdict {
        FITS,
        EDITED_LINE_FULL,
        OTHER_LINE_FULL
    }

    private EditFitGate() {}

    /**
     * As {@link #judge(Edit, LyricMeasurement, BooleanSupplier)}, where the edited line fits when it
     * fits as {@code edit} leaves it.
     */
    public static Verdict judge(ProjectedEdit edit, LyricMeasurement lyricMeasurement) {
        return judge(Edit.of(edit), lyricMeasurement, () -> MeasuredLine.from(edit, lyricMeasurement).fits());
    }

    /**
     * Call before the edit's modification bracket opens. The edit's own walk, run by the song
     * once the bracket records the edit, is what stamps the live notes for good and records the
     * stamps into the same undo step.
     *
     * @param editedLinesFit the edit's fit check over its edited lines as the edit will leave them,
     *                       evaluated exactly once, with every restamp in place. It shows nothing;
     *                       the caller tells the user from the verdict
     * @return {@link Verdict#EDITED_LINE_FULL} when {@code editedLinesFit} answers false;
     *         otherwise {@link Verdict#OTHER_LINE_FULL} when another line that the edit changes has no
     *         room, whether for an accidental or for the mark of a missing lyric; otherwise
     *         {@link Verdict#FITS}
     * @effects nothing is recorded. A refusal leaves every note, live and detached, in the state
     *          it held on entry. {@link Verdict#FITS} leaves every live note as it was and leaves
     *          each note in {@link Edit#detached} stamped as the projection decided, so a replacement
     *          or a pasted clone lands with a sounding alteration
     * @invariant a live note — one not in {@link Edit#detached} — holds on return the state it held on
     *            entry, whatever the verdict
     */
    public static Verdict judge(Edit edit, LyricMeasurement lyricMeasurement, BooleanSupplier editedLinesFit) {
        var stamped = stamp(edit.restamps());
        Set<StaffElement> keepStamped = Collections.emptySet();

        try {
            if (!editedLinesFit.getAsBoolean()) {
                return Verdict.EDITED_LINE_FULL;
            }

            if (!otherLinesFit(edit, stamped, lyricMeasurement)) {
                return Verdict.OTHER_LINE_FULL;
            }

            keepStamped = identities(edit.detached());
            return Verdict.FITS;
        } finally {
            restore(stamped, keepStamped);
        }
    }

    private static List<Stamped> stamp(List<AccidentalChain.Restamp> restamps) {
        var stamped = new ArrayList<Stamped>(restamps.size());

        for (var restamp : restamps) {
            var note = restamp.note();
            var drawnBefore = note.accidentalState().drawn();
            var provisional = restamp.stampProvisionally();
            var drawnChanged = !Objects.equals(drawnBefore, note.accidentalState().drawn());
            stamped.add(new Stamped(restamp.line(), provisional, drawnChanged));
        }

        return stamped;
    }

    private static boolean otherLinesFit(Edit edit, List<Stamped> stamped, LyricMeasurement lyricMeasurement) {
        var projectedSong = edit.projectedSong();
        Set<Line> changed = identities(List.of());

        stamped.stream().filter(Stamped::drawnChanged).map(Stamped::line).forEach(changed::add);

        // Asked only now, with the stamps in place.
        for (var projectedLine : projectedSong.linesWithChangedLyrics(lyricMeasurement.script())) {
            changed.add(projectedLine.line());
        }

        edit.editedLines().forEach(changed::remove);

        return changed.stream()
            .allMatch(line -> MeasuredLine.from(projectedSong.projectedLine(line), lyricMeasurement).fits());
    }

    private static void restore(List<Stamped> stamped, Set<StaffElement> keepStamped) {
        for (var stamp : stamped) {
            var provisional = stamp.provisional();

            if (!keepStamped.contains(provisional.note())) {
                provisional.restore();
            }
        }
    }

    /** A set that matches by identity, not equality. */
    private static <T> Set<T> identities(List<? extends T> members) {
        Set<T> identities = Collections.newSetFromMap(new IdentityHashMap<>());
        identities.addAll(members);
        return identities;
    }
}
