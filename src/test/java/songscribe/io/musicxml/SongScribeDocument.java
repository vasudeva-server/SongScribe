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

package songscribe.io.musicxml;

import static songscribe.io.XmlFixtures.element;

/**
 * A MusicXML document that this program names as its own, for a test of how a document is judged by
 * the program that wrote it.
 *
 * <p>E2e tests use this class, so it must never reach {@link songscribe.UnitTest}, whose static
 * initializer changes process-global state.
 *
 * @param text the text of a document whose {@code <software>} is {@link SoftwareProvenance#SOFTWARE}
 */
public record SongScribeDocument(String text) {

    private static final String SOFTWARE_LINE = element(MusicXmlTags.SOFTWARE, SoftwareProvenance.SOFTWARE);

    public SongScribeDocument {
        if (!text.contains(SOFTWARE_LINE)) {
            throw new IllegalArgumentException("The document does not hold " + SOFTWARE_LINE);
        }
    }

    public String withSoftware(String software) {
        return text.replace(SOFTWARE_LINE, element(MusicXmlTags.SOFTWARE, software));
    }

    public String withoutSoftware() {
        return text.replace(SOFTWARE_LINE, "");
    }

    /** @return the text as the SongScribe of {@code version} names itself in it */
    public String writtenBySongScribe(String version) {
        return withSoftware(SoftwareProvenance.software(version));
    }
}
