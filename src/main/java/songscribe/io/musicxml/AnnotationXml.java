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
package songscribe.io.musicxml;

import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.LeftCenterRight;

import songscribe.dom.Annotation;
import songscribe.dom.Direction;

/**
 * The two-way mapping between an {@link Annotation}'s alignment and placement and the
 * MusicXML values that carry them, so the writer and the reader cannot disagree.
 */
final class AnnotationXml {

    private AnnotationXml() {
    }

    static LeftCenterRight toXml(Annotation.Alignment alignment) {
        return switch (alignment) {
            case LEFT -> LeftCenterRight.LEFT;
            case CENTER -> LeftCenterRight.CENTER;
            case RIGHT -> LeftCenterRight.RIGHT;
        };
    }

    static Annotation.Alignment fromXml(LeftCenterRight alignment) {
        return switch (alignment) {
            case LEFT -> Annotation.Alignment.LEFT;
            case CENTER -> Annotation.Alignment.CENTER;
            case RIGHT -> Annotation.Alignment.RIGHT;
        };
    }

    static AboveBelow toXml(Direction placement) {
        return switch (placement) {
            case UP -> AboveBelow.ABOVE;
            case DOWN -> AboveBelow.BELOW;
        };
    }

    static Direction fromXml(AboveBelow placement) {
        return switch (placement) {
            case ABOVE -> Direction.UP;
            case BELOW -> Direction.DOWN;
        };
    }
}
