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
package songscribe.ui.dialog;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementWrite;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoMap;
import songscribe.ui.LocalizedMessage;
import songscribe.util.Copyable;

/**
 * The controllers of the marks that carry a beat: a tempo change and a beat change.
 *
 * <p>The controller refuses a mark that restates the beat and the speed in force before it, and
 * then a mark that makes another mark redundant. The user sees only the first reason that applies,
 * and the dialog stays open.
 *
 * @param <T> the mark's value type
 */
public abstract sealed class MetronomeDialogController<T extends Copyable<T>> extends AttachmentDialogController<T>
    permits TempoChangeController, BeatChangeController {

    /**
     * @param element is on a line
     */
    protected MetronomeDialogController(StaffElement element) {
        super(element);
    }

    @Override
    protected final AttachmentKind<MetronomeAttachment> kind() {
        return AttachmentKind.METRONOME;
    }

    protected abstract MetronomeAttachment markOf(T values);

    /**
     * @return the key of the message that refuses a mark that restates the beat and the speed in
     *     force before it
     */
    protected abstract Strings.PlainKey redundantMessageKey();

    @Override
    protected abstract @Nullable ValidationFailure validate(T values);

    protected final TempoMap tempoMapWith(T values) {
        var element = element();

        return TempoMap.withMark(element.requireParentLine().getSong(), element.location(), markOf(values));
    }

    /**
     * @param tempoMap is from {@link #tempoMapWith}, for the proposed values
     * @return {@code null} when the mark is not redundant and makes no other mark redundant
     */
    protected final @Nullable ValidationFailure redundancyRefusal(TempoMap tempoMap) {
        var redundantLocations = tempoMap.redundantMarks().stream().map(TempoMap.PlacedMark::location).toList();

        if (redundantLocations.contains(element().location())) {
            return new ValidationFailure(
                Strings.ALERT_TITLE_REDUNDANT_MARK,
                LocalizedMessage.of(redundantMessageKey())
            );
        }

        if (!redundantLocations.isEmpty()) {
            return new ValidationFailure(
                Strings.ALERT_TITLE_REDUNDANT_MARK,
                LocalizedMessage.of(Strings.ERROR_MARK_MAKES_ANOTHER_REDUNDANT)
            );
        }

        return null;
    }

    @Override
    protected final AfterCommit commit(T values) {
        return modifyElement(commitOp(), new ElementWrite.PutAttachment(markOf(values)));
    }
}
