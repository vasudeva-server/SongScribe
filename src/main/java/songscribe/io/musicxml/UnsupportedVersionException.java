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

import org.xml.sax.SAXException;

/**
 * Thrown when a document's {@code <software>} names this program but carries a
 * version that is not semver, or one older than the first SongScribe version that wrote MusicXML.
 */
public final class UnsupportedVersionException extends SAXException {

    private final String version;

    UnsupportedVersionException(String version) {
        super("Unsupported SongScribe version: " + version);
        this.version = version;
    }

    public String version() {
        return version;
    }
}
