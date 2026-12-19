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

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.ValidationEventHandler;
import org.audiveris.proxymusic.ScorePartwise;

/**
 * The JAXB binding of {@link ScorePartwise}, for writing and reading. Each call returns a new
 * {@code Marshaller} or {@code Unmarshaller}, because neither is thread-safe.
 */
final class MusicXmlBinding {

    private static final JAXBContext CONTEXT;

    static {
        try {
            CONTEXT = JAXBContext.newInstance(ScorePartwise.class);
        } catch (JAXBException e) {
            throw new IllegalStateException("Failed to build the MusicXML JAXB context", e);
        }
    }

    private MusicXmlBinding() {}

    static Marshaller newMarshaller() {
        try {
            return CONTEXT.createMarshaller();
        } catch (JAXBException e) {
            throw new IllegalStateException("Failed to create a MusicXML marshaller", e);
        }
    }

    static Unmarshaller newUnmarshaller(ValidationEventHandler handler) {
        try {
            var unmarshaller = CONTEXT.createUnmarshaller();
            unmarshaller.setEventHandler(handler);
            return unmarshaller;
        } catch (JAXBException e) {
            throw new IllegalStateException("Failed to create a MusicXML unmarshaller", e);
        }
    }
}
