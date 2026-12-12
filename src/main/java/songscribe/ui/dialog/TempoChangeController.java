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
import songscribe.dom.EditOutcome;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;

/**
 * Reads and writes the tempo change on one element, for {@link TempoDialog}. A tempo
 * change carries the beat, so it redefines the beat from its element onwards as a beat change
 * does.
 *
 * <p>The value crossing the dialog interface is a {@link Tempo}, not the
 * {@link TempoChangeAttachment} that holds it, which is a node in the document graph.
 *
 * <p>Every tempo is one a song may have, so {@link DialogController#validate} keeps its default.
 */
public final class TempoChangeController extends AttachmentDialogController<Tempo> {

    public TempoChangeController(AttachmentTarget target) {
        super(target);
    }

    @Override
    protected AttachmentKind<MetronomeAttachment> kind() {
        return AttachmentKind.METRONOME;
    }

    @Override
    protected String opLabel(AttachmentOp op) {
        return Strings.get(switch (op) {
            case ADD -> Strings.ACTION_EDIT_OP_ADD_TEMPO_CHANGE;
            case CHANGE -> Strings.ACTION_EDIT_OP_CHANGE_TEMPO_CHANGE;
            case REMOVE -> Strings.ACTION_EDIT_OP_REMOVE_TEMPO_CHANGE;
        });
    }

    @Override
    protected @Nullable Tempo read() {
        return element().findAttachment(kind()) instanceof TempoChangeAttachment attachment
            ? attachment.getTempo()
            : null;
    }

    @Override
    protected EditOutcome commit(Tempo change) {
        var element = element();

        return modifyTarget(commitOp(), () -> element.putAttachment(new TempoChangeAttachment(change)));
    }
}
