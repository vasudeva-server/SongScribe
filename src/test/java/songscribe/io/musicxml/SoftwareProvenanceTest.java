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

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.semver4j.Semver;

import songscribe.UnitTest;
import songscribe.Version;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Covers {@link SoftwareProvenance#check}: which {@code <software>} values pass, which are
 * refused as written by another program, which as a SongScribe version this program does
 * not read, and which as a SongScribe of a newer major version.
 */
class SoftwareProvenanceTest extends UnitTest {

    private static final Semver CURRENT_VERSION = new Semver(Version.PUBLIC_VERSION);

    /**
     * @param refusal what {@code check} throws for {@code software}, or null when it accepts it
     */
    private record SoftwareCase(
        String description, @Nullable String software, @Nullable Class<? extends Exception> refusal
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("softwareCases")
    void testCheckAcceptsOrRefusesEachSoftwareValue(SoftwareCase testCase) {
        var refusal = testCase.refusal();

        if (refusal == null) {
            assertThatCode(() -> SoftwareProvenance.check(testCase.software())).doesNotThrowAnyException();
        } else {
            assertThatExceptionOfType(refusal).isThrownBy(() -> SoftwareProvenance.check(testCase.software()));
        }
    }

    static Stream<SoftwareCase> softwareCases() {
        var minimum = Semver.parse(SoftwareProvenance.MIN_VERSION);
        assertThat(minimum).isNotNull();
        var belowMinimum = (minimum.getMajor() - 1) + ".9.9";

        return Stream.of(
            accepted("the software value this program writes", SoftwareProvenance.SOFTWARE),
            accepted("the minimum version", SoftwareProvenance.software(SoftwareProvenance.MIN_VERSION)),
            accepted("a newer minor version",
                SoftwareProvenance.software(CURRENT_VERSION.nextMinor().getVersion())),
            accepted("a newer patch version",
                SoftwareProvenance.software(CURRENT_VERSION.nextPatch().getVersion())),
            new SoftwareCase("a newer major version",
                SoftwareProvenance.software(CURRENT_VERSION.nextMajor().getVersion()),
                NewerMajorVersionException.class),
            foreign("no software value", null),
            foreign("an empty software value", ""),
            foreign("another program", "MuseScore 4.0"),
            foreign("another program whose name starts with SongScribe", "SongScribeMax 1.0"),
            new SoftwareCase("a version that is no version number",
                SoftwareProvenance.software("2.x"), UnsupportedVersionException.class),
            new SoftwareCase("a version below the minimum",
                SoftwareProvenance.software(belowMinimum), UnsupportedVersionException.class)
        );
    }

    private static SoftwareCase accepted(String description, String software) {
        return new SoftwareCase(description, software, null);
    }

    private static SoftwareCase foreign(String description, @Nullable String software) {
        return new SoftwareCase(description, software, ForeignSoftwareException.class);
    }
}
