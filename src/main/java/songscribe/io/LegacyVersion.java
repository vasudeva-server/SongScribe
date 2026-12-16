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

import java.math.BigInteger;
import java.util.regex.Pattern;

import org.xml.sax.SAXException;

/**
 * A version of the {@code .mssw} format.
 */
record LegacyVersion(int major, int minor) {

    private static final LegacyVersion ORIGINAL = new LegacyVersion(1, 0);

    /**
     * Raise this when the reader learns a new revision.
     */
    private static final LegacyVersion LATEST_READABLE = new LegacyVersion(2, 10);

    private static final Pattern MAJOR_AND_MINOR = Pattern.compile("([0-9]+)\\.([0-9]+)");
    private static final BigInteger MAX_PART = BigInteger.valueOf(Integer.MAX_VALUE);

    /**
     * @param text the {@code version} attribute of a document
     * @return a version that this program reads
     * @throws SongIO.NewerVersionException if the version is later than {@link #LATEST_READABLE}
     * @throws SAXException if the text is not two whole numbers, in the digits 0 to 9, with one
     *     period between them, or if the version is earlier than {@link #ORIGINAL}
     */
    static LegacyVersion parse(String text) throws SAXException {
        var matcher = MAJOR_AND_MINOR.matcher(text);

        if (!matcher.matches()) {
            throw new SAXException("The version \"" + text + "\" is not two whole numbers with a period between them.");
        }

        var version = new LegacyVersion(parsePart(matcher.group(1)), parsePart(matcher.group(2)));

        if (version.isBefore(ORIGINAL)) {
            throw new SAXException("The version \"" + text + "\" is older than the first version of the format.");
        }

        if (LATEST_READABLE.isBefore(version)) {
            throw new SongIO.NewerVersionException();
        }

        return version;
    }

    /**
     * A number too large for an {@code int} gives the largest one, so that its version still
     * compares as later than every version the program knows.
     */
    private static int parsePart(String digits) {
        return new BigInteger(digits).min(MAX_PART).intValue();
    }

    /**
     * The original version has a document structure of its own. All later versions share another.
     */
    boolean isOriginal() {
        return equals(ORIGINAL);
    }

    boolean isBefore(LegacyVersion other) {
        return major < other.major || (major == other.major && minor < other.minor);
    }
}
