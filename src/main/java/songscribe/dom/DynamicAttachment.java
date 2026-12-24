/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import org.jspecify.annotations.Nullable;

import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * A dynamic marking attached to a note.
 */
public final class DynamicAttachment extends Attachment implements IntrinsicHeight {

    /**
     * Limited to types with a glyph: a dynamic with none would be invisible yet still reserve
     * its footprint, pushing everything above it outward.
     */
    public enum DynamicType {
        PIANISSIMO("pp", SMuFLGlyph.DYNAMIC_PP, 0.25),
        PIANO("p", SMuFLGlyph.DYNAMIC_PIANO, 0.40),
        MEZZO_PIANO("mp", SMuFLGlyph.DYNAMIC_MP, 0.53),
        MEZZO_FORTE("mf", SMuFLGlyph.DYNAMIC_MF, 0.63),
        FORTE("f", SMuFLGlyph.DYNAMIC_FORTE, 0.78),
        FORTISSIMO("ff", SMuFLGlyph.DYNAMIC_FF, 1.00);

        private final String symbol;
        private final SMuFLGlyph glyph;
        private final double velocityFraction;

        DynamicType(String symbol, SMuFLGlyph glyph, double velocityFraction) {
            this.symbol = symbol;
            this.glyph = glyph;
            this.velocityFraction = velocityFraction;
        }

        /**
         * @return {@code null} when no supported dynamic has {@code symbol}, such as
         *     {@code sfz}
         */
        public static @Nullable DynamicType fromSymbol(String symbol) {
            for (var type : values()) {
                if (type.symbol.equals(symbol)) {
                    return type;
                }
            }

            return null;
        }

        public SMuFLGlyph getGlyph() {
            return glyph;
        }

        /**
         * @return the share of the maximum MIDI velocity that a note under this dynamic strikes
         *     with, 0 to 1
         */
        public double getVelocityFraction() {
            return velocityFraction;
        }
    }

    private final DynamicType type;

    public DynamicAttachment(DynamicType type) {
        this.type = type;
    }

    @Override
    protected Attachment createCopy() {
        return new DynamicAttachment(type);
    }

    @Override
    public AttachmentKind<DynamicAttachment> kind() {
        return AttachmentKind.DYNAMIC;
    }

    public DynamicType getType() {
        return type;
    }

    @Override
    public double intrinsicHeightSs() {
        return SMuFLMetadata.bboxSs(type.getGlyph()).heightSs();
    }
}
