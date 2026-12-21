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

import jakarta.xml.bind.JAXBElement;
import org.audiveris.proxymusic.EmptyPlacement;
import org.audiveris.proxymusic.ObjectFactory;

import songscribe.dom.ArticulationType;

/**
 * Pairs each {@link ArticulationType} with its MusicXML element inside {@code <articulations>}.
 */
final class ArticulationMapping {

    private ArticulationMapping() {}

    static String tagName(ArticulationType type) {
        return switch (type) {
            case ACCENT -> MusicXmlTags.ACCENT;
            case STACCATO -> MusicXmlTags.STACCATO;
        };
    }

    static JAXBElement<EmptyPlacement> toMusicXml(
        ObjectFactory factory, ArticulationType type, EmptyPlacement placement
    ) {
        return switch (type) {
            case ACCENT -> factory.createArticulationsAccent(placement);
            case STACCATO -> factory.createArticulationsStaccato(placement);
        };
    }
}
