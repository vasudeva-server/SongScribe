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

package songscribe.e2e;

import java.util.List;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.dom.DynamicAttachment;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A dynamic applied to a selected note that holds another dynamic replaces it: the note holds one
 * dynamic afterwards, the one applied. That a put keeps the replaced dynamic's offsets is
 * unit-tested in {@code StaffElementAttachmentsTest}.
 */
class DynamicMarkingSelectionTest extends AttachmentDialogE2ETest {

    @Test
    void testADynamicAppliedToANoteThatHoldsAnotherReplacesIt() {
        buildANoteWith(Actions.DYNAMIC_MF_ACTION);
        assertThat(dynamicTypes()).as("the note holds the first dynamic")
            .containsExactly(Actions.DYNAMIC_MF_ACTION.getDynamicType());

        clickAction(Actions.DYNAMIC_P_ACTION);

        assertThat(dynamicTypes()).as("the note holds only the dynamic applied")
            .containsExactly(Actions.DYNAMIC_P_ACTION.getDynamicType());
    }

    private List<DynamicAttachment.DynamicType> dynamicTypes() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> song().getLine(LINE).getElement(DECORATED_NOTE).getAttachments().stream()
                .filter(DynamicAttachment.class::isInstance)
                .map(attachment -> ((DynamicAttachment) attachment).getType())
                .toList()));
    }
}
