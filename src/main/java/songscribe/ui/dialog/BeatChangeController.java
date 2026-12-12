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
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.EditOutcome;
import songscribe.dom.ElementLocation;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.TempoMap;
import songscribe.ui.LocalizedMessage;

/**
 * Reads and writes the beat change on one element, for {@link BeatChangeDialog}. A beat change
 * redefines the beat from its element onwards.
 *
 * <p>A beat change that would take the speed out of range is refused.
 */
public final class BeatChangeController extends AttachmentDialogController<BeatChange> {

    public BeatChangeController(AttachmentTarget target) {
        super(target);
    }

    @Override
    protected AttachmentKind<MetronomeAttachment> kind() {
        return AttachmentKind.METRONOME;
    }

    @Override
    protected String opLabel(AttachmentOp op) {
        return Strings.get(switch (op) {
            case ADD -> Strings.ACTION_EDIT_OP_ADD_BEAT_CHANGE;
            case CHANGE -> Strings.ACTION_EDIT_OP_CHANGE_BEAT_CHANGE;
            case REMOVE -> Strings.ACTION_EDIT_OP_REMOVE_BEAT_CHANGE;
        });
    }

    @Override
    protected @Nullable BeatChange read() {
        return element().findAttachment(kind()) instanceof BeatChangeAttachment attachment
            ? attachment.getBeatChange()
            : null;
    }

    /**
     * Refuses a beat change that, applied to the speed in force before its element, leaves the
     * range of {@link QuarterNotesPerMinute}. The dialog stays open on the refused choice.
     */
    @Override
    protected ValidationResult validate(BeatChange values) {
        var target = target();
        var line = target.line();
        var location = new ElementLocation(line.index(), target.elementIndex());
        var speedBefore = TempoMap.of(line.getSong()).quarterNotesPerMinuteBefore(location);

        if (values.applyTo(speedBefore).isInRange()) {
            return ValidationResult.valid();
        }

        return ValidationResult.invalid(new ValidationFailure(
            Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE,
            new LocalizedMessage(Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE)));
    }

    @Override
    protected EditOutcome commit(BeatChange change) {
        var element = element();

        return modifyTarget(commitOp(), () -> element.putAttachment(new BeatChangeAttachment(change)));
    }
}
