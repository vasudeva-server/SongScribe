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
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.ui.LocalizedMessage;

/**
 * Reads and writes the beat change on one element, for {@link BeatChangeDialog}.
 *
 * <p>A beat change that takes the speed at its element out of range is refused before the refusals
 * of {@link MetronomeDialogController}.
 */
public final class BeatChangeController extends MetronomeDialogController<BeatChange> {

    /**
     * @param element is on a line, and holds no tempo change
     */
    public BeatChangeController(StaffElement element) {
        super(element);
    }

    @Override
    protected OpName opName(AttachmentOp op) {
        return OpName.of(switch (op) {
            case ADD -> Strings.ACTION_EDIT_OP_ADD_BEAT_CHANGE;
            case CHANGE -> Strings.ACTION_EDIT_OP_CHANGE_BEAT_CHANGE;
            case REMOVE -> Strings.ACTION_EDIT_OP_REMOVE_BEAT_CHANGE;
        });
    }

    @Override
    protected @Nullable BeatChange read() {
        var attachment = (BeatChangeAttachment) element().findAttachment(kind());

        return attachment != null ? attachment.getBeatChange() : null;
    }

    @Override
    protected Strings.PlainKey redundantMessageKey() {
        return Strings.ERROR_BEAT_CHANGE_REDUNDANT;
    }

    @Override
    protected MetronomeAttachment markOf(BeatChange values) {
        return new BeatChangeAttachment(values);
    }

    @Override
    protected @Nullable ValidationFailure validate(BeatChange values) {
        var tempoMap = tempoMapWith(values);

        if (!tempoMap.quarterNotesPerMinuteAt(element().location()).isInRange()) {
            return new ValidationFailure(
                Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE,
                LocalizedMessage.of(Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE)
            );
        }

        return redundancyRefusal(tempoMap);
    }
}
