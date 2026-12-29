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
 * Rewrites the {@code <software>} line of a MusicXML document, for a test of how a document is
 * judged by the program that wrote it.
 *
 * <p>E2e tests use this class, so it must never reach {@link songscribe.UnitTest}: the static
 * initializer of that class changes process-global state, which includes the replacement of the
 * reaction to a fatal error with one that throws.
 */
public final class SoftwareLines {

    private SoftwareLines() {
    }

    /**
     * @param document a document whose {@code <software>} is {@link SoftwareProvenance#SOFTWARE}
     * @return {@code document} with that {@code <software>} value replaced by {@code software}
     */
    public static String withSoftware(String document, String software) {
        var written = element(MusicXmlTags.SOFTWARE, SoftwareProvenance.SOFTWARE);

        if (!document.contains(written)) {
            throw new IllegalArgumentException("The document does not hold " + written);
        }

        return document.replace(written, element(MusicXmlTags.SOFTWARE, software));
    }

    /**
     * @param document a document whose {@code <software>} is {@link SoftwareProvenance#SOFTWARE}
     * @return {@code document} with that {@code <software>} element removed
     */
    public static String withoutSoftware(String document) {
        return withSoftware(document, "").replace(element(MusicXmlTags.SOFTWARE, ""), "");
    }

    /**
     * @param document a document whose {@code <software>} is this program's
     * @return {@code document} as the SongScribe of {@code version} names itself in it
     */
    public static String writtenBySongScribe(String document, String version) {
        return withSoftware(document, SoftwareProvenance.software(version));
    }
}
