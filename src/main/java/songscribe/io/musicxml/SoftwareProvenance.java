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

import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.semver4j.Semver;

import songscribe.Version;

/**
 * The {@code <software>} provenance string: the one place that spells what this
 * program writes into {@code <encoding>} and what its reader will accept there.
 *
 * <p>Recognition is exact, not a prefix match: {@code SongScribeMax 1.0} is foreign and is
 * refused.
 */
final class SoftwareProvenance {

    private static final String PRODUCT_NAME = "SongScribe";

    /**
     * The first version that wrote MusicXML at all, so nothing below it was ever emitted.
     */
    static final String MIN_VERSION = "2.0.0";

    static final String SOFTWARE = software(Version.PUBLIC_VERSION);

    private static final Pattern RECOGNIZED = Pattern.compile('^' + Pattern.quote(PRODUCT_NAME) + " (.+)$");

    private static final int CURRENT_MAJOR = new Semver(Version.PUBLIC_VERSION).getMajor();

    private SoftwareProvenance() {}

    /** The {@code <software>} value that the SongScribe of {@code version} writes. */
    static String software(String version) {
        return PRODUCT_NAME + ' ' + version;
    }

    /**
     * @param software the document's {@code <software>} value, or {@code null} when
     *                 the document carries no {@code <software>} element
     * @invariant {@link #SOFTWARE} always passes, whatever
     *            {@link Version#PUBLIC_VERSION} says, since no released version
     *            precedes {@link #MIN_VERSION}
     * @throws ForeignSoftwareException if {@code software} is
     *         {@code null}, blank, or does not have the form <em>product name,
     *         space, version</em> — including a product whose name merely begins
     *         with this one. The document was written by other software.
     * @throws UnsupportedVersionException if the form matches but the
     *         version is not semver, or is lower than {@link #MIN_VERSION}. Either
     *         means a hand-edited document, since no SongScribe that wrote MusicXML
     *         emitted such a version.
     * @throws NewerMajorVersionException if the form matches and the version's major
     *         version is above that of {@link Version#PUBLIC_VERSION}. A newer minor or
     *         patch version passes.
     */
    static void check(@Nullable String software)
        throws ForeignSoftwareException, UnsupportedVersionException, NewerMajorVersionException {
        var matcher = software == null ? null : RECOGNIZED.matcher(software);

        if (matcher == null || !matcher.matches()) {
            throw new ForeignSoftwareException(software);
        }

        var version = matcher.group(1);
        var parsed = Semver.parse(version);

        if (parsed == null) {
            throw new UnsupportedVersionException(version);
        }

        if (parsed.isLowerThan(MIN_VERSION)) {
            throw new UnsupportedVersionException(version);
        }

        if (parsed.getMajor() > CURRENT_MAJOR) {
            throw new NewerMajorVersionException(version);
        }
    }
}
