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

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.audiveris.proxymusic.Supports;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

/**
 * The features a document declares, one {@code <supports type="yes">} entry each. The
 * writer emits every constant; the reader honors a feature only when the document
 * declares it, which is how an older document is read as its own writer meant it.
 */
enum SupportedFeature {

    /** A document that declares this states every {@code <accidental>} a note needs. */
    ACCIDENTAL(MusicXmlTags.ACCIDENTAL, null),

    /** A document that declares this states every {@code <beam>}. */
    BEAM(MusicXmlTags.BEAM, null),

    /** A document that declares this states every {@code <stem>}. */
    STEM(MusicXmlTags.STEM, null),

    /**
     * {@code <note relative-x>} is the user's own horizontal offset. A document without
     * this feature wrote its layout position there, which the reader must not take for an
     * offset.
     */
    NOTE_RELATIVE_X(MusicXmlTags.NOTE, MusicXmlTags.ATTR_RELATIVE_X),

    /** A document that declares this states every line start of its lyrics. */
    END_LINE(MusicXmlTags.END_LINE, null),

    /**
     * A document that declares this states every font size in points, those of the font fields
     * included. A document without this feature stated them in document pixels.
     */
    FONT_SIZE(MusicXmlTags.WORD_FONT, MusicXmlTags.ATTR_FONT_SIZE);

    final String element;

    /** {@code null} when the feature is a whole element. */
    final @Nullable String attribute;

    SupportedFeature(String element, @Nullable String attribute) {
        this.element = element;
        this.attribute = attribute;
    }

    /**
     * The features that {@code entries} declare. An entry naming a different element or
     * attribute, or {@code type="no"}, leaves a feature out.
     */
    static Set<SupportedFeature> declaredIn(List<Supports> entries) {
        var declared = EnumSet.noneOf(SupportedFeature.class);

        for (var supports : entries) {
            for (var feature : values()) {
                if (feature.matches(supports)) {
                    declared.add(feature);
                }
            }
        }

        return declared;
    }

    private boolean matches(Supports supports) {
        return element.equals(supports.getElement())
            && Objects.equals(attribute, supports.getAttribute())
            && supports.getType() == YesNo.YES;
    }
}
