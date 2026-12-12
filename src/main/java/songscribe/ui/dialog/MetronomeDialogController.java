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

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.EditOutcome;
import songscribe.dom.ElementLocation;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.TempoMap;
import songscribe.ui.LocalizedMessage;
import songscribe.util.Copyable;

/**
 * The controllers of the marks that carry a beat: a tempo change and a beat change. Both write
 * a {@link MetronomeAttachment} on the element.
 *
 * <p>The controller refuses a mark that takes the speed out of range, a mark that is redundant, and
 * a mark that makes another mark redundant, each judged over {@link TempoMap#withMark} for the
 * target's location. The dialog stays open on a refused choice.
 *
 * @param <T> the mark's value type
 */
public abstract sealed class MetronomeDialogController<T extends Copyable<T>> extends AttachmentDialogController<T>
    permits TempoChangeController, BeatChangeController {

    protected MetronomeDialogController(AttachmentTarget target) {
        super(target);
    }

    @Override
    protected final AttachmentKind<MetronomeAttachment> kind() {
        return AttachmentKind.METRONOME;
    }

    /**
     * @return the mark that carries {@code values}
     */
    protected abstract MetronomeAttachment markOf(T values);

    /**
     * @return the key of the message that refuses a mark that restates the beat and the speed in
     *     force before it
     */
    protected abstract String redundantMessageKey();

    @Override
    protected final ValidationResult validate(T values) {
        var target = target();
        var location = new ElementLocation(target.line().index(), target.elementIndex());
        var tempoMap = TempoMap.withMark(target.line().getSong(), location, markOf(values));

        if (!tempoMap.quarterNotesPerMinuteAt(location).isInRange()) {
            return refusal(Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE, Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE);
        }

        var redundantMarks = tempoMap.redundantMarks();

        if (redundantMarks.contains(location)) {
            return refusal(Strings.ALERT_TITLE_REDUNDANT_MARK, redundantMessageKey());
        }

        if (!redundantMarks.isEmpty()) {
            return refusal(Strings.ALERT_TITLE_REDUNDANT_MARK, Strings.ERROR_MARK_MAKES_ANOTHER_REDUNDANT);
        }

        return ValidationResult.valid();
    }

    private static ValidationResult refusal(String titleKey, String messageKey) {
        return ValidationResult.invalid(new ValidationFailure(titleKey, new LocalizedMessage(messageKey)));
    }

    @Override
    protected final EditOutcome commit(T values) {
        var element = element();

        return modifyTarget(commitOp(), () -> element.putAttachment(markOf(values)));
    }
}
