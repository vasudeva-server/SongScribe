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

import jakarta.xml.bind.JAXBElement;
import org.audiveris.proxymusic.Empty;
import org.audiveris.proxymusic.ObjectFactory;

import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional mapping between a dynamic and the child of {@code <dynamics>} that names it.
 */
final class DynamicMapping {

    private static final MusicXmlLookup<DynamicType, String> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(DynamicType.class), DynamicMapping::elementName);

    private DynamicMapping() {}

    static String elementName(DynamicType type) {
        return ProxyMusicAccess.elementName(toMusicXml(new ObjectFactory(), type));
    }

    /**
     * Built by its factory method, because a bare {@link Empty} in the list of {@code <dynamics>}
     * does not marshal.
     */
    static JAXBElement<Empty> toMusicXml(ObjectFactory factory, DynamicType type) {
        var empty = factory.createEmpty();

        return switch (type) {
            case PIANISSIMO -> factory.createDynamicsPp(empty);
            case PIANO -> factory.createDynamicsP(empty);
            case MEZZO_PIANO -> factory.createDynamicsMp(empty);
            case MEZZO_FORTE -> factory.createDynamicsMf(empty);
            case FORTE -> factory.createDynamicsF(empty);
            case FORTISSIMO -> factory.createDynamicsFf(empty);
        };
    }

    /**
     * @param elementName the local name of a child of {@code <dynamics>}
     * @invariant for each {@link DynamicType} {@code t}, passing {@code elementName(t)} returns
     *     {@code t}
     * @throws DamagedDocumentException for every other name
     */
    static DynamicType fromMusicXml(String elementName) throws DamagedDocumentException {
        return LOOKUP.read(elementName, new TagName(MusicXmlTags.DYNAMICS));
    }
}
