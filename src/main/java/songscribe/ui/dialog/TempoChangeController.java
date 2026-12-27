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
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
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
 * <p>A tempo change that restates the beat and the speed in force before it, or that makes another
 * mark redundant, is refused, as {@link MetronomeDialogController} states.
 */
public final class TempoChangeController extends MetronomeDialogController<Tempo> {

    /**
     * @param element is on a line
     */
    public TempoChangeController(StaffElement element) {
        super(element);
    }

    @Override
    protected OpName opName(AttachmentOp op) {
        return OpName.of(switch (op) {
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
    protected String redundantMessageKey() {
        return Strings.ERROR_TEMPO_CHANGE_REDUNDANT;
    }

    @Override
    protected MetronomeAttachment markOf(Tempo values) {
        return new TempoChangeAttachment(values);
    }
}
