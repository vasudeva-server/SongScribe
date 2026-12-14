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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

import songscribe.dom.AccidentalChain;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;

/**
 * The fit gate for an edit whose chain walk restamps notes: answers whether the edit still fits
 * with every accidental the walk decided drawn, and guarantees that a refusal leaves every note
 * exactly as it was.
 *
 * <p>The gate is called before the edit's modification bracket opens; the live notes it stamped are
 * put back before it returns, so the song's own chain walk finds them as they stood.
 *
 * <p>A chain crosses line breaks, so a restamp may land on a line outside {@link Edit#lines}. Such a
 * line is measured as it stands, and only when the restamp changes what its note draws.
 */
public final class AccidentalFitGate {

    private record Stamped(Line line, NoteElement.SavedAccidental prior, boolean drawnChanged) {
    }

    /**
     * The lines an edit touches, and what the edit's chain walk decided.
     *
     * @param lines    every line that the edit's own fit check measures
     * @param restamps the walk's decisions for the edit, naming each note at most once;
     *                 {@link AccidentalChain.Restamp#line} is the live line each note is on or is
     *                 about to land on
     * @param detached elements not on any line — a preview note, a selection action's stand-in, a
     *                 replacement, a pasted clone — that the edit will place on one of {@code lines}
     */
    public record Edit(
        List<Line> lines, List<AccidentalChain.Restamp> restamps, List<? extends StaffElement> detached) {}

    public enum Verdict {
        FITS,
        EDITED_LINE_FULL,
        OTHER_LINE_FULL
    }

    private AccidentalFitGate() {}

    /**
     * Judges whether {@code edit} fits: its lines as the edit will leave them, and every other line a
     * restamp widens as it stands, each with the walk's decisions drawn.
     *
     * <p>Call before the edit's modification bracket opens. The edit's own walk, run by the song
     * once the bracket records the edit, is what stamps the live notes for good and records the
     * stamps into the same undo step.
     *
     * @param editedLinesFit the edit's fit check over its lines as the edit will leave them,
     *                       evaluated exactly once, with every restamp in place. It shows nothing;
     *                       the caller tells the user from the verdict
     * @return {@link Verdict#EDITED_LINE_FULL} when {@code editedLinesFit} answers false;
     *         otherwise {@link Verdict#OTHER_LINE_FULL} when another line a restamp widens no
     *         longer fits its song's line width; otherwise {@link Verdict#FITS}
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

            if (!otherLinesFit(edit.lines(), stamped, lyricMeasurement)) {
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
            var prior = note.saveAccidentalState();
            var drawnBefore = note.accidentalState().drawn();
            restamp.stamp();
            var drawnChanged = !Objects.equals(drawnBefore, note.accidentalState().drawn());
            stamped.add(new Stamped(restamp.line(), prior, drawnChanged));
        }

        return stamped;
    }

    private static boolean otherLinesFit(
        List<Line> editedLines, List<Stamped> stamped, LyricMeasurement lyricMeasurement) {

        Set<Line> measured = Collections.newSetFromMap(new IdentityHashMap<>());
        measured.addAll(editedLines);

        for (var stamp : stamped) {
            var line = stamp.line();

            if (!stamp.drawnChanged() || !measured.add(line)) {
                continue;
            }

            if (!InsertionSpacingCalculator.fitsInPlace(line, Map.of(), lyricMeasurement)) {
                return false;
            }
        }

        return true;
    }

    private static void restore(List<Stamped> stamped, Set<StaffElement> keepStamped) {
        for (var stamp : stamped) {
            var prior = stamp.prior();

            if (!keepStamped.contains(prior.note())) {
                prior.restore();
            }
        }
    }

    /** Detached notes are matched by identity, not equality. */
    private static Set<StaffElement> identities(List<? extends StaffElement> elements) {
        Set<StaffElement> identities = Collections.newSetFromMap(new IdentityHashMap<>());
        identities.addAll(elements);
        return identities;
    }
}
