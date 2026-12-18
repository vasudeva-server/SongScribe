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
package songscribe.io;

import java.util.List;

import songscribe.dom.AttachmentKind;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * Migrates song data from a legacy {@code .mssw} format to the current model.
 */
public final class FormatMigrator {

    private FormatMigrator() {
    }

    public static void migrateAnnotationDynamics(List<? extends Line> lines) {
        for (var line : lines) {
            for (var i = 0; i < line.elementCount(); i++) {
                migrateAnnotationDynamic(line, line.getElement(i));
            }
        }
    }

    private static void migrateAnnotationDynamic(Line line, StaffElement note) {
        var annotationAttachment = note.findAttachment(AttachmentKind.ANNOTATION);

        if (annotationAttachment == null) {
            return;
        }

        var annotation = annotationAttachment.getAnnotation();
        var dynamicType = DynamicAttachment.DynamicType.fromSymbol(annotation.text());

        if (dynamicType == null) {
            return;
        }

        var removeAnnotation = new ElementWrite.RemoveAttachment(AttachmentKind.ANNOTATION);

        if (note.findAttachment(AttachmentKind.DYNAMIC) == null) {
            line.write(note, removeAnnotation, new ElementWrite.PutAttachment(new DynamicAttachment(dynamicType)));
        } else {
            line.write(note, removeAnnotation);
        }
    }
}
