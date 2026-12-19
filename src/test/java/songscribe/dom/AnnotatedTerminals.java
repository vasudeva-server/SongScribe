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

package songscribe.dom;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.bar;

/**
 * A terminal barline that carries an annotation with both hand-placed offsets, and the assertion
 * that another barline carries that annotation as it was.
 */
final class AnnotatedTerminals {

    private static final Annotation ANNOTATION = Annotation.of("Fine");
    private static final UserOffset USER_OFFSET = new UserOffset(new Ss(1.5), new Ss(3.25));

    private AnnotatedTerminals() {}

    static StaffElement annotatedTerminal(TerminalType terminalType) {
        var attachment = new AnnotationAttachment(ANNOTATION);
        attachment.setUserOffset(USER_OFFSET);

        var terminal = bar(terminalType.elementType());
        terminal.putAttachment(attachment);

        return terminal;
    }

    static void assertKeepsTheAnnotation(StaffElement barline) {
        var kept = barline.findAttachment(AttachmentKind.ANNOTATION);

        assertThat(kept).isNotNull();
        assertThat(kept.getAnnotation()).isEqualTo(ANNOTATION);
        assertThat(kept.getUserOffset()).isEqualTo(USER_OFFSET);
    }
}
